package com.karyaflow.ai.data.remote

import android.util.Base64
import android.util.Xml
import com.karyaflow.ai.BuildConfig
import com.karyaflow.ai.data.local.entity.AnalyticsInsightEntity
import com.karyaflow.ai.domain.model.AspectRatioOption
import com.karyaflow.ai.domain.model.AudienceTarget
import com.karyaflow.ai.domain.model.CaptionOption
import com.karyaflow.ai.domain.model.ContentGoal
import com.karyaflow.ai.domain.model.DramaSeriesProfile
import com.karyaflow.ai.domain.model.GeminiVoiceOption
import com.karyaflow.ai.domain.model.SalesProductBrief
import com.karyaflow.ai.domain.model.ScenePrompt
import com.karyaflow.ai.domain.model.StoryGenre
import com.karyaflow.ai.domain.model.TrendingTopic
import com.karyaflow.ai.domain.model.VideoIdea
import com.karyaflow.ai.domain.model.VideoScript
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.StringReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit

class GeminiService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    val hasApiKey: Boolean
        get() = BuildConfig.GEMINI_API_KEY.isNotBlank()

    companion object {
        const val PHOTOREALISTIC_KEYWORDS_ID =
            "Photorealistic raw candid footage, real Indonesian person, natural skin texture with pores, shot on 35mm lens, natural lighting, slight handheld camera movement, 4k realistic video, no 3D render, no cartoon, no CGI"
        const val PHOTOREALISTIC_KEYWORDS_GLOBAL =
            "Photorealistic raw candid footage, real expressive young adult creator, natural skin texture with pores, shot on 35mm lens, natural lighting, slight handheld camera movement, 4k realistic video, no 3D render, no cartoon, no CGI"
        const val DEFAULT_MASTER_VISUAL_ANCHOR_ID =
            "Indonesian young person in early 20s, short textured black hair, wearing a clean navy blue crewneck t-shirt and dark grey chinos, seated in a warm sunlit modern minimalist Indonesian workspace with light wooden desk and indoor green plant, natural warm daylight from side window, 35mm lens, candid angle"
        const val DEFAULT_MASTER_VISUAL_ANCHOR_GLOBAL =
            "Relatable modern creator in mid-20s, neat contemporary hairstyle, wearing an olive-green casual overshirt over a crisp white crew t-shirt and dark jeans, in a warm sunlit modern minimalist apartment studio with oak desk, indoor plant, and natural window daylight, 35mm lens, candid angle"
    }

    private fun photorealisticKeywords(audienceTarget: AudienceTarget): String =
        if (audienceTarget == AudienceTarget.GLOBAL_ENGLISH) PHOTOREALISTIC_KEYWORDS_GLOBAL else PHOTOREALISTIC_KEYWORDS_ID

    private fun visualStyleKeywords(audienceTarget: AudienceTarget, storyGenre: StoryGenre): String {
        return if (storyGenre.isAnimated3D) {
            storyGenre.stylePrompt
        } else {
            "${storyGenre.stylePrompt}, ${photorealisticKeywords(audienceTarget)}"
        }
    }

    private fun defaultAnchor(
        audienceTarget: AudienceTarget,
        storyGenre: StoryGenre = StoryGenre.DRAMA_ID
    ): String {
        if (storyGenre == StoryGenre.ANIMATION_3D) {
            return "Expressive 3D animated young hero with bright amber eyes, spiky dark chestnut hair, wearing a teal utility jacket over a mustard hoodie, inside a whimsical sunlit lantern-lit workshop with glowing crystal props, rich Pixar-inspired volumetric lighting"
        }
        return if (audienceTarget == AudienceTarget.GLOBAL_ENGLISH) DEFAULT_MASTER_VISUAL_ANCHOR_GLOBAL else DEFAULT_MASTER_VISUAL_ANCHOR_ID
    }

    private fun ensureStyledPrompt(
        prompt: String,
        audienceTarget: AudienceTarget,
        aspectRatio: AspectRatioOption,
        storyGenre: StoryGenre
    ): String {
        var cleaned = prompt.trim()
        cleaned = cleaned.replace(Regex("^Vertical 9:16( portrait)? aspect ratio[^,]*,\\s*", RegexOption.IGNORE_CASE), "")
        cleaned = cleaned.replace(Regex("^Horizontal 16:9( widescreen cinema)? aspect ratio[^,]*,\\s*", RegexOption.IGNORE_CASE), "")
        val styleTag = visualStyleKeywords(audienceTarget, storyGenre)
        val hasStyle = cleaned.contains("Photorealistic raw candid footage", ignoreCase = true) ||
            cleaned.contains("3D CGI cinematic animated movie", ignoreCase = true)
        val base = if (cleaned.endsWith(",")) cleaned.dropLast(1).trim() else cleaned
        val withStyle = if (hasStyle) base else "$base, $styleTag"
        return "${aspectRatio.promptPrefix}$withStyle"
    }

    private fun buildConsistentVisualPrompt(
        rawPrompt: String,
        masterVisualAnchor: String,
        sceneIndex: Int,
        audienceTarget: AudienceTarget,
        aspectRatio: AspectRatioOption = AspectRatioOption.VERTICAL_9_16,
        storyGenre: StoryGenre = StoryGenre.DRAMA_ID,
        isDramaSeries: Boolean = false
    ): String {
        val anchor = masterVisualAnchor.ifBlank { defaultAnchor(audienceTarget, storyGenre) }.trim().trimEnd('.')
        val keywords = visualStyleKeywords(audienceTarget, storyGenre)
        var base = rawPrompt.trim()
        base = base.replace(Regex("^Vertical 9:16( portrait)? aspect ratio[^,]*,\\s*", RegexOption.IGNORE_CASE), "")
        base = base.replace(Regex("^Horizontal 16:9( widescreen cinema)? aspect ratio[^,]*,\\s*", RegexOption.IGNORE_CASE), "")
        base = base.replace(Regex(",?\\s*Photorealistic raw candid footage.*$", RegexOption.IGNORE_CASE), "").trim()
        base = base.replace(Regex(",?\\s*High-end 3D CGI cinematic animated movie.*$", RegexOption.IGNORE_CASE), "").trim()
        base = base.replace(Regex(",?\\s*(cinematic Indonesian|Korean drama|high-octane theatrical|eerie atmospheric|bright lively modern comedy).*$", RegexOption.IGNORE_CASE), "").trim()
        base = base.replace(Regex("^Master Visual Anchor:?\\s*[^.]+\\.\\s*", RegexOption.IGNORE_CASE), "").trim()
        base = base.replace(Regex("^Continuing smoothly from [^:]*:\\s*", RegexOption.IGNORE_CASE), "").trim()
        base = base.replace(Regex("^Scene 1 Hook setup:\\s*", RegexOption.IGNORE_CASE), "").trim()
        base = base.replace(Regex("^Episode Scene 1 Opening Hook:\\s*", RegexOption.IGNORE_CASE), "").trim()

        val transition = if (sceneIndex > 1) {
            "Continuing smoothly from Scene ${sceneIndex - 1} end position with exact same character, identical outfit, same room/location, and consistent lighting angle: "
        } else if (isDramaSeries) {
            "Episode Scene 1 Opening Hook: "
        } else {
            "Scene 1 Hook setup: "
        }

        return "${aspectRatio.promptPrefix}Master Visual Anchor: $anchor. $transition$base, $keywords"
    }

    suspend fun fetchGoogleTrendsRss(audienceTarget: AudienceTarget): Result<List<TrendingTopic>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url(audienceTarget.rssUrl)
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                    )
                    .header("Accept", "application/rss+xml, application/xml, text/xml;q=0.9, */*;q=0.8")
                    .get()
                    .build()

                val xmlText = client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful || body.isBlank()) {
                        throw IllegalStateException("Gagal memuat RSS Google Trends (${response.code}).")
                    }
                    body
                }
                parseGoogleTrendsXml(xmlText).take(15)
            }
        }

    private fun parseGoogleTrendsXml(xmlText: String): List<TrendingTopic> {
        val topics = mutableListOf<TrendingTopic>()
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(StringReader(xmlText))
        }

        var insideItem = false
        var currentTitle = ""
        var currentTraffic = ""
        var currentPubDate = ""
        var currentNewsHint = ""
        var currentTag = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name.orEmpty()
                    if (currentTag.equals("item", ignoreCase = true)) {
                        insideItem = true
                        currentTitle = ""
                        currentTraffic = ""
                        currentPubDate = ""
                        currentNewsHint = ""
                    }
                }

                XmlPullParser.TEXT -> {
                    val text = parser.text?.trim().orEmpty()
                    if (insideItem && text.isNotEmpty()) {
                        when {
                            currentTag.equals("title", ignoreCase = true) -> {
                                if (currentTitle.isBlank()) currentTitle = text
                            }
                            currentTag.equals("ht:approx_traffic", ignoreCase = true) ||
                                currentTag.equals("approx_traffic", ignoreCase = true) -> {
                                if (currentTraffic.isBlank()) currentTraffic = text
                            }
                            currentTag.equals("pubDate", ignoreCase = true) -> {
                                if (currentPubDate.isBlank()) currentPubDate = text
                            }
                            currentTag.equals("ht:news_item_title", ignoreCase = true) ||
                                currentTag.equals("news_item_title", ignoreCase = true) -> {
                                if (currentNewsHint.isBlank()) currentNewsHint = text
                            }
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    val endTag = parser.name.orEmpty()
                    if (endTag.equals("item", ignoreCase = true) && insideItem) {
                        if (currentTitle.isNotBlank()) {
                            topics.add(
                                TrendingTopic(
                                    title = currentTitle,
                                    approxTraffic = currentTraffic.ifBlank { "Trending" },
                                    pubDate = currentPubDate,
                                    newsHint = currentNewsHint
                                )
                            )
                        }
                        insideItem = false
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return topics
    }

    suspend fun generateDramaSeriesBible(
        seriesProfile: DramaSeriesProfile,
        storyGenre: StoryGenre,
        audienceTarget: AudienceTarget,
        aspectRatio: AspectRatioOption,
        niche: String,
        isNextEpisode: Boolean,
        trendingTopics: List<TrendingTopic>,
        useDemoMode: Boolean
    ): Result<DramaSeriesProfile> = withContext(Dispatchers.IO) {
        val targetEpisode = if (isNextEpisode) (seriesProfile.episodeNumber.coerceAtLeast(1) + 1) else 1
        val demoResult = demoDramaBible(
            seriesProfile = seriesProfile,
            storyGenre = storyGenre,
            audienceTarget = audienceTarget,
            isNextEpisode = isNextEpisode,
            targetEpisode = targetEpisode
        )
        if (useDemoMode || !hasApiKey) {
            return@withContext Result.success(demoResult)
        }

        val isEnglish = audienceTarget == AudienceTarget.GLOBAL_ENGLISH
        val trendsHint = trendingTopics.take(5).joinToString("; ") { it.title }.ifBlank { niche }
        val prompt = if (isEnglish) {
            if (isNextEpisode) {
                """
                    You are an acclaimed Showrunner at KARYAFLOW AI writing Episode $targetEpisode of an ongoing 1-minute vertical/widescreen micro-drama series.
                    Genre: ${storyGenre.label} | Aspect Ratio: ${aspectRatio.label}.
                    STRICT LANGUAGE RULE: Generate "seriesTitle" and "synopsis" 100% in NATIVE ENGLISH. Keep "characterBible" in detailed visual English.
                    EXISTING SERIES TITLE: "${seriesProfile.seriesTitle.ifBlank { demoResult.seriesTitle }}"
                    LOCKED CHARACTER BIBLE (DO NOT CHANGE names, ages, outfits, or main setting):
                    "${seriesProfile.characterBible.ifBlank { demoResult.characterBible }}"
                    PREVIOUS EPISODE CLIFFHANGER TO CONTINUE DIRECTLY FROM:
                    "${seriesProfile.lastCliffhangerSummary.ifBlank { seriesProfile.synopsis }}"

                    Write a high-tension Episode $targetEpisode synopsis picking up at the exact second the Episode ${targetEpisode - 1} cliffhanger ended, escalating the stakes for a new 60-second episode.
                    Reply ONLY with valid JSON object:
                    {
                      "seriesTitle": "${seriesProfile.seriesTitle.ifBlank { demoResult.seriesTitle }}",
                      "episodeNumber": $targetEpisode,
                      "synopsis": "2-3 gripping English sentences continuing directly from Episode ${targetEpisode - 1} cliffhanger",
                      "characterBible": "${seriesProfile.characterBible.ifBlank { demoResult.characterBible }}"
                    }
                """.trimIndent()
            } else {
                """
                    You are an acclaimed Showrunner at KARYAFLOW AI creating Episode 1 of a brand-new addictive 1-minute micro-drama series.
                    Genre: ${storyGenre.label} | Style: ${storyGenre.stylePrompt} | Aspect Ratio: ${aspectRatio.label} | Theme/Trends hint: "$trendsHint".
                    STRICT LANGUAGE RULE: Generate "seriesTitle" and "synopsis" 100% in NATIVE ENGLISH. Generate "characterBible" in detailed visual English.
                    Make a punchy memorable series title, an addictive Episode 1 hook synopsis, and a crystal-clear "characterBible" describing 1-2 fixed characters (exact age, hairstyle, exact clothing items & colors) + 1 fixed main room/location + lighting mood so Meta AI keeps 100% consistency across episodes.
                    Reply ONLY with valid JSON object:
                    {
                      "seriesTitle": "Short punchy series title",
                      "episodeNumber": 1,
                      "synopsis": "2-3 gripping sentences setting up Episode 1 conflict and big twist",
                      "characterBible": "Exact English visual description of protagonist(s), outfits with colors, recurring room/location, and ${storyGenre.label} lighting"
                    }
                """.trimIndent()
            }
        } else {
            if (isNextEpisode) {
                """
                    Kamu adalah Showrunner Serial Drama Pendek 1 Menit di KARYAFLOW AI yang menulis kelanjutan Episode $targetEpisode.
                    Genre: ${storyGenre.label} | Orientasi Layar: ${aspectRatio.label}.
                    JUDUL SERIAL TETAP: "${seriesProfile.seriesTitle.ifBlank { demoResult.seriesTitle }}"
                    CHARACTER BIBLE TETAP (DILARANG MENGUBAH nama tokoh, umur, pakaian, atau lokasi utama):
                    "${seriesProfile.characterBible.ifBlank { demoResult.characterBible }}"
                    CLIFFHANGER EPISODE ${targetEpisode - 1} YANG WAJIB DILANJUTKAN LANGSUNG:
                    "${seriesProfile.lastCliffhangerSummary.ifBlank { seriesProfile.synopsis }}"

                    Buat sinopsis Episode $targetEpisode dalam Bahasa Indonesia dramatis yang menyambung tepat 1 detik setelah cliffhanger Episode ${targetEpisode - 1}, dengan eskalasi konflik baru berdurasi 60 detik.
                    Balas HANYA JSON object valid:
                    {
                      "seriesTitle": "${seriesProfile.seriesTitle.ifBlank { demoResult.seriesTitle }}",
                      "episodeNumber": $targetEpisode,
                      "synopsis": "2-3 kalimat Bahasa Indonesia menegangkan melanjutkan langsung cliffhanger episode sebelumnya",
                      "characterBible": "${seriesProfile.characterBible.ifBlank { demoResult.characterBible }}"
                    }
                """.trimIndent()
            } else {
                """
                    Kamu adalah Showrunner Serial Drama Pendek 1 Menit di KARYAFLOW AI yang merancang Episode 1 serial baru yang bikin ketagihan penonton TikTok/Reels/YouTube.
                    Genre: ${storyGenre.label} | Gaya Visual: ${storyGenre.stylePrompt} | Orientasi Layar: ${aspectRatio.label} | Inspirasi Tren/Tema: "$trendsHint".
                    Buat "seriesTitle" & "synopsis" dalam Bahasa Indonesia yang emosional dan memikat, serta "characterBible" dalam BAHASA INGGRIS visual super detail (1-2 nama tokoh tetap, usia, gaya rambut, warna pakaian lengkap, lokasi ruangan utama, dan pencahayaan) agar konsisten 100% di Meta AI dari episode ke episode.
                    Balas HANYA JSON object valid:
                    {
                      "seriesTitle": "Judul serial singkat yang kuat dan bikin penasaran",
                      "episodeNumber": 1,
                      "synopsis": "2-3 kalimat Bahasa Indonesia konflik pembuka Episode 1 yang emosional dan mengejutkan",
                      "characterBible": "Detailed English visual anchor of fixed characters, exact clothing colors, main recurring location, and ${storyGenre.label} cinematography"
                    }
                """.trimIndent()
            }
        }

        runCatching {
            val raw = callGeminiJson(
                prompt = prompt,
                useGoogleSearch = true,
                temperature = 1.15,
                topP = 0.95
            )
            val obj = JSONObject(extractJsonObject(raw))
            val resolvedTitle = if (isNextEpisode && seriesProfile.seriesTitle.isNotBlank()) {
                seriesProfile.seriesTitle
            } else {
                obj.optString("seriesTitle").trim().ifBlank { demoResult.seriesTitle }
            }
            val resolvedBible = if (isNextEpisode && seriesProfile.characterBible.isNotBlank()) {
                seriesProfile.characterBible
            } else {
                obj.optString("characterBible").trim().ifBlank { demoResult.characterBible }
            }
            DramaSeriesProfile(
                seriesTitle = resolvedTitle,
                episodeNumber = targetEpisode,
                synopsis = obj.optString("synopsis").trim().ifBlank { demoResult.synopsis },
                characterBible = resolvedBible,
                lastCliffhangerSummary = if (isNextEpisode) "" else seriesProfile.lastCliffhangerSummary
            )
        }.recoverCatching {
            if (useDemoMode) demoResult else throw it
        }
    }

    suspend fun generateDailyIdeas(
        niche: String,
        contentGoal: ContentGoal,
        salesBrief: SalesProductBrief,
        audienceTarget: AudienceTarget,
        sceneCount: Int,
        trendingTopics: List<TrendingTopic>,
        recentIdeaHistory: List<String>,
        recentInsights: List<AnalyticsInsightEntity>,
        useDemoMode: Boolean,
        aspectRatio: AspectRatioOption = AspectRatioOption.VERTICAL_9_16,
        storyGenre: StoryGenre = StoryGenre.DRAMA_ID,
        dramaSeriesProfile: DramaSeriesProfile = DramaSeriesProfile()
    ): Result<List<VideoIdea>> = withContext(Dispatchers.IO) {
        if (useDemoMode || !hasApiKey) {
            return@withContext Result.success(
                demoIdeas(
                    niche = niche,
                    contentGoal = contentGoal,
                    salesBrief = salesBrief,
                    audienceTarget = audienceTarget,
                    trendingTopics = trendingTopics,
                    insights = recentInsights,
                    storyGenre = storyGenre,
                    dramaSeriesProfile = dramaSeriesProfile
                )
            )
        }

        val isDrama = contentGoal == ContentGoal.DRAMA_SERIES
        val effectiveScenes = if (isDrama) 6 else sceneCount
        val targetDurationSec = if (isDrama) 60 else effectiveScenes * 5
        val isEnglish = audienceTarget == AudienceTarget.GLOBAL_ENGLISH
        val trendsBlock = if (trendingTopics.isEmpty()) {
            if (isEnglish) "Use live Google Search to discover today's top surging US/global topics."
            else "Gunakan Google Search langsung untuk menemukan topik viral Indonesia hari ini."
        } else {
            trendingTopics.take(15).mapIndexed { i, t ->
                val hint = if (t.newsHint.isNotBlank()) " — ${t.newsHint}" else ""
                "${i + 1}. ${t.title} (${t.approxTraffic})$hint"
            }.joinToString("\n")
        }

        val historyBlock = if (recentIdeaHistory.isEmpty()) {
            if (isEnglish) "No prior history yet." else "Belum ada riwayat ide sebelumnya."
        } else {
            recentIdeaHistory.take(15).joinToString("\n") { "- $it" }
        }

        val insightContext = if (recentInsights.isEmpty()) {
            if (isEnglish) "No prior analytics insights." else "Belum ada data performa sebelumnya."
        } else {
            recentInsights.joinToString("\n") {
                "- \"${it.ideaTitle}\" (${it.niche}): ${it.views} views, ${it.likes} likes. Notes: ${it.notes}"
            }
        }

        val prompt = if (isEnglish) {
            val modeDirective = when (contentGoal) {
                ContentGoal.SALES_AFFILIATE -> {
                    val product = salesBrief.productName.ifBlank { "Featured Product ($niche)" }
                    val benefit = salesBrief.mainBenefitPromo.ifBlank { "Limited-time deal & warranty" }
                    val problem = salesBrief.targetProblem.ifBlank { "everyday frustration in $niche" }
                    """
                        CONTENT GOAL: PRODUCT & AFFILIATE SALES.
                        Genre Aesthetic: ${storyGenre.label} | Screen Format: ${aspectRatio.label}.
                        Product/Service: "$product"
                        Key Benefit / Offer: "$benefit"
                        Target Pain Point: "$problem"
                        Create 5 diverse high-converting angles: Problem-Agitate-Solve, Honest Review, Before vs After, Hands-on Demo, Urgency Offer.
                    """.trimIndent()
                }
                ContentGoal.DRAMA_SERIES -> {
                    val seriesTitle = dramaSeriesProfile.seriesTitle.ifBlank { "New ${storyGenre.label} Micro-Series" }
                    val epNum = dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
                    val prevCliff = dramaSeriesProfile.lastCliffhangerSummary.ifBlank { dramaSeriesProfile.synopsis }
                    """
                        CONTENT GOAL: 1-MINUTE SERIALIZED DRAMA SERIES (6 scenes × 10 seconds = 60s).
                        Genre: ${storyGenre.label} | Screen Format: ${aspectRatio.label}.
                        Series Title: "$seriesTitle" | Target Episode: #$epNum | Story Context: "$prevCliff"
                        Create 5 dramatic cliffhanger episode plot directions for Episode #$epNum tailored to ${storyGenre.label}.
                    """.trimIndent()
                }
                else -> {
                    """
                        CONTENT GOAL: VIRAL EDUCATION & STORYTELLING.
                        Genre Visual Style: ${storyGenre.label} | Screen Format: ${aspectRatio.label}.
                        Focus on 5 fresh, scroll-stopping angles built for high saves, shares, and comments in "$niche".
                    """.trimIndent()
                }
            }

            """
                You are the Lead Viral Content Strategist at KARYAFLOW AI targeting GLOBAL / US English audiences.
                STRICT LANGUAGE RULE: Generate 100% of your output in natural, idiomatic NATIVE ENGLISH (US/Global). Zero Indonesian words allowed anywhere.
                Target duration: $targetDurationSec seconds ($effectiveScenes scenes). Niche: "$niche".
                $modeDirective

                REAL GOOGLE TRENDS US TODAY (use Google Search Grounding to verify fresh context and connect with niche "$niche"):
                $trendsBlock

                ANTI-MONOTONY BLACKLIST (DO NOT repeat, clone, or closely paraphrase these recent 15 titles/hooks):
                $historyBlock

                PRIOR ANALYTICS CONTEXT:
                $insightContext

                Reply ONLY with a valid JSON array of 5 objects:
                [
                  {
                    "id": "idea_1",
                    "title": "Punchy English title max 12 words",
                    "hookAngle": "Fresh opening hook line with high curiosity or emotional tension",
                    "angleTag": "${storyGenre.label} / Hook / Plot Twist",
                    "trendSource": "Google Trends US — 100K+ searches"
                  }
                ]
            """.trimIndent()
        } else {
            val modeDirective = when (contentGoal) {
                ContentGoal.SALES_AFFILIATE -> {
                    val product = salesBrief.productName.ifBlank { "Produk Unggulan ($niche)" }
                    val benefit = salesBrief.mainBenefitPromo.ifBlank { "Promo spesial hari ini & bergaransi" }
                    val problem = salesBrief.targetProblem.ifBlank { "Masalah harian calon pembeli di niche $niche" }
                    """
                        MODE TUJUAN: KONTEN JUALAN (PRODUK & AFFILIATE).
                        Gaya Film/Visual: ${storyGenre.label} | Orientasi Layar: ${aspectRatio.label}.
                        Detail Produk/Jasa: "$product" | Keunggulan Utama: "$benefit" | Masalah Pembeli: "$problem".
                        Buat 5 sudut pandang jualan yang segar dan berbeda: Problem-Agitate-Solve, Review Jujur, Sebelum vs Sesudah, Unboxing/Demo, Promo Terbatas.
                    """.trimIndent()
                }
                ContentGoal.DRAMA_SERIES -> {
                    val seriesTitle = dramaSeriesProfile.seriesTitle.ifBlank { "Serial ${storyGenre.label} Baru" }
                    val epNum = dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
                    val prevCliff = dramaSeriesProfile.lastCliffhangerSummary.ifBlank { dramaSeriesProfile.synopsis }
                    """
                        MODE TUJUAN: DRAMA SERIES 1 MENIT (6 Adegan × 10 Detik = 60 Detik).
                        Genre: ${storyGenre.label} | Orientasi Layar: ${aspectRatio.label}.
                        Judul Serial: "$seriesTitle" | Episode #$epNum | Konteks Sebelumnya: "$prevCliff".
                        Buat 5 variasi alur Episode #$epNum yang menegangkan dengan ending cliffhanger menggantung khas ${storyGenre.label}.
                    """.trimIndent()
                }
                else -> {
                    """
                        MODE TUJUAN: KONTEN BIASA (EDUKASI & VIRAL).
                        Gaya Film/Visual: ${storyGenre.label} | Orientasi Layar: ${aspectRatio.label}.
                        Fokus menghasilkan 5 ide segar yang memancing rasa penasaran tinggi, save/share, dan komentar aktif di niche "$niche".
                    """.trimIndent()
                }
            }

            """
                Kamu adalah Kepala Strategi Konten AI di KARYAFLOW AI untuk TARGET AUDIENS INDONESIA.
                Tugas: Buat tepat 5 ide video (${aspectRatio.label}, durasi $targetDurationSec detik / $effectiveScenes adegan) dalam Bahasa Indonesia natural untuk niche: "$niche".
                $modeDirective

                DATA TREN NYATA GOOGLE TRENDS INDONESIA HARI INI (gunakan Google Search Grounding untuk riset konteks terbaru & hubungkan secara kreatif dengan niche "$niche"):
                $trendsBlock

                DAFTAR ANTI-MONOTON (DILARANG mengulang atau memparafrase 15 judul & pola hook lama berikut):
                $historyBlock

                Konteks analisa performa sebelumnya:
                $insightContext

                Setiap ide WAJIB menyertakan "trendSource" (contoh: "Google Trends — 100rb+ pencarian" atau topik tren yang dirujuk).
                Balas HANYA dalam JSON valid array of objects:
                [
                  {
                    "id": "idea_1",
                    "title": "Judul segar maksimal 12 kata",
                    "hookAngle": "Kalimat hook pembuka 3 detik yang unik & penuh tensi",
                    "angleTag": "${storyGenre.label} / Konflik / Plot Twist",
                    "trendSource": "Google Trends — 100rb+ pencarian"
                  }
                ]
            """.trimIndent()
        }

        runCatching {
            val raw = callGeminiJson(
                prompt = prompt,
                useGoogleSearch = true,
                temperature = 1.15,
                topP = 0.95
            )
            val cleaned = extractJsonArray(raw)
            val arr = JSONArray(cleaned)
            val defaultSourcePrefix = if (isEnglish) "Google Trends US" else "Google Trends ID"
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val fallbackTrend = trendingTopics.getOrNull(i)
                    val parsedSource = obj.optString("trendSource").trim().ifBlank {
                        if (fallbackTrend != null) {
                            "$defaultSourcePrefix — ${fallbackTrend.approxTraffic} (${fallbackTrend.title.take(28)})"
                        } else {
                            if (isEnglish) "Google Search Live Trends" else "Google Search Tren Terkini"
                        }
                    }
                    add(
                        VideoIdea(
                            id = obj.optString("id", "idea_${i + 1}"),
                            title = obj.optString("title"),
                            hookAngle = obj.optString("hookAngle"),
                            angleTag = obj.optString("angleTag", storyGenre.label),
                            trendSource = parsedSource
                        )
                    )
                }
            }.ifEmpty {
                demoIdeas(
                    niche = niche,
                    contentGoal = contentGoal,
                    salesBrief = salesBrief,
                    audienceTarget = audienceTarget,
                    trendingTopics = trendingTopics,
                    insights = recentInsights,
                    storyGenre = storyGenre,
                    dramaSeriesProfile = dramaSeriesProfile
                )
            }
        }.recoverCatching {
            if (useDemoMode) {
                demoIdeas(
                    niche = niche,
                    contentGoal = contentGoal,
                    salesBrief = salesBrief,
                    audienceTarget = audienceTarget,
                    trendingTopics = trendingTopics,
                    insights = recentInsights,
                    storyGenre = storyGenre,
                    dramaSeriesProfile = dramaSeriesProfile
                )
            } else {
                throw it
            }
        }
    }

    suspend fun generateAndPolishScript(
        niche: String,
        contentGoal: ContentGoal,
        salesBrief: SalesProductBrief,
        audienceTarget: AudienceTarget,
        sceneCount: Int,
        idea: VideoIdea,
        revisionNote: String?,
        trendingTopics: List<TrendingTopic> = emptyList(),
        recentIdeaHistory: List<String> = emptyList(),
        useDemoMode: Boolean,
        hasModelPhoto: Boolean = false,
        productPhotoCount: Int = 0,
        aspectRatio: AspectRatioOption = AspectRatioOption.VERTICAL_9_16,
        storyGenre: StoryGenre = StoryGenre.DRAMA_ID,
        dramaSeriesProfile: DramaSeriesProfile = DramaSeriesProfile()
    ): Result<VideoScript> = withContext(Dispatchers.IO) {
        val isDrama = contentGoal == ContentGoal.DRAMA_SERIES
        val safeSceneCount = if (isDrama) 6 else sceneCount.coerceIn(3, 12)
        val sceneDurationSec = if (isDrama) 10 else 5
        val totalSeconds = safeSceneCount * sceneDurationSec

        if (useDemoMode || !hasApiKey) {
            return@withContext Result.success(
                demoScript(
                    niche = niche,
                    contentGoal = contentGoal,
                    salesBrief = salesBrief,
                    audienceTarget = audienceTarget,
                    sceneCount = safeSceneCount,
                    sceneDurationSec = sceneDurationSec,
                    idea = idea,
                    revisionNote = revisionNote,
                    hasModelPhoto = hasModelPhoto,
                    productPhotoCount = productPhotoCount,
                    aspectRatio = aspectRatio,
                    storyGenre = storyGenre,
                    dramaSeriesProfile = dramaSeriesProfile
                )
            )
        }

        val isEnglish = audienceTarget == AudienceTarget.GLOBAL_ENGLISH
        val keywords = visualStyleKeywords(audienceTarget, storyGenre)
        val lockedCharacterBible = if (isDrama && dramaSeriesProfile.characterBible.isNotBlank()) {
            dramaSeriesProfile.characterBible.trim()
        } else {
            ""
        }

        val noteSection = if (revisionNote.isNullOrBlank()) {
            if (isEnglish) "No revision note." else "Tidak ada catatan revisi khusus."
        } else {
            if (isEnglish) "Mandatory user revision note: $revisionNote"
            else "Catatan revisi pengguna yang WAJIB diterapkan: $revisionNote"
        }

        val modelDirective = if (hasModelPhoto) {
            "For Scene 1, Scene 2, and Scene $safeSceneCount, MUST include in visualPrompt: \"Keep the exact same face, hairstyle, skin tone, and character identity matching the attached Model reference photo\"."
        } else if (storyGenre.isAnimated3D) {
            if (isEnglish) "Use consistent 3D CGI animated characters across all $safeSceneCount scenes."
            else "Gunakan tokoh animasi 3D CGI sinematik yang konsisten 100% di seluruh $safeSceneCount adegan."
        } else {
            if (isEnglish) "Use a natural photorealistic character consistent across all $safeSceneCount scenes."
            else "Gunakan deskripsi tokoh manusia nyata yang natural & konsisten pada seluruh $safeSceneCount adegan."
        }

        val productDirective = if (contentGoal == ContentGoal.SALES_AFFILIATE && productPhotoCount > 0) {
            "For Scene 3 through Scene $safeSceneCount, MUST include in visualPrompt: \"Keep the exact shape, color, texture, label, and packaging 100% identical to the attached real Product reference photo(s) without distortion\"."
        } else {
            ""
        }

        val timeSlotsList = (1..safeSceneCount).joinToString(", ") { "\"${defaultTimeWindow(it, sceneDurationSec)}\"" }
        val trendContext = trendingTopics.take(5).joinToString("; ") { "${it.title} (${it.approxTraffic})" }
        val antiMonotoneNote = if (recentIdeaHistory.isNotEmpty()) {
            recentIdeaHistory.take(8).joinToString("; ")
        } else {
            "None"
        }

        val wordRangeRuleEn = if (isDrama) {
            "22–26 spoken words per scene (timed carefully for a 10-second emotional narration per scene)"
        } else {
            "MINIMUM 10–15 spoken words per scene"
        }
        val wordRangeRuleId = if (isDrama) {
            "WAJIB tepat 22–26 kata per adegan (pas untuk durasi Voice Over 10 detik per adegan)"
        } else {
            "MINIMAL 10–15 kata per adegan"
        }

        val prompt = if (isEnglish) {
            val formulaInstruction = when (contentGoal) {
                ContentGoal.SALES_AFFILIATE -> {
                    val product = salesBrief.productName.ifBlank { "Featured Product ($niche)" }
                    val benefit = salesBrief.mainBenefitPromo.ifBlank { "fast guaranteed results" }
                    val problem = salesBrief.targetProblem.ifBlank { "everyday frustration in $niche" }
                    """
                        MODE: PRODUCT & AFFILIATE SALES — EXACTLY $totalSeconds SECONDS ($safeSceneCount scenes × ${sceneDurationSec}s).
                        Genre Style: ${storyGenre.label} (${storyGenre.stylePrompt}) | Aspect Ratio: ${aspectRatio.label}.
                        Product: "$product" | Benefit/Offer: "$benefit" | Pain Point: "$problem".
                        - Scene 1 (Hook): Hit the pain point "$problem" immediately so viewers stop scrolling.
                        - Scenes 2..${safeSceneCount - 1}: Smooth progression from problem agitation -> product reveal -> hands-on demonstration -> proof/before-after -> daily lifestyle outcome.
                        - Scene $safeSceneCount (CTA): Strong call-to-action ("Tap the link or shop cart now while today's offer is live!").
                    """.trimIndent()
                }
                ContentGoal.DRAMA_SERIES -> {
                    val seriesTitle = dramaSeriesProfile.seriesTitle.ifBlank { idea.title }
                    val epNum = dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
                    val synopsis = dramaSeriesProfile.synopsis.ifBlank { idea.hookAngle }
                    val prevCliff = dramaSeriesProfile.lastCliffhangerSummary
                    val cliffBlock = if (prevCliff.isNotBlank()) "MUST CONTINUE DIRECTLY FROM PREVIOUS EPISODE CLIFFHANGER: \"$prevCliff\"" else ""
                    """
                        MODE: SERIALIZED 1-MINUTE DRAMA SERIES — EXACTLY 60 SECONDS (6 scenes × 10 seconds each).
                        Series Title: "$seriesTitle" — Episode #$epNum | Genre: ${storyGenre.label} | Aspect Ratio: ${aspectRatio.label}.
                        Episode Synopsis: "$synopsis"
                        $cliffBlock
                        MANDATORY 6-SCENE DRAMATURGY ARC:
                        - Scene 1 ("Conflict Hook" / 00:00 - 00:10): Immediate tense situation or shocking reveal hooking viewers in second 1.
                        - Scene 2 ("Reaction" / 00:10 - 00:20): Emotional facial/physical reaction and initial confrontation.
                        - Scene 3 ("Escalating Conflict" / 00:20 - 00:30): Stakes rise sharply with unexpected pressure or secret clue.
                        - Scene 4 ("Turning Point" / 00:30 - 00:40): Crucial realization, betrayal reveal, or bold counter-move.
                        - Scene 5 ("Climax" / 00:40 - 00:50): Peak dramatic showdown of the episode.
                        - Scene 6 ("Suspenseful Cliffhanger" / 00:50 - 01:00): Unresolved shocking twist ending right at a gasp moment + narrator tease for Episode ${epNum + 1}.
                        Also populate "cliffhangerSummary" with 1-2 sentences describing the exact unresolved moment at the end of Scene 6 for Episode ${epNum + 1}.
                    """.trimIndent()
                }
                else -> {
                    """
                        MODE: VIRAL EDUCATION — EXACTLY $totalSeconds SECONDS ($safeSceneCount scenes × ${sceneDurationSec}s).
                        Genre Visual Style: ${storyGenre.label} | Aspect Ratio: ${aspectRatio.label}.
                        - Scene 1 (Hook): High-curiosity opening statement that stops scrolling in 2 seconds.
                        - Scenes 2..${safeSceneCount - 1}: Step-by-step actionable insights, real examples, and tangible proof.
                        - Scene $safeSceneCount (CTA): Save, follow, and comment engagement prompt.
                    """.trimIndent()
                }
            }

            val anchorRule = if (lockedCharacterBible.isNotBlank()) {
                "LOCKED CHARACTER BIBLE — YOU MUST USE THIS EXACT STRING AS \"masterVisualAnchor\" VERBATIM:\n\"$lockedCharacterBible\""
            } else {
                "Define ONE specific \"masterVisualAnchor\" in English (age, hairstyle, exact outfit & colors, room/location, ${storyGenre.label} lighting) and keep that EXACT same anchor across all $safeSceneCount scenes."
            }

            """
                You are an AI Scriptwriter, Showrunner, Visual Director, and Self-Critique Editor for ${aspectRatio.label} videos lasting EXACTLY $totalSeconds SECONDS ($safeSceneCount scenes × ${sceneDurationSec} seconds each).
                STRICT LANGUAGE RULE: Output 100% NATIVE ENGLISH across ALL fields (voiceOverLine, hook, body, cta, roleLabel, selfCritiqueNote, masterVisualAnchor, visualPrompt, cliffhangerSummary). ZERO Indonesian words.
                Niche: "$niche" | Idea: "${idea.title}" | Hook Angle: "${idea.hookAngle}" | Genre: "${storyGenre.label}" | Trend Context: "$trendContext".
                Avoid repeating old hook patterns: $antiMonotoneNote
                $formulaInstruction
                $noteSection
                $modelDirective
                $productDirective

                MASTER VISUAL ANCHOR RULE:
                $anchorRule

                MANDATORY RULES FOR ALL $safeSceneCount SCENES:
                1. Generate EXACTLY $safeSceneCount objects in "scenes" (sceneIndex 1..$safeSceneCount).
                2. "timeWindow": must strictly use $timeSlotsList.
                3. "voiceOverLine": Natural spoken English narration ready for TTS ($wordRangeRuleEn, NEVER empty or camera directions).
                4. "visualPrompt": Cinematic ${aspectRatio.code} English prompt matching ${storyGenre.label} (NO lip-sync talking-to-camera) starting with "${aspectRatio.promptPrefix}", referencing the exact same Master Visual Anchor, ending with "$keywords".

                Reply ONLY with a valid JSON object:
                {
                  "masterVisualAnchor": "${lockedCharacterBible.ifBlank { defaultAnchor(audienceTarget, storyGenre) }}",
                  "cliffhangerSummary": "Exact unresolved twist at Scene $safeSceneCount end (for series continuation)",
                  "hook": "Scene 1 voiceover summary",
                  "body": "Combined Scenes 2..${safeSceneCount - 1} voiceover",
                  "cta": "Scene $safeSceneCount voiceover",
                  "selfCritiqueNote": "Editor critique of pacing across $safeSceneCount scenes × ${sceneDurationSec}s ($totalSeconds seconds)",
                  "estimatedSeconds": $totalSeconds,
                  "scenes": [
                    {
                      "sceneIndex": 1,
                      "timeWindow": "${defaultTimeWindow(1, sceneDurationSec)}",
                      "roleLabel": "${if (isDrama) "Conflict Hook" else "Hook"}",
                      "voiceOverLine": "Spoken English voiceover line matching target word count...",
                      "visualPrompt": "${aspectRatio.promptPrefix}Master Visual Anchor: ..., ..., $keywords"
                    }
                  ]
                }
            """.trimIndent()
        } else {
            val formulaInstruction = when (contentGoal) {
                ContentGoal.SALES_AFFILIATE -> {
                    val product = salesBrief.productName.ifBlank { "Produk Unggulan ($niche)" }
                    val benefit = salesBrief.mainBenefitPromo.ifBlank { "Promo spesial & bergaransi" }
                    val problem = salesBrief.targetProblem.ifBlank { "Masalah utama pembeli di niche $niche" }
                    """
                        MODE: KONTEN JUALAN (PRODUK & AFFILIATE) — TEPAT $totalSeconds DETIK ($safeSceneCount Adegan × ${sceneDurationSec} detik).
                        Gaya Visual/Genre: ${storyGenre.label} | Rasio Layar: ${aspectRatio.label}.
                        Produk: "$product" | Keunggulan/Promo: "$benefit" | Masalah: "$problem".
                        - Scene 1 (Hook): Sentuh langsung masalah "$problem".
                        - Scene 2..${safeSceneCount - 1}: Alur bertahap dari masalah -> solusi -> demo fitur nyata "$product" -> bukti hasil "$benefit" -> pemakaian harian.
                        - Scene $safeSceneCount (CTA): Ajakan aksi tegas ("Klik Keranjang Kuning sekarang atau chat link di bio mumpung promo aktif!").
                    """.trimIndent()
                }
                ContentGoal.DRAMA_SERIES -> {
                    val seriesTitle = dramaSeriesProfile.seriesTitle.ifBlank { idea.title }
                    val epNum = dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
                    val synopsis = dramaSeriesProfile.synopsis.ifBlank { idea.hookAngle }
                    val prevCliff = dramaSeriesProfile.lastCliffhangerSummary
                    val cliffBlock = if (prevCliff.isNotBlank()) "WAJIB MENYAMBUNG LANGSUNG DARI CLIFFHANGER EPISODE SEBELUMNYA: \"$prevCliff\"" else ""
                    """
                        MODE: DRAMA SERIES 1 MENIT — TEPAT 60 DETIK (6 Adegan × 10 detik per adegan).
                        Judul Serial: "$seriesTitle" — Episode #$epNum | Genre: ${storyGenre.label} | Orientasi Layar: ${aspectRatio.label}.
                        Sinopsis Episode: "$synopsis"
                        $cliffBlock
                        STRUKTUR DRAMATURGI 6 ADEGAN WAJIB:
                        - Scene 1 ("Hook Konflik" / 00:00 - 00:10): Konflik pembuka menegangkan atau rahasia mengejutkan di detik pertama.
                        - Scene 2 ("Reaksi" / 00:10 - 00:20): Reaksi emosional tokoh utama & benturan awal.
                        - Scene 3 ("Konflik Memanas" / 00:20 - 00:30): Tekanan makin tinggi karena bukti/ucapan baru.
                        - Scene 4 ("Titik Balik" / 00:30 - 00:40): Fakta tak terduga atau keputusan berani membalikkan keadaan.
                        - Scene 5 ("Klimaks" / 00:40 - 00:50): Puncak ketegangan / konfrontasi emosional episode ini.
                        - Scene 6 ("Cliffhanger Menggantung" / 00:50 - 01:00): Kejutan akhir menggantung bikin penasaran + kalimat pancingan menuju Episode ${epNum + 1}.
                        Wajib isi "cliffhangerSummary" dengan 1-2 kalimat tepat posisi akhir adegan ke-6 agar Episode ${epNum + 1} bisa menyambung otomatis.
                    """.trimIndent()
                }
                else -> {
                    """
                        MODE: KONTEN BIASA (EDUKASI & VIRAL) — TEPAT $totalSeconds DETIK ($safeSceneCount Adegan × ${sceneDurationSec} detik).
                        Gaya Visual/Genre: ${storyGenre.label} | Rasio Layar: ${aspectRatio.label}.
                        - Scene 1 (Hook): Kalimat pembuka memancing rasa penasaran tinggi & anti-klise.
                        - Scene 2..${safeSceneCount - 1}: Penjelasan bertahap masalah umum -> langkah praktis 1, 2, dst -> bukti nyata & hasil harian.
                        - Scene $safeSceneCount (CTA): Ajakan Simpan, Follow, dan Komentar aktif.
                    """.trimIndent()
                }
            }

            val anchorRule = if (lockedCharacterBible.isNotBlank()) {
                "CHARACTER BIBLE TERKUNCI — WAJIB SALIN PERSIS TEKS INI SEBAGAI \"masterVisualAnchor\":\n\"$lockedCharacterBible\""
            } else {
                "Tentukan SATU \"masterVisualAnchor\" dalam Bahasa Inggris yang sangat spesifik (usia, tokoh, gaya rambut, pakaian lengkap dengan warna, ruangan/lokasi, pencahayaan ${storyGenre.label}) dan pakai SAMA PERSIS di seluruh $safeSceneCount scene."
            }

            """
                Kamu adalah Penulis Naskah, Showrunner Drama, Sutradara Visual, + Editor Self-Critique AI untuk video ${aspectRatio.label} TEPAT $totalSeconds DETIK ($safeSceneCount Adegan × ${sceneDurationSec} detik).
                Niche: "$niche" | Judul Ide: "${idea.title}" | Hook Angle: "${idea.hookAngle}" | Genre: "${storyGenre.label}" | Konteks Tren: "$trendContext".
                Hindari pola kalimat pembuka yang mirip riwayat lama: $antiMonotoneNote
                $formulaInstruction
                $noteSection
                $modelDirective
                $productDirective

                KUNCI KONSISTENSI VISUAL (MASTER VISUAL ANCHOR / CHARACTER BIBLE):
                $anchorRule

                ATURAN WAJIB SETIAP SCENE (1 sampai $safeSceneCount):
                1. Wajib hasilkan TEPAT $safeSceneCount objek dalam array "scenes" (sceneIndex 1..$safeSceneCount).
                2. "timeWindow": wajib tepat mengikuti urutan $timeSlotsList.
                3. "voiceOverLine": WAJIB dialog / narasi Voice Over Bahasa Indonesia yang natural, hidup, ekspresif (${storyGenre.ttsMoodId}), siap diucapkan pengisi suara ($wordRangeRuleId, DILARANG KOSONG atau deskripsi kamera).
                4. "visualPrompt": WAJIB prompt sinematik Bahasa Inggris rasio ${aspectRatio.code} bergaya ${storyGenre.label} (NO lip-sync to camera) diawali "${aspectRatio.promptPrefix}", memuat Master Visual Anchor yang sama persis, diakhiri: "$keywords".

                Balas HANYA dalam JSON object valid:
                {
                  "masterVisualAnchor": "${lockedCharacterBible.ifBlank { defaultAnchor(audienceTarget, storyGenre) }}",
                  "cliffhangerSummary": "Ringkasan posisi akhir adegan ke-$safeSceneCount yang menggantung untuk episode lanjutannya",
                  "hook": "Ringkasan dialog Scene 1",
                  "body": "Gabungan dialog Scene 2..${safeSceneCount - 1}",
                  "cta": "Ringkasan dialog Scene $safeSceneCount",
                  "selfCritiqueNote": "Ringkasan pemeriksaan mandiri AI terhadap ritme $safeSceneCount adegan × ${sceneDurationSec} detik ($totalSeconds detik)",
                  "estimatedSeconds": $totalSeconds,
                  "scenes": [
                    {
                      "sceneIndex": 1,
                      "timeWindow": "${defaultTimeWindow(1, sceneDurationSec)}",
                      "roleLabel": "${if (isDrama) "Hook Konflik" else "Hook"}",
                      "voiceOverLine": "Kalimat ucapan VO Bahasa Indonesia sesuai target jumlah kata...",
                      "visualPrompt": "${aspectRatio.promptPrefix}Master Visual Anchor: ..., ..., $keywords"
                    }
                  ]
                }
            """.trimIndent()
        }

        runCatching {
            val raw = callGeminiJson(
                prompt = prompt,
                useGoogleSearch = true,
                temperature = 1.15,
                topP = 0.95
            )
            val cleaned = extractJsonObject(raw)
            val obj = JSONObject(cleaned)
            val fallbackScript = demoScript(
                niche = niche,
                contentGoal = contentGoal,
                salesBrief = salesBrief,
                audienceTarget = audienceTarget,
                sceneCount = safeSceneCount,
                sceneDurationSec = sceneDurationSec,
                idea = idea,
                revisionNote = revisionNote,
                hasModelPhoto = hasModelPhoto,
                productPhotoCount = productPhotoCount,
                aspectRatio = aspectRatio,
                storyGenre = storyGenre,
                dramaSeriesProfile = dramaSeriesProfile
            )
            val masterAnchor = lockedCharacterBible.ifBlank {
                obj.optString("masterVisualAnchor").trim().ifBlank {
                    fallbackScript.masterVisualAnchor.ifBlank { defaultAnchor(audienceTarget, storyGenre) }
                }
            }
            val arr = obj.optJSONArray("scenes")
            val parsedScenes = buildList {
                if (arr != null) {
                    for (i in 0 until minOf(arr.length(), safeSceneCount)) {
                        val sObj = arr.getJSONObject(i)
                        val idx = i + 1
                        val fb = fallbackScript.scenes[i]
                        val vo = sObj.optString("voiceOverLine").trim()
                        val vp = sObj.optString("visualPrompt").trim()
                        val finalVp = buildConsistentVisualPrompt(
                            rawPrompt = if (vp.isNotBlank()) vp else fb.visualPrompt,
                            masterVisualAnchor = masterAnchor,
                            sceneIndex = idx,
                            audienceTarget = audienceTarget,
                            aspectRatio = aspectRatio,
                            storyGenre = storyGenre,
                            isDramaSeries = isDrama
                        )
                        val minWords = if (isDrama) 10 else 6
                        add(
                            ScenePrompt(
                                sceneIndex = idx,
                                timeWindow = sObj.optString("timeWindow").ifBlank { defaultTimeWindow(idx, sceneDurationSec) },
                                roleLabel = sObj.optString("roleLabel").ifBlank { fb.roleLabel },
                                voiceOverLine = if (vo.split(Regex("\\s+")).size >= minWords) vo else fb.voiceOverLine,
                                visualPrompt = finalVp,
                                durationSec = sceneDurationSec,
                                referenceType = resolveSceneReferenceType(idx, contentGoal, hasModelPhoto, productPhotoCount)
                            )
                        )
                    }
                }
            }
            val finalScenes = if (parsedScenes.size == safeSceneCount) {
                parsedScenes
            } else {
                (parsedScenes + fallbackScript.scenes.drop(parsedScenes.size)).take(safeSceneCount)
            }
            val hookText = obj.optString("hook").ifBlank { finalScenes.first().voiceOverLine }
            val bodyText = obj.optString("body").ifBlank {
                finalScenes.drop(1).dropLast(1).joinToString(" ") { it.voiceOverLine }
            }
            val ctaText = obj.optString("cta").ifBlank { finalScenes.last().voiceOverLine }
            val cliffhangerText = obj.optString("cliffhangerSummary").trim().ifBlank {
                if (isDrama) finalScenes.last().voiceOverLine else ""
            }
            VideoScript(
                hook = hookText,
                body = bodyText,
                cta = ctaText,
                selfCritiqueNote = obj.optString("selfCritiqueNote").ifBlank { fallbackScript.selfCritiqueNote },
                estimatedSeconds = totalSeconds,
                scenes = finalScenes,
                masterVisualAnchor = masterAnchor,
                cliffhangerSummary = cliffhangerText
            )
        }
    }

    private fun defaultTimeWindow(sceneIndex: Int, durationSec: Int = 5): String {
        val dur = durationSec.coerceAtLeast(5)
        val start = ((sceneIndex - 1).coerceAtLeast(0)) * dur
        val end = start + dur
        return String.format("%02d:%02d - %02d:%02d", start / 60, start % 60, end / 60, end % 60)
    }

    private fun resolveSceneReferenceType(
        sceneIndex: Int,
        contentGoal: ContentGoal,
        hasModelPhoto: Boolean,
        productPhotoCount: Int
    ): String {
        val hasProduct = contentGoal == ContentGoal.SALES_AFFILIATE && productPhotoCount > 0
        if (contentGoal == ContentGoal.SALES_AFFILIATE) {
            return when {
                hasModelPhoto && hasProduct -> "MODEL_AND_PRODUCT"
                hasModelPhoto -> "MODEL"
                hasProduct -> "PRODUCT"
                else -> ""
            }
        }
        return when (sceneIndex) {
            1 -> if (hasModelPhoto) "MODEL" else ""
            else -> "CONTINUITY_FRAME"
        }
    }

    suspend fun generateProductionPack(
        niche: String,
        contentGoal: ContentGoal,
        salesBrief: SalesProductBrief,
        audienceTarget: AudienceTarget,
        sceneCount: Int,
        idea: VideoIdea,
        script: VideoScript,
        useDemoMode: Boolean,
        hasModelPhoto: Boolean = false,
        productPhotoCount: Int = 0,
        aspectRatio: AspectRatioOption = AspectRatioOption.VERTICAL_9_16,
        storyGenre: StoryGenre = StoryGenre.DRAMA_ID,
        dramaSeriesProfile: DramaSeriesProfile = DramaSeriesProfile()
    ): Result<Pair<List<ScenePrompt>, String>> = withContext(Dispatchers.IO) {
        val isDrama = contentGoal == ContentGoal.DRAMA_SERIES
        val safeSceneCount = if (isDrama) 6 else sceneCount.coerceIn(3, 12)
        val sceneDurationSec = if (isDrama) 10 else 5
        val masterAnchor = if (isDrama && dramaSeriesProfile.characterBible.isNotBlank()) {
            dramaSeriesProfile.characterBible.trim()
        } else {
            script.masterVisualAnchor.ifBlank { defaultAnchor(audienceTarget, storyGenre) }
        }

        if (script.scenes.size == safeSceneCount) {
            val preserved = script.scenes.mapIndexed { idx, scene ->
                val sceneNum = idx + 1
                scene.copy(
                    sceneIndex = sceneNum,
                    timeWindow = defaultTimeWindow(sceneNum, sceneDurationSec),
                    durationSec = sceneDurationSec,
                    visualPrompt = buildConsistentVisualPrompt(
                        rawPrompt = scene.visualPrompt,
                        masterVisualAnchor = masterAnchor,
                        sceneIndex = sceneNum,
                        audienceTarget = audienceTarget,
                        aspectRatio = aspectRatio,
                        storyGenre = storyGenre,
                        isDramaSeries = isDrama
                    ),
                    referenceType = resolveSceneReferenceType(
                        sceneIndex = sceneNum,
                        contentGoal = contentGoal,
                        hasModelPhoto = hasModelPhoto,
                        productPhotoCount = productPhotoCount
                    )
                )
            }
            return@withContext Result.success(preserved to buildSrt(preserved))
        }

        val fallback = demoScenes(
            niche = niche,
            contentGoal = contentGoal,
            salesBrief = salesBrief,
            audienceTarget = audienceTarget,
            sceneCount = safeSceneCount,
            sceneDurationSec = sceneDurationSec,
            idea = idea,
            script = script,
            hasModelPhoto = hasModelPhoto,
            productPhotoCount = productPhotoCount,
            aspectRatio = aspectRatio,
            storyGenre = storyGenre,
            dramaSeriesProfile = dramaSeriesProfile
        )
        if (useDemoMode || !hasApiKey) {
            return@withContext Result.success(fallback to buildSrt(fallback))
        }

        val isEnglish = audienceTarget == AudienceTarget.GLOBAL_ENGLISH
        val totalSeconds = safeSceneCount * sceneDurationSec
        val keywords = visualStyleKeywords(audienceTarget, storyGenre)

        val prompt = """
            Generate EXACTLY $safeSceneCount ${aspectRatio.code} Meta AI video scenes ($sceneDurationSec seconds each, total $totalSeconds seconds) for:
            Niche: "$niche", Genre: "${storyGenre.label}", Idea: "${idea.title}", Master Visual Anchor: "$masterAnchor".
            Language for voiceOverLine & roleLabel: ${if (isEnglish) "100% NATIVE ENGLISH (zero Indonesian)" else "Natural Bahasa Indonesia"}.
            VisualPrompt: MUST be English prompt starting with "${aspectRatio.promptPrefix}", including the exact Master Visual Anchor, NO talking head / NO lip-sync, ending with "$keywords".
            Each voiceOverLine must have ${if (isDrama) "22-26" else "10-15"} spoken words.
            Reply ONLY with a JSON array of $safeSceneCount objects:
            [{"sceneIndex":1,"timeWindow":"${defaultTimeWindow(1, sceneDurationSec)}","roleLabel":"${if (isDrama) "Hook Konflik" else "Hook"}","visualPrompt":"...","voiceOverLine":"...","durationSec":$sceneDurationSec}]
        """.trimIndent()

        runCatching {
            val raw = callGeminiJson(prompt, useGoogleSearch = false, temperature = 0.9, topP = 0.95)
            val cleaned = extractJsonArray(raw)
            val arr = JSONArray(cleaned)
            val parsed = buildList {
                for (i in 0 until minOf(arr.length(), safeSceneCount)) {
                    val obj = arr.getJSONObject(i)
                    val sceneNum = i + 1
                    val fb = fallback[i]
                    val vo = obj.optString("voiceOverLine").trim()
                    add(
                        ScenePrompt(
                            sceneIndex = sceneNum,
                            timeWindow = defaultTimeWindow(sceneNum, sceneDurationSec),
                            visualPrompt = ensureStyledPrompt(obj.optString("visualPrompt").ifBlank { fb.visualPrompt }, audienceTarget, aspectRatio, storyGenre),
                            voiceOverLine = if (vo.split(Regex("\\s+")).size >= 6) vo else fb.voiceOverLine,
                            durationSec = sceneDurationSec,
                            roleLabel = obj.optString("roleLabel").ifBlank { fb.roleLabel },
                            referenceType = resolveSceneReferenceType(sceneNum, contentGoal, hasModelPhoto, productPhotoCount)
                        )
                    )
                }
            }
            val scenes = if (parsed.size == safeSceneCount) parsed else (parsed + fallback.drop(parsed.size)).take(safeSceneCount)
            scenes to buildSrt(scenes)
        }
    }

    suspend fun generateCaptions(
        niche: String,
        contentGoal: ContentGoal,
        salesBrief: SalesProductBrief,
        audienceTarget: AudienceTarget,
        idea: VideoIdea,
        script: VideoScript,
        useDemoMode: Boolean,
        storyGenre: StoryGenre = StoryGenre.DRAMA_ID,
        dramaSeriesProfile: DramaSeriesProfile = DramaSeriesProfile()
    ): Result<List<CaptionOption>> = withContext(Dispatchers.IO) {
        if (useDemoMode || !hasApiKey) {
            return@withContext Result.success(
                demoCaptions(niche, contentGoal, salesBrief, audienceTarget, idea, storyGenre, dramaSeriesProfile)
            )
        }

        val isEnglish = audienceTarget == AudienceTarget.GLOBAL_ENGLISH
        val epNum = dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
        val seriesTitle = dramaSeriesProfile.seriesTitle.ifBlank { idea.title }
        val prompt = if (isEnglish) {
            val style = when (contentGoal) {
                ContentGoal.SALES_AFFILIATE -> {
                    val product = salesBrief.productName.ifBlank { idea.title }
                    val benefit = salesBrief.mainBenefitPromo.ifBlank { "Limited-time deal" }
                    "Write 1 high-converting English social media caption + hashtags for product \"$product\" ($benefit) in ${storyGenre.label} style for TikTok, Instagram Reels, and YouTube Shorts."
                }
                ContentGoal.DRAMA_SERIES -> {
                    "Write 1 gripping English micro-drama series caption + hashtags for \"$seriesTitle\" (Episode $epNum, genre: ${storyGenre.label}) teasing the cliffhanger and inviting followers for Episode ${epNum + 1}."
                }
                else -> {
                    "Write 1 high-engagement English viral caption + hashtags (${storyGenre.label} tone) encouraging saves, shares, and comments for TikTok, Instagram Reels, and YouTube Shorts."
                }
            }
            """
                STRICT LANGUAGE RULE: 100% NATIVE ENGLISH ONLY. Zero Indonesian words.
                $style
                Niche: "$niche", Title: "${idea.title}", CTA: "${script.cta}".
                Reply ONLY with a valid JSON array (1 best item):
                [{"label":"Best Auto Caption","caption":"...","hashtags":"#shorts #reels #tiktok"}]
            """.trimIndent()
        } else {
            val style = when (contentGoal) {
                ContentGoal.SALES_AFFILIATE -> {
                    val product = salesBrief.productName.ifBlank { idea.title }
                    val benefit = salesBrief.mainBenefitPromo.ifBlank { "Promo terbatas hari ini" }
                    "Buat TEPAT 1 caption jualan terbaik untuk \"$product\" ($benefit) bergaya ${storyGenre.label} lengkap dengan ajakan klik Keranjang Kuning / chat WA dan hashtag relevan."
                }
                ContentGoal.DRAMA_SERIES -> {
                    "Buat TEPAT 1 caption serial drama pendek terbaik untuk \"$seriesTitle — Episode $epNum\" (Genre: ${storyGenre.label}) yang memancing penasaran penonton atas cliffhanger-nya dan mengajak follow agar tidak ketinggalan Episode ${epNum + 1}."
                }
                else -> {
                    "Buat TEPAT 1 caption terbaik bergaya ${storyGenre.label} yang paling memancing klik, save, share, dan komentar untuk Facebook Reels, TikTok, dan YouTube Shorts + hashtag relevan."
                }
            }
            """
                $style
                Niche: "$niche", Judul: "${idea.title}", CTA Naskah: "${script.cta}".
                Balas HANYA dalam JSON array valid (1 item terbaik):
                [{"label":"Caption Terbaik Otomatis","caption":"Isi caption siap posting...","hashtags":"#karyaflow #fyp"}]
            """.trimIndent()
        }

        runCatching {
            val raw = callGeminiJson(prompt, useGoogleSearch = false, temperature = 0.9, topP = 0.95)
            val cleaned = extractJsonArray(raw)
            val arr = JSONArray(cleaned)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        CaptionOption(
                            label = obj.optString("label", if (isEnglish) "Best Auto Caption" else "Caption Terbaik Otomatis"),
                            caption = obj.optString("caption"),
                            hashtags = obj.optString("hashtags")
                        )
                    )
                }
            }.ifEmpty {
                demoCaptions(niche, contentGoal, salesBrief, audienceTarget, idea, storyGenre, dramaSeriesProfile)
            }
        }
    }

    suspend fun synthesizeGeminiTtsWav(
        voiceOverText: String,
        audienceTarget: AudienceTarget,
        voiceOption: GeminiVoiceOption,
        outFile: File,
        storyGenre: StoryGenre = StoryGenre.DRAMA_ID
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = BuildConfig.GEMINI_API_KEY
            if (apiKey.isBlank()) throw IllegalStateException("GEMINI_API_KEY kosong.")
            val cleanScript = voiceOverText.trim()
            if (cleanScript.isBlank()) throw IllegalArgumentException("Teks Voice Over kosong.")

            val deliveryDirection = if (audienceTarget == AudienceTarget.GLOBAL_ENGLISH) {
                "Speak in a natural, expressive NATIVE ENGLISH storytelling voice (${storyGenre.ttsMoodEn}) with crisp pacing:\n\n$cleanScript"
            } else {
                "Ucapkan dalam Bahasa Indonesia natural (${storyGenre.ttsMoodId}) yang jernih, penuh penghayatan, dan berkarakter:\n\n$cleanScript"
            }

            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-tts:generateContent?key=$apiKey"
            val bodyJson = JSONObject().apply {
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().apply {
                            put("role", "user")
                            put(
                                "parts",
                                JSONArray().put(JSONObject().put("text", deliveryDirection))
                            )
                        }
                    )
                )
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("responseModalities", JSONArray().put("AUDIO"))
                        put(
                            "speechConfig",
                            JSONObject().put(
                                "voiceConfig",
                                JSONObject().put(
                                    "prebuiltVoiceConfig",
                                    JSONObject().put("voiceName", voiceOption.voiceName)
                                )
                            )
                        )
                    }
                )
            }

            val request = Request.Builder()
                .url(url)
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Gemini TTS error (${response.code}): ${rawBody.take(180)}")
                }
                val root = JSONObject(rawBody)
                val candidates = root.optJSONArray("candidates")
                    ?: throw IllegalStateException("Respons Gemini TTS kosong.")
                val parts = candidates.getJSONObject(0).getJSONObject("content").getJSONArray("parts")
                var inlineData: JSONObject? = null
                for (i in 0 until parts.length()) {
                    val candidatePart = parts.getJSONObject(i)
                    if (candidatePart.has("inlineData")) {
                        inlineData = candidatePart.getJSONObject("inlineData")
                        break
                    }
                }
                val dataObj = inlineData ?: throw IllegalStateException("Audio inlineData tidak ditemukan di respons Gemini TTS.")
                val base64Audio = dataObj.getString("data")
                val mimeType = dataObj.optString("mimeType", "audio/L16;rate=24000")
                val decodedBytes = Base64.decode(base64Audio, Base64.DEFAULT)
                if (decodedBytes.isEmpty()) throw IllegalStateException("Data audio Gemini TTS kosong.")

                val isAlreadyWav = decodedBytes.size >= 4 &&
                    decodedBytes[0] == 'R'.code.toByte() &&
                    decodedBytes[1] == 'I'.code.toByte() &&
                    decodedBytes[2] == 'F'.code.toByte() &&
                    decodedBytes[3] == 'F'.code.toByte()

                val finalBytes = if (isAlreadyWav || mimeType.contains("wav", ignoreCase = true)) {
                    decodedBytes
                } else {
                    val sampleRate = Regex("rate=(\\d+)").find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000
                    wrapPcm16AsWav(decodedBytes, sampleRate = sampleRate, channels = 1, bitsPerSample = 16)
                }

                outFile.parentFile?.mkdirs()
                if (outFile.exists()) outFile.delete()
                FileOutputStream(outFile).use { fos ->
                    fos.write(finalBytes)
                }
                outFile
            }
        }
    }

    private fun wrapPcm16AsWav(
        pcmData: ByteArray,
        sampleRate: Int = 24000,
        channels: Int = 1,
        bitsPerSample: Int = 16
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val dataSize = pcmData.size
        val chunkSize = 36 + dataSize

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(chunkSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM subchunk1Size
            putShort(1.toShort()) // AudioFormat = 1 (PCM)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        return ByteArrayOutputStream(44 + dataSize).apply {
            write(header)
            write(pcmData)
        }.toByteArray()
    }

    private fun callGeminiJson(
        prompt: String,
        useGoogleSearch: Boolean = false,
        temperature: Double = 1.0,
        topP: Double = 0.95
    ): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"

        fun executeCall(withSearchTool: Boolean): Pair<Int, String> {
            val bodyJson = JSONObject().apply {
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", prompt))
                        )
                    )
                )
                if (withSearchTool) {
                    put(
                        "tools",
                        JSONArray().put(JSONObject().put("google_search", JSONObject()))
                    )
                }
                put(
                    "generationConfig",
                    JSONObject().apply {
                        if (!withSearchTool) {
                            put("responseMimeType", "application/json")
                        }
                        put("temperature", temperature)
                        put("topP", topP)
                    }
                )
            }

            val request = Request.Builder()
                .url(url)
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                return response.code to response.body?.string().orEmpty()
            }
        }

        var (code, rawBody) = executeCall(useGoogleSearch)
        if ((code == 400 || code == 403) && useGoogleSearch) {
            val retry = executeCall(false)
            code = retry.first
            rawBody = retry.second
        }
        if (code !in 200..299) {
            throw IllegalStateException("Gemini API error ($code): ${rawBody.take(180)}")
        }
        val root = JSONObject(rawBody)
        val candidates = root.optJSONArray("candidates")
            ?: throw IllegalStateException("Respons Gemini kosong.")
        val first = candidates.getJSONObject(0)
        val parts = first.getJSONObject("content").getJSONArray("parts")
        val textSb = StringBuilder()
        for (i in 0 until parts.length()) {
            val partText = parts.getJSONObject(i).optString("text")
            if (partText.isNotBlank()) textSb.append(partText)
        }
        return textSb.toString()
    }

    private fun extractJsonArray(raw: String): String {
        val start = raw.indexOf('[')
        val end = raw.lastIndexOf(']')
        return if (start >= 0 && end > start) raw.substring(start, end + 1) else raw.trim()
    }

    private fun extractJsonObject(raw: String): String {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        return if (start >= 0 && end > start) raw.substring(start, end + 1) else raw.trim()
    }

    fun buildSrt(scenes: List<ScenePrompt>): String {
        var currentSec = 0
        val sb = StringBuilder()
        scenes.forEachIndexed { idx, scene ->
            val startStr = formatSrtTime(currentSec)
            currentSec += scene.durationSec.coerceAtLeast(5)
            val endStr = formatSrtTime(currentSec)
            sb.appendLine("${idx + 1}")
            sb.appendLine("$startStr --> $endStr")
            sb.appendLine(scene.voiceOverLine)
            sb.appendLine()
        }
        return sb.toString().trim()
    }

    private fun formatSrtTime(totalSeconds: Int): String {
        val hrs = totalSeconds / 3600
        val mins = (totalSeconds % 3600) / 60
        val secs = totalSeconds % 60
        return String.format("%02d:%02d:%02d,000", hrs, mins, secs)
    }

    private fun demoDramaBible(
        seriesProfile: DramaSeriesProfile,
        storyGenre: StoryGenre,
        audienceTarget: AudienceTarget,
        isNextEpisode: Boolean,
        targetEpisode: Int
    ): DramaSeriesProfile {
        val isEnglish = audienceTarget == AudienceTarget.GLOBAL_ENGLISH
        val defaultTitle = if (isEnglish) {
            when (storyGenre) {
                StoryGenre.KDRAMA -> "Paper Umbrellas at Seoul Station"
                StoryGenre.ACTION -> "Last Signal Before Midnight"
                StoryGenre.HORROR -> "Room 404 Never Checked Out"
                StoryGenre.ANIMATION_3D -> "The Clockwork Lantern Keeper"
                StoryGenre.COMEDY -> "My Boss Is Actually My Roommate"
                StoryGenre.DRAMA_ID -> "The Secret Behind the Velvet Door"
            }
        } else {
            when (storyGenre) {
                StoryGenre.KDRAMA -> "Payung Senja di Stasiun Kota"
                StoryGenre.ACTION -> "Sandi Terakhir Tengah Malam"
                StoryGenre.HORROR -> "Pintu Kamar 404 Jam Tiga"
                StoryGenre.ANIMATION_3D -> "Penjaga Lentera Ajaib"
                StoryGenre.COMEDY -> "Bos Galak Tetangga Sebelah"
                StoryGenre.DRAMA_ID -> "Rahasia di Balik Pintu Merah"
            }
        }
        val title = if (isNextEpisode && seriesProfile.seriesTitle.isNotBlank()) {
            seriesProfile.seriesTitle
        } else {
            defaultTitle
        }
        val bible = if (isNextEpisode && seriesProfile.characterBible.isNotBlank()) {
            seriesProfile.characterBible
        } else {
            when (storyGenre) {
                StoryGenre.ANIMATION_3D ->
                    "Animated 3D hero Raka (expressive big hazel eyes, messy dark curls, teal explorer vest over cream sweater) inside a glowing lantern-lit wooden clocktower attic with floating golden dust and brass gears"
                StoryGenre.ACTION ->
                    "Determined protagonist Arga (mid-20s, sharp jawline, tactical charcoal utility jacket over black crewneck tee) inside a rain-slicked dim underground parking garage illuminated by flickering cyan and amber overhead lights"
                StoryGenre.HORROR ->
                    "Alert young protagonist Nadia (early 20s, tied-back dark hair, beige trench coat over burgundy knit top) holding a warm flashlight in a narrow vintage apartment corridor with peeling cream wallpaper and flickering ceiling bulbs"
                StoryGenre.KDRAMA ->
                    "Expressive young protagonist Hana (early 20s, soft shoulder-length dark hair, camel wool coat over white turtleneck) at a golden-hour rain-kissed glass coffee shop overlooking a quiet urban avenue"
                StoryGenre.COMEDY ->
                    "Relatable young office worker Bagas (mid-20s, round glasses, mint cardigan over striped shirt) in a bright cozy Jakarta living-kitchenette with warm daylight and colorful coffee mugs"
                StoryGenre.DRAMA_ID ->
                    "Indonesian young woman Sinta (mid-20s, neat low bun, emerald linen blouse over cream trousers) in a warm sunlit Indonesian family living room with teak wood furniture, vintage wall clock, and soft window light"
            }
        }
        val synopsis = if (isNextEpisode) {
            val prev = seriesProfile.lastCliffhangerSummary.ifBlank {
                if (isEnglish) "the mysterious envelope left on the table" else "amplop rahasia yang tergeletak di meja"
            }
            if (isEnglish) {
                "Picking up 1 second after Episode ${targetEpisode - 1} ended ($prev), an unexpected confrontation forces the truth out before midnight—ending in an even bigger betrayal."
            } else {
                "Melanjutkan tepat 1 detik setelah Episode ${targetEpisode - 1} berakhir ($prev), sebuah pengakuan mengejutkan pecah dan membuka rahasia lebih besar menjelang tengah malam."
            }
        } else {
            if (isEnglish) {
                "A calm evening shatters when a hidden message reveals someone inside the closest circle has been keeping a dangerous secret all along."
            } else {
                "Malam yang tampak biasa mendadak berubah tegang ketika sebuah pesan rahasia membongkar kebohongan orang terdekat yang selama ini dipercaya."
            }
        }
        return DramaSeriesProfile(
            seriesTitle = title,
            episodeNumber = targetEpisode,
            synopsis = synopsis,
            characterBible = bible,
            lastCliffhangerSummary = if (isNextEpisode) "" else seriesProfile.lastCliffhangerSummary
        )
    }

    private fun demoIdeas(
        niche: String,
        contentGoal: ContentGoal,
        salesBrief: SalesProductBrief,
        audienceTarget: AudienceTarget,
        trendingTopics: List<TrendingTopic>,
        insights: List<AnalyticsInsightEntity>,
        storyGenre: StoryGenre = StoryGenre.DRAMA_ID,
        dramaSeriesProfile: DramaSeriesProfile = DramaSeriesProfile()
    ): List<VideoIdea> {
        val isEnglish = audienceTarget == AudienceTarget.GLOBAL_ENGLISH
        val topTrend = trendingTopics.firstOrNull()
        val trendLabel: (Int) -> String = { idx ->
            val t = trendingTopics.getOrNull(idx) ?: topTrend
            if (t != null) {
                if (isEnglish) "Google Trends US — ${t.approxTraffic} (${t.title.take(26)})"
                else "Google Trends — ${t.approxTraffic} pencarian (${t.title.take(26)})"
            } else {
                if (isEnglish) "Google Trends US — 100K+ searches" else "Google Trends — 100rb+ pencarian"
            }
        }

        if (contentGoal == ContentGoal.DRAMA_SERIES) {
            val epNum = dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
            val sTitle = dramaSeriesProfile.seriesTitle.ifBlank {
                if (isEnglish) "${storyGenre.label} Micro-Drama" else "Serial ${storyGenre.label}"
            }
            return if (isEnglish) {
                listOf(
                    VideoIdea("idea_1", "$sTitle — Episode $epNum: The Unopened Letter", "Right as the door clicks shut, a crumpled note slides across the wooden table.", "${storyGenre.label} · Ep $epNum", trendLabel(0)),
                    VideoIdea("idea_2", "$sTitle — Episode $epNum: Two Minutes Before Midnight", "Everyone thought the secret stayed buried until the phone screen lit up.", "${storyGenre.label} · Suspense", trendLabel(1)),
                    VideoIdea("idea_3", "$sTitle — Episode $epNum: The Witness in the Hallway", "Only one person saw who swapped the key—and they finally spoke.", "${storyGenre.label} · Turning Point", trendLabel(2)),
                    VideoIdea("idea_4", "$sTitle — Episode $epNum: A Smile That Hid Everything", "Behind the calm apology was a trap prepared three days earlier.", "${storyGenre.label} · Twist", trendLabel(3)),
                    VideoIdea("idea_5", "$sTitle — Episode $epNum: No Turning Back Now", "Once the truth hits the group chat, nobody leaves the room unscathed.", "${storyGenre.label} · Climax", trendLabel(4))
                )
            } else {
                listOf(
                    VideoIdea("idea_1", "$sTitle — Episode $epNum: Amplop yang Tak Pernah Dikirim", "Begitu pintu terkunci dari luar, sebuah catatan kusut jatuh tepat di depan kakinya.", "${storyGenre.label} · Ep $epNum", trendLabel(0)),
                    VideoIdea("idea_2", "$sTitle — Episode $epNum: Dua Menit Sebelum Rahasia Terbongkar", "Semua mengira masalah sudah selesai sampai layar ponsel itu menyala lagi.", "${storyGenre.label} · Ketegangan", trendLabel(1)),
                    VideoIdea("idea_3", "$sTitle — Episode $epNum: Saksi yang Tiba-Tiba Menghilang", "Hanya satu orang yang tahu ke mana kunci asli itu dibawa pergi malam tadi.", "${storyGenre.label} · Titik Balik", trendLabel(2)),
                    VideoIdea("idea_4", "$sTitle — Episode $epNum: Senyum di Balik Rencana Besar", "Di balik permintaan maaf yang tenang, ada bukti yang sengaja disembunyikan.", "${storyGenre.label} · Plot Twist", trendLabel(3)),
                    VideoIdea("idea_5", "$sTitle — Episode $epNum: Keputusan yang Mengubah Segalanya", "Malam ini tidak ada lagi jalan mundur—siapa pun harus memilih satu sisi.", "${storyGenre.label} · Klimaks", trendLabel(4))
                )
            }
        }

        if (isEnglish) {
            if (contentGoal == ContentGoal.SALES_AFFILIATE) {
                val product = salesBrief.productName.ifBlank { "Smart Daily Essential" }
                val benefit = salesBrief.mainBenefitPromo.ifBlank { "saves hours & backed by warranty" }
                val problem = salesBrief.targetProblem.ifBlank { "daily workflow frustration" }
                return listOf(
                    VideoIdea("idea_1", "Why Everyone Is Switching to $product Right Now", "Still dealing with $problem every single morning? Watch this 5-second fix.", "Problem-Agitate-Solve", trendLabel(0)),
                    VideoIdea("idea_2", "Unfiltered 7-Day Test of $product: Worth It?", "I thought it was hype until I saw how it $benefit.", "Honest Review", trendLabel(1)),
                    VideoIdea("idea_3", "Before vs After Using $product in Real Life", "Spot the difference in 10 seconds—no studio trickery.", "Before vs After", trendLabel(2)),
                    VideoIdea("idea_4", "Hands-On Unboxing & Feature Stress Test: $product", "Let's test the boldest claim about $product live.", "Hands-On Demo", trendLabel(3)),
                    VideoIdea("idea_5", "Today's Flash Offer on $product Before Stock Drops", "This bundle ($benefit) rarely stays in stock past tonight.", "Limited Offer", trendLabel(4))
                )
            }
            val trendTitleHint = topTrend?.title?.let { " & $it" }.orEmpty()
            return listOf(
                VideoIdea("idea_1", "The Hidden Shift Behind $niche$trendTitleHint This Week", "95% of creators are still using last year's playbook—here's what changed.", "Trend Breakdown", trendLabel(0)),
                VideoIdea("idea_2", "3 Micro-Habits Separating Top Performers in $niche", "It takes less than 5 minutes a day, yet almost nobody checks step #2.", "Actionable Tips", trendLabel(1)),
                VideoIdea("idea_3", "Why Most Beginners Burn Out in $niche (And the Reset)", "Stop forcing the hardest path when one small workflow flip doubles output.", "Myth vs Reality", trendLabel(2)),
                VideoIdea("idea_4", "30-Second Experiment: Testing Viral $niche Advice", "Does this trending shortcut actually hold up in real life? Let's test it.", "Live Experiment", trendLabel(3)),
                VideoIdea("idea_5", "What Nobody Tells You About Scaling $niche Consistently", "Save this checklist before you start your next project this week.", "Deep Dive", trendLabel(4))
            )
        }

        val insightHint = insights.firstOrNull()?.let { " (Lanjutan '${it.ideaTitle}')" } ?: ""
        if (contentGoal == ContentGoal.SALES_AFFILIATE) {
            val product = salesBrief.productName.ifBlank { "Produk Unggulan $niche" }
            val benefit = salesBrief.mainBenefitPromo.ifBlank { "hemat waktu & bergaransi" }
            val problem = salesBrief.targetProblem.ifBlank { "masalah harian yang bikin repot" }
            return listOf(
                VideoIdea("idea_1", "Solusi Cepat $problem Pakai $product$insightHint", "Masih sering pusing gara-gara $problem? Ini jalan keluar tercepatnya!", "Problem-Agitate-Solve", trendLabel(0)),
                VideoIdea("idea_2", "Review Jujur $product Setelah Pemakaian Nyata", "Awalnya ragu, tapi pas tahu $benefit langsung nggak mau ganti!", "Review Jujur", trendLabel(1)),
                VideoIdea("idea_3", "Sebelum vs Sesudah Pakai $product: Bedanya Jelas Banget", "Lihat perbandingan langsung sebelum dan sesudah pakai $product dalam hitungan detik!", "Sebelum vs Sesudah", trendLabel(2)),
                VideoIdea("idea_4", "Demo & Unboxing $product — Sekeren Ini Ternyata!", "Baru datang langsung kita tes fitur utamanya: beneran $benefit!", "Unboxing / Demo", trendLabel(3)),
                VideoIdea("idea_5", "Promo Terbatas $product: Jangan Sampai Kehabisan Hari Ini", "Khusus hari ini lagi ada $benefit—cek keranjang sebelum stok habis!", "Promo Terbatas", trendLabel(4))
            )
        }

        val trendSuffix = topTrend?.title?.let { " (Tren: $it)" }.orEmpty()
        return listOf(
            VideoIdea("idea_1", "Rahasia Baru di $niche yang Lagi Ramai Dibahas$trendSuffix$insightHint", "90% orang masih pakai cara lama, padahal trik baru ini jauh lebih cepat!", "Riset Tren", trendLabel(0)),
            VideoIdea("idea_2", "3 Kebiasaan Kecil di $niche yang Diam-Diam Bikin Hasil Naik", "Cuma butuh 5 menit sehari, tapi nomor dua sering banget kelewat!", "Edukasi Cepat", trendLabel(1)),
            VideoIdea("idea_3", "Kenapa Banyak Pemula Gagal Konsisten di Topik $niche?", "Ternyata bukan soal alat mahal—ini satu kesalahan paling sering terjadi.", "Mitos vs Fakta", trendLabel(2)),
            VideoIdea("idea_4", "Eksperimen Singkat Membuktikan Trik Viral $niche Hari Ini", "Kita uji langsung apakah cara yang lagi trending ini beneran efektif.", "Eksperimen", trendLabel(3)),
            VideoIdea("idea_5", "Checklist Praktis Sebelum Mulai di Bidang $niche Minggu Ini", "Simpan video ini dulu biar besok nggak bingung mulai dari mana!", "Panduan Praktis", trendLabel(4))
        )
    }

    private fun demoScript(
        niche: String,
        contentGoal: ContentGoal,
        salesBrief: SalesProductBrief,
        audienceTarget: AudienceTarget,
        sceneCount: Int,
        sceneDurationSec: Int = 5,
        idea: VideoIdea,
        revisionNote: String?,
        hasModelPhoto: Boolean = false,
        productPhotoCount: Int = 0,
        aspectRatio: AspectRatioOption = AspectRatioOption.VERTICAL_9_16,
        storyGenre: StoryGenre = StoryGenre.DRAMA_ID,
        dramaSeriesProfile: DramaSeriesProfile = DramaSeriesProfile()
    ): VideoScript {
        val safeSceneCount = if (contentGoal == ContentGoal.DRAMA_SERIES) 6 else sceneCount.coerceIn(3, 12)
        val durSec = if (contentGoal == ContentGoal.DRAMA_SERIES) 10 else sceneDurationSec.coerceAtLeast(5)
        val totalSeconds = safeSceneCount * durSec
        val isEnglish = audienceTarget == AudienceTarget.GLOBAL_ENGLISH
        val revisionTail = if (!revisionNote.isNullOrBlank()) " (${revisionNote.trim()})" else ""
        val anchor = if (contentGoal == ContentGoal.DRAMA_SERIES && dramaSeriesProfile.characterBible.isNotBlank()) {
            dramaSeriesProfile.characterBible.trim()
        } else {
            defaultAnchor(audienceTarget, storyGenre)
        }

        val placeholderScript = VideoScript(
            hook = idea.hookAngle,
            body = "",
            cta = "",
            selfCritiqueNote = "",
            estimatedSeconds = totalSeconds,
            masterVisualAnchor = anchor
        )

        val scenes = demoScenes(
            niche = niche,
            contentGoal = contentGoal,
            salesBrief = salesBrief,
            audienceTarget = audienceTarget,
            sceneCount = safeSceneCount,
            sceneDurationSec = durSec,
            idea = idea,
            script = placeholderScript,
            hasModelPhoto = hasModelPhoto,
            productPhotoCount = productPhotoCount,
            revisionTail = revisionTail,
            aspectRatio = aspectRatio,
            storyGenre = storyGenre,
            dramaSeriesProfile = dramaSeriesProfile
        )

        val critique = if (isEnglish) {
            "AI Script Editor (${storyGenre.label} · ${aspectRatio.code}): Complete $safeSceneCount scenes × ${durSec}s = ${totalSeconds}s script with expressive VO lines & consistent Character/Visual Anchor."
        } else {
            "AI Editor (${storyGenre.label} · ${aspectRatio.code}): Naskah lengkap $safeSceneCount Adegan × ${durSec} detik = $totalSeconds detik dengan alur konsisten."
        }

        val epNum = dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
        val cliff = if (contentGoal == ContentGoal.DRAMA_SERIES) {
            if (isEnglish) {
                "At the end of Episode $epNum, the locked drawer clicks open revealing the missing second key right before footsteps stop outside the door."
            } else {
                "Di akhir Episode $epNum, laci terkunci itu terbuka menampakkan kunci kedua yang hilang tepat saat langkah kaki berhenti di depan pintu."
            }
        } else {
            ""
        }

        return VideoScript(
            hook = scenes.first().voiceOverLine,
            body = scenes.drop(1).dropLast(1).joinToString(" ") { it.voiceOverLine },
            cta = scenes.last().voiceOverLine,
            selfCritiqueNote = critique,
            estimatedSeconds = totalSeconds,
            scenes = scenes,
            masterVisualAnchor = anchor,
            cliffhangerSummary = cliff
        )
    }

    private fun demoScenes(
        niche: String,
        contentGoal: ContentGoal,
        salesBrief: SalesProductBrief,
        audienceTarget: AudienceTarget,
        sceneCount: Int,
        sceneDurationSec: Int = 5,
        idea: VideoIdea,
        script: VideoScript,
        hasModelPhoto: Boolean = false,
        productPhotoCount: Int = 0,
        revisionTail: String = "",
        aspectRatio: AspectRatioOption = AspectRatioOption.VERTICAL_9_16,
        storyGenre: StoryGenre = StoryGenre.DRAMA_ID,
        dramaSeriesProfile: DramaSeriesProfile = DramaSeriesProfile()
    ): List<ScenePrompt> {
        val isDrama = contentGoal == ContentGoal.DRAMA_SERIES
        val safeSceneCount = if (isDrama) 6 else sceneCount.coerceIn(3, 12)
        val durSec = if (isDrama) 10 else sceneDurationSec.coerceAtLeast(5)
        val isEnglish = audienceTarget == AudienceTarget.GLOBAL_ENGLISH
        val anchor = if (isDrama && dramaSeriesProfile.characterBible.isNotBlank()) {
            dramaSeriesProfile.characterBible.trim()
        } else {
            script.masterVisualAnchor.ifBlank { defaultAnchor(audienceTarget, storyGenre) }
        }
        val hasProduct = contentGoal == ContentGoal.SALES_AFFILIATE && productPhotoCount > 0
        val modelIdentityLock = if (hasModelPhoto) {
            "Use attached Model reference photo — maintain exact same face, hairstyle, skin tone, and character identity, "
        } else {
            ""
        }
        val productLock = if (hasProduct) {
            "Use attached real Product reference photo(s) — preserve 100% original shape, color, label, and packaging without distortion, "
        } else {
            ""
        }

        val productEn = salesBrief.productName.ifBlank { "featured product" }
        val benefitEn = salesBrief.mainBenefitPromo.ifBlank { "fast guaranteed results" }
        val problemEn = salesBrief.targetProblem.ifBlank { "everyday workflow frustration" }
        val epNum = dramaSeriesProfile.episodeNumber.coerceAtLeast(1)

        return (1..safeSceneCount).map { idx ->
            val timeWindow = defaultTimeWindow(idx, durSec)
            val refType = resolveSceneReferenceType(idx, contentGoal, hasModelPhoto, productPhotoCount)
            val isHook = idx == 1
            val isCta = idx == safeSceneCount

            val roleLabel = when {
                isDrama && isEnglish -> listOf("Conflict Hook", "Reaction", "Escalating Conflict", "Turning Point", "Climax", "Suspenseful Cliffhanger")[idx - 1]
                isDrama -> listOf("Hook Konflik", "Reaksi", "Konflik Memanas", "Titik Balik", "Klimaks", "Cliffhanger Menggantung")[idx - 1]
                isHook -> "Hook"
                isCta -> "CTA"
                isEnglish && contentGoal == ContentGoal.SALES_AFFILIATE -> listOf("Pain & Solution", "Product Demo", "Real Proof", "Daily Outcome", "Comparison", "Value Recap")[(idx - 2) % 6]
                isEnglish -> listOf("Core Problem", "Step 1", "Step 2", "Real Proof", "Daily Result", "Pro Tip")[(idx - 2) % 6]
                contentGoal == ContentGoal.SALES_AFFILIATE -> listOf("Masalah & Solusi", "Demonstrasi Produk", "Bukti Nyata", "Hasil Harian", "Perbandingan", "Nilai Tambah")[(idx - 2) % 6]
                else -> listOf("Masalah Umum", "Langkah 1", "Langkah 2", "Bukti Nyata", "Hasil Harian", "Tips Tambahan")[(idx - 2) % 6]
            }

            val voLine = if (isDrama) {
                if (isEnglish) {
                    when (idx) {
                        1 -> "Episode $epNum begins the second the hallway light flickers out and a folded message slips silently beneath the locked door right at midnight."
                        2 -> "Hands trembling slightly, our protagonist picks up the note, realizing only someone inside this very room could know that old private code.$revisionTail"
                        3 -> "Suddenly the phone vibrates with an unknown call warning that three witnesses already left town before the truth could ever reach the morning meeting."
                        4 -> "Flipping the photo frame on the desk, a hidden brass key taped behind the glass changes every suspicion held since last Tuesday evening."
                        5 -> "Footsteps rush past the stairwell as the locked wooden drawer snaps open, exposing torn ledger pages signed in unmistakable familiar ink tonight."
                        else -> "Before anyone can breathe, the main door handle turns slowly from outside—follow now so you do not miss Episode ${epNum + 1} tomorrow!"
                    }
                } else {
                    when (idx) {
                        1 -> "Episode $epNum dibuka tepat saat lampu lorong berkedip dan sepucuk catatan terlipat diselipkan diam-diam dari balik pintu kamar yang sudah terkunci rapat."
                        2 -> "Tangannya bergetar pelan membaca tulisan itu, sadar betul bahwa hanya orang terdekat di ruangan ini yang tahu kode rahasia lama tersebut.$revisionTail"
                        3 -> "Tiba-tiba layar ponsel bergetar menampilkan pesan ancaman bahwa semua bukti penting akan dihapus sebelum matahari terbit kalau dia berani buka suara malam ini."
                        4 -> "Saat membalik bingkai foto di sudut meja, kunci kuningan kecil yang tertempel di balik kaca seketika mematahkan semua dugaan sejak kemarin sore."
                        5 -> "Langkah tergesa terdengar mendekat ke tangga sementara laci kayu akhirnya terbuka, memperlihatkan lembaran perjanjian asli dengan tanda tangan yang sangat dikenalinya."
                        else -> "Tepat sebelum sempat bersembunyi, gagang pintu utama berputar perlahan dari luar—ikuti akun ini sekarang biar tidak ketinggalan kelanjutan Episode ${epNum + 1}!"
                    }
                }
            } else if (isEnglish) {
                if (contentGoal == ContentGoal.SALES_AFFILIATE) {
                    when {
                        isHook -> "${idea.hookAngle} If $problemEn has been slowing down your day, watch what fixes it cleanly."
                        isCta -> "Grab $productEn using the link or cart below while today's $benefitEn offer is still active."
                        idx == 2 -> "Instead of wasting time with outdated workarounds, $productEn handles $problemEn right out of the box.$revisionTail"
                        idx % 2 == 1 -> "Look closely at how $productEn delivers $benefitEn effortlessly during real everyday use."
                        else -> "The before-and-after difference shows up immediately, making your daily routine smoother and stress-free."
                    }
                } else {
                    when {
                        isHook -> "${idea.hookAngle} Most people overlook one simple shift in $niche that changes everything."
                        isCta -> "Save this video for later, follow for daily breakdowns, and drop your thoughts in the comments below."
                        idx == 2 -> "Too many beginners waste energy following noisy trends in $niche without fixing the root workflow.$revisionTail"
                        idx % 2 == 1 -> "Start with step ${idx - 1}: simplify your setup so every daily action compounds faster with less effort."
                        else -> "Once you apply this consistently for a few days, the improvement shows up clearly in your results."
                    }
                }
            } else {
                val productId = salesBrief.productName.ifBlank { "Produk Unggulan $niche" }
                val benefitId = salesBrief.mainBenefitPromo.ifBlank { "proses cepat, praktis, dan bergaransi resmi" }
                val problemId = salesBrief.targetProblem.ifBlank { "masalah harian yang bikin boros waktu" }
                if (contentGoal == ContentGoal.SALES_AFFILIATE) {
                    when {
                        isHook -> "Masih sering pusing gara-gara $problemId tiap hari? Coba deh lihat cara paling gampang buat beresin ini."
                        isCta -> "Mumpung promo hari ini masih aktif dan stoknya aman, buruan klik Keranjang Kuning atau link bio sekarang!"
                        idx == 2 -> "Stop buang tenaga pakai cara lama yang ribet, sekarang kamu bisa langsung andalkan $productId setiap hari.$revisionTail"
                        idx % 2 == 1 -> "Yang bikin banyak orang langsung suka karena $productId punya keunggulan $benefitId tanpa keluar biaya besar."
                        else -> "Coba lihat perbedaannya sebelum dan sesudah dipakai, hasilnya langsung kelihatan rapi dan aktivitas jauh lebih hemat waktu."
                    }
                } else {
                    when {
                        isHook -> "Pernah nggak kamu merasa hasil di topik $niche masih mentok padahal sudah coba macam-macam cara setiap hari?"
                        isCta -> "Simpan video ini sekarang biar nggak lupa, tekan follow, lalu tulis di komentar poin mana yang mau kamu coba!"
                        idx == 2 -> "Faktanya banyak pemula di topik $niche masih terjebak kebiasaan lama yang bikin tenaga habis tapi hasilnya lambat.$revisionTail"
                        idx % 2 == 1 -> "Langkah ke-${idx - 1} yang wajib kamu ubah adalah merapikan alur intinya dulu sebelum meniru trik yang lagi ramai."
                        else -> "Kalau dilakukan konsisten beberapa hari saja, perubahan hasilnya langsung kelihatan jelas dan kerjaanmu terasa lebih ringan."
                    }
                }
            }

            val rawAction = when {
                isDrama && idx == 1 ->
                    "${modelIdentityLock}dramatic cinematic scene of a folded paper note sliding slowly beneath a closed wooden door while the main character turns sharply in suspense, no lip-sync"
                isDrama && idx == 2 ->
                    "${modelIdentityLock}close-up emotional reaction shot as the character picks up the folded note and reads it with wide shocked eyes under dramatic ${storyGenre.label} lighting, no lip-sync"
                isDrama && idx == 3 ->
                    "${modelIdentityLock}tense mid-shot of the character glancing down at a glowing smartphone screen showing an incoming alert, shoulders tense, dramatic camera push-in, no lip-sync"
                isDrama && idx == 4 ->
                    "${modelIdentityLock}over-the-shoulder reveal shot of hands flipping a desk photo frame to discover a small brass key taped behind the glass, dramatic focus rack, no lip-sync"
                isDrama && idx == 5 ->
                    "${modelIdentityLock}intense climax shot of the character unlocking the wooden desk drawer and pulling out a stamped document folder in rising tension, no lip-sync"
                isDrama ->
                    "${modelIdentityLock}suspenseful cliffhanger wide-to-medium shot as the character freezes looking toward the main door handle slowly turning in shadow, no lip-sync"
                isHook && contentGoal == ContentGoal.SALES_AFFILIATE ->
                    "${modelIdentityLock}candid B-roll action of the person looking at a smartphone screen with surprised expression facing $problemEn, no talking head, no lip-sync"
                isHook ->
                    "${modelIdentityLock}candid B-roll of the person reacting with genuine curiosity while looking down at a glowing smartphone on the desk, topic: ${idea.title}, no talking head, no lip-sync"
                isCta && contentGoal == ContentGoal.SALES_AFFILIATE ->
                    "${modelIdentityLock}${productLock}candid lifestyle B-roll of the satisfied character smiling warmly while holding $productEn comfortably by the sunlit window, mouth closed without speaking to camera"
                isCta ->
                    "${modelIdentityLock}candid B-roll of the satisfied character smiling warmly and nodding convincingly while holding a smartphone or notebook by the sunlit window, mouth closed without speaking to camera"
                contentGoal == ContentGoal.SALES_AFFILIATE ->
                    "${productLock}close-up candid B-roll showing hands actively demonstrating $productEn highlighting $benefitEn in clean natural indoor light, no talking head, no lip-sync"
                else ->
                    "over-the-shoulder and close-up candid B-roll showing practical hands-on progress for $niche at the sunlit desk, smooth natural movement, no talking head, no lip-sync"
            }

            ScenePrompt(
                sceneIndex = idx,
                timeWindow = timeWindow,
                roleLabel = roleLabel,
                referenceType = refType,
                visualPrompt = buildConsistentVisualPrompt(
                    rawPrompt = rawAction,
                    masterVisualAnchor = anchor,
                    sceneIndex = idx,
                    audienceTarget = audienceTarget,
                    aspectRatio = aspectRatio,
                    storyGenre = storyGenre,
                    isDramaSeries = isDrama
                ),
                voiceOverLine = voLine,
                durationSec = durSec
            )
        }
    }

    private fun demoCaptions(
        niche: String,
        contentGoal: ContentGoal,
        salesBrief: SalesProductBrief,
        audienceTarget: AudienceTarget,
        idea: VideoIdea,
        storyGenre: StoryGenre = StoryGenre.DRAMA_ID,
        dramaSeriesProfile: DramaSeriesProfile = DramaSeriesProfile()
    ): List<CaptionOption> {
        val cleanTag = niche.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "creator" }
        val epNum = dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
        val sTitle = dramaSeriesProfile.seriesTitle.ifBlank { idea.title }

        if (audienceTarget == AudienceTarget.GLOBAL_ENGLISH) {
            if (contentGoal == ContentGoal.DRAMA_SERIES) {
                return listOf(
                    CaptionOption(
                        label = "Best Auto Caption",
                        caption = "$sTitle — Episode $epNum 🎬 That final twist changed EVERYTHING! Who do you think was behind the door? Follow now so you don't miss Episode ${epNum + 1}!",
                        hashtags = "#microdrama #shortfilm #dramaseries #cliffhanger #reels #youtubeshorts"
                    )
                )
            }
            if (contentGoal == ContentGoal.SALES_AFFILIATE) {
                val product = salesBrief.productName.ifBlank { "Must-Have Essential" }
                val benefit = salesBrief.mainBenefitPromo.ifBlank { "Fast results & limited-time offer" }
                val problem = salesBrief.targetProblem.ifBlank { "daily headaches" }
                return listOf(
                    CaptionOption(
                        label = "Best Auto Caption",
                        caption = "Tired of $problem? Meet $product!\n✅ $benefit\n✅ Clean, effortless daily upgrade\n\nToday's deal is live right now—tap the link in bio or shop below before stock runs out!",
                        hashtags = "#tiktokmademebuyit #reels #youtubeshorts #$cleanTag #dailyessentials #trending"
                    )
                )
            }
            return listOf(
                CaptionOption(
                    label = "Best Auto Caption",
                    caption = "${idea.title} 👀 Save this so you can try it this week! Which step surprised you most? Drop a comment below 👇",
                    hashtags = "#$cleanTag #karyaflow #creatortips #reels #youtubeshorts #viralshorts"
                )
            )
        }

        if (contentGoal == ContentGoal.DRAMA_SERIES) {
            return listOf(
                CaptionOption(
                    label = "Caption Terbaik Otomatis",
                    caption = "$sTitle — Episode $epNum (${storyGenre.label}) 🎬 Ending-nya bikin merinding! Menurutmu siapa yang baru saja membuka pintu itu? Follow sekarang biar nggak ketinggalan Episode ${epNum + 1}!",
                    hashtags = "#dramapendek #series1menit #dramaviral #fyp #reelsindo #shortsindonesia"
                )
            )
        }

        if (contentGoal == ContentGoal.SALES_AFFILIATE) {
            val product = salesBrief.productName.ifBlank { "Produk Pilihan" }
            val benefit = salesBrief.mainBenefitPromo.ifBlank { "Promo spesial & garansi resmi" }
            val problem = salesBrief.targetProblem.ifBlank { "masalah harian kamu" }
            return listOf(
                CaptionOption(
                    label = "Caption Terbaik Otomatis",
                    caption = "Capek sama $problem? Saatnya pindah ke $product!\n✅ $benefit\n✅ Praktis & terbukti aman\n\nStok promo hari ini terbatas—klik Keranjang Kuning / Link di Bio atau chat WA sekarang sebelum kehabisan!",
                    hashtags = "#keranjangkuning #racuntiktok #reelsfb #youtubeshorts #$cleanTag #promo"
                )
            )
        }

        return listOf(
            CaptionOption(
                label = "Caption Terbaik Otomatis",
                caption = "${idea.title} 👀 Simpan dulu biar gampang dipraktekin! Poin kedua sering banget kelewat—menurutmu mana yang paling kepake? Tulis di komentar 👇",
                hashtags = "#$cleanTag #karyaflowai #tipsindonesia #fyp #reelsindo #shortsindonesia"
            )
        )
    }
}
