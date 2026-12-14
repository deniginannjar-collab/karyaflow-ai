package com.karyaflow.ai.data.remote

import android.util.Base64
import android.util.Xml
import com.karyaflow.ai.BuildConfig
import com.karyaflow.ai.data.local.ApiKeyManager
import com.karyaflow.ai.data.local.entity.AnalyticsInsightEntity
import com.karyaflow.ai.domain.model.AspectRatioOption
import com.karyaflow.ai.domain.model.AudienceTarget
import com.karyaflow.ai.domain.model.CaptionOption
import com.karyaflow.ai.domain.model.ContentGoal
import com.karyaflow.ai.domain.model.DramaCameraShot
import com.karyaflow.ai.domain.model.DramaEpisodeOutline
import com.karyaflow.ai.domain.model.DramaSeriesProfile
import com.karyaflow.ai.domain.model.EpisodeProductionStatus
import com.karyaflow.ai.domain.model.GeminiVoiceOption
import com.karyaflow.ai.domain.model.MasterStoryBlueprint
import com.karyaflow.ai.domain.model.MasterVisualAsset
import com.karyaflow.ai.domain.model.MasterVisualAssetType
import com.karyaflow.ai.domain.model.SalesProductBrief
import com.karyaflow.ai.domain.model.ScenePrompt
import com.karyaflow.ai.domain.model.StoryGenre
import com.karyaflow.ai.domain.model.TrendingTopic
import com.karyaflow.ai.domain.model.VideoIdea
import com.karyaflow.ai.domain.model.VideoScript
import com.karyaflow.ai.domain.model.formatGlobalSceneNumber2
import com.karyaflow.ai.domain.model.formatGlobalSceneNumber3
import com.karyaflow.ai.domain.model.resolveDramaActLabel
import com.karyaflow.ai.domain.model.resolveGlobalSceneNumber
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
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.concurrent.TimeUnit

class GeminiService(
    private val apiKeyManager: ApiKeyManager? = null
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun resolveApiKey(): String =
        apiKeyManager?.getApiKey()?.takeIf { it.isNotBlank() } ?: BuildConfig.GEMINI_API_KEY.trim()

    val hasApiKey: Boolean
        get() = resolveApiKey().isNotBlank()

    companion object {
        const val PRIMARY_TEXT_MODEL = "gemini-3.1-flash-lite"
        val TEXT_MODEL_FALLBACK_CHAIN = listOf(
            "gemini-3.1-flash-lite",
            "gemini-3.8-flash",
            "gemini-3.6-flash",
            "gemini-3.5-flash-lite"
        )
        val TTS_MODEL_FALLBACK_CHAIN = listOf(
            "gemini-3.8-flash-lite-tts",
            "gemini-3.8-flash-tts"
        )
        const val PHOTOREALISTIC_KEYWORDS_ID =
            "Photorealistic raw candid footage, real Indonesian person, natural skin texture with pores, shot on 35mm lens, natural lighting, slight handheld camera movement, 4k realistic video, no 3D render, no cartoon, no CGI"
        const val PHOTOREALISTIC_KEYWORDS_GLOBAL =
            "Photorealistic raw candid footage, real expressive young adult creator, natural skin texture with pores, shot on 35mm lens, natural lighting, slight handheld camera movement, 4k realistic video, no 3D render, no cartoon, no CGI"
        const val CLEAN_FRAME_NEGATIVE_REGULAR =
            "clean cinematic frame, strictly no on-screen text, no subtitles, no captions, no letters, no watermark"
        const val CLEAN_FRAME_NEGATIVE_DRAMA =
            "realistic ambient room audio and subtle dramatic background score, clean cinematic frame, strictly no on-screen text, no subtitles, no captions, no letters, no watermark, natural lip sync"
        const val DRAMA_CONSISTENCY_LOCK =
            "No English narration, no sudden outfit changes, keep exact same outfit and hairstyle for every character across all 6 scenes"
        const val SILENT_VO_ACTING_INSTRUCTION =
            "cinematic silent acting, natural lip movement without speaking aloud, no background voice, no narrator"
        const val GOOGLE_FLOW_NARRATOR_VOCAL_DIRECTIVE =
            "expressive human Indonesian drama narrator voice-over with natural breath pauses, emotional warmth, and cinematic storytelling pacing, no robotic TTS tone"
        const val DEFAULT_MASTER_VISUAL_ANCHOR_ID =
            "Indonesian young person in early 20s, short textured black hair, wearing a clean navy blue crewneck t-shirt and dark grey chinos, seated in a warm sunlit modern minimalist Indonesian workspace with light wooden desk and indoor green plant, natural warm daylight from side window, 35mm lens, candid angle"
        const val DEFAULT_MASTER_VISUAL_ANCHOR_GLOBAL =
            "Relatable modern creator in mid-20s, neat contemporary hairstyle, wearing an olive-green casual overshirt over a crisp white crew t-shirt and dark jeans, in a warm sunlit modern minimalist apartment studio with oak desk, indoor plant, and natural window daylight, 35mm lens, candid angle"

        fun appendDramaConsistencyLock(prompt: String): String {
            val trimmed = prompt.trim().trimEnd(',')
            if (trimmed.contains("No English narration", ignoreCase = true) &&
                trimmed.contains("keep exact same outfit and hairstyle", ignoreCase = true)
            ) {
                return trimmed
            }
            val separator = if (trimmed.endsWith(".") || trimmed.endsWith("!") || trimmed.endsWith("?")) " " else ". "
            return "$trimmed$separator$DRAMA_CONSISTENCY_LOCK."
        }

        fun buildEpisodeContinuationDirective(episodeNumber: Int): String =
            "THIS IS EPISODE $episodeNumber (DIRECT CONTINUATION). DO NOT re-introduce the characters or repeat the backstory from Episode 1. Scene 1 (seconds 0-5) MUST start immediately from the exact physical action and emotional cliffhanger where the previous episode ended, keeping the exact same character names, outfits, hairstyles, and setting."

        fun sanitizePureDialogForMetaAi(rawDialog: String): String {
            var cleaned = rawDialog
                .replace('\r', ' ')
                .replace('\n', ' ')
                .trim()
            if (cleaned.isBlank()) return ""

            // Hapus catatan ekspresi/aksi dalam tanda kurung biasa maupun kurung siku
            cleaned = cleaned.replace(Regex("\\([^)]*\\)|\\[[^\\]]*\\]"), " ")

            // Hapus label Scene / Adegan bernomor atau ber-titik-dua
            cleaned = cleaned.replace(
                Regex("\\b(?:Scene|Adegan)\\s*#?\\d+(?:\\s*[:.\\-–—])?|\\b(?:Scene|Adegan)\\s*[:\\-–—]", RegexOption.IGNORE_CASE),
                " "
            )

            // Hapus label nama tokoh pembicara seperti "Raka:", "Tokoh 1:", "Ibu Ratna:", "Ji-hoon:"
            cleaned = cleaned.replace(
                Regex("(?:^|(?<=[\\s.!?,;\"'“”\\-–—]))(?:[A-ZÀ-ÖØ-Þ][A-Za-zÀ-ÖØ-öø-ÿ.'-]{0,20}|(?:tokoh|aktor|pemeran|narator|karakter))(?:\\s+(?:[A-ZÀ-ÖØ-Þ][A-Za-zÀ-ÖØ-öø-ÿ.'-]{0,18}|\\d{1,2})){0,2}\\s*:\\s*"),
                " "
            )

            // Hapus tanda kutip pembungkus sambil menjaga apostrof di tengah kata (misal don't / Jum'at)
            cleaned = cleaned.replace(Regex("[\"“”`]+"), " ")
            cleaned = cleaned.replace(Regex("(^|\\s)['‘’]+|['‘’]+($|\\s|[.!?,;:])"), "$1$2")

            return cleaned
                .replace(Regex("\\s+([.!?,;:])"), "$1")
                .replace(Regex("^[:\\-–—.\\s]+"), "")
                .replace(Regex("\\s{2,}"), " ")
                .trim()
        }

        fun stripTrailingDialogDirectives(raw: String): String {
            var cleaned = raw.trim()
            cleaned = cleaned.replace(
                Regex("(?:^|\\r?\\n)Close-up focus on [^\\n]+.*$", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)),
                ""
            )
            cleaned = cleaned.replace(
                Regex("(?:^|\\r?\\n)Character speaks clearly in (?:Indonesian|English):.*$", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)),
                ""
            )
            cleaned = cleaned.replace(
                Regex("(?:^|\\r?\\n)[A-ZÀ-ÖØ-Þ][A-Za-zÀ-ÖØ-öø-ÿ.'\\-\\s]{0,36}\\bspeaks\\s+(?:clearly\\s+)?(?:in\\s+(?:Indonesian|English)\\s+)?to\\s+[^:\\n]{1,40}:.*$", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)),
                ""
            )
            return cleaned.trim()
        }

        fun formatExplicitSpeakerDialogLines(
            dialogAktor: String,
            castInScene: List<String> = emptyList(),
            dramaProfile: DramaSeriesProfile = DramaSeriesProfile(),
            audienceTarget: AudienceTarget = AudienceTarget.INDONESIA,
            fallbackVisualPrompt: String = ""
        ): String {
            val raw = dialogAktor
                .replace('\r', ' ')
                .replace('\n', ' ')
                .trim()
            if (raw.isBlank()) return ""

            val langLabel = if (audienceTarget == AudienceTarget.GLOBAL_ENGLISH) "English" else "Indonesian"
            val castPool = buildList {
                castInScene.forEach { entry ->
                    val name = entry.substringBefore("(").trim()
                    if (name.isNotBlank()) add(name)
                }
                dramaProfile.castMembers.forEach { entry ->
                    val name = entry.substringBefore("(").trim()
                    if (name.isNotBlank()) add(name)
                }
                if (fallbackVisualPrompt.isNotBlank()) {
                    val castLine = Regex("(?:Characters present[^:]*|Cast):\\s*([^.]+)", RegexOption.IGNORE_CASE)
                        .find(fallbackVisualPrompt)?.groupValues?.getOrNull(1).orEmpty()
                    castLine.split(";").forEach { segment ->
                        val name = segment.substringBefore("(").trim()
                        if (name.isNotBlank()) add(name)
                    }
                }
            }.distinctBy { it.lowercase() }

            val speakerPrefixRegex = Regex(
                "(?:^|(?<=[\\s.!?,;\"'“”\\-–—]))([A-ZÀ-ÖØ-Þ][A-Za-zÀ-ÖØ-öø-ÿ.'\\-]{0,20}(?:\\s+(?:[A-ZÀ-ÖØ-Þ][A-Za-zÀ-ÖØ-öø-ÿ.'\\-]{0,18}|\\d{1,2})){0,2})\\s*:\\s*"
            )
            val matches = speakerPrefixRegex.findAll(raw).toList()

            val parsedTurns = if (matches.isNotEmpty()) {
                buildList {
                    matches.forEachIndexed { idx, match ->
                        val speakerCandidate = match.groupValues[1].trim()
                        if (speakerCandidate.equals("Scene", ignoreCase = true) ||
                            speakerCandidate.equals("Adegan", ignoreCase = true)
                        ) {
                            return@forEachIndexed
                        }
                        val contentStart = match.range.last + 1
                        val contentEnd = if (idx + 1 < matches.size) matches[idx + 1].range.first else raw.length
                        val segment = raw.substring(contentStart, contentEnd).trim()
                        val pureSpeech = sanitizePureDialogForMetaAi(segment)
                        if (pureSpeech.isNotBlank()) {
                            add(speakerCandidate to pureSpeech)
                        }
                    }
                }
            } else {
                emptyList()
            }

            val allNames = (parsedTurns.map { it.first } + castPool).distinctBy { it.lowercase() }
            val (speaker, pureSpeech) = if (parsedTurns.isNotEmpty()) {
                parsedTurns.first()
            } else {
                val pure = sanitizePureDialogForMetaAi(raw)
                if (pure.isBlank()) return ""
                val spk = castPool.firstOrNull() ?: if (langLabel == "Indonesian") "Pemeran Utama" else "Lead Character"
                spk to pure
            }

            if (pureSpeech.isBlank()) return ""

            val listener = allNames.firstOrNull { !it.equals(speaker, ignoreCase = true) }
                ?: if (langLabel == "Indonesian") "lawan bicaranya" else "the other character"

            val otherCharacters = allNames.filter {
                !it.equals(speaker, ignoreCase = true) && !it.equals(listener, ignoreCase = true)
            }

            val silentOthers = when {
                otherCharacters.isNotEmpty() -> otherCharacters.joinToString(" and ")
                listener.isNotBlank() && !listener.equals("lawan bicaranya", ignoreCase = true) && !listener.equals("the other character", ignoreCase = true) -> listener
                else -> if (langLabel == "Indonesian") "Karakter lainnya" else "Other characters"
            }

            return "Close-up focus on $speaker. After a brief 1-second pause, $speaker looks directly at $listener and speaks in $langLabel with clear lip-sync: '$pureSpeech'. $silentOthers stays completely silent with closed mouth, listening and reacting emotionally."
        }

        fun resolveBlueprintLocations(
            mainLocation: String,
            explicitLocations: List<String>,
            storyGenre: StoryGenre,
            isEnglish: Boolean
        ): List<String> {
            val cleaned = buildList {
                if (mainLocation.isNotBlank()) add(mainLocation.trim())
                explicitLocations.forEach { loc ->
                    val trimmed = loc.trim()
                    if (trimmed.isNotBlank() && none { it.equals(trimmed, ignoreCase = true) }) {
                        add(trimmed)
                    }
                }
            }.toMutableList()

            if (cleaned.size < 2) {
                val secondaryLoc = when (storyGenre) {
                    StoryGenre.KDRAMA ->
                        "Upscale Seoul minimalist cafe corner with warm timber tables, floor-to-ceiling rain-streaked glass window, soft golden bokeh"
                    StoryGenre.ACTION ->
                        "Dimly lit concrete underground parking garage with steel pillars, overhead fluorescent tubes, wet asphalt reflections"
                    StoryGenre.HORROR ->
                        "Narrow shadowed vintage wooden hallway with flickering amber wall sconce and rain against tall glass doors"
                    StoryGenre.ANIMATION_3D ->
                        "Magical cozy sunlit courtyard garden with glowing lanterns, carved wooden bench, cobblestone path, stylized 3D foliage"
                    StoryGenre.COMEDY ->
                        "Bright modern neighborhood coffee bar with pastel menu board, sunlit outdoor terrace table, lively warm daylight"
                    StoryGenre.DRAMA_ID ->
                        "Quiet Indonesian upscale cafe and terrace overlooking evening city lights, warm pendant lamps, wooden interior"
                }
                if (cleaned.none { it.equals(secondaryLoc, ignoreCase = true) }) {
                    cleaned.add(secondaryLoc)
                }
            }
            if (cleaned.isEmpty()) {
                cleaned.add(
                    if (isEnglish) "Modern warm minimalist living room with oak dining table and soft window light"
                    else "Warm modern Indonesian family living room with oak table, neutral sofa, warm indoor lamp light"
                )
            }
            return cleaned.take(4)
        }

        private fun extractCharacterKeywords(name: String, fullEntry: String): List<String> {
            val honorifics = setOf("bapak", "ibu", "pak", "bu", "mas", "mbak", "tuan", "nyonya", "dr", "mr", "mrs", "ms")
            val tokens = buildList {
                add(name.trim())
                name.split(Regex("[\\s,.-]+"))
                    .map { it.trim() }
                    .filter { it.length >= 3 && it.lowercase() !in honorifics }
                    .forEach { add(it) }
                Regex("\\(([^)]+)\\)").find(fullEntry)?.groupValues?.getOrNull(1)
                    ?.split(Regex("[,;]+"))
                    ?.take(2)
                    ?.map { it.trim() }
                    ?.filter { it.length >= 4 }
                    ?.forEach { add(it) }
            }
            return tokens.distinctBy { it.lowercase() }.take(8)
        }

        private fun extractLocationKeywords(locationDesc: String): List<String> {
            val stopWords = setOf(
                "with", "and", "the", "from", "warm", "soft", "natural", "light", "lighting",
                "modern", "minimalist", "indoor", "room", "interior", "exterior", "bright",
                "clean", "subtle", "yang", "dan", "dengan", "dari", "pada", "dalam"
            )
            val baseTokens = locationDesc.lowercase()
                .split(Regex("[^a-z0-9]+"))
                .map { it.trim() }
                .filter { it.length >= 4 && it !in stopWords }
                .distinct()
                .take(8)
                .toMutableList()
            val locAliases = mapOf(
                "office" to listOf("office", "kantor", "meeting", "desk"),
                "living" to listOf("living room", "ruang tamu", "sofa", "family"),
                "cafe" to listOf("cafe", "kafe", "coffee", "restoran", "restaurant"),
                "hospital" to listOf("hospital", "rumah sakit", "clinic", "klinik"),
                "kitchen" to listOf("kitchen", "dapur", "dining", "meja makan"),
                "bedroom" to listOf("bedroom", "kamar tidur", "kamar"),
                "street" to listOf("street", "jalan", "parking", "parkir", "outdoor"),
                "hallway" to listOf("hallway", "lorong", "corridor")
            )
            locAliases.forEach { (key, aliases) ->
                if (locationDesc.lowercase().contains(key) || aliases.any { locationDesc.lowercase().contains(it) }) {
                    baseTokens.addAll(aliases)
                }
            }
            return baseTokens.distinct().take(12)
        }

        fun buildCharacterSheetPrompt(
            castEntry: String,
            storyGenre: StoryGenre,
            seriesTitle: String
        ): String {
            val cleanEntry = castEntry.trim()
            val charName = cleanEntry.substringBefore("(").trim().ifBlank { "Lead Character" }
            val visualSpec = cleanEntry.substringAfter("(", "").substringBeforeLast(")").trim()
                .ifBlank { cleanEntry }
            val styleDirective = if (storyGenre.isAnimated3D) {
                "High-end 3D CGI animated movie character model look (Pixar/DreamWorks quality, rich PBR skin and fabric shaders, no live action)"
            } else {
                "Ultra-photorealistic 4K live-action film production character photography, natural human skin texture with realistic pores, sharp 50mm lens"
            }
            return "AI Character Reference Sheet - Full Body & Multi Angle collage layout for drama \"$seriesTitle\", character \"$charName\" ($visualSpec). Strictly organized clean grid composition with crisp thin dividers on a neutral light-grey studio background (#E5E7EB) under bright even softbox studio lighting: Left large full-height panel showing Tampak Depan (Full Body Front View from head to shoes in neutral standing pose); 3 upper-right panels showing Tampak Samping Depan (3/4 Front-Side View), Tampak Samping (Full Side Profile View), and Tampak Belakang (Full Back View showing back of hair and outfit); 3 lower-right panels showing Close Up Wajah (Facial Portrait Detail with neutral expression), Detail Atasan / Pakaian (Collar, fabric weave, sleeve cuff, accessories texture detail), and Detail Body / Postur (Body proportions, posture stance, lower outfit silhouette, and footwear detail); plus a neat bottom character specification box bar along the bottom edge showing visual color swatches and clean silhouette reference markers. $styleDirective. 100% identical face, eye shape, hairstyle, body proportions, outfit cut, and exact colors across all 7 panels. Strictly no garbled text, no random letters, no watermarks."
        }

        fun buildLocationSheetPrompt(
            locationDesc: String,
            locationIndex: Int,
            storyGenre: StoryGenre,
            seriesTitle: String
        ): String {
            val cleanLoc = locationDesc.trim().ifBlank { "Main Story Set" }
            val styleDirective = if (storyGenre.isAnimated3D) {
                "High-end 3D CGI animated movie set design, detailed architectural props and volumetric light, no live action"
            } else {
                "Photorealistic 4K cinema architectural set photography, 24mm-35mm anamorphic lens, natural practical lighting"
            }
            return "AI Location Reference Sheet - Multi Angle environmental design collage for drama \"$seriesTitle\" (Set #${locationIndex + 1}: $cleanLoc). Strictly organized clean grid composition with thin neutral dividers: Left large panel showing Wide Establishing Shot capturing the entire room layout, ceiling, floor, and key exits; 3 upper-right panels showing Left Angle View, Right Angle View, and Reverse 180-Degree Opposite Wall View; 3 lower-right panels showing Close-Up Detail Pencahayaan & Suasana (window rays, practical lamps, atmospheric shadows), Hero Furniture & Surface Texture Detail, and Foreground Props & Decor Detail. $styleDirective. 100% consistent architecture, furniture placement, color palette, wall textures, and lighting across all 7 panels. Empty film set with zero people, strictly no text labels, no letters, no watermarks."
        }

        fun buildMasterVisualAssetsForBlueprint(
            blueprint: MasterStoryBlueprint,
            existingAssets: List<MasterVisualAsset> = blueprint.masterVisualAssets
        ): List<MasterVisualAsset> {
            val storyGenre = StoryGenre.fromName(blueprint.genreName)
            val isEnglish = false
            val castList = blueprint.castMembers.filter { it.isNotBlank() }.take(5)
            val locList = resolveBlueprintLocations(
                mainLocation = blueprint.mainLocation,
                explicitLocations = blueprint.locations,
                storyGenre = storyGenre,
                isEnglish = isEnglish
            )
            val existingById = existingAssets.associateBy { it.id }

            val charAssets = castList.mapIndexed { idx, entry ->
                val assetId = "master_char_${idx + 1}"
                val titleName = entry.substringBefore("(").trim().ifBlank { "Pemeran ${idx + 1}" }
                val roleDetail = entry.substringAfter("(", "").substringBeforeLast(")").trim()
                val prevPath = existingById[assetId]?.localImagePath.orEmpty()
                    .ifBlank {
                        existingAssets.firstOrNull {
                            it.assetType == MasterVisualAssetType.CHARACTER &&
                                it.title.equals(titleName, ignoreCase = true) &&
                                it.localImagePath.isNotBlank()
                        }?.localImagePath.orEmpty()
                    }
                MasterVisualAsset(
                    id = assetId,
                    assetType = MasterVisualAssetType.CHARACTER,
                    title = titleName,
                    subtitle = roleDetail.ifBlank { "Pemeran Tetap #${idx + 1} · Full Body & Multi-Angle Sheet" },
                    storyboardPrompt = buildCharacterSheetPrompt(
                        castEntry = entry,
                        storyGenre = storyGenre,
                        seriesTitle = blueprint.seriesTitle
                    ),
                    localImagePath = prevPath,
                    keywords = extractCharacterKeywords(titleName, entry)
                )
            }

            val locAssets = locList.mapIndexed { idx, loc ->
                val assetId = "master_loc_${idx + 1}"
                val shortLabel = loc.split(",", ";").firstOrNull()?.trim().orEmpty()
                    .take(44)
                    .ifBlank { if (idx == 0) "Lokasi Utama" else "Lokasi Pendukung ${idx + 1}" }
                val prevPath = existingById[assetId]?.localImagePath.orEmpty()
                    .ifBlank {
                        existingAssets.firstOrNull {
                            it.assetType == MasterVisualAssetType.LOCATION &&
                                it.title.equals(shortLabel, ignoreCase = true) &&
                                it.localImagePath.isNotBlank()
                        }?.localImagePath.orEmpty()
                    }
                MasterVisualAsset(
                    id = assetId,
                    assetType = MasterVisualAssetType.LOCATION,
                    title = if (idx == 0) "Set Utama: $shortLabel" else "Set #${idx + 1}: $shortLabel",
                    subtitle = loc,
                    storyboardPrompt = buildLocationSheetPrompt(
                        locationDesc = loc,
                        locationIndex = idx,
                        storyGenre = storyGenre,
                        seriesTitle = blueprint.seriesTitle
                    ),
                    localImagePath = prevPath,
                    keywords = extractLocationKeywords(loc)
                )
            }

            return charAssets + locAssets
        }

        fun ensureMasterVisualAssets(blueprint: MasterStoryBlueprint): MasterStoryBlueprint {
            val storyGenre = StoryGenre.fromName(blueprint.genreName)
            val resolvedLocs = resolveBlueprintLocations(
                mainLocation = blueprint.mainLocation,
                explicitLocations = blueprint.locations,
                storyGenre = storyGenre,
                isEnglish = false
            )
            if (blueprint.masterVisualAssets.isNotEmpty() && blueprint.locations.isNotEmpty()) {
                return blueprint
            }
            val populated = blueprint.copy(locations = resolvedLocs)
            val assets = if (blueprint.masterVisualAssets.isNotEmpty()) {
                blueprint.masterVisualAssets
            } else {
                buildMasterVisualAssetsForBlueprint(populated)
            }
            return populated.copy(masterVisualAssets = assets)
        }

        fun ensureMasterVisualAssetsFromState(
            blueprint: MasterStoryBlueprint?,
            profile: DramaSeriesProfile,
            storyGenre: StoryGenre
        ): MasterStoryBlueprint? {
            if (blueprint != null) {
                return ensureMasterVisualAssets(blueprint)
            }
            val hasStoryProfile = profile.seriesTitle.isNotBlank() ||
                profile.castMembers.any { it.isNotBlank() } ||
                profile.mainLocation.isNotBlank() ||
                profile.characterBible.isNotBlank()
            if (!hasStoryProfile) return null
            val fallbackCast = profile.castMembers
                .filter { it.isNotBlank() }
                .ifEmpty {
                    listOf(
                        profile.characterBible.takeIf { it.isNotBlank() }
                            ?: "${profile.seriesTitle.ifBlank { "Tokoh Utama" }} (Lead protagonist in signature story outfit)"
                    )
                }
            val draft = MasterStoryBlueprint(
                seriesTitle = profile.seriesTitle.ifBlank { "Serial DramaBox" },
                genreName = storyGenre.name,
                mainPremise = profile.synopsis,
                mainLocation = profile.mainLocation,
                locations = resolveBlueprintLocations(
                    mainLocation = profile.mainLocation,
                    explicitLocations = emptyList(),
                    storyGenre = storyGenre,
                    isEnglish = false
                ),
                castMembers = fallbackCast,
                characterBible = profile.characterBible,
                totalEpisodes = 90
            )
            return ensureMasterVisualAssets(draft)
        }
    }

    private fun photorealisticKeywords(audienceTarget: AudienceTarget): String =
        if (audienceTarget == AudienceTarget.GLOBAL_ENGLISH) PHOTOREALISTIC_KEYWORDS_GLOBAL else PHOTOREALISTIC_KEYWORDS_ID

    private fun visualStyleKeywords(
        audienceTarget: AudienceTarget,
        storyGenre: StoryGenre,
        isDramaSeries: Boolean = false
    ): String {
        if (!isDramaSeries) {
            return photorealisticKeywords(audienceTarget)
        }
        return if (storyGenre.isAnimated3D) {
            storyGenre.stylePrompt
        } else {
            "${storyGenre.stylePrompt}, ${photorealisticKeywords(audienceTarget)}"
        }
    }

    private fun genreCharacterNamingRule(
        storyGenre: StoryGenre,
        isEnglish: Boolean
    ): String {
        val freshDirective = "Generate completely fresh, realistic, and varied character names, ages, outfits, and settings tailored strictly to this specific story premise. NEVER reuse generic placeholder names or character names from previous projects."
        return if (isEnglish) {
            when (storyGenre) {
                StoryGenre.KDRAMA ->
                    "Match 100% of all character names to genre [Drama Korea / K-Drama]: MUST invent authentic varied Korean names matching the story mood. $freshDirective"
                StoryGenre.DRAMA_ID ->
                    "Match 100% of all character names to genre [Drama Indonesia]: MUST invent authentic natural Indonesian names matching the story mood. $freshDirective"
                StoryGenre.ACTION ->
                    "Match 100% of all character names to genre [Film Action / Laga]: invent grounded action-thriller names fitting the premise. $freshDirective"
                StoryGenre.HORROR ->
                    "Match 100% of all character names to genre [Horor / Misteri]: invent realistic atmospheric names fitting suspense horror. $freshDirective"
                StoryGenre.ANIMATION_3D ->
                    "Match 100% of all character names to genre [Animasi 3D Sinematik]: invent memorable expressive animated story names. $freshDirective"
                StoryGenre.COMEDY ->
                    "Match 100% of all character names to genre [Komedi / Sketsa]: invent relatable everyday names fitting comedy. $freshDirective"
            }
        } else {
            "Sesuaikan 100% nama seluruh pemeran dengan genre [${storyGenre.label}]: jika Drama Korea wajib memakai nama Korea asli; jika Drama Indonesia wajib memakai nama Indonesia. $freshDirective"
        }
    }

    private fun defaultAnchor(
        audienceTarget: AudienceTarget,
        storyGenre: StoryGenre = StoryGenre.DRAMA_ID,
        isDramaSeries: Boolean = false
    ): String {
        if (isDramaSeries && storyGenre == StoryGenre.ANIMATION_3D) {
            return "Expressive 3D animated young hero with bright amber eyes, spiky dark chestnut hair, wearing a teal utility jacket over a mustard hoodie, inside a whimsical sunlit lantern-lit workshop with glowing crystal props, rich volumetric lighting"
        }
        return if (audienceTarget == AudienceTarget.GLOBAL_ENGLISH) DEFAULT_MASTER_VISUAL_ANCHOR_GLOBAL else DEFAULT_MASTER_VISUAL_ANCHOR_ID
    }

    private fun stripPromptBoilerplate(raw: String): String {
        var cleaned = stripTrailingDialogDirectives(raw)
        cleaned = cleaned.replace(Regex("^Vertical 9:16( portrait)? aspect ratio[^,]*,\\s*", RegexOption.IGNORE_CASE), "")
        cleaned = cleaned.replace(Regex("^Horizontal 16:9( widescreen cinema)? aspect ratio[^,]*,\\s*", RegexOption.IGNORE_CASE), "")
        cleaned = cleaned.replace(Regex("^10-second continuous cinematic video,\\s*slow realistic pacing,?\\s*", RegexOption.IGNORE_CASE), "")
        cleaned = cleaned.replace(Regex("^Exactly 3 people in the room,[^:]*:\\s*", RegexOption.IGNORE_CASE), "")
        cleaned = cleaned.replace(Regex("^Animate\\s+(?:9:16|16:9)\\s+(?:drama cinema clip|video)\\s*\\([^)]*\\):\\s*", RegexOption.IGNORE_CASE), "")
        cleaned = cleaned.replace(Regex("\\b5-second\\b|\\b5\\s*seconds\\b", RegexOption.IGNORE_CASE), "10-second")
        cleaned = cleaned.replace(Regex(",?\\s*cinematic silent acting,.*$", RegexOption.IGNORE_CASE), "").trim()
        cleaned = cleaned.replace(Regex(",?\\s*clean cinematic frame,.*$", RegexOption.IGNORE_CASE), "").trim()
        cleaned = cleaned.replace(Regex(",?\\s*realistic ambient room audio.*$", RegexOption.IGNORE_CASE), "").trim()
        cleaned = cleaned.replace(Regex(",?\\s*Photorealistic raw candid footage.*$", RegexOption.IGNORE_CASE), "").trim()
        cleaned = cleaned.replace(Regex(",?\\s*High-end 3D CGI cinematic animated movie.*$", RegexOption.IGNORE_CASE), "").trim()
        cleaned = cleaned.replace(Regex(",?\\s*(cinematic Indonesian|Korean drama|high-octane theatrical|eerie atmospheric|bright lively modern comedy).*$", RegexOption.IGNORE_CASE), "").trim()
        return cleaned.trimEnd(',', '.', ' ')
    }

    private fun ensureStyledPrompt(
        prompt: String,
        audienceTarget: AudienceTarget,
        aspectRatio: AspectRatioOption,
        storyGenre: StoryGenre,
        isDramaSeries: Boolean = false
    ): String {
        val base = stripPromptBoilerplate(prompt)
        val styleTag = visualStyleKeywords(audienceTarget, storyGenre, isDramaSeries)
        return if (isDramaSeries) {
            "${aspectRatio.promptPrefix}$base, $styleTag, $CLEAN_FRAME_NEGATIVE_REGULAR"
        } else {
            "${aspectRatio.promptPrefix}$base, $styleTag, $SILENT_VO_ACTING_INSTRUCTION, $CLEAN_FRAME_NEGATIVE_REGULAR"
        }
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
        val anchor = masterVisualAnchor.ifBlank { defaultAnchor(audienceTarget, storyGenre, isDramaSeries) }.trim().trimEnd('.')
        val keywords = visualStyleKeywords(audienceTarget, storyGenre, isDramaSeries)
        var base = stripPromptBoilerplate(rawPrompt)
        base = base.replace(Regex("^Master Visual Anchor:?\\s*[^.]+\\.\\s*", RegexOption.IGNORE_CASE), "").trim()
        base = base.replace(Regex("^Continuing smoothly from [^:]*:\\s*", RegexOption.IGNORE_CASE), "").trim()
        base = base.replace(Regex("^Scene 1 Hook setup:\\s*", RegexOption.IGNORE_CASE), "").trim()
        base = base.replace(Regex("^Episode Scene 1 Opening Hook:\\s*", RegexOption.IGNORE_CASE), "").trim()

        val transition = if (sceneIndex > 1) {
            "Continuing smoothly from previous shot with exact same character, identical outfit, same room/location, and consistent lighting angle: "
        } else {
            "Opening hook shot: "
        }

        return "${aspectRatio.promptPrefix}Master Visual Anchor: $anchor. $transition$base, $keywords, $SILENT_VO_ACTING_INSTRUCTION, $CLEAN_FRAME_NEGATIVE_REGULAR"
    }

    fun buildDramaCinematicVisualPrompt(
        rawActionPrompt: String,
        dramaProfile: DramaSeriesProfile,
        castInScene: List<String>,
        backgroundExtras: String,
        dialogAktor: String,
        sceneIndex: Int,
        audienceTarget: AudienceTarget,
        aspectRatio: AspectRatioOption,
        storyGenre: StoryGenre,
        voEnabled: Boolean = false
    ): String {
        val isEnglish = audienceTarget == AudienceTarget.GLOBAL_ENGLISH
        var cleanAction = stripPromptBoilerplate(rawActionPrompt)
        cleanAction = cleanAction
            .replace(Regex("^.*?(?:Opening (?:Scene 1 )?establishing shot|opening conflict hook shot[^:]*|natural two-phase opening[^:]*|Continuing seamlessly(?: from Scene \\d+)? in the exact same world|continuing directly from previous scene[^:]*):\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\b5\\s*(?:-|\\s)?seconds?\\b", RegexOption.IGNORE_CASE), "10-second")
            .replace(Regex(",?\\s*characters acting and speaking naturally.*$", RegexOption.IGNORE_CASE), "")
            .replace(Regex(",?\\s*speaking naturally with emotional expression.*$", RegexOption.IGNORE_CASE), "")
            .replace(Regex(",?\\s*realistic background extras in soft shallow depth-of-field:.*$", RegexOption.IGNORE_CASE), "")
            .trim()
            .trimEnd(',', '.')
        if (cleanAction.isBlank()) {
            cleanAction = if (sceneIndex == 1 && dramaProfile.episodeNumber >= 2) {
                "direct continuation from Episode ${dramaProfile.episodeNumber - 1} cliffhanger without any character re-introduction or backstory, immediately resuming the physical action and tense reaction in the exact same outfits and room"
            } else if (sceneIndex == 1) {
                "seconds 0-5 emotional Indonesian Narrator Hook introducing both characters, their relationship, and the incident triggering tonight over a warm establishing shot with $GOOGLE_FLOW_NARRATOR_VOCAL_DIRECTIVE (no shouting or raw confrontation at second 0); seconds 5-10 visual action of opening and revealing the physical evidence with stunned reaction"
            } else {
                "all characters in the same room visibly reacting with continuous blocking and physical prop retrieval before speaking"
            }
        }

        val locationClause = dramaProfile.mainLocation.trim().ifBlank {
            dramaProfile.characterBible.trim().ifBlank { "consistent dramatic indoor cinema set" }
        }.trimEnd('.')

        val allCastEntries = dramaProfile.castMembers
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val castDescriptions = when {
            allCastEntries.isNotEmpty() -> {
                val extraSceneNames = castInScene.filter { sceneName ->
                    val cleanName = sceneName.substringBefore("(").trim()
                    cleanName.isNotBlank() && allCastEntries.none { it.contains(cleanName, ignoreCase = true) }
                }
                (allCastEntries + extraSceneNames).joinToString("; ")
            }
            castInScene.isNotEmpty() -> castInScene.joinToString("; ")
            else -> dramaProfile.characterBible.trim()
        }

        val extrasClause = if (dramaProfile.includeBackgroundExtras && backgroundExtras.isNotBlank()) {
            ", subtle blurred background extras: ${backgroundExtras.trim().trimEnd('.')}"
        } else {
            ""
        }

        val cameraShot = DramaCameraShot.resolveForScene(sceneIndex)
        val styleClause = if (storyGenre.isAnimated3D) {
            "${storyGenre.stylePrompt}, ${cameraShot.directorDirectiveEn}"
        } else {
            "${cameraShot.directorDirectiveEn}, ${storyGenre.stylePrompt}, photorealistic skin texture, natural lighting"
        }

        val transitionNote = when (sceneIndex) {
            1 -> if (dramaProfile.episodeNumber >= 2) {
                "10-second continuous video, ${buildEpisodeContinuationDirective(dramaProfile.episodeNumber)} Keep exact same outfit colors, sleeve cuts, hairstyles, and room lighting from Episode ${dramaProfile.episodeNumber - 1}"
            } else {
                "10-second continuous video, strictly NO slow door-entry filler and NO angry shouting at second 0: jump straight into the room conflict with seconds 0-5 establishing intro + $GOOGLE_FLOW_NARRATOR_VOCAL_DIRECTIVE introducing both characters, their relationship, and what triggered tonight; seconds 5-10 smooth visual action opening and revealing the evidence, establishing exact outfit colors, sleeve cuts, positions, and room lighting"
            }
            2 -> "10-second continuous video, direct reverse close-up portrait of Speaker A in the exact same room with soft bokeh matching background walls, wearing exact same outfit colors"
            3 -> "10-second continuous video, reverse-shot close-up reaction of Speaker B facing opposite eyeline in the exact same room with soft bokeh, wearing exact same outfit colors"
            4 -> "10-second continuous video, over-the-shoulder confrontation two-shot keeping all room cast & subtle background reactions consistent in exact same outfit colors"
            5 -> "10-second continuous video, tight close-up insert shot showing physical prop retrieval first before holding any evidence prop (or stunned 3rd character arrival) in the exact same room"
            6 -> "10-second continuous video, dramatic slow push-in tightening onto lead character's face at climax cliffhanger, continuing directly from previous scene in the exact same room with every character still present and visibly reacting, wearing exact same outfit colors, showing physical retrieval action first before holding any evidence prop matching climax dialogue"
            else -> "10-second continuous video, continuing directly from previous scene in the exact same room with every character from previous scene still present and visibly reacting, wearing exact same outfit colors, showing physical retrieval action first before holding any new prop"
        }

        val dialogDirectiveBlock = formatExplicitSpeakerDialogLines(
            dialogAktor = dialogAktor,
            castInScene = castInScene,
            dramaProfile = dramaProfile,
            audienceTarget = audienceTarget
        )
        val isEp1NarratorScene = sceneIndex == 1 && dramaProfile.episodeNumber <= 1 && voEnabled
        val useSilentActing = voEnabled || dialogDirectiveBlock.isBlank()
        val cameraTagPrefix = "[CAMERA SHOT: ${cameraShot.badgeLabel}]"
        val bodyWithoutOldCamTag = cleanAction.replace(Regex("^\\[CAMERA SHOT:[^\\]]*\\]\\s*", RegexOption.IGNORE_CASE), "").trim()
        val visualCore = "${aspectRatio.promptPrefix}$cameraTagPrefix 10-second continuous cinematic video, slow realistic pacing. Exactly 3 people in the room, no background extras, no duplicate reflections: $castDescriptions. Location: $locationClause. $styleClause. $transitionNote: $bodyWithoutOldCamTag$extrasClause"

        val assembled = when {
            isEp1NarratorScene && dialogDirectiveBlock.isNotBlank() ->
                "$visualCore, $GOOGLE_FLOW_NARRATOR_VOCAL_DIRECTIVE, $CLEAN_FRAME_NEGATIVE_REGULAR\n$dialogDirectiveBlock"
            isEp1NarratorScene ->
                "$visualCore, $GOOGLE_FLOW_NARRATOR_VOCAL_DIRECTIVE, $CLEAN_FRAME_NEGATIVE_REGULAR"
            useSilentActing ->
                "$visualCore, $SILENT_VO_ACTING_INSTRUCTION, $CLEAN_FRAME_NEGATIVE_REGULAR"
            else ->
                "$visualCore, $CLEAN_FRAME_NEGATIVE_REGULAR\n$dialogDirectiveBlock"
        }
        return appendDramaConsistencyLock(assembled)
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
        useDemoMode: Boolean,
        previousScriptSummary: String = "",
        requestId: String = UUID.randomUUID().toString(),
        timestamp: Long = System.currentTimeMillis()
    ): Result<DramaSeriesProfile> = withContext(Dispatchers.IO) {
        val targetEpisode = if (isNextEpisode) (seriesProfile.episodeNumber.coerceAtLeast(1) + 1) else 1
        if (useDemoMode) {
            return@withContext Result.success(
                demoDramaBible(
                    seriesProfile = seriesProfile,
                    storyGenre = storyGenre,
                    audienceTarget = audienceTarget,
                    isNextEpisode = isNextEpisode,
                    targetEpisode = targetEpisode
                )
            )
        }
        if (!hasApiKey) {
            return@withContext Result.failure(
                IllegalStateException("GEMINI_API_KEY belum tersedia. Silakan cek konfigurasi API key atau aktifkan Mode Demo.")
            )
        }

        val isEnglish = audienceTarget == AudienceTarget.GLOBAL_ENGLISH
        val trendsHint = trendingTopics.take(5).joinToString("; ") { it.title }.ifBlank { niche }
        val requestSeed = "$timestamp-${requestId.take(12)}"
        val genreNamingDirective = genreCharacterNamingRule(storyGenre, isEnglish)
        val antiRepeatDirective = if (previousScriptSummary.isNotBlank()) {
            if (isEnglish) {
                "STRICTLY FORBIDDEN to reuse any character names, locations, or core conflict from the previous script: [$previousScriptSummary]."
            } else {
                "DILARANG KERAS memakai ulang nama tokoh, lokasi, atau konflik dari naskah sebelumnya: [$previousScriptSummary]."
            }
        } else {
            ""
        }

        val prompt = if (isEnglish) {
            if (isNextEpisode) {
                val existingCast = if (seriesProfile.castMembers.isNotEmpty()) {
                    seriesProfile.castMembers.joinToString("; ")
                } else {
                    seriesProfile.characterBible
                }
                val existingLoc = seriesProfile.mainLocation.ifBlank { "same recurring series location" }
                """
                    [REQUEST_ID: $requestId | TIMESTAMP: $timestamp | SEED: $requestSeed]
                    You are an acclaimed Showrunner at KARYAFLOW AI writing Episode $targetEpisode of an ongoing 1-minute micro-drama series.
                    Genre: ${storyGenre.label} | Aspect Ratio: ${aspectRatio.label}.
                    STRICT LANGUAGE RULE: Generate "seriesTitle" and "synopsis" 100% in NATIVE ENGLISH. Keep "mainLocation", "castMembers", and "characterBible" in detailed visual English.
                    $genreNamingDirective
                    $antiRepeatDirective
                    EXISTING SERIES TITLE: "${seriesProfile.seriesTitle}"
                    LOCKED MAIN LOCATION: "$existingLoc"
                    LOCKED MULTI-CAST: "$existingCast"
                    PREVIOUS EPISODE CLIFFHANGER TO CONTINUE DIRECTLY FROM:
                    "${seriesProfile.lastCliffhangerSummary.ifBlank { seriesProfile.synopsis }}"

                    Write a fresh high-tension Episode $targetEpisode synopsis picking up at the exact second Episode ${targetEpisode - 1} ended, escalating stakes for a 60-second episode.
                    Reply ONLY with valid JSON object:
                    {
                      "seriesTitle": "${seriesProfile.seriesTitle}",
                      "episodeNumber": $targetEpisode,
                      "synopsis": "2-3 gripping English sentences continuing directly from Episode ${targetEpisode - 1} cliffhanger",
                      "mainLocation": "$existingLoc",
                      "castMembers": ${JSONArray(seriesProfile.castMembers)},
                      "characterBible": "${seriesProfile.characterBible}"
                    }
                """.trimIndent()
            } else {
                """
                    [REQUEST_ID: $requestId | TIMESTAMP: $timestamp | SEED: $requestSeed]
                    You are an acclaimed Showrunner creating Episode 1 of a COMPLETELY ORIGINAL, BRAND-NEW 1-minute micro-drama series.
                    Genre: ${storyGenre.label} | Style: ${storyGenre.stylePrompt} | Aspect Ratio: ${aspectRatio.label} | Inspiration hint: "$trendsHint".
                    STRICT UNIQUENESS RULE: Invent 100% fresh character names, fresh setting, and original plot conflict (never reuse cliché templates).
                    $genreNamingDirective
                    $antiRepeatDirective
                    STRICT LANGUAGE RULE: Generate "seriesTitle" and "synopsis" 100% in NATIVE ENGLISH. Generate "mainLocation", "castMembers" (3 to 5 distinct characters: Lead 1, Lead 2, and 1-3 Supporting/Antagonist characters with age, hair, and exact outfit+colors), and "characterBible" in detailed visual English.
                    Reply ONLY with valid JSON object:
                    {
                      "seriesTitle": "Short punchy original series title",
                      "episodeNumber": 1,
                      "synopsis": "2-3 gripping sentences setting up Episode 1 conflict and big twist",
                      "mainLocation": "Detailed English description of the fixed main recurring location & lighting",
                      "castMembers": [
                        "Name 1 (Lead 1, age, hairstyle, exact outfit with colors)",
                        "Name 2 (Lead 2, age, hairstyle, exact outfit with colors)",
                        "Name 3 (Antagonist/Supporting, age, hairstyle, exact outfit with colors)"
                      ],
                      "characterBible": "Combined English visual summary of cast and main location"
                    }
                """.trimIndent()
            }
        } else {
            if (isNextEpisode) {
                val existingCast = if (seriesProfile.castMembers.isNotEmpty()) {
                    seriesProfile.castMembers.joinToString("; ")
                } else {
                    seriesProfile.characterBible
                }
                val existingLoc = seriesProfile.mainLocation.ifBlank { "lokasi utama serial sebelumnya" }
                """
                    [REQUEST_ID: $requestId | TIMESTAMP: $timestamp | SEED: $requestSeed]
                    Kamu adalah Showrunner Serial Drama Pendek 1 Menit yang menulis kelanjutan Episode $targetEpisode.
                    Genre: ${storyGenre.label} | Orientasi Layar: ${aspectRatio.label}.
                    $genreNamingDirective
                    $antiRepeatDirective
                    JUDUL SERIAL TETAP: "${seriesProfile.seriesTitle}"
                    LOKASI UTAMA TETAP: "$existingLoc"
                    MULTI-CAST TETAP: "$existingCast"
                    CLIFFHANGER EPISODE ${targetEpisode - 1} YANG WAJIB DILANJUTKAN LANGSUNG:
                    "${seriesProfile.lastCliffhangerSummary.ifBlank { seriesProfile.synopsis }}"

                    Buat sinopsis Episode $targetEpisode dalam Bahasa Indonesia dramatis yang menyambung tepat 1 detik setelah cliffhanger Episode ${targetEpisode - 1}, dengan eskalasi konflik baru berdurasi 60 detik.
                    Balas HANYA JSON object valid:
                    {
                      "seriesTitle": "${seriesProfile.seriesTitle}",
                      "episodeNumber": $targetEpisode,
                      "synopsis": "2-3 kalimat Bahasa Indonesia menegangkan melanjutkan langsung cliffhanger episode sebelumnya",
                      "mainLocation": "$existingLoc",
                      "castMembers": ${JSONArray(seriesProfile.castMembers)},
                      "characterBible": "${seriesProfile.characterBible}"
                    }
                """.trimIndent()
            } else {
                """
                    [REQUEST_ID: $requestId | TIMESTAMP: $timestamp | SEED: $requestSeed]
                    Kamu adalah Showrunner Serial Drama Pendek 1 Menit yang merancang Episode 1 serial BARU yang 100% orisinal dan bikin ketagihan penonton.
                    Genre: ${storyGenre.label} | Gaya Visual: ${storyGenre.stylePrompt} | Orientasi Layar: ${aspectRatio.label} | Inspirasi Tren: "$trendsHint".
                    WAJIB: Ciptakan nama-nama tokoh yang 100% baru, lokasi latar baru, dan konflik yang benar-benar segar.
                    $genreNamingDirective
                    $antiRepeatDirective
                    Buat "seriesTitle" & "synopsis" dalam Bahasa Indonesia yang emosional, serta "mainLocation" dan "castMembers" (3 sampai 5 pemeran tetap: Tokoh Utama 1, Tokoh Utama 2, dan 1-3 Tokoh Pendukung/Antagonis lengkap dengan nama, usia, gaya rambut, dan pakaian tetap dalam BAHASA INGGRIS) plus "characterBible".
                    Balas HANYA JSON object valid:
                    {
                      "seriesTitle": "Judul serial singkat yang kuat dan bikin penasaran",
                      "episodeNumber": 1,
                      "synopsis": "2-3 kalimat Bahasa Indonesia konflik pembuka Episode 1 yang emosional dan mengejutkan",
                      "mainLocation": "Detailed English visual description of recurring location and ${storyGenre.label} lighting",
                      "castMembers": [
                        "Name 1 (Tokoh Utama 1, age, hair, exact outfit & colors)",
                        "Name 2 (Tokoh Utama 2, age, hair, exact outfit & colors)",
                        "Name 3 (Antagonis/Pendukung, age, hair, exact outfit & colors)"
                      ],
                      "characterBible": "Combined English visual summary of cast and main location"
                    }
                """.trimIndent()
            }
        }

        runCatching {
            val raw = callGeminiJson(
                prompt = prompt,
                useGoogleSearch = false,
                temperature = 1.15,
                topP = 0.95,
                maxOutputTokens = 4096
            )
            val obj = JSONObject(extractJsonObject(raw))
            val resolvedTitle = if (isNextEpisode && seriesProfile.seriesTitle.isNotBlank()) {
                seriesProfile.seriesTitle
            } else {
                obj.optString("seriesTitle").trim()
            }
            if (resolvedTitle.isBlank()) {
                throw IllegalStateException("Gemini tidak mengembalikan judul serial. Silakan tekan Revisi lagi.")
            }
            val parsedCastArr = obj.optJSONArray("castMembers")
            val parsedCast = if (parsedCastArr != null) {
                buildList {
                    for (i in 0 until parsedCastArr.length()) {
                        val entry = parsedCastArr.optString(i).trim()
                        if (entry.isNotBlank()) add(entry)
                    }
                }.take(5)
            } else {
                emptyList()
            }
            val finalCast = if (isNextEpisode && seriesProfile.castMembers.isNotEmpty()) {
                seriesProfile.castMembers
            } else {
                parsedCast
            }
            if (finalCast.isEmpty()) {
                throw IllegalStateException("Gemini tidak mengembalikan daftar tokoh cerita. Silakan tekan Revisi lagi.")
            }
            val finalLocation = if (isNextEpisode && seriesProfile.mainLocation.isNotBlank()) {
                seriesProfile.mainLocation
            } else {
                obj.optString("mainLocation").trim()
            }
            if (finalLocation.isBlank()) {
                throw IllegalStateException("Gemini tidak mengembalikan lokasi latar cerita. Silakan tekan Revisi lagi.")
            }
            val resolvedSynopsis = obj.optString("synopsis").trim()
            if (resolvedSynopsis.isBlank()) {
                throw IllegalStateException("Gemini tidak mengembalikan sinopsis cerita. Silakan tekan Revisi lagi.")
            }
            val resolvedBible = if (isNextEpisode && seriesProfile.characterBible.isNotBlank()) {
                seriesProfile.characterBible
            } else {
                obj.optString("characterBible").trim().ifBlank {
                    "Cast: ${finalCast.joinToString("; ")}. Location: $finalLocation"
                }
            }
            DramaSeriesProfile(
                seriesTitle = resolvedTitle,
                episodeNumber = targetEpisode,
                synopsis = resolvedSynopsis,
                characterBible = resolvedBible,
                lastCliffhangerSummary = if (isNextEpisode) "" else seriesProfile.lastCliffhangerSummary,
                mainLocation = finalLocation,
                castMembers = finalCast,
                includeBackgroundExtras = seriesProfile.includeBackgroundExtras
            )
        }
    }

    suspend fun generateMasterStoryBlueprint90(
        niche: String,
        storyGenre: StoryGenre,
        audienceTarget: AudienceTarget,
        aspectRatio: AspectRatioOption,
        customIdeaInput: String = "",
        trendingTopics: List<TrendingTopic> = emptyList(),
        existingProfile: DramaSeriesProfile = DramaSeriesProfile(),
        previousCastExclusionHint: String = "",
        useDemoMode: Boolean,
        requestId: String = UUID.randomUUID().toString(),
        timestamp: Long = System.currentTimeMillis()
    ): Result<MasterStoryBlueprint> = withContext(Dispatchers.IO) {
        if (useDemoMode) {
            return@withContext Result.success(
                demoMasterStoryBlueprint(
                    niche = niche,
                    storyGenre = storyGenre,
                    audienceTarget = audienceTarget,
                    customIdeaInput = customIdeaInput,
                    existingProfile = DramaSeriesProfile(includeBackgroundExtras = existingProfile.includeBackgroundExtras),
                    previousCastExclusionHint = previousCastExclusionHint
                )
            )
        }
        if (!hasApiKey) {
            return@withContext Result.failure(
                IllegalStateException("GEMINI_API_KEY belum tersedia. Silakan lengkapi API key atau aktifkan Mode Demo.")
            )
        }

        val isEnglish = audienceTarget == AudienceTarget.GLOBAL_ENGLISH
        val trendsHint = trendingTopics.take(6).joinToString("; ") { it.title }.ifBlank { niche }
        val customSeed = customIdeaInput.trim()
        val requestSeed = "$timestamp-${requestId.take(12)}"
        val genreNamingDirective = genreCharacterNamingRule(storyGenre, isEnglish)
        val exclusionList = previousCastExclusionHint.trim()
        val exclusionDirective = if (exclusionList.isNotBlank()) {
            "STRICTLY FORBIDDEN PREVIOUS PROJECT NAMES/TITLES (NEVER reuse any of these names, characters, or titles): [$exclusionList]"
        } else {
            ""
        }

        runCatching {
            // Tahap 1 (01 Raka & 02 Nadia): Master Bible + Babak 1 (Ep 1-20) & Babak 2 (Ep 21-45)
            val part1Prompt = if (isEnglish) {
                """
                    [REQUEST_ID: $requestId | SEED: $requestSeed]
                    You are 01 Raka (Concept Architect) & 02 Nadia (Viral Trend Strategist) designing a BRAND-NEW 90-MINUTE VERTICAL DRAMA SERIES (90 Episodes x 1 Minute each).
                    Genre: ${storyGenre.label} | Aspect Ratio: ${aspectRatio.label} | Trending Inspiration: "$trendsHint".
                    ${if (customSeed.isNotBlank()) "USER CORE PREMISE / IDEA: \"$customSeed\"" else ""}
                    $genreNamingDirective
                    Generate completely fresh, realistic, and varied character names, ages, outfits, and settings tailored strictly to this specific story premise. NEVER reuse generic placeholder names or character names from previous projects.
                    $exclusionDirective

                    TASK (PART 1 OF 2):
                    1. Create a 100% NEW locked series identity for THIS series only (Episodes 1..90):
                       - "seriesTitle" (punchy addictive drama title in English tailored strictly to this premise)
                       - "mainPremise" (2-3 gripping sentences summarizing the full 90-episode arc)
                       - "mainLocation" (detailed English visual description of the primary recurring set & lighting)
                       - "locations": array of 2 to 3 recurring location descriptions in English (index 0 = primary set, index 1..2 = secondary recurring sets for variety across 90 episodes)
                       - "castMembers": 3 to 5 brand-new fixed recurring characters with Name, age, exact hairstyle, and exact outfit & colors in English (locked for Episodes 1..90 of this series only)
                       - "characterBible": combined locked English character + location sheet
                    2. Create tightly connected sequential plot outlines for EPISODES 1 to 45 ONLY:
                       - Act 1 (Ep 1-20): Introduction & Initial Conflict (Ep 1 MUST introduce characters & relationship clearly before first shock)
                       - Act 2 (Ep 21-45): Escalation & Betrayal (every episode continues directly from the previous cliffhanger)
                       Each episode item MUST have:
                       - "ep": integer 1..45
                       - "title": concise 2-5 word punchy episode title in English
                       - "core": 1-2 concise plot sentences
                       - "cliff": 1 concise cliffhanger sentence leading directly into ep+1

                    Reply ONLY with valid JSON object:
                    {
                      "seriesTitle": "...",
                      "mainPremise": "...",
                      "mainLocation": "...",
                      "locations": ["Primary Set ...", "Secondary Set 2 ..."],
                      "castMembers": ["Fresh Name 1 (...)", "Fresh Name 2 (...)", "Fresh Name 3 (...)"],
                      "characterBible": "...",
                      "episodes": [
                        {"ep": 1, "title": "...", "core": "...", "cliff": "..."}
                      ]
                    }
                """.trimIndent()
            } else {
                """
                    [REQUEST_ID: $requestId | SEED: $requestSeed]
                    Kamu adalah kolaborasi 01 Raka (Konsep Cerita) & 02 Nadia (Riset Tren Viral) merancang MASTER STORY BLUEPRINT 90 MENIT BARU (90 Episode x 1 Menit) untuk Serial Drama Vertikal.
                    Genre: ${storyGenre.label} | Orientasi: ${aspectRatio.label} | Inspirasi Tren: "$trendsHint".
                    ${if (customSeed.isNotBlank()) "PREMIS / IDE UTAMA PENGGUNA: \"$customSeed\"" else ""}
                    $genreNamingDirective
                    Generate completely fresh, realistic, and varied character names, ages, outfits, and settings tailored strictly to this specific story premise. NEVER reuse generic placeholder names or character names from previous projects.
                    $exclusionDirective

                    TUGAS (BAGIAN 1 DARI 2):
                    1. Ciptakan identitas serial yang 100% BARU khusus untuk proyek serial ini (dikunci untuk Episode 1 sampai 90 judul ini saja):
                       - "seriesTitle": Judul serial Bahasa Indonesia yang baru, unik, kuat, dan sesuai premis cerita ini
                       - "mainPremise": 2-3 kalimat premis utama serial 90 episode
                       - "mainLocation": Deskripsi visual lokasi utama & pencahayaan dalam BAHASA INGGRIS sesuai latar cerita ini
                       - "locations": Array berisi 2 sampai 3 deskripsi set lokasi berulang dalam BAHASA INGGRIS (indeks 0 = lokasi utama, indeks 1..2 = lokasi pendukung serial)
                       - "castMembers": 3 sampai 5 tokoh tetap yang 100% BARU (Nama baru yang realistis & unik, usia, gaya rambut persis, model & warna pakaian tetap dalam BAHASA INGGRIS) agar konsisten Ep 1–90
                       - "characterBible": Ringkasan visual [CHARACTER BIBLE] terkunci (tokoh + lokasi)
                    2. Susun daftar alur berurutan yang saling menyambung ketat untuk EPISODE 1 s/d 45:
                       - Babak 1 (Ep 1–20): Pengenalan & Konflik Awal (Ep 1 mengenalkan hubungan tokoh & pemicu malam itu)
                       - Babak 2 (Ep 21–45): Eskalasi & Pengkhianatan (setiap episode menyambung langsung dari cliffhanger episode sebelumnya)
                       Setiap item WAJIB memuat:
                       - "ep": angka 1..45
                       - "title": judul episode singkat 2-5 kata Bahasa Indonesia yang dramatis
                       - "core": 1-2 kalimat inti cerita Bahasa Indonesia
                       - "cliff": 1 kalimat cliffhanger penutup yang langsung bersambung ke episode berikutnya

                    Balas HANYA JSON object valid:
                    {
                      "seriesTitle": "...",
                      "mainPremise": "...",
                      "mainLocation": "...",
                      "locations": ["Lokasi Utama ...", "Lokasi Pendukung 2 ..."],
                      "castMembers": ["Nama Baru 1 (...)", "Nama Baru 2 (...)", "Nama Baru 3 (...)"],
                      "characterBible": "...",
                      "episodes": [
                        {"ep": 1, "title": "...", "core": "...", "cliff": "..."}
                      ]
                    }
                """.trimIndent()
            }

            val rawPart1 = callGeminiJson(
                prompt = part1Prompt,
                useGoogleSearch = false,
                temperature = 1.05,
                topP = 0.95,
                maxOutputTokens = 8192,
                readTimeoutMs = 60000
            )
            val obj1 = JSONObject(extractJsonObject(rawPart1))
            val fallbackFresh = demoDramaBible(
                seriesProfile = DramaSeriesProfile(includeBackgroundExtras = existingProfile.includeBackgroundExtras),
                storyGenre = storyGenre,
                audienceTarget = audienceTarget,
                isNextEpisode = false,
                targetEpisode = 1,
                seedHint = "$customSeed-$requestSeed",
                previousCastExclusionHint = exclusionList
            )
            val resolvedTitle = obj1.optString("seriesTitle").trim()
                .ifBlank { fallbackFresh.seriesTitle }
            val resolvedPremise = obj1.optString("mainPremise").trim()
                .ifBlank { customSeed.ifBlank { fallbackFresh.synopsis } }
            val resolvedLoc = obj1.optString("mainLocation").trim()
                .ifBlank { fallbackFresh.mainLocation }

            val castArr = obj1.optJSONArray("castMembers")
            val parsedCast = if (castArr != null) {
                buildList {
                    for (i in 0 until castArr.length()) {
                        val c = castArr.optString(i).trim()
                        if (c.isNotBlank()) add(c)
                    }
                }.take(5)
            } else {
                emptyList()
            }
            val finalCast = parsedCast.ifEmpty { fallbackFresh.castMembers }
            val locArr = obj1.optJSONArray("locations")
            val parsedLocs = if (locArr != null) {
                buildList {
                    for (i in 0 until locArr.length()) {
                        val l = locArr.optString(i).trim()
                        if (l.isNotBlank()) add(l)
                    }
                }.take(4)
            } else {
                emptyList()
            }
            val finalLocations = resolveBlueprintLocations(
                mainLocation = resolvedLoc,
                explicitLocations = parsedLocs,
                storyGenre = storyGenre,
                isEnglish = isEnglish
            )
            val resolvedBible = obj1.optString("characterBible").trim().ifBlank {
                "Cast: ${finalCast.joinToString("; ")}. Main Location: $resolvedLoc"
            }

            val part1Episodes = parseBlueprintEpisodeArray(
                arr = obj1.optJSONArray("episodes"),
                minEp = 1,
                maxEp = 45
            )
            val ep45Ref = part1Episodes.lastOrNull()
            val ep45Context = ep45Ref?.let {
                "Ep 45 Core: ${it.coreSummary} | Ep 45 Cliffhanger: ${it.cliffhanger}"
            } ?: resolvedPremise

            // Tahap 2: Babak 3 (Ep 46-75) & Babak 4 (Ep 76-90) menyambung ketat dari Ep 45 sampai Tamat Ep 90
            val part2Prompt = if (isEnglish) {
                """
                    [REQUEST_ID: $requestId | SEED: $requestSeed-P2]
                    Continue the 90-MINUTE MASTER STORY BLUEPRINT for "$resolvedTitle".
                    MAIN PREMISE: "$resolvedPremise"
                    LOCKED CHARACTER BIBLE (DO NOT CHANGE CHARACTERS): "$resolvedBible"
                    EXACT ENDING OF EPISODE 45 TO CONTINUE FROM: "$ep45Context"

                    TASK (PART 2 OF 2 — EPISODES 46 TO 90):
                    Write tightly connected sequential plot outlines for EPISODES 46 to 90:
                    - Act 3 (Ep 46-75): Plot Twist & Retribution (shocking reversals, hidden truths exposed, power shift)
                    - Act 4 (Ep 76-90): Final Climax & Grand Finale Ending at Episode 90 (Ep 90 concludes all storylines decisively)
                    Each item MUST have:
                    - "ep": integer 46..90
                    - "title": concise 2-5 word punchy episode title in English
                    - "core": 1-2 concise plot sentences
                    - "cliff": 1 concise cliffhanger sentence (or final resolution note for Ep 90)

                    Reply ONLY with valid JSON object:
                    {
                      "episodes": [
                        {"ep": 46, "title": "...", "core": "...", "cliff": "..."}
                      ]
                    }
                """.trimIndent()
            } else {
                """
                    [REQUEST_ID: $requestId | SEED: $requestSeed-P2]
                    Lanjutkan penyusunan MASTER STORY BLUEPRINT 90 MENIT untuk serial "$resolvedTitle".
                    PREMIS UTAMA: "$resolvedPremise"
                    [CHARACTER BIBLE] TERKUNCI (DILARANG MENGUBAH NAMA/TOKOH): "$resolvedBible"
                    AKHIR EPISODE 45 YANG WAJIB DISAMBUNG LANGSUNG: "$ep45Context"

                    TUGAS (BAGIAN 2 DARI 2 — EPISODE 46 s/d 90):
                    Susun daftar alur berurutan yang saling menyambung ketat untuk EPISODE 46 s/d 90:
                    - Babak 3 (Ep 46–75): Plot Twist & Pembalasan (kebenaran terbalik, bukti besar terbuka, posisi berbalik)
                    - Babak 4 (Ep 76–90): Klimaks Akhir & Tamat di Episode 90 (konflik memuncak dan tuntas memuaskan di Ep 90)
                    Setiap item WAJIB memuat:
                    - "ep": angka 46..90
                    - "title": judul episode singkat 2-5 kata Bahasa Indonesia
                    - "core": 1-2 kalimat inti cerita Bahasa Indonesia
                    - "cliff": 1 kalimat cliffhanger yang langsung bersambung ke episode berikutnya (atau penutup tuntas untuk Ep 90)

                    Balas HANYA JSON object valid:
                    {
                      "episodes": [
                        {"ep": 46, "title": "...", "core": "...", "cliff": "..."}
                      ]
                    }
                """.trimIndent()
            }

            val rawPart2 = callGeminiJson(
                prompt = part2Prompt,
                useGoogleSearch = false,
                temperature = 1.0,
                topP = 0.95,
                maxOutputTokens = 8192,
                readTimeoutMs = 60000
            )
            val obj2 = JSONObject(extractJsonObject(rawPart2))
            val part2Episodes = parseBlueprintEpisodeArray(
                arr = obj2.optJSONArray("episodes"),
                minEp = 46,
                maxEp = 90
            )

            val combinedByNum = (part1Episodes + part2Episodes).associateBy { it.episodeNumber }
            val normalized90 = (1..90).map { epNum ->
                combinedByNum[epNum]?.let { item ->
                    item.copy(actLabel = resolveDramaActLabel(epNum))
                } ?: DramaEpisodeOutline(
                    episodeNumber = epNum,
                    actLabel = resolveDramaActLabel(epNum),
                    coreSummary = if (isEnglish) {
                        "Episode $epNum escalates the central conflict of \"$resolvedTitle\" directly from Episode ${epNum - 1}."
                    } else {
                        "Episode $epNum melanjutkan eskalasi konflik utama \"$resolvedTitle\" tepat setelah kejadian Episode ${epNum - 1}."
                    },
                    cliffhanger = if (epNum == 90) {
                        if (isEnglish) "Final emotional resolution as every secret comes to light."
                        else "Semua rahasia terbongkar tuntas dan kisah berakhir penuh keadilan."
                    } else if (isEnglish) {
                        "A shocking clue forces an immediate confrontation at the start of Episode ${epNum + 1}."
                    } else {
                        "Petunjuk mengejutkan memicu konfrontasi langsung di awal Episode ${epNum + 1}."
                    },
                    status = EpisodeProductionStatus.BELUM_DIBUAT
                )
            }

            val draftBlueprint = MasterStoryBlueprint(
                seriesTitle = resolvedTitle,
                mainPremise = resolvedPremise,
                characterBible = resolvedBible,
                mainLocation = resolvedLoc,
                locations = finalLocations,
                castMembers = finalCast,
                genreName = storyGenre.name,
                totalEpisodes = 90,
                episodes = normalized90,
                createdAtMillis = System.currentTimeMillis()
            )
            draftBlueprint.copy(
                masterVisualAssets = buildMasterVisualAssetsForBlueprint(draftBlueprint)
            )
        }
    }

    private fun parseBlueprintEpisodeArray(
        arr: JSONArray?,
        minEp: Int,
        maxEp: Int
    ): List<DramaEpisodeOutline> {
        if (arr == null) return emptyList()
        val list = mutableListOf<DramaEpisodeOutline>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val epNum = item.optInt("ep", item.optInt("episodeNumber", minEp + i))
            if (epNum !in minEp..maxEp) continue
            val epTitle = item.optString("title", item.optString("episodeTitle", "")).trim()
            val core = item.optString("core", item.optString("coreSummary", "")).trim()
            val cliff = item.optString("cliff", item.optString("cliffhanger", "")).trim()
            if (core.isBlank() && cliff.isBlank()) continue
            list.add(
                DramaEpisodeOutline(
                    episodeNumber = epNum,
                    episodeTitle = epTitle,
                    actLabel = resolveDramaActLabel(epNum),
                    coreSummary = core.ifBlank { cliff },
                    cliffhanger = cliff.ifBlank { core },
                    status = EpisodeProductionStatus.BELUM_DIBUAT
                )
            )
        }
        return list.distinctBy { it.episodeNumber }.sortedBy { it.episodeNumber }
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
        if (useDemoMode) {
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
        if (!hasApiKey) {
            return@withContext Result.failure(
                IllegalStateException("GEMINI_API_KEY belum tersedia. Silakan lengkapi API key atau aktifkan Mode Demo.")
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
                        Screen Format: ${aspectRatio.label}.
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
                        Screen Format: ${aspectRatio.label}.
                        Focus on 5 fresh, scroll-stopping angles built for high saves, shares, and comments in "$niche".
                    """.trimIndent()
                }
            }

            """
                You are the Lead Viral Content Strategist targeting GLOBAL / US English audiences.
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
                    "angleTag": "${if (isDrama) storyGenre.label else "Viral Hook"}",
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
                        Orientasi Layar: ${aspectRatio.label}.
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
                        Orientasi Layar: ${aspectRatio.label}.
                        Fokus menghasilkan 5 ide segar yang memancing rasa penasaran tinggi, save/share, dan komentar aktif di niche "$niche".
                    """.trimIndent()
                }
            }

            """
                Kamu adalah Kepala Strategi Konten AI untuk TARGET AUDIENS INDONESIA.
                Tugas: Buat tepat 5 ide video (${aspectRatio.label}, durasi $targetDurationSec detik / $effectiveScenes adegan) dalam Bahasa Indonesia natural untuk niche: "$niche".
                $modeDirective

                DATA TREN NYATA GOOGLE TRENDS INDONESIA HARI INI (hubungkan secara kreatif dengan niche "$niche"):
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
                    "angleTag": "${if (isDrama) storyGenre.label else "Hook Viral"}",
                    "trendSource": "Google Trends — 100rb+ pencarian"
                  }
                ]
            """.trimIndent()
        }

        runCatching {
            val raw = callGeminiJson(
                prompt = prompt,
                useGoogleSearch = false,
                temperature = if (isDrama) 1.15 else 1.2,
                topP = 0.95,
                maxOutputTokens = 4096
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
                            angleTag = obj.optString("angleTag", if (isDrama) storyGenre.label else "Viral"),
                            trendSource = parsedSource
                        )
                    )
                }
            }.ifEmpty {
                throw IllegalStateException("Gemini API mengembalikan daftar ide kosong. Silakan coba lagi.")
            }
        }
    }

    suspend fun generateDramaScript(
        niche: String,
        audienceTarget: AudienceTarget,
        idea: VideoIdea,
        revisionNote: String?,
        trendingTopics: List<TrendingTopic> = emptyList(),
        recentIdeaHistory: List<String> = emptyList(),
        useDemoMode: Boolean,
        hasModelPhoto: Boolean = false,
        aspectRatio: AspectRatioOption = AspectRatioOption.VERTICAL_9_16,
        storyGenre: StoryGenre = StoryGenre.DRAMA_ID,
        dramaSeriesProfile: DramaSeriesProfile = DramaSeriesProfile(),
        previousScriptSummary: String = "",
        isNextEpisode: Boolean = false,
        targetEpisodeOverride: Int? = null,
        blueprintEpisodeContext: String = "",
        requestId: String = UUID.randomUUID().toString(),
        timestamp: Long = System.currentTimeMillis(),
        temperature: Double = 1.15
    ): Result<Pair<DramaSeriesProfile, VideoScript>> = withContext(Dispatchers.IO) {
        val targetEpisode = (targetEpisodeOverride ?: if (isNextEpisode) {
            dramaSeriesProfile.episodeNumber.coerceAtLeast(1) + 1
        } else {
            dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
        }).coerceAtLeast(1)
        val isContinuation = targetEpisode >= 2
        val baseProfile = if (previousScriptSummary.isNotBlank() && !isContinuation) {
            DramaSeriesProfile(
                episodeNumber = targetEpisode,
                includeBackgroundExtras = dramaSeriesProfile.includeBackgroundExtras
            )
        } else {
            dramaSeriesProfile.copy(episodeNumber = targetEpisode)
        }

        if (useDemoMode) {
            val demoProfile = demoDramaBible(
                seriesProfile = baseProfile,
                storyGenre = storyGenre,
                audienceTarget = audienceTarget,
                isNextEpisode = isContinuation && baseProfile.characterBible.isBlank(),
                targetEpisode = targetEpisode
            ).let { generated ->
                if (isContinuation) {
                    generated.copy(
                        seriesTitle = baseProfile.seriesTitle.ifBlank { generated.seriesTitle },
                        episodeNumber = targetEpisode,
                        characterBible = baseProfile.characterBible.ifBlank { generated.characterBible },
                        mainLocation = baseProfile.mainLocation.ifBlank { generated.mainLocation },
                        castMembers = baseProfile.castMembers.ifEmpty { generated.castMembers }
                    )
                } else {
                    generated
                }
            }
            val demoEpIdea = idea.copy(
                title = "${demoProfile.seriesTitle} — Episode ${demoProfile.episodeNumber}",
                hookAngle = demoProfile.synopsis
            )
            val demoEpScript = demoScript(
                niche = niche,
                contentGoal = ContentGoal.DRAMA_SERIES,
                salesBrief = SalesProductBrief(),
                audienceTarget = audienceTarget,
                sceneCount = 6,
                sceneDurationSec = 10,
                idea = demoEpIdea,
                revisionNote = revisionNote,
                hasModelPhoto = hasModelPhoto,
                productPhotoCount = 0,
                aspectRatio = aspectRatio,
                storyGenre = storyGenre,
                dramaSeriesProfile = demoProfile
            )
            return@withContext Result.success(demoProfile to demoEpScript)
        }
        if (!hasApiKey) {
            return@withContext Result.failure(
                IllegalStateException("GEMINI_API_KEY belum tersedia. Silakan lengkapi API key atau aktifkan Mode Demo.")
            )
        }

        val isEnglish = audienceTarget == AudienceTarget.GLOBAL_ENGLISH
        val requestSeed = "$timestamp-${requestId.take(12)}"
        val genreNamingDirective = genreCharacterNamingRule(storyGenre, isEnglish)
        val antiRepeatDirective = if (previousScriptSummary.isNotBlank() && !isContinuation) {
            if (isEnglish) {
                "STRICTLY FORBIDDEN to reuse any character names, locations, or conflict from the previous script: [$previousScriptSummary]. Create a 100% BRAND-NEW cast, setting, and story."
            } else {
                "DILARANG KERAS memakai ulang nama tokoh, lokasi, atau konflik dari naskah sebelumnya: [$previousScriptSummary]. Wajib ciptakan tokoh, lokasi, dan cerita yang 100% BARU."
            }
        } else {
            ""
        }
        val noteSection = if (revisionNote.isNullOrBlank()) {
            ""
        } else {
            if (isEnglish) "Mandatory revision note: $revisionNote" else "Catatan revisi wajib: $revisionNote"
        }
        val modelDirective = if (hasModelPhoto) {
            "For Scene 1, Scene 2, and Scene 6, include exact face & identity reference to the attached Model photo."
        } else if (storyGenre.isAnimated3D) {
            "Use consistent 3D CGI animated characters across all 6 scenes."
        } else {
            "Use consistent photorealistic human characters across all 6 scenes."
        }
        val shouldLockExistingIdentity = isContinuation || blueprintEpisodeContext.isNotBlank()
        val lockedTitle = if (shouldLockExistingIdentity && baseProfile.seriesTitle.isNotBlank()) baseProfile.seriesTitle.trim() else ""
        val lockedLocation = if (shouldLockExistingIdentity && baseProfile.mainLocation.isNotBlank()) baseProfile.mainLocation.trim() else ""
        val lockedCast = if (shouldLockExistingIdentity && baseProfile.castMembers.isNotEmpty()) baseProfile.castMembers else emptyList()
        val lockedBible = if (shouldLockExistingIdentity) {
            baseProfile.characterBible.trim().ifBlank {
                buildString {
                    if (lockedCast.isNotEmpty()) append("Cast: ${lockedCast.joinToString("; ")}. ")
                    if (lockedLocation.isNotBlank()) append("Location: $lockedLocation")
                }.trim()
            }
        } else {
            ""
        }
        val prevCliff = if (isContinuation) baseProfile.lastCliffhangerSummary.ifBlank { baseProfile.synopsis }.trim() else ""

        val episodeTitle = if (shouldLockExistingIdentity && baseProfile.seriesTitle.isNotBlank()) {
            baseProfile.seriesTitle
        } else {
            idea.title.ifBlank { baseProfile.seriesTitle.ifBlank { "Drama Series Episode $targetEpisode" } }
        }
        val storyPremise = idea.hookAngle.ifBlank { baseProfile.synopsis }
        val continuationHardRule = if (isContinuation) buildEpisodeContinuationDirective(targetEpisode) else ""
        val freshEp1NamingDirective = if (!isContinuation && lockedBible.isBlank()) {
            "Generate completely fresh, realistic, and varied character names, ages, outfits, and settings tailored strictly to this specific story premise. NEVER reuse generic placeholder names or character names from previous projects."
        } else {
            ""
        }

        val prompt = if (isEnglish) {
            val scene1RuleEn = if (isContinuation) {
                "- MANDATORY EPISODE CONTINUATION RULE: $continuationHardRule ZERO narrator introduction or Episode 1 backstory in Scene 1."
            } else {
                "- MANDATORY Film Intro Narrator in Episode 1 Scene 1 (0-10s): Seconds 0-5 MUST start with a Narrator Film Intro Voice-Over (1-2 sharp emotional sentences in warm conversational Indonesian introducing the lead character names and the core conflict) over a MEDIUM-WIDE Establishing Shot of the leads in the main location (strictly NO raw angry shouting at second 0). Then at seconds 5-10 transition straight into the first conflict dialogue and stunned visual reaction."
            }
            val scene1FormatEn = if (isContinuation) {
                "9:16 vertical cinematic drama, photorealistic 4K. [CAMERA SHOT: MEDIUM-WIDE SHOT] Exactly [COUNT] people in [LOCATION], no background extras, no duplicate reflections: [EXACT LOCKED CLOTHING & HAIR FROM CHARACTER BIBLE]. Seconds 0-5 (Immediate Direct Continuation of Episode ${targetEpisode - 1} — NO narrator intro, NO character re-introduction or Episode 1 backstory): Start immediately at the exact physical action and emotional cliffhanger where Episode ${targetEpisode - 1} ended, keeping identical character names, outfits, hairstyles, and setting while [SPEAKER NAME] reacts immediately and speaks briefly: \"[BRIEF LINE]\". Seconds 5-10 (Immediate Consequence): Visual escalation of the confrontation in the exact same room with stunned reactions. Smooth handheld drama camera, consistent lighting, 10-second continuous take. $DRAMA_CONSISTENCY_LOCK."
            } else {
                "9:16 vertical cinematic drama, photorealistic 4K. [CAMERA SHOT: MEDIUM-WIDE SHOT] Exactly [COUNT] people in [LOCATION], no background extras, no duplicate reflections: [FULL DESCRIPTION OF CLOTHING & HAIR OF ALL CHARACTERS]. Seconds 0-5 (Establishing Shot & Film Intro Narrator — strictly NO raw angry shouting at second 0): Warm moody establishing shot of lead characters in the main location with $GOOGLE_FLOW_NARRATOR_VOCAL_DIRECTIVE as an Indonesian drama narrator delivers 1-2 sharp emotional sentences introducing the lead character names and core conflict (with commas and '...' dramatic pauses): \"[1-2 KALIMAT TAJAM BEREMOSI NARATOR INTRO TOKOH & KONFLIK]\". Seconds 5-10 (First Conflict Dialogue & Evidence Reveal): [SPEAKER NAME] opens/reveals the proof prop with stunned expression and speaks the first conflict line: \"[FIRST CONFLICT DIALOGUE]\". Smooth handheld drama camera, consistent lighting, 10-second continuous take. $DRAMA_CONSISTENCY_LOCK."
            }
            """
                [REQUEST_ID: $requestId | SEED: $requestSeed]
                STORY CONTEXT FROM FOLDER 01 & 02:
                - Series Title: "$episodeTitle" (Episode $targetEpisode)
                - Premise / Conflict: "$storyPremise"
                - Genre: "${storyGenre.label}"
                ${if (niche.isNotBlank()) "- Niche / Theme: \"$niche\"" else ""}
                ${if (lockedTitle.isNotBlank()) "- Locked Series Title: \"$lockedTitle\"" else ""}
                ${if (lockedLocation.isNotBlank()) "- Locked Main Location: \"$lockedLocation\"" else ""}
                ${if (lockedCast.isNotEmpty()) "- Locked Cast: ${lockedCast.joinToString("; ")}" else ""}
                ${if (lockedBible.isNotBlank()) "- LOCKED [CHARACTER BIBLE] (DO NOT CHANGE NAMES, FACES, OUTFITS, OR HAIRSTYLES):\n$lockedBible" else ""}
                ${if (prevCliff.isNotBlank()) "- PREVIOUS EPISODE ${targetEpisode - 1} CLIFFHANGER SUMMARY (MUST CONTINUE DIRECTLY FROM THIS): \"$prevCliff\"" else ""}
                ${if (blueprintEpisodeContext.isNotBlank()) "- EPISODE $targetEpisode PLOT POINT FROM 90-MINUTE MASTER BLUEPRINT (MUST FOLLOW FAITHFULLY):\n$blueprintEpisodeContext" else ""}
                ${if (continuationHardRule.isNotBlank()) "- CRITICAL CONTINUATION DIRECTIVE: $continuationHardRule" else ""}
                $genreNamingDirective
                $freshEp1NamingDirective
                $antiRepeatDirective
                $noteSection
                $modelDirective

                Act as a Professional Vertical Drama Director & Screenwriter (DramaBox standard, 9:16 aspect ratio, total duration 60 seconds = 6 Scenes x 10 seconds).

                Create a 6-scene highly emotional, logical vertical drama script ready for direct execution by AI video generators (Meta AI & Google Flow) strictly adhering to ALL technical rules:

                1. AI VIDEO ANTI-ERROR RULES (MANDATORY):
                - 1 Scene = 1 Single Speaker: In each 10-second scene, EXACTLY ONE CHARACTER SPEAKS. Other characters stay completely silent with closed mouth and react emotionally. No back-and-forth dialogue in the same clip.
                - Character Count Lock (Anti-Cloning): Start every scene prompt with the exact number of people in the room (e.g., "Exactly 3 people in the room, no background extras, no duplicate reflections:").
                - Complete Costume & Hair Lock: Identically repeat outfit colors, sleeve cuts, and hairstyles for all characters across Scene 1 to Scene 6.
                $scene1RuleEn
                - Action Bridge & Prop Synchronization (Scene 5-6): If an evidence prop is present (ultrasound photo, will, ring, contract), physically describe retrieving it first (reaching into bag/desk) and it MUST 100% match the climax dialogue in Scene 6.
                - MANDATORY DRAMABOX SHOT-REVERSE-SHOT CAMERA ROTATION (DO NOT USE MONOTONOUS WIDE SHOTS):
                  * [ADEGAN 1] (00-10s Golden Hook & Establishing): MEDIUM-WIDE SHOT establishing lead cast & locked location straight inside the trigger (no walking through doors).
                  * [ADEGAN 2] (10-20s Speaker A): CLOSE-UP PORTRAIT focused sharply on Speaker A's face & emotion with consistent bokeh background.
                  * [ADEGAN 3] (20-30s Reverse-Shot Speaker B): CLOSE-UP REACTION & DIALOGUE with opposite eyeline as Speaker B replies.
                  * [ADEGAN 4] (30-40s Escalation & Extras): OVER-THE-SHOULDER / TWO-SHOT showing heated confrontation + supporting cast/extras in the same room.
                  * [ADEGAN 5] (40-50s Twist / Evidence): TIGHT CLOSE-UP / INSERT SHOT on the retrieved physical evidence prop, stunned reaction, or 3rd character entrance.
                  * [ADEGAN 6] (50-60s Cliffhanger): DRAMATIC SLOW PUSH-IN tightening onto lead character's face at climax cut off cleanly at 60s.
                - Strict Audio & Outfit Prohibition (ALL 6 SCENES): Every single scene from [ADEGAN 1] to [ADEGAN 6] MUST end with this exact sentence: "$DRAMA_CONSISTENCY_LOCK."
                - Gaze Direction: The speaker looks directly at the character named.

                2. STANDARD OUTPUT FORMAT (DO NOT CHANGE HEADERS):
                Write the exact output using the following marker structure:

                [CHARACTER BIBLE]
                ${if (isContinuation && lockedBible.isNotBlank()) "$lockedBible (KEEP IDENTICAL — DO NOT CHANGE)" else "- Character 1: (Name, age, exact hairstyle, full outfit and colors from top to bottom)\n- Character 2: (Name, age, exact hairstyle, full outfit and colors from top to bottom)\n- Character 3: (Name, age, exact hairstyle, full outfit and colors from top to bottom)\n- Main Location: (Consistent room description and lighting for all scenes)"}

                [ADEGAN 1]
                $scene1FormatEn

                [ADEGAN 2]
                (Write full complete paragraph for Scene 2 using CLOSE-UP PORTRAIT focusing sharply on Speaker A's face & emotion, ending with: "$DRAMA_CONSISTENCY_LOCK.")

                [ADEGAN 3]
                (Write full complete paragraph for Scene 3 using CLOSE-UP REACTION & DIALOGUE REVERSE-SHOT on Speaker B with opposite eyeline, ending with: "$DRAMA_CONSISTENCY_LOCK.")

                [ADEGAN 4]
                (Write full complete paragraph for Scene 4 using OVER-THE-SHOULDER TWO-SHOT with escalation & room reactions, ending with: "$DRAMA_CONSISTENCY_LOCK.")

                [ADEGAN 5]
                (Write full complete paragraph for Scene 5 using TIGHT CLOSE-UP / INSERT SHOT with physical action of retrieving proof prop before speaking, ending with: "$DRAMA_CONSISTENCY_LOCK.")

                [ADEGAN 6]
                (Write full complete paragraph for Scene 6 using DRAMATIC SLOW PUSH-IN onto lead character's face as climax cliffhanger discussing that proof prop, ending with: "$DRAMA_CONSISTENCY_LOCK.")
            """.trimIndent()
        } else {
            val scene1RuleId = if (isContinuation) {
                "- ATURAN KERAS LANJUTAN EPISODE $targetEpisode: $continuationHardRule DILARANG KERAS mengulang narasi pengenalan film atau perkenalan tokoh dari Episode 1 di Adegan 1."
            } else {
                "- WAJIB Narator Intro Pengenalan Film Khusus Episode 1 (Detik 0–10): Detik 0–5 Adegan 1 WAJIB diawali Suara Narator Intro Pengenalan Film (1–2 kalimat tajam beremosi berbahasa tutur Indonesia yang hangat & dramatis, memperkenalkan siapa tokoh utamanya dan apa konflik utamanya, dengan tanda koma ',' dan jeda '...') berbarengan dengan Establishing Shot (MEDIUM-WIDE SHOT) tokoh utama di lokasi inti (DILARANG langsung teriak marah tanpa konteks di detik 0!). Lalu di detik 00:05–00:10 langsung masuk ke aksi membuka bukti & dialog konflik pertama."
            }
            val scene1FormatId = if (isContinuation) {
                "9:16 vertical cinematic drama, photorealistic 4K. [CAMERA SHOT: MEDIUM-WIDE SHOT] Exactly [JUMLAH] people in [LOKASI], no background extras, no duplicate reflections: [DESKRIPSI PAKAIAN & RAMBUT IDENTIK DARI CHARACTER BIBLE TERKUNCI]. Seconds 0-5 (Direct Continuation of Episode ${targetEpisode - 1} — ZERO narrator intro, NO character re-introduction or Episode 1 backstory): Start immediately from the exact physical action and emotional cliffhanger where Episode ${targetEpisode - 1} ended, keeping identical character names, outfits, hairstyles, and setting while [NAMA PEMBICARA] speaks immediately in Indonesian: \"[DIALOG SINGKAT LANJUTAN INDONESIA]\". Seconds 5-10 (Immediate Escalation): [AKSI VISUAL LANJUTAN LANGSUNG] with all characters reacting in the exact same room. Smooth handheld drama camera, consistent lighting, 10-second continuous take. $DRAMA_CONSISTENCY_LOCK."
            } else {
                "9:16 vertical cinematic drama, photorealistic 4K. [CAMERA SHOT: MEDIUM-WIDE SHOT] Exactly [JUMLAH] people in [LOKASI], no background extras, no duplicate reflections: [DESKRIPSI LENGKAP PAKAIAN & RAMBUT SEMUA KARAKTER]. Seconds 0-5 (Establishing Shot & Film Intro Narrator — strictly NO angry shouting at second 0): Warm moody establishing shot showing the lead characters in the main location with $GOOGLE_FLOW_NARRATOR_VOCAL_DIRECTIVE as an Indonesian narrator delivers 1-2 sharp emotional sentences introducing the lead characters and core conflict (with commas ',' and '...' dramatic pauses): \"[1-2 KALIMAT TAJAM BEREMOSI NARATOR INTRO TOKOH & KONFLIK]\". Seconds 5-10 (First Conflict Dialogue & Evidence Reveal): [AKSI VISUAL MEMBUKA/MELIHAT BUKTI] while [NAMA PEMBICARA] reacts with shock and speaks the first conflict dialogue in Indonesian: \"[DIALOG KONFLIK PERTAMA INDONESIA]\". [KARAKTER LAIN] remains completely silent with mouth tightly closed, reacting emotionally. Smooth handheld drama camera, consistent lighting, 10-second continuous take. $DRAMA_CONSISTENCY_LOCK."
            }
            """
                [REQUEST_ID: $requestId | SEED: $requestSeed]
                TOPIK & KONSEP CERITA DARI FOLDER 01 & 02:
                - Judul Seri: "$episodeTitle" (Episode $targetEpisode)
                - Premis / Ide Cerita: "$storyPremise"
                - Genre: "${storyGenre.label}"
                ${if (niche.isNotBlank()) "- Niche / Tema: \"$niche\"" else ""}
                ${if (lockedTitle.isNotBlank()) "- Judul Serial Tetap: \"$lockedTitle\"" else ""}
                ${if (lockedLocation.isNotBlank()) "- Lokasi Utama Tetap: \"$lockedLocation\"" else ""}
                ${if (lockedCast.isNotEmpty()) "- Pemeran Tetap: ${lockedCast.joinToString("; ")}" else ""}
                ${if (lockedBible.isNotBlank()) "- [CHARACTER BIBLE] TERKUNCI (DILARANG MENGACAK NAMA, WAJAH, BAJU, ATAU RAMBUT):\n$lockedBible" else ""}
                ${if (prevCliff.isNotBlank()) "- RINGKASAN CLIFFHANGER EPISODE ${targetEpisode - 1} (WAJIB DISAMBUNG LANGSUNG): \"$prevCliff\"" else ""}
                ${if (blueprintEpisodeContext.isNotBlank()) "- POIN ALUR EPISODE $targetEpisode DARI MASTER BLUEPRINT 90 MENIT (WAJIB DIIKUTI):\n$blueprintEpisodeContext" else ""}
                ${if (continuationHardRule.isNotBlank()) "- ATURAN WAJIB EPISODE LANJUTAN: $continuationHardRule" else ""}
                $genreNamingDirective
                $freshEp1NamingDirective
                $antiRepeatDirective
                $noteSection
                $modelDirective

                Bertindaklah sebagai Sutradara & Penulis Skenario Drama Vertikal Profesional (standar DramaBox, rasio 9:16, durasi total 60 detik = 6 Adegan x 10 detik).

                Buatkan naskah drama 6 adegan yang sangat emosional, logis, dan siap langsung dieksekusi oleh generator video AI (Meta AI & Google Flow) dengan mematuhi SEMUA aturan teknis berikut secara ketat:

                1. ATURAN ANTI-EROR VIDEO AI (WAJIB):
                - 1 Adegan = 1 Pembicara Tunggal: Dalam satu adegan 10 detik, HANYA BOLEH ADA 1 KARAKTER YANG BERBICARA. Karakter lain wajib diam dengan mulut tertutup rapat dan hanya bereaksi lewat ekspresi wajah. Dilarang membuat dialog sahut-sahutan dua orang dalam satu klip.
                - Kunci Jumlah Karakter (Anti-Kloning): Awali setiap prompt dengan jumlah pasti orang di ruangan (misal: "Exactly 3 people in the room, no background extras, no duplicate reflections:").
                - Kunci Kostum & Gaya Rambut Lengkap: Tuliskan ulang warna baju, potongan lengan, serta model rambut seluruh karakter secara IDENTIK di setiap adegan dari Adegan 1 sampai Adegan 6 agar tidak berubah di tengah cerita.
                $scene1RuleId
                - Jembatan Aksi & Sinkronisasi Properti (Adegan 5–6): Jika ada benda bukti (foto USG, surat wasiat, cincin, kontrak), wajib tuliskan gerakan fisik mengambil benda tersebut terlebih dahulu (misal merogoh tas/saku) dan benda tersebut HARUS 100% sesuai dengan isi dialog klimaks di Adegan 6.
                - ROTASI KAMERA WAJIB ALA DRAMABOX (SHOT-REVERSE-SHOT — DILARANG MONOTON WIDE SHOT TERUS):
                  * [ADEGAN 1] (00–10s Golden Hook & Establishing): MEDIUM-WIDE SHOT memperlihatkan tokoh utama & lokasi terkunci langsung masuk ke puncak konflik (tanpa basa-basi jalan masuk pintu).
                  * [ADEGAN 2] (10–20s Shot Tokoh A): CLOSE-UP PORTRAIT fokus tajam pada wajah & emosi tokoh A yang berdialog dengan latar belakang bokeh konsisten.
                  * [ADEGAN 3] (20–30s Reverse-Shot Tokoh B): CLOSE-UP REACTION & DIALOGUE menyorot wajah lawan bicara membalas dengan arah pandang (eyeline) berlawanan.
                  * [ADEGAN 4] (30–40s Eskalasi & Figuran): OVER-THE-SHOULDER / TWO-SHOT menampakkan ketegangan antar tokoh beserta reaksi figuran/tokoh lain di ruangan yang sama.
                  * [ADEGAN 5] (40–50s Plot Twist / Bukti): TIGHT CLOSE-UP / INSERT SHOT menyorot benda bukti yang diambil (surat, foto, HP, cincin), ekspresi syok, atau kedatangan tokoh ke-3.
                  * [ADEGAN 6] (50–60s Cliffhanger Gantung): DRAMATIC SLOW PUSH-IN mendekat perlahan ke wajah tokoh utama saat klimaks terputus tajam di detik ke-60.
                - Larangan Keras Audio Inggris & Perubahan Baju (SEMUA ADEGAN 1–6): Setiap prompt dari [ADEGAN 1] sampai [ADEGAN 6] WAJIB ditutup dengan kalimat persis berikut: "$DRAMA_CONSISTENCY_LOCK."
                - Arah Pandangan: Pembicara wajib menatap langsung ke karakter yang dipanggil namanya.

2. FORMAT OUTPUT BAKU (JANGAN UBAH HEADER-NYA):
Tulis output persis menggunakan struktur penanda berikut:

[CHARACTER BIBLE]
${if (isContinuation && lockedBible.isNotBlank()) "$lockedBible (WAJIB SAMA PERSIS — JANGAN DIUBAH)" else "- Karakter 1: (Nama, usia, gaya rambut persis, warna & model baju lengkap dari atas ke bawah)\n- Karakter 2: (Nama, usia, gaya rambut persis, warna & model baju lengkap dari atas ke bawah)\n- Karakter 3: (Nama, usia, gaya rambut persis, warna & model baju lengkap dari atas ke bawah)\n- Lokasi Utama: (Deskripsi ruangan & pencahayaan yang konsisten untuk semua adegan)"}

[ADEGAN 1]
$scene1FormatId

[ADEGAN 2]
(Tulis seluruh paragraf lengkap Adegan 2 dengan sudut kamera CLOSE-UP PORTRAIT fokus tajam ke wajah & emosi Tokoh A, diakhiri: "$DRAMA_CONSISTENCY_LOCK.")

[ADEGAN 3]
(Tulis seluruh paragraf lengkap Adegan 3 dengan sudut kamera CLOSE-UP REACTION & DIALOGUE REVERSE-SHOT pada Tokoh B dengan eyeline berlawanan, diakhiri: "$DRAMA_CONSISTENCY_LOCK.")

[ADEGAN 4]
(Tulis seluruh paragraf lengkap Adegan 4 dengan sudut kamera OVER-THE-SHOULDER / TWO-SHOT eskalasi konflik bersama tokoh lain di ruangan, diakhiri: "$DRAMA_CONSISTENCY_LOCK.")

[ADEGAN 5]
(Tulis seluruh paragraf lengkap Adegan 5 dengan sudut kamera TIGHT CLOSE-UP / INSERT SHOT saat mengambil properti bukti secara fisik sebelum bicara, diakhiri: "$DRAMA_CONSISTENCY_LOCK.")

[ADEGAN 6]
(Tulis seluruh paragraf lengkap Adegan 6 dengan sudut kamera DRAMATIC SLOW PUSH-IN ke wajah tokoh utama sebagai cliffhanger klimaks yang membahas properti bukti tersebut, diakhiri: "$DRAMA_CONSISTENCY_LOCK.")
            """.trimIndent()
        }

        runCatching {
            val raw = callGeminiJson(
                prompt = prompt,
                useGoogleSearch = false,
                temperature = if (previousScriptSummary.isBlank()) 1.15 else temperature,
                topP = 0.95,
                maxOutputTokens = 8192,
                forceJsonMime = false
            )

            val parsedFromDramaBox = parseDramaBoxScript(
                rawText = raw,
                targetEpisode = targetEpisode,
                baseProfile = baseProfile,
                aspectRatio = aspectRatio,
                storyGenre = storyGenre,
                audienceTarget = audienceTarget,
                hasModelPhoto = hasModelPhoto,
                fallbackTitle = episodeTitle
            )

            if (parsedFromDramaBox != null) {
                return@runCatching parsedFromDramaBox
            }

            // Fallback: If model returned JSON instead of markers
            val obj = JSONObject(extractJsonObject(raw))
            val resolvedTitle = lockedTitle.ifBlank { obj.optString("seriesTitle").trim() }.ifBlank { episodeTitle }
            if (resolvedTitle.isBlank()) {
                throw IllegalStateException("Gemini tidak mengembalikan judul serial. Silakan coba lagi.")
            }
            val parsedCastArr = obj.optJSONArray("castMembers")
            val parsedCast = if (parsedCastArr != null) {
                buildList {
                    for (i in 0 until parsedCastArr.length()) {
                        val entry = parsedCastArr.optString(i).trim()
                        if (entry.isNotBlank()) add(entry)
                    }
                }.take(5)
            } else {
                emptyList()
            }
            val finalCast = lockedCast.ifEmpty { parsedCast }
            val finalLocation = lockedLocation.ifBlank {
                obj.optString("mainLocation").trim().ifBlank {
                    obj.optString("masterVisualAnchor").trim()
                }
            }
            val resolvedSynopsis = obj.optString("synopsis").trim().ifBlank { obj.optString("hook").trim() }
            val resolvedBible = lockedBible.ifBlank {
                obj.optString("characterBible").trim()
                    .ifBlank { obj.optString("masterVisualAnchor").trim() }
                    .ifBlank { "Cast: ${finalCast.joinToString("; ")}. Location: $finalLocation" }
            }

            val finalProfile = DramaSeriesProfile(
                seriesTitle = resolvedTitle,
                episodeNumber = targetEpisode,
                synopsis = resolvedSynopsis,
                characterBible = resolvedBible,
                lastCliffhangerSummary = "",
                mainLocation = finalLocation,
                castMembers = finalCast,
                includeBackgroundExtras = baseProfile.includeBackgroundExtras
            )

            val arr = obj.optJSONArray("scenes")
                ?: throw IllegalStateException("Respons Gemini tidak memuat daftar 6 adegan drama.")
            if (arr.length() == 0) {
                throw IllegalStateException("Daftar adegan drama dari Gemini kosong.")
            }

            val parsedScenes = buildList {
                for (i in 0 until minOf(arr.length(), 6)) {
                    val sObj = arr.getJSONObject(i)
                    val idx = i + 1
                    val castArr = sObj.optJSONArray("castInScene")
                    val castList = if (castArr != null) {
                        buildList {
                            for (c in 0 until castArr.length()) {
                                val cName = castArr.optString(c).trim()
                                if (cName.isNotBlank()) add(cName)
                            }
                        }
                    } else {
                        finalCast.take(3)
                    }
                    val extrasText = if (finalProfile.includeBackgroundExtras) {
                        sObj.optString("backgroundExtras").trim()
                    } else {
                        ""
                    }
                    val dialogText = sObj.optString("dialogAktor").trim()
                        .ifBlank { sObj.optString("voiceOverLine").trim() }
                    if (dialogText.isBlank()) {
                        throw IllegalStateException("Dialog adegan $idx dari Gemini kosong. Silakan coba lagi.")
                    }
                    val rawNarasiText = sObj.optString("narasiVo").trim()
                    val narasiText = if (idx == 1 && targetEpisode >= 2) {
                        ""
                    } else if (idx == 1 && targetEpisode <= 1 && rawNarasiText.isBlank()) {
                        val c1 = castList.firstOrNull()?.substringBefore("(")?.trim().orEmpty().ifBlank { "Raka" }
                        val c2 = castList.getOrNull(1)?.substringBefore("(")?.trim().orEmpty().ifBlank { "Laras" }
                        "$c1 dan $c2 bertahun-tahun menjaga rahasia keluarga ini... namun malam ini, satu bukti membongkar pengkhianatan mereka."
                    } else {
                        rawNarasiText
                    }
                    val hasVo = narasiText.isNotBlank()
                    val vp = sObj.optString("visualPrompt").trim()
                    val finalVp = buildDramaCinematicVisualPrompt(
                        rawActionPrompt = vp.ifBlank { "Dramatic confrontation in scene $idx" },
                        dramaProfile = finalProfile,
                        castInScene = castList,
                        backgroundExtras = extrasText,
                        dialogAktor = dialogText,
                        sceneIndex = idx,
                        audienceTarget = audienceTarget,
                        aspectRatio = aspectRatio,
                        storyGenre = storyGenre,
                        voEnabled = hasVo
                    )
                    val combinedDisplayVo = if (hasVo) narasiText else dialogText
                    add(
                        ScenePrompt(
                            sceneIndex = idx,
                            timeWindow = sObj.optString("timeWindow").ifBlank { defaultTimeWindow(idx, 10) },
                            roleLabel = sObj.optString("roleLabel").ifBlank { "Adegan $idx" },
                            voiceOverLine = combinedDisplayVo,
                            visualPrompt = finalVp,
                            durationSec = 10,
                            referenceType = resolveSceneReferenceType(idx, ContentGoal.DRAMA_SERIES, hasModelPhoto, 0),
                            dialogAktor = dialogText,
                            narasiVo = narasiText,
                            voEnabled = hasVo,
                            castInScene = castList,
                            backgroundExtras = extrasText,
                            cameraShotLabel = DramaCameraShot.resolveForScene(idx).badgeLabel
                        )
                    )
                }
            }

            val hookText = obj.optString("hook").ifBlank {
                parsedScenes.firstOrNull()?.let { it.dialogAktor.ifBlank { it.narasiVo } }.orEmpty()
            }
            val bodyText = obj.optString("body").ifBlank {
                parsedScenes.drop(1).dropLast(1).joinToString(" ") { it.dialogAktor.ifBlank { it.narasiVo } }
            }
            val ctaText = obj.optString("cta").ifBlank {
                parsedScenes.lastOrNull()?.let { it.dialogAktor.ifBlank { it.narasiVo } }.orEmpty()
            }
            val cliffhangerText = obj.optString("cliffhangerSummary").trim().ifBlank { ctaText }
            val resolvedEpTitle = obj.optString("episodeTitle").trim()
                .ifBlank { idea.title.substringAfter(":", "").trim() }

            val script = VideoScript(
                hook = hookText,
                body = bodyText,
                cta = ctaText,
                selfCritiqueNote = obj.optString("selfCritiqueNote").ifBlank {
                    "Naskah Drama Series (${parsedScenes.size} adegan × 10s = 60s) siap dicek."
                },
                estimatedSeconds = 60,
                scenes = parsedScenes,
                masterVisualAnchor = resolvedBible,
                cliffhangerSummary = cliffhangerText,
                seriesTitle = resolvedTitle,
                episodeTitle = resolvedEpTitle
            )
            finalProfile.copy(lastCliffhangerSummary = cliffhangerText) to script
        }
    }

    private fun parseDramaBoxScript(
        rawText: String,
        targetEpisode: Int,
        baseProfile: DramaSeriesProfile,
        aspectRatio: AspectRatioOption,
        storyGenre: StoryGenre,
        audienceTarget: AudienceTarget,
        hasModelPhoto: Boolean,
        fallbackTitle: String
    ): Pair<DramaSeriesProfile, VideoScript>? {
        if (!rawText.contains("[ADEGAN", ignoreCase = true) &&
            !rawText.contains("[SCENE", ignoreCase = true) &&
            !rawText.contains("[CHARACTER BIBLE]", ignoreCase = true)
        ) {
            return null
        }

        val bibleStartIdx = rawText.indexOf("[CHARACTER BIBLE]", ignoreCase = true)
        val firstSceneIdx = listOf(
            rawText.indexOf("[ADEGAN 1]", ignoreCase = true),
            rawText.indexOf("[SCENE 1]", ignoreCase = true),
            rawText.indexOf("[ADEGAN", ignoreCase = true)
        ).filter { it >= 0 }.minOrNull() ?: -1

        val isContinuation = targetEpisode >= 2
        val characterBibleRaw = if (isContinuation && baseProfile.characterBible.isNotBlank()) {
            baseProfile.characterBible.trim()
        } else if (bibleStartIdx >= 0 && firstSceneIdx > bibleStartIdx) {
            rawText.substring(bibleStartIdx + "[CHARACTER BIBLE]".length, firstSceneIdx).trim()
        } else if (bibleStartIdx >= 0) {
            rawText.substring(bibleStartIdx + "[CHARACTER BIBLE]".length).trim()
        } else {
            baseProfile.characterBible
        }

        val titleMatch = Regex("""(?i)(?:Series Title|Judul Serial|Judul Drama|Title)\s*[:=]\s*([^\n\r]+)""").find(rawText)
        val resolvedTitle = baseProfile.seriesTitle.ifBlank {
            titleMatch?.groupValues?.get(1)?.trim()?.removeSurrounding("\"")?.ifBlank { null }
        } ?: fallbackTitle

        val locMatch = Regex("""(?i)(?:Main Location|Lokasi Utama|Lokasi Tetap|Location)\s*[:=]\s*([^\n\r]+)""").find(rawText)
        val resolvedLocation = baseProfile.mainLocation.ifBlank {
            locMatch?.groupValues?.get(1)?.trim()?.ifBlank { null }
        } ?: "Ruang Tamu Mewah"

        val castMatch = Regex("""(?m)^\s*(?:[-*•]|\d+\.)\s*([A-Za-z0-9_ -]+?)\s*[:=]\s*(.+)$""").findAll(characterBibleRaw)
        val parsedCast = castMatch.mapNotNull { m ->
            val left = m.groupValues[1].trim()
            val right = m.groupValues[2].trim()
            when {
                left.startsWith("Format", ignoreCase = true) ||
                    left.startsWith("Lokasi", ignoreCase = true) ||
                    left.startsWith("Main", ignoreCase = true) ||
                    left.startsWith("Location", ignoreCase = true) -> null
                left.startsWith("Karakter", ignoreCase = true) ||
                    left.startsWith("Character", ignoreCase = true) ||
                    left.startsWith("Tokoh", ignoreCase = true) -> right.takeIf { it.isNotBlank() }
                else -> "$left ($right)".trim().takeIf { left.isNotBlank() }
            }
        }.toList()
        val finalCast = baseProfile.castMembers.ifEmpty {
            if (parsedCast.isNotEmpty()) {
                parsedCast.take(5)
            } else {
                demoDramaBible(
                    seriesProfile = baseProfile,
                    storyGenre = storyGenre,
                    audienceTarget = audienceTarget,
                    isNextEpisode = false,
                    targetEpisode = targetEpisode,
                    seedHint = resolvedTitle
                ).castMembers
            }
        }

        val resolvedBible = if (isContinuation && baseProfile.characterBible.isNotBlank()) {
            baseProfile.characterBible.trim()
        } else {
            characterBibleRaw.ifBlank {
                "Cast: ${finalCast.joinToString("; ")}. Location: $resolvedLocation"
            }
        }

        val parsedScenes = mutableListOf<ScenePrompt>()
        for (idx in 1..6) {
            val globalIdx = resolveGlobalSceneNumber(idx, targetEpisode, true)
            val startCandidateTags = listOf(
                "[ADEGAN $idx]",
                "[SCENE $idx]",
                "[ADEGAN $globalIdx]",
                "[ADEGAN ${formatGlobalSceneNumber2(globalIdx)}]",
                "[ADEGAN ${formatGlobalSceneNumber3(globalIdx)}]",
                "[SCENE $globalIdx]",
                "[SCENE ${formatGlobalSceneNumber2(globalIdx)}]",
                "[SCENE ${formatGlobalSceneNumber3(globalIdx)}]"
            ).distinct()
            var start = -1
            var tagLen = 0
            for (candidateTag in startCandidateTags) {
                val found = rawText.indexOf(candidateTag, ignoreCase = true)
                if (found >= 0) {
                    start = found
                    tagLen = candidateTag.length
                    break
                }
            }

            val segment = if (start >= 0) {
                val nextGlobalIdx = globalIdx + 1
                val endCandidateTags = listOf(
                    "[ADEGAN ${idx + 1}]",
                    "[SCENE ${idx + 1}]",
                    "[ADEGAN $nextGlobalIdx]",
                    "[ADEGAN ${formatGlobalSceneNumber2(nextGlobalIdx)}]",
                    "[ADEGAN ${formatGlobalSceneNumber3(nextGlobalIdx)}]",
                    "[SCENE $nextGlobalIdx]",
                    "[SCENE ${formatGlobalSceneNumber2(nextGlobalIdx)}]",
                    "[SCENE ${formatGlobalSceneNumber3(nextGlobalIdx)}]"
                ).distinct()
                val end = endCandidateTags
                    .map { rawText.indexOf(it, startIndex = start + tagLen, ignoreCase = true) }
                    .filter { it >= 0 }
                    .minOrNull() ?: -1
                if (end >= 0) {
                    rawText.substring(start + tagLen, end).trim()
                } else {
                    rawText.substring(start + tagLen).trim()
                }
            } else {
                ""
            }

            if (segment.isNotBlank()) {
                val sanitizedSegment = if (idx == 1 && isContinuation) {
                    segment
                        .replace(Regex(",?\\s*expressive human Indonesian drama narrator voice-over[^.\\n]*", RegexOption.IGNORE_CASE), "")
                        .replace(Regex("(?i)\\b(?:narrator|narator)\\b[^\"”\\n]{0,80}[\"“][^\"”]+[\"”]\\.?"), "")
                        .trim()
                } else {
                    segment
                }
                val shotSpec = DramaCameraShot.resolveForScene(idx)
                val withShotDirective = if (sanitizedSegment.contains(shotSpec.badgeLabel, ignoreCase = true) ||
                    sanitizedSegment.contains("[CAMERA SHOT:", ignoreCase = true)
                ) {
                    sanitizedSegment
                } else {
                    "[CAMERA SHOT: ${shotSpec.badgeLabel}] ${shotSpec.directorDirectiveEn}. $sanitizedSegment"
                }
                val fullVisualPrompt = appendDramaConsistencyLock(withShotDirective)
                val allQuotedLines = Regex("""["“]([^"”]{4,240})["”]""")
                    .findAll(sanitizedSegment)
                    .map { it.groupValues[1].trim() }
                    .filter { it.isNotBlank() }
                    .toList()
                val explicitNarratorQuote = Regex(
                    """(?i)(?:narrator|narator)[^"”\n]{0,120}["“]([^"”]{4,240})["”]"""
                ).find(sanitizedSegment)?.groupValues?.get(1)?.trim()

                val dialogQuoteMatch = Regex("""(?i)(?:says in Indonesian|speaks(?: briefly)? in Indonesian|berkata|bilang|mengatakan|says|dialog|ucapan)\s*[:=]?\s*["“]([^"”]+)["”]""").find(sanitizedSegment)
                    ?: Regex("""["“]([^"”]{4,240})["”]""").findAll(sanitizedSegment).lastOrNull()

                val castInScene = finalCast.filter { cName ->
                    sanitizedSegment.contains(cName, ignoreCase = true)
                }.ifEmpty { finalCast.take(3) }
                val leadA = castInScene.getOrNull(0)?.substringBefore("(")?.trim().orEmpty().ifBlank { "Tokoh Utama" }
                val leadB = castInScene.getOrNull(1)?.substringBefore("(")?.trim().orEmpty().ifBlank { "pasangannya" }

                val extractedNarratorVo = if (idx == 1 && !isContinuation) {
                    explicitNarratorQuote
                        ?.takeIf { it.isNotBlank() }
                        ?: if (allQuotedLines.size >= 2) {
                            allQuotedLines.first()
                        } else if (allQuotedLines.size == 1 && sanitizedSegment.contains("Seconds 0-5", ignoreCase = true)) {
                            allQuotedLines.first()
                        } else {
                            "Bertahun-tahun $leadA dan $leadB menjaga kepercayaan bersama... namun malam ini, satu rahasia keji membongkar semuanya."
                        }
                } else {
                    ""
                }

                val dialogText = if (idx == 1 && !isContinuation && allQuotedLines.size >= 2) {
                    allQuotedLines.last()
                } else {
                    dialogQuoteMatch?.groupValues?.get(1)?.trim()
                        ?.ifBlank { null }
                        ?: when {
                            idx == 1 && isContinuation -> "Jangan diam saja—jelaskan sekarang juga apa maksud semua ini!"
                            idx == 1 -> "Apa maksud semua ini... kenapa nama kamu ada di sini?!"
                            idx == 6 -> "Kebenaran ini tidak bisa kamu tutupi lagi!"
                            else -> "Kamu tidak bisa lari dari kenyataan ini!"
                        }
                }

                val hasNarratorVo = extractedNarratorVo.isNotBlank()
                parsedScenes.add(
                    ScenePrompt(
                        sceneIndex = idx,
                        timeWindow = defaultTimeWindow(idx, 10),
                        roleLabel = "Adegan $globalIdx",
                        voiceOverLine = if (hasNarratorVo) extractedNarratorVo else dialogText,
                        visualPrompt = fullVisualPrompt,
                        durationSec = 10,
                        referenceType = resolveSceneReferenceType(idx, ContentGoal.DRAMA_SERIES, hasModelPhoto, 0),
                        dialogAktor = dialogText,
                        narasiVo = extractedNarratorVo,
                        voEnabled = hasNarratorVo,
                        castInScene = castInScene,
                        backgroundExtras = "",
                        cameraShotLabel = shotSpec.badgeLabel
                    )
                )
            }
        }

        if (parsedScenes.isEmpty()) {
            return null
        }

        while (parsedScenes.size < 6) {
            val idx = parsedScenes.size + 1
            val globalIdx = resolveGlobalSceneNumber(idx, targetEpisode, true)
            val shotSpec = DramaCameraShot.resolveForScene(idx)
            val fallbackVp = appendDramaConsistencyLock(
                "${aspectRatio.promptPrefix}[CAMERA SHOT: ${shotSpec.badgeLabel}] Vertical cinematic drama, 9:16 vertical video. Exactly 3 people in the room, no background extras, no duplicate reflections: ${shotSpec.directorDirectiveEn}. Dramatic scene $globalIdx with ${finalCast.joinToString(", ")}. Audio: Realistic ambient audio."
            )
            val fallbackDialog = when {
                idx == 1 && isContinuation -> "Jangan mengelak lagi—katakan yang sebenarnya sekarang!"
                idx == 1 -> "Kenapa baru sekarang kamu jujur soal surat ini?!"
                else -> "Aku tidak akan membiarkan ini berlanjut!"
            }
            val leadA = finalCast.getOrNull(0)?.substringBefore("(")?.trim().orEmpty().ifBlank { "Tokoh Utama" }
            val leadB = finalCast.getOrNull(1)?.substringBefore("(")?.trim().orEmpty().ifBlank { "rekannya" }
            val fallbackNarrator = if (idx == 1 && !isContinuation) {
                "Bertahun-tahun $leadA dan $leadB membangun segalanya bersama... tapi malam ini, sepucuk rahasia menghancurkan segalanya."
            } else {
                ""
            }
            parsedScenes.add(
                ScenePrompt(
                    sceneIndex = idx,
                    timeWindow = defaultTimeWindow(idx, 10),
                    roleLabel = "Adegan $globalIdx",
                    voiceOverLine = fallbackNarrator.ifBlank { fallbackDialog },
                    visualPrompt = fallbackVp,
                    durationSec = 10,
                    referenceType = resolveSceneReferenceType(idx, ContentGoal.DRAMA_SERIES, hasModelPhoto, 0),
                    dialogAktor = fallbackDialog,
                    narasiVo = fallbackNarrator,
                    voEnabled = fallbackNarrator.isNotBlank(),
                    castInScene = finalCast.take(3),
                    backgroundExtras = "",
                    cameraShotLabel = shotSpec.badgeLabel
                )
            )
        }

        val hookText = parsedScenes.firstOrNull()?.dialogAktor.orEmpty()
        val bodyText = parsedScenes.drop(1).dropLast(1).joinToString(" ") { it.dialogAktor }
        val ctaText = parsedScenes.lastOrNull()?.dialogAktor.orEmpty()
        val cliffhangerText = ctaText

        val finalProfile = baseProfile.copy(
            seriesTitle = resolvedTitle,
            episodeNumber = targetEpisode,
            characterBible = resolvedBible,
            lastCliffhangerSummary = cliffhangerText,
            mainLocation = resolvedLocation,
            castMembers = finalCast
        )

        val epTitleMatch = Regex("""(?i)(?:Episode Title|Judul Episode)\s*[:=]\s*([^\n\r]+)""").find(rawText)
        val resolvedEpTitle = epTitleMatch?.groupValues?.get(1)?.trim()?.removeSurrounding("\"")?.trim().orEmpty()

        val script = VideoScript(
            hook = hookText,
            body = bodyText,
            cta = ctaText,
            selfCritiqueNote = "Naskah Drama Series Standar DramaBox (6 adegan × 10s = 60s) dengan Master Prompt Sutradara berhasil disusun.",
            estimatedSeconds = 60,
            scenes = parsedScenes,
            masterVisualAnchor = resolvedBible,
            cliffhangerSummary = cliffhangerText,
            seriesTitle = resolvedTitle,
            episodeTitle = resolvedEpTitle
        )

        return finalProfile to script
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
        dramaSeriesProfile: DramaSeriesProfile = DramaSeriesProfile(),
        previousScriptSummary: String = "",
        requestId: String = UUID.randomUUID().toString(),
        timestamp: Long = System.currentTimeMillis(),
        temperature: Double = 1.25
    ): Result<VideoScript> = withContext(Dispatchers.IO) {
        val isDrama = contentGoal == ContentGoal.DRAMA_SERIES
        val safeSceneCount = if (isDrama) 6 else sceneCount.coerceIn(3, 12)
        val sceneDurationSec = if (isDrama) 10 else 5
        val totalSeconds = safeSceneCount * sceneDurationSec

        if (useDemoMode) {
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
        if (!hasApiKey) {
            return@withContext Result.failure(
                IllegalStateException("GEMINI_API_KEY belum tersedia. Silakan lengkapi API key atau aktifkan Mode Demo.")
            )
        }

        val isEnglish = audienceTarget == AudienceTarget.GLOBAL_ENGLISH
        val requestSeed = "$timestamp-${requestId.take(12)}"
        val keywords = visualStyleKeywords(audienceTarget, storyGenre, isDrama)
        val genreNamingDirective = genreCharacterNamingRule(storyGenre, isEnglish)
        val lockedCharacterBible = if (isDrama && dramaSeriesProfile.characterBible.isNotBlank()) {
            dramaSeriesProfile.characterBible.trim()
        } else {
            ""
        }

        val noteSection = if (revisionNote.isNullOrBlank()) {
            if (isEnglish) "No manual revision note." else "Tidak ada catatan revisi khusus."
        } else {
            if (isEnglish) "Mandatory user revision note: $revisionNote"
            else "Catatan revisi pengguna yang WAJIB diterapkan: $revisionNote"
        }

        val freshRewriteDirective = if (previousScriptSummary.isNotBlank()) {
            if (isEnglish) {
                """
                    MANDATORY FRESH REWRITE DIRECTIVE (REQUEST_ID: $requestId | TIMESTAMP: $timestamp | SEED: $requestSeed):
                    STRICTLY FORBIDDEN to reuse any character names, locations, or core conflict from the previous script: [$previousScriptSummary].
                    $genreNamingDirective
                    CREATE A 100% DIFFERENT STORY. Never copy or paraphrase lines from the previous script.
                """.trimIndent()
            } else {
                """
                    INSTRUKSI KERAS REVISI TOTAL (REQUEST_ID: $requestId | TIMESTAMP: $timestamp | SEED: $requestSeed):
                    DILARANG KERAS memakai ulang nama tokoh, lokasi, atau konflik dari naskah sebelumnya: [$previousScriptSummary].
                    $genreNamingDirective
                    WAJIB: BUAT CERITA YANG 100% BERBEDA, tokoh baru, lokasi baru, dan konflik baru. Dilarang mendaur ulang adegan atau kalimat dari naskah lama.
                """.trimIndent()
            }
        } else {
            """
                [REQUEST_ID: $requestId | TIMESTAMP: $timestamp | SEED: $requestSeed]
                $genreNamingDirective
            """.trimIndent()
        }

        val modelDirective = if (hasModelPhoto) {
            "For Scene 1, Scene 2, and Scene $safeSceneCount, MUST include in visualPrompt: \"Keep the exact same face, hairstyle, skin tone, and character identity matching the attached Model reference photo\"."
        } else if (isDrama && storyGenre.isAnimated3D) {
            if (isEnglish) "Use consistent 3D CGI animated characters across all $safeSceneCount scenes."
            else "Gunakan tokoh animasi 3D CGI sinematik yang konsisten 100% di seluruh $safeSceneCount adegan."
        } else {
            if (isEnglish) "Use natural photorealistic human characters consistent across all $safeSceneCount scenes."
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

        val prompt = if (isDrama) {
            val seriesTitle = dramaSeriesProfile.seriesTitle.ifBlank { idea.title }
            val epNum = dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
            val isContinuation = epNum >= 2
            val synopsis = dramaSeriesProfile.synopsis.ifBlank { idea.hookAngle }
            val prevCliff = if (isContinuation) {
                dramaSeriesProfile.lastCliffhangerSummary.ifBlank { dramaSeriesProfile.synopsis }.trim()
            } else {
                ""
            }
            val castBlock = if (dramaSeriesProfile.castMembers.isNotEmpty()) {
                dramaSeriesProfile.castMembers.joinToString("\n- ")
            } else {
                lockedCharacterBible.ifBlank { "Create 3 to 5 distinct fixed characters (Lead 1, Lead 2, Antagonist/Supporting) in English with exact ages, hair, and outfits." }
            }
            val locationBlock = dramaSeriesProfile.mainLocation.ifBlank {
                "Define 1 rich fixed recurring location in English matching ${storyGenre.label}."
            }
            val extrasRule = if (dramaSeriesProfile.includeBackgroundExtras) {
                "BACKGROUND EXTRAS ON: For each scene, set \"backgroundExtras\" (English, 8-15 words) describing realistic background extras appropriate to the location reacting naturally without stealing camera focus."
            } else {
                "BACKGROUND EXTRAS OFF: Set \"backgroundExtras\" to \"\" (empty string) for all scenes."
            }
            val continuationDirective = if (isContinuation) buildEpisodeContinuationDirective(epNum) else ""

            if (isEnglish) {
                val scene1ArcEn = if (isContinuation) {
                    "- Scene 1 (MANDATORY DIRECT CONTINUATION): $continuationDirective ZERO narrator intro or Episode 1 backstory."
                } else {
                    "- Scene 1 (MANDATORY Film Intro Narrator for Episode 1 — NO raw shouting at second 0): Seconds 0-5 MUST open with a Narrator Film Intro Voice-Over (1-2 sharp emotional sentences in warm conversational Indonesian introducing the lead character names and core conflict) over a MEDIUM-WIDE Establishing Shot of the leads in the main location. Seconds 5-10 transition straight into the first conflict dialogue and stunned visual reaction."
                }
                val narasiVoRuleEn = if (isContinuation) {
                    "- \"narasiVo\": Keep EMPTY \"\" for Scene 1 (NO Episode 1 recap/narrator intro!) and keep EMPTY \"\" for Scenes 2-6 when direct actor dialogue carries the scene."
                } else {
                    "- \"narasiVo\": For Scene 1 seconds 0-5, write 1-2 sharp emotional sentences in warm conversational Indonesian introducing the lead characters and core conflict (with commas ',' and dramatic pauses '...' at tension points); for Scenes 2-6 keep EMPTY \"\" if direct actor dialogue carries the scene!"
                }
                val visualPromptRuleEn = if (isContinuation) {
                    "- \"visualPrompt\": Dense English cinematic direction starting with \"${aspectRatio.promptPrefix}10-second continuous cinematic video, slow realistic pacing\", repeating EVERY character's FULL exact locked outfit & hairstyle from [CHARACTER BIBLE] across ALL 6 scenes, explicitly describing Scene 1 starting immediately from the physical action & emotional cliffhanger of Episode ${epNum - 1} (NO Episode 1 re-introduction, NO narrator), always describing physical prop retrieval before holding any new object, and ALWAYS ending with: \"$DRAMA_CONSISTENCY_LOCK.\" (no text/subtitles/captions)."
                } else {
                    "- \"visualPrompt\": Dense English cinematic direction starting with \"${aspectRatio.promptPrefix}10-second continuous cinematic video, slow realistic pacing\", repeating EVERY character's FULL exact outfit & color description across ALL 6 scenes, explicitly describing Scene 1's 0-5s establishing shot & Film Intro Narrator ($GOOGLE_FLOW_NARRATOR_VOCAL_DIRECTIVE) followed by 5-10s first conflict dialogue & evidence reveal, always describing physical prop retrieval before holding any new object, and ALWAYS ending with: \"$DRAMA_CONSISTENCY_LOCK.\" (no text/subtitles/captions)."
                }
                """
                    $freshRewriteDirective
                    You are a Showrunner, Dialogue Writer, and Cinematographer for a 1-MINUTE SERIALIZED MICRO-DRAMA (6 scenes × 10s = 60s total, ${aspectRatio.label}, Genre: ${storyGenre.label}).
                    STRICT LANGUAGE RULE: 100% NATIVE ENGLISH across ALL fields. ZERO Indonesian words.
                    Series: "$seriesTitle" — Episode #$epNum | Synopsis: "$synopsis"
                    ${if (prevCliff.isNotBlank()) "Continue directly from Episode ${epNum - 1} cliffhanger: \"$prevCliff\"" else ""}
                    ${if (continuationDirective.isNotBlank()) "MANDATORY CONTINUATION RULE: $continuationDirective" else ""}
                    $noteSection
                    $modelDirective

                    MULTI-CAST & MAIN LOCATION BIBLE (LOCKED):
                    Location: $locationBlock
                    Fixed Cast (3-5 recurring characters):
                    - $castBlock
                    ${if (lockedCharacterBible.isNotBlank()) "Locked [CHARACTER BIBLE]: $lockedCharacterBible" else ""}
                    $extrasRule

                    6-SCENE STRICT CONTINUITY ARC (EXACTLY 10s per scene, $timeSlotsList — ZERO 5-second beats):
                    $scene1ArcEn
                    - Scenes 2-3 (Shot / Reverse-Shot Dialogue): CLOSE-UP PORTRAIT on Speaker A (Scene 2) and CLOSE-UP REACTION REVERSE-SHOT on Speaker B with opposite eyeline (Scene 3), deepening stakes in the same room.
                    - Scenes 4-5 (Escalation & Evidence Twist): Scene 4 OVER-THE-SHOULDER TWO-SHOT with supporting cast/extras reacting; Scene 5 TIGHT CLOSE-UP / INSERT SHOT on retrieved physical evidence prop or 3rd character arrival.
                    - Scene 6 (Cliffhanger + Slow Push-In): DRAMATIC SLOW PUSH-IN tightening onto lead character's face at climax cut off cleanly at 60s + fill "cliffhangerSummary". ANTI-JUMP-CUT PROP & PRESENCE RULES: NEVER spawn new props (will, envelope, phone, ring) suddenly in a hand; ALWAYS write the physical retrieval action at the start of the clip (e.g., "Dewi steps back, opens her handbag, pulls out a folded will with a red wax seal, and holds it up to Arya"). Keep ALL characters from Scene 5 present and visibly reacting in the same room (nobody vanishes).

                    DIRECT ACTOR DIALOG (10s CALIBRATION) + CONTINUITY RULE:
                    - "castInScene": array of ALL characters present in the room (never drop a character between Scene 5 and Scene 6).
                    - "dialogAktor": Spoken dialogue in English with explicit speaker name prefix (`Name 1: "..."`) STRICTLY calibrated to 12-16 words per scene so it paces naturally across 10 seconds with emotional pauses (never rushed, never cut off).
                    $narasiVoRuleEn
                    $visualPromptRuleEn

                    Reply ONLY with valid JSON object:
                    {
                      "masterVisualAnchor": "Combined English summary of cast and main location",
                      "cliffhangerSummary": "Exact unresolved twist at Scene 6 end",
                      "hook": "Scene 1 key dialog/hook",
                      "body": "Scenes 2-5 core drama summary",
                      "cta": "Scene 6 cliffhanger tease",
                      "selfCritiqueNote": "Showrunner review of scene-to-scene continuity, 10s pacing & dialog fit",
                      "estimatedSeconds": 60,
                      "scenes": [
                        {
                          "sceneIndex": 1,
                          "timeWindow": "00:00 - 00:10",
                          "roleLabel": "Conflict Hook",
                          "castInScene": ["Character 1", "Character 2"],
                          "backgroundExtras": "${if (dramaSeriesProfile.includeBackgroundExtras) "nearby cafe patrons glancing discreetly in soft bokeh" else ""}",
                          "dialogAktor": "Character 1: '...' Character 2: '...'",
                          "narasiVo": "",
                          "visualPrompt": "${aspectRatio.promptPrefix}10-second continuous cinematic video, slow realistic pacing..."
                        }
                      ]
                    }
                """.trimIndent()
            } else {
                val scene1ArcId = if (isContinuation) {
                    "- Adegan 1 (ATURAN KERAS LANJUTAN LANGSUNG EPISODE $epNum): $continuationDirective DILARANG KERAS mengulang narasi pengenalan film atau perkenalan tokoh dari Episode 1 di Adegan 1."
                } else {
                    "- Adegan 1 (WAJIB Narator Intro Pengenalan Film Khusus Episode 1): Detik 0–5 WAJIB diawali Suara Narator Intro Pengenalan Film (1–2 kalimat tajam beremosi berbahasa tutur Indonesia yang hangat & dramatis, memperkenalkan siapa tokoh utamanya dan apa konflik utamanya, dengan tanda koma ',' dan jeda '...') berbarengan dengan Establishing Shot tokoh utama di lokasi inti (DILARANG marah mentah di detik 0!). Lalu di detik 5–10 langsung masuk ke dialog konflik pertama & aksi visual membuka bukti."
                }
                val narasiVoRuleId = if (isContinuation) {
                    "- \"narasiVo\": KOSONGKAN \"\" di Adegan 1 (DILARANG mengulang narasi pengenalan Episode 1!) dan kosongkan \"\" di Adegan 2–6 jika adegan cukup kuat dengan dialog langsung!"
                } else {
                    "- \"narasiVo\": Khusus Adegan 1 detik 0–5 wajib diisi Narator Intro Pengenalan Film (1–2 kalimat tajam beremosi Bahasa Indonesia bertutur hangat, memperkenalkan nama tokoh utama dan konflik inti, dengan koma ',' dan jeda '...'); untuk Adegan 2–6 kosongkan \"\" jika adegan cukup kuat dengan dialog langsung!"
                }
                val visualPromptRuleId = if (isContinuation) {
                    "- \"visualPrompt\": Arahan sinematik Bahasa Inggris padat diawali \"${aspectRatio.promptPrefix}10-second continuous cinematic video, slow realistic pacing\", WAJIB mengulang deskripsi nama, wajah, gaya rambut & warna baju TERKUNCI dari [CHARACTER BIBLE] di seluruh adegan 1–6, memulai Adegan 1 detik 0–5 langsung dari aksi fisik & cliffhanger Episode ${epNum - 1} (TANPA perkenalan ulang, TANPA narator intro), menuliskan aksi fisik mengambil properti sebelum benda dipegang, dan WAJIB diakhiri: \"$DRAMA_CONSISTENCY_LOCK.\" (tanpa teks/subtitle di layar)."
                } else {
                    "- \"visualPrompt\": Arahan sinematik Bahasa Inggris padat diawali \"${aspectRatio.promptPrefix}10-second continuous cinematic video, slow realistic pacing\", WAJIB mengulang deskripsi warna baju lengkap setiap karakter di seluruh adegan 1–6, membagi Adegan 1 menjadi 0-5s Establishing Shot + Narator Intro ($GOOGLE_FLOW_NARRATOR_VOCAL_DIRECTIVE) lalu 5-10s dialog konflik pertama & membuka bukti, menuliskan aksi fisik mengambil properti sebelum benda dipegang, dan WAJIB diakhiri: \"$DRAMA_CONSISTENCY_LOCK.\" (tanpa teks/subtitle di layar)."
                }
                """
                    $freshRewriteDirective
                    Kamu adalah Showrunner, Penulis Dialog, & Sutradara Film untuk SERIAL DRAMA 1 MENIT (6 Adegan × 10 detik = 60 detik, ${aspectRatio.label}, Genre: ${storyGenre.label}).
                    Judul Serial: "$seriesTitle" — Episode #$epNum | Sinopsis: "$synopsis"
                    ${if (prevCliff.isNotBlank()) "WAJIB MENYAMBUNG LANGSUNG DARI CLIFFHANGER EPISODE ${epNum - 1}: \"$prevCliff\"" else ""}
                    ${if (continuationDirective.isNotBlank()) "ATURAN WAJIB EPISODE LANJUTAN: $continuationDirective" else ""}
                    $noteSection
                    $modelDirective

                    MULTI-CAST & LOKASI TETAP (TERKUNCI):
                    Lokasi Utama: $locationBlock
                    Daftar Pemeran Tetap (3-5 tokoh):
                    - $castBlock
                    ${if (lockedCharacterBible.isNotBlank()) "[CHARACTER BIBLE] TERKUNCI: $lockedCharacterBible" else ""}
                    $extrasRule

                    ATURAN KESINAMBUNGAN KETAT 6 ADEGAN (WAJIB 10 DETIK/ADEGAN, $timeSlotsList — HAPUS KONSEP 5 DETIK):
                    $scene1ArcId
                    - Adegan 2–3 (Shot / Reverse-Shot Dialog): Adegan 2 CLOSE-UP PORTRAIT wajah Tokoh A, diikuti Adegan 3 CLOSE-UP REACTION REVERSE-SHOT lawan bicara dengan eyeline berlawanan di ruangan yang sama.
                    - Adegan 4–5 (Eskalasi & Plot Twist Bukti): Adegan 4 OVER-THE-SHOULDER TWO-SHOT dengan reaksi figuran/tokoh lain; Adegan 5 TIGHT CLOSE-UP / INSERT SHOT menyorot benda bukti yang diambil atau kedatangan tokoh ke-3.
                    - Adegan 6 (Cliffhanger + Slow Push-In + Jembatan Aksi Anti-Loncat): DRAMATIC SLOW PUSH-IN ke wajah tokoh utama di klimaks + isi "cliffhangerSummary". ATURAN PROPERTI & KEHADIRAN: Dilarang memunculkan benda baru (surat wasiat, amplop, HP, cincin) tiba-tiba di tangan; wajib tulis aksi fisik mengambilnya di awal klip (contoh: "Dewi steps back, opens her handbag, pulls out a folded will with a red wax seal, and holds it up to Arya"). Wajib pertahankan seluruh tokoh dari Adegan 5 agar tetap terlihat bereaksi di ruangan yang sama di Adegan 6 (jangan ada tokoh yang menghilang mendadak).

                    ATURAN DIALOG 10 DETIK & VISUAL BERKELANJUTAN:
                    - "castInScene": array seluruh tokoh yang berada di ruangan agar konsisten dari Adegan 1 sampai 6.
                    - "dialogAktor": WAJIB percakapan langsung Bahasa Indonesia natural dengan label pembicara tunggal (`Nama 1: '...'`) berjumlah TEPAT 12–16 kata per adegan agar pas mengisi video 10 detik dengan jeda emosi natural (tidak terburu-buru & tidak terpotong).
                    $narasiVoRuleId
                    $visualPromptRuleId

                    Balas HANYA dalam JSON object valid:
                    {
                      "masterVisualAnchor": "Ringkasan Bahasa Inggris pemeran dan lokasi tetap",
                      "cliffhangerSummary": "Ringkasan 1-2 kalimat akhir adegan ke-6 yang menggantung",
                      "hook": "Ringkasan dialog pembuka Scene 1",
                      "body": "Ringkasan konflik Scene 2-5",
                      "cta": "Pancingan cliffhanger Scene 6",
                      "selfCritiqueNote": "Catatan kesinambungan antar adegan, ritme 10 detik & pasnya dialog 12-16 kata",
                      "estimatedSeconds": 60,
                      "scenes": [
                        {
                          "sceneIndex": 1,
                          "timeWindow": "00:00 - 00:10",
                          "roleLabel": "Hook Konflik",
                          "castInScene": ["Tokoh 1", "Tokoh 2"],
                          "backgroundExtras": "${if (dramaSeriesProfile.includeBackgroundExtras) "beberapa pengunjung kafe di latar belakang blur alami" else ""}",
                          "dialogAktor": "Tokoh 1: '...' Tokoh 2: '...'",
                          "narasiVo": "",
                          "visualPrompt": "${aspectRatio.promptPrefix}10-second continuous cinematic video, slow realistic pacing..."
                        }
                      ]
                    }
                """.trimIndent()
            }
        } else if (isEnglish) {
            val formulaInstruction = if (contentGoal == ContentGoal.SALES_AFFILIATE) {
                val product = salesBrief.productName.ifBlank { "Featured Product ($niche)" }
                val benefit = salesBrief.mainBenefitPromo.ifBlank { "fast guaranteed results" }
                val problem = salesBrief.targetProblem.ifBlank { "everyday frustration in $niche" }
                """
                    MODE: PRODUCT & AFFILIATE SALES — EXACTLY $totalSeconds SECONDS ($safeSceneCount scenes × ${sceneDurationSec}s).
                    Aspect Ratio: ${aspectRatio.label}.
                    Product: "$product" | Benefit/Offer: "$benefit" | Pain Point: "$problem".
                    - Scene 1 (Hook): Hit the pain point "$problem" immediately so viewers stop scrolling.
                    - Scenes 2..${safeSceneCount - 1}: Smooth progression from problem agitation -> product reveal -> hands-on demonstration -> proof/before-after -> daily lifestyle outcome.
                    - Scene $safeSceneCount (CTA): Strong call-to-action ("Tap the link or shop cart now while today's offer is live!").
                """.trimIndent()
            } else {
                """
                    MODE: VIRAL EDUCATION — EXACTLY $totalSeconds SECONDS ($safeSceneCount scenes × ${sceneDurationSec}s).
                    Aspect Ratio: ${aspectRatio.label}.
                    - Scene 1 (Hook): High-curiosity opening statement that stops scrolling in 2 seconds.
                    - Scenes 2..${safeSceneCount - 1}: Step-by-step actionable insights, real examples, and tangible proof.
                    - Scene $safeSceneCount (CTA): Save, follow, and comment engagement prompt.
                """.trimIndent()
            }

            """
                $freshRewriteDirective
                You are an AI Scriptwriter, Visual Director, and Editor for ${aspectRatio.label} videos lasting EXACTLY $totalSeconds SECONDS ($safeSceneCount scenes × ${sceneDurationSec} seconds each).
                STRICT LANGUAGE RULE: Output 100% NATIVE ENGLISH across ALL fields. ZERO Indonesian words.
                Niche: "$niche" | Idea: "${idea.title}" | Hook Angle: "${idea.hookAngle}" | Trend Context: "$trendContext".
                Avoid repeating old hook patterns: $antiMonotoneNote
                $formulaInstruction
                $noteSection
                $modelDirective
                $productDirective

                Define ONE specific "masterVisualAnchor" in English (age, hairstyle, exact outfit & colors, room/location, natural lighting) and keep that EXACT same anchor across all $safeSceneCount scenes.

                MANDATORY RULES FOR ALL $safeSceneCount SCENES:
                1. Generate EXACTLY $safeSceneCount objects in "scenes" (sceneIndex 1..$safeSceneCount).
                2. "timeWindow": must strictly use $timeSlotsList.
                3. "voiceOverLine": Natural spoken English narration ready for TTS (MINIMUM 10-15 words per scene, NEVER empty).
                4. "visualPrompt": Photorealistic ${aspectRatio.code} English prompt (NO lip-sync talking-to-camera, NO on-screen text) starting with "${aspectRatio.promptPrefix}", referencing the exact same Master Visual Anchor, ending with "$keywords, $CLEAN_FRAME_NEGATIVE_REGULAR".

                Reply ONLY with a valid JSON object:
                {
                  "masterVisualAnchor": "${defaultAnchor(audienceTarget, storyGenre, false)}",
                  "hook": "Scene 1 voiceover",
                  "body": "Combined Scenes 2..${safeSceneCount - 1} voiceover",
                  "cta": "Scene $safeSceneCount voiceover",
                  "selfCritiqueNote": "Editor critique of pacing across $safeSceneCount scenes × ${sceneDurationSec}s ($totalSeconds seconds)",
                  "estimatedSeconds": $totalSeconds,
                  "scenes": [
                    {
                      "sceneIndex": 1,
                      "timeWindow": "${defaultTimeWindow(1, sceneDurationSec)}",
                      "roleLabel": "Hook",
                      "voiceOverLine": "Spoken English voiceover line...",
                      "visualPrompt": "${aspectRatio.promptPrefix}Master Visual Anchor: ..., $keywords, $CLEAN_FRAME_NEGATIVE_REGULAR"
                    }
                  ]
                }
            """.trimIndent()
        } else {
            val formulaInstruction = if (contentGoal == ContentGoal.SALES_AFFILIATE) {
                val product = salesBrief.productName.ifBlank { "Produk Unggulan ($niche)" }
                val benefit = salesBrief.mainBenefitPromo.ifBlank { "Promo spesial & bergaransi" }
                val problem = salesBrief.targetProblem.ifBlank { "Masalah utama pembeli di niche $niche" }
                """
                    MODE: KONTEN JUALAN (PRODUK & AFFILIATE) — TEPAT $totalSeconds DETIK ($safeSceneCount Adegan × ${sceneDurationSec} detik).
                    Rasio Layar: ${aspectRatio.label}.
                    Produk: "$product" | Keunggulan/Promo: "$benefit" | Masalah: "$problem".
                    - Scene 1 (Hook): Sentuh langsung masalah "$problem".
                    - Scene 2..${safeSceneCount - 1}: Alur bertahap dari masalah -> solusi -> demo fitur nyata "$product" -> bukti hasil "$benefit" -> pemakaian harian.
                    - Scene $safeSceneCount (CTA): Ajakan aksi tegas ("Klik Keranjang Kuning sekarang atau chat link di bio mumpung promo aktif!").
                """.trimIndent()
            } else {
                """
                    MODE: KONTEN BIASA (EDUKASI & VIRAL) — TEPAT $totalSeconds DETIK ($safeSceneCount Adegan × ${sceneDurationSec} detik).
                    Rasio Layar: ${aspectRatio.label}.
                    - Scene 1 (Hook): Kalimat pembuka memancing rasa penasaran tinggi & anti-klise.
                    - Scene 2..${safeSceneCount - 1}: Penjelasan bertahap masalah umum -> langkah praktis 1, 2, dst -> bukti nyata & hasil harian.
                    - Scene $safeSceneCount (CTA): Ajakan Simpan, Follow, dan Komentar aktif.
                """.trimIndent()
            }

            """
                $freshRewriteDirective
                Kamu adalah Penulis Naskah, Sutradara Visual, + Editor AI untuk video ${aspectRatio.label} TEPAT $totalSeconds DETIK ($safeSceneCount Adegan × ${sceneDurationSec} detik).
                Niche: "$niche" | Judul Ide: "${idea.title}" | Hook Angle: "${idea.hookAngle}" | Konteks Tren: "$trendContext".
                Hindari pola kalimat pembuka yang mirip riwayat lama: $antiMonotoneNote
                $formulaInstruction
                $noteSection
                $modelDirective
                $productDirective

                Tentukan SATU "masterVisualAnchor" dalam Bahasa Inggris yang sangat spesifik (usia, tokoh, gaya rambut, pakaian lengkap dengan warna, ruangan/lokasi, pencahayaan alami) dan pakai SAMA PERSIS di seluruh $safeSceneCount scene.

                ATURAN WAJIB SETIAP SCENE (1 sampai $safeSceneCount):
                1. Wajib hasilkan TEPAT $safeSceneCount objek dalam array "scenes" (sceneIndex 1..$safeSceneCount).
                2. "timeWindow": wajib tepat mengikuti urutan $timeSlotsList.
                3. "voiceOverLine": WAJIB narasi Voice Over Bahasa Indonesia yang natural, hidup, ekspresif, siap diucapkan pengisi suara (MINIMAL 10–15 kata per adegan, DILARANG KOSONG).
                4. "visualPrompt": WAJIB prompt fotorealistik Bahasa Inggris rasio ${aspectRatio.code} (NO lip-sync to camera, NO on-screen text) diawali "${aspectRatio.promptPrefix}", memuat Master Visual Anchor yang sama persis, diakhiri: "$keywords, $CLEAN_FRAME_NEGATIVE_REGULAR".

                Balas HANYA dalam JSON object valid:
                {
                  "masterVisualAnchor": "${defaultAnchor(audienceTarget, storyGenre, false)}",
                  "hook": "Ringkasan narasi Scene 1",
                  "body": "Gabungan narasi Scene 2..${safeSceneCount - 1}",
                  "cta": "Ringkasan narasi Scene $safeSceneCount",
                  "selfCritiqueNote": "Ringkasan pemeriksaan mandiri AI terhadap ritme $safeSceneCount adegan × ${sceneDurationSec} detik ($totalSeconds detik)",
                  "estimatedSeconds": $totalSeconds,
                  "scenes": [
                    {
                      "sceneIndex": 1,
                      "timeWindow": "${defaultTimeWindow(1, sceneDurationSec)}",
                      "roleLabel": "Hook",
                      "voiceOverLine": "Kalimat ucapan VO Bahasa Indonesia minimal 10-15 kata...",
                      "visualPrompt": "${aspectRatio.promptPrefix}Master Visual Anchor: ..., $keywords, $CLEAN_FRAME_NEGATIVE_REGULAR"
                    }
                  ]
                }
            """.trimIndent()
        }

        runCatching {
            val raw = callGeminiJson(
                prompt = prompt,
                useGoogleSearch = false,
                temperature = if (isDrama && previousScriptSummary.isBlank()) 1.15 else temperature,
                topP = 0.95,
                maxOutputTokens = 4096
            )
            val cleaned = extractJsonObject(raw)
            val obj = JSONObject(cleaned)
            val masterAnchor = lockedCharacterBible.ifBlank {
                obj.optString("masterVisualAnchor").trim().ifBlank {
                    defaultAnchor(audienceTarget, storyGenre, isDrama)
                }
            }
            val arr = obj.optJSONArray("scenes")
                ?: throw IllegalStateException("Respons Gemini tidak memuat daftar adegan (scenes). Silakan tekan Revisi lagi.")
            if (arr.length() == 0) {
                throw IllegalStateException("Daftar adegan Gemini kosong. Silakan tekan Revisi lagi.")
            }

            val parsedScenes = buildList {
                for (i in 0 until minOf(arr.length(), safeSceneCount)) {
                    val sObj = arr.getJSONObject(i)
                    val idx = i + 1
                    val vp = sObj.optString("visualPrompt").trim()
                    if (isDrama) {
                        val castArr = sObj.optJSONArray("castInScene")
                        val castList = if (castArr != null) {
                            buildList {
                                for (c in 0 until castArr.length()) {
                                    val cName = castArr.optString(c).trim()
                                    if (cName.isNotBlank()) add(cName)
                                }
                            }
                        } else {
                            dramaSeriesProfile.castMembers.take(3)
                        }
                        val extrasText = if (dramaSeriesProfile.includeBackgroundExtras) {
                            sObj.optString("backgroundExtras").trim()
                        } else {
                            ""
                        }
                        val dialogText = sObj.optString("dialogAktor").trim()
                            .ifBlank { sObj.optString("voiceOverLine").trim() }
                        if (dialogText.isBlank()) {
                            throw IllegalStateException("Respons dialog adegan $idx dari Gemini kosong. Silakan tekan Revisi lagi.")
                        }
                        val rawNarasiText = sObj.optString("narasiVo").trim()
                        val epNumForScene = dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
                        val narasiText = if (idx == 1 && epNumForScene >= 2) {
                            ""
                        } else if (idx == 1 && epNumForScene <= 1 && rawNarasiText.isBlank()) {
                            val c1 = castList.firstOrNull()?.substringBefore("(")?.trim().orEmpty().ifBlank { "Raka" }
                            val c2 = castList.getOrNull(1)?.substringBefore("(")?.trim().orEmpty().ifBlank { "Laras" }
                            "Bertahun-tahun $c1 dan $c2 menjaga nama baik keluarga ini... namun malam ini, satu rahasia keji menghancurkan segalanya."
                        } else {
                            rawNarasiText
                        }
                        val hasVo = narasiText.isNotBlank()
                        val effectiveProfile = dramaSeriesProfile.copy(
                            characterBible = masterAnchor,
                            mainLocation = dramaSeriesProfile.mainLocation.ifBlank { masterAnchor }
                        )
                        val finalVp = buildDramaCinematicVisualPrompt(
                            rawActionPrompt = vp.ifBlank { "Dramatic confrontation in scene $idx" },
                            dramaProfile = effectiveProfile,
                            castInScene = castList,
                            backgroundExtras = extrasText,
                            dialogAktor = dialogText,
                            sceneIndex = idx,
                            audienceTarget = audienceTarget,
                            aspectRatio = aspectRatio,
                            storyGenre = storyGenre,
                            voEnabled = hasVo
                        )
                        val globalIdx = resolveGlobalSceneNumber(idx, epNumForScene, true)
                        val combinedDisplayVo = if (hasVo) narasiText else dialogText
                        add(
                            ScenePrompt(
                                sceneIndex = idx,
                                timeWindow = sObj.optString("timeWindow").ifBlank { defaultTimeWindow(idx, sceneDurationSec) },
                                roleLabel = sObj.optString("roleLabel").ifBlank { "Adegan $globalIdx" },
                                voiceOverLine = combinedDisplayVo,
                                visualPrompt = finalVp,
                                durationSec = sceneDurationSec,
                                referenceType = resolveSceneReferenceType(idx, contentGoal, hasModelPhoto, productPhotoCount),
                                dialogAktor = dialogText,
                                narasiVo = narasiText,
                                voEnabled = hasVo,
                                castInScene = castList,
                                backgroundExtras = extrasText,
                                cameraShotLabel = DramaCameraShot.resolveForScene(idx).badgeLabel
                            )
                        )
                    } else {
                        val vo = sObj.optString("voiceOverLine").trim()
                        val finalVp = buildConsistentVisualPrompt(
                            rawPrompt = vp.ifBlank { "Candid real-life scene $idx for $niche" },
                            masterVisualAnchor = masterAnchor,
                            sceneIndex = idx,
                            audienceTarget = audienceTarget,
                            aspectRatio = aspectRatio,
                            storyGenre = storyGenre,
                            isDramaSeries = false
                        )
                        add(
                            ScenePrompt(
                                sceneIndex = idx,
                                timeWindow = sObj.optString("timeWindow").ifBlank { defaultTimeWindow(idx, sceneDurationSec) },
                                roleLabel = sObj.optString("roleLabel").ifBlank { if (idx == 1) "Hook" else if (idx == safeSceneCount) "CTA" else "Isi $idx" },
                                voiceOverLine = vo,
                                visualPrompt = finalVp,
                                durationSec = sceneDurationSec,
                                referenceType = resolveSceneReferenceType(idx, contentGoal, hasModelPhoto, productPhotoCount),
                                dialogAktor = "",
                                narasiVo = vo,
                                voEnabled = true
                            )
                        )
                    }
                }
            }
            val hookText = obj.optString("hook").ifBlank {
                parsedScenes.firstOrNull()?.let { if (isDrama) it.dialogAktor.ifBlank { it.narasiVo } else it.voiceOverLine }.orEmpty()
            }
            val bodyText = obj.optString("body").ifBlank {
                parsedScenes.drop(1).dropLast(1).joinToString(" ") {
                    if (isDrama) it.dialogAktor.ifBlank { it.narasiVo } else it.voiceOverLine
                }
            }
            val ctaText = obj.optString("cta").ifBlank {
                parsedScenes.lastOrNull()?.let { if (isDrama) it.dialogAktor.ifBlank { it.narasiVo } else it.voiceOverLine }.orEmpty()
            }
            val cliffhangerText = if (isDrama) {
                obj.optString("cliffhangerSummary").trim().ifBlank { ctaText }
            } else {
                ""
            }
            val resolvedEpTitle = obj.optString("episodeTitle").trim()
                .ifBlank { idea.title.substringAfter(":", "").trim() }
            VideoScript(
                hook = hookText,
                body = bodyText,
                cta = ctaText,
                selfCritiqueNote = obj.optString("selfCritiqueNote").ifBlank {
                    "Pemeriksaan naskah selesai (${parsedScenes.size} adegan × ${sceneDurationSec}s)."
                },
                estimatedSeconds = parsedScenes.sumOf { it.durationSec }.coerceAtLeast(totalSeconds),
                scenes = parsedScenes,
                masterVisualAnchor = masterAnchor,
                cliffhangerSummary = cliffhangerText,
                seriesTitle = if (isDrama) dramaSeriesProfile.seriesTitle else "",
                episodeTitle = resolvedEpTitle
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
            script.masterVisualAnchor.ifBlank { defaultAnchor(audienceTarget, storyGenre, isDrama) }
        }

        if (script.scenes.size == safeSceneCount) {
            val preserved = script.scenes.mapIndexed { idx, scene ->
                val sceneNum = idx + 1
                val builtPrompt = if (isDrama) {
                    val effectiveProfile = dramaSeriesProfile.copy(
                        characterBible = masterAnchor,
                        mainLocation = dramaSeriesProfile.mainLocation.ifBlank { masterAnchor }
                    )
                    buildDramaCinematicVisualPrompt(
                        rawActionPrompt = scene.visualPrompt,
                        dramaProfile = effectiveProfile,
                        castInScene = scene.castInScene,
                        backgroundExtras = scene.backgroundExtras,
                        dialogAktor = scene.dialogAktor,
                        sceneIndex = sceneNum,
                        audienceTarget = audienceTarget,
                        aspectRatio = aspectRatio,
                        storyGenre = storyGenre,
                        voEnabled = scene.voEnabled
                    )
                } else {
                    buildConsistentVisualPrompt(
                        rawPrompt = scene.visualPrompt,
                        masterVisualAnchor = masterAnchor,
                        sceneIndex = sceneNum,
                        audienceTarget = audienceTarget,
                        aspectRatio = aspectRatio,
                        storyGenre = storyGenre,
                        isDramaSeries = false
                    )
                }
                scene.copy(
                    sceneIndex = sceneNum,
                    timeWindow = defaultTimeWindow(sceneNum, sceneDurationSec),
                    durationSec = sceneDurationSec,
                    visualPrompt = builtPrompt,
                    referenceType = resolveSceneReferenceType(
                        sceneIndex = sceneNum,
                        contentGoal = contentGoal,
                        hasModelPhoto = hasModelPhoto,
                        productPhotoCount = productPhotoCount
                    ),
                    cameraShotLabel = if (isDrama) DramaCameraShot.resolveForScene(sceneNum).badgeLabel else scene.cameraShotLabel
                )
            }
            return@withContext Result.success(preserved to buildSrt(preserved))
        }

        if (useDemoMode) {
            val demoResult = demoScenes(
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
            return@withContext Result.success(demoResult to buildSrt(demoResult))
        }
        if (!hasApiKey) {
            return@withContext Result.failure(
                IllegalStateException("GEMINI_API_KEY belum tersedia untuk membuat paket produksi live.")
            )
        }

        val isEnglish = audienceTarget == AudienceTarget.GLOBAL_ENGLISH
        val totalSeconds = safeSceneCount * sceneDurationSec
        val keywords = visualStyleKeywords(audienceTarget, storyGenre, isDrama)

        val prompt = """
            Generate EXACTLY $safeSceneCount ${aspectRatio.code} Meta AI video scenes ($sceneDurationSec seconds each, total $totalSeconds seconds) for:
            Niche: "$niche", Idea: "${idea.title}", Master Visual Anchor: "$masterAnchor".
            Language for voiceOverLine & roleLabel: ${if (isEnglish) "100% NATIVE ENGLISH (zero Indonesian)" else "Natural Bahasa Indonesia"}.
            VisualPrompt: MUST be English prompt starting with "${aspectRatio.promptPrefix}", including the exact Master Visual Anchor, ending with "$keywords, $CLEAN_FRAME_NEGATIVE_REGULAR".
            Reply ONLY with a JSON array of $safeSceneCount objects:
            [{"sceneIndex":1,"timeWindow":"${defaultTimeWindow(1, sceneDurationSec)}","roleLabel":"${if (isDrama) "Hook Konflik" else "Hook"}","visualPrompt":"...","voiceOverLine":"...","durationSec":$sceneDurationSec}]
        """.trimIndent()

        runCatching {
            val raw = callGeminiJson(prompt, useGoogleSearch = false, temperature = 1.25, topP = 0.95)
            val cleaned = extractJsonArray(raw)
            val arr = JSONArray(cleaned)
            if (arr.length() == 0) {
                throw IllegalStateException("Respons paket adegan Gemini kosong. Silakan coba lagi.")
            }
            val parsed = buildList {
                for (i in 0 until minOf(arr.length(), safeSceneCount)) {
                    val obj = arr.getJSONObject(i)
                    val sceneNum = i + 1
                    val vo = obj.optString("voiceOverLine").trim()
                    val vp = obj.optString("visualPrompt").trim()
                    if (vo.isBlank() || vp.isBlank()) {
                        throw IllegalStateException("Data adegan $sceneNum dari Gemini tidak lengkap.")
                    }
                    add(
                        ScenePrompt(
                            sceneIndex = sceneNum,
                            timeWindow = defaultTimeWindow(sceneNum, sceneDurationSec),
                            visualPrompt = ensureStyledPrompt(vp, audienceTarget, aspectRatio, storyGenre, isDrama),
                            voiceOverLine = vo,
                            durationSec = sceneDurationSec,
                            roleLabel = obj.optString("roleLabel").ifBlank { if (sceneNum == 1) "Hook" else "Adegan $sceneNum" },
                            referenceType = resolveSceneReferenceType(sceneNum, contentGoal, hasModelPhoto, productPhotoCount),
                            voEnabled = !isDrama
                        )
                    )
                }
            }
            if (parsed.size < safeSceneCount) {
                throw IllegalStateException("Gemini hanya mengembalikan ${parsed.size}/$safeSceneCount adegan. Silakan coba lagi.")
            }
            parsed to buildSrt(parsed)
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
        if (useDemoMode) {
            return@withContext Result.success(
                demoCaptions(niche, contentGoal, salesBrief, audienceTarget, idea, storyGenre, dramaSeriesProfile)
            )
        }
        if (!hasApiKey) {
            return@withContext Result.failure(
                IllegalStateException("GEMINI_API_KEY belum tersedia untuk membuat caption live.")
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
                throw IllegalStateException("Gemini mengembalikan caption kosong. Silakan coba lagi.")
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
            val apiKey = resolveApiKey()
            if (apiKey.isBlank()) throw IllegalStateException("GEMINI_API_KEY belum tersedia. Silakan masukkan API Key Gemini.")
            val cleanScript = voiceOverText.trim()
            if (cleanScript.isBlank()) throw IllegalArgumentException("Teks Voice Over kosong.")

            val deliveryDirection = if (audienceTarget == AudienceTarget.GLOBAL_ENGLISH) {
                "Read the following English drama narration with a warm, deep, natural human storyteller voice, rich emotion, dramatic breath pauses, and absolutely no robotic tone (${storyGenre.ttsMoodEn}):\n\n$cleanScript"
            } else {
                "Bacakan narasi Bahasa Indonesia berikut dengan suara pencerita drama yang hangat, dalam, natural, penuh emosi, berjeda dramatis (${storyGenre.ttsMoodId}), dan sama sekali tidak terdengar seperti robot:\n\n$cleanScript"
            }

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

            val payloadBytes = bodyJson.toString().toByteArray(Charsets.UTF_8)
            var lastTtsModel = TTS_MODEL_FALLBACK_CHAIN.first()
            var responseCode = 0
            var rawBody = ""

            for ((idx, ttsModel) in TTS_MODEL_FALLBACK_CHAIN.withIndex()) {
                lastTtsModel = ttsModel
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$ttsModel:generateContent?key=$apiKey"
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 25000
                    doInput = true
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }

                val (code, body) = try {
                    connection.outputStream.use { os ->
                        os.write(payloadBytes)
                        os.flush()
                    }
                    val respCode = connection.responseCode
                    val stream = if (respCode in 200..299) connection.inputStream else connection.errorStream
                    val respBody = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                    respCode to respBody
                } finally {
                    connection.disconnect()
                }

                responseCode = code
                rawBody = body
                if (responseCode in 200..299) {
                    break
                }
                val isRetryableFallback = responseCode == 404 ||
                    responseCode == 429 ||
                    rawBody.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
                    rawBody.contains("Quota exceeded", ignoreCase = true) ||
                    rawBody.contains("rate limit", ignoreCase = true) ||
                    rawBody.contains("NOT_FOUND", ignoreCase = true) ||
                    rawBody.contains("no longer available", ignoreCase = true)
                if (!isRetryableFallback || idx == TTS_MODEL_FALLBACK_CHAIN.lastIndex) {
                    break
                }
            }

            if (responseCode !in 200..299) {
                throw IllegalStateException("Gemini TTS error ($responseCode, model: $lastTtsModel): ${rawBody.take(180)}")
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
            val dataObj = inlineData
                ?: throw IllegalStateException("Audio inlineData tidak ditemukan di respons Gemini TTS.")
            val base64Audio = dataObj.getString("data")
            val resolvedMimeType = dataObj.optString("mimeType", "audio/L16;rate=24000")
            val decodedBytes = Base64.decode(base64Audio, Base64.DEFAULT)
            if (decodedBytes.isEmpty()) {
                throw IllegalStateException("Data audio Gemini TTS kosong.")
            }

            val isAlreadyWav = decodedBytes.size >= 4 &&
                decodedBytes[0] == 'R'.code.toByte() &&
                decodedBytes[1] == 'I'.code.toByte() &&
                decodedBytes[2] == 'F'.code.toByte() &&
                decodedBytes[3] == 'F'.code.toByte()

            val finalBytes = if (isAlreadyWav || resolvedMimeType.contains("wav", ignoreCase = true)) {
                decodedBytes
            } else {
                val sampleRate = Regex("rate=(\\d+)").find(resolvedMimeType)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000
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
        topP: Double = 0.95,
        maxOutputTokens: Int = 4096,
        forceJsonMime: Boolean = true,
        readTimeoutMs: Int = 25000
    ): String {
        val apiKey = resolveApiKey()
        if (apiKey.isBlank()) {
            throw IllegalStateException("GEMINI_API_KEY belum tersedia. Silakan masukkan API Key Gemini atau aktifkan Mode Demo.")
        }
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
            if (useGoogleSearch) {
                put(
                    "tools",
                    JSONArray().put(JSONObject().put("google_search", JSONObject()))
                )
            }
            put(
                "generationConfig",
                JSONObject().apply {
                    if (!useGoogleSearch && forceJsonMime) {
                        put("responseMimeType", "application/json")
                    }
                    put("temperature", temperature)
                    put("topP", topP)
                    put("maxOutputTokens", maxOutputTokens)
                }
            )
        }
        val payloadBytes = bodyJson.toString().toByteArray(Charsets.UTF_8)

        fun executeRequestOnce(modelName: String): Pair<Int, String> {
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=$apiKey"
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = readTimeoutMs
                doInput = true
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            return try {
                connection.outputStream.use { os ->
                    os.write(payloadBytes)
                    os.flush()
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                code to body
            } finally {
                connection.disconnect()
            }
        }

        fun isServerBusyOrRateLimit(code: Int, body: String): Boolean {
            val lower = body.lowercase()
            return code == 429 || code == 503 || code == 500 || code == 502 || code == 504 ||
                lower.contains("resource_exhausted") ||
                lower.contains("quota exceeded") ||
                lower.contains("rate limit") ||
                lower.contains("high demand") ||
                lower.contains("overloaded") ||
                lower.contains("unavailable") ||
                lower.contains("server error")
        }

        fun isModelNotFound(code: Int, body: String): Boolean {
            val lower = body.lowercase()
            return code == 404 ||
                lower.contains("not_found") ||
                lower.contains("no longer available") ||
                lower.contains("is not found for api version")
        }

        var lastTriedModel = PRIMARY_TEXT_MODEL
        var finalCode = 0
        var finalRawBody = ""

        for ((idx, modelName) in TEXT_MODEL_FALLBACK_CHAIN.withIndex()) {
            lastTriedModel = modelName
            var success = false
            var attempt = 0
            val maxAttempts = 3

            while (attempt < maxAttempts && !success) {
                attempt++
                val (code, body) = executeRequestOnce(modelName)
                finalCode = code
                finalRawBody = body

                if (finalCode in 200..299) {
                    success = true
                    break
                }

                val shouldRetryOrFallback = isModelNotFound(finalCode, finalRawBody) || isServerBusyOrRateLimit(finalCode, finalRawBody)
                if (!shouldRetryOrFallback) {
                    break
                }

                if (attempt < maxAttempts) {
                    // Exponential backoff retry: 2s on 1st retry, 4s on 2nd retry
                    val backoffMs = if (attempt == 1) 2_000L else 4_000L
                    runCatching { Thread.sleep(backoffMs) }
                }
            }

            if (success) {
                break
            }

            val shouldMoveToNextModel = isModelNotFound(finalCode, finalRawBody) || isServerBusyOrRateLimit(finalCode, finalRawBody)
            if (!shouldMoveToNextModel || idx == TEXT_MODEL_FALLBACK_CHAIN.lastIndex) {
                break
            }

            // Jeda antar model cadangan
            runCatching { Thread.sleep(1_500L) }
        }

        if (finalCode !in 200..299) {
            val userError = when {
                isServerBusyOrRateLimit(finalCode, finalRawBody) ->
                    "Server Gemini sedang mengalami lonjakan trafik tinggi (Error 503 / High Demand). Sistem telah mencoba otomatis dengan backoff dan model cadangan (${TEXT_MODEL_FALLBACK_CHAIN.joinToString(" → ")}). Silakan tunggu 15–30 detik lalu coba lagi, atau aktifkan Mode Demo."
                finalCode == 401 || finalCode == 403 ->
                    "API Key Gemini tidak valid atau akses ditolak ($finalCode). Periksa API Key Anda di badge status pojok kanan atas."
                isModelNotFound(finalCode, finalRawBody) ->
                    "Model Gemini (${TEXT_MODEL_FALLBACK_CHAIN.joinToString(", ")}) tidak ditemukan (404): ${finalRawBody.take(140)}"
                else ->
                    "Gagal menghubungi Gemini API ($finalCode, model: $lastTriedModel): ${finalRawBody.take(160)}"
            }
            throw IllegalStateException(userError)
        }
        val root = JSONObject(finalRawBody)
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

    private fun stripMarkdownCodeFences(raw: String): String {
        return raw
            .replace(Regex("```(?:json|JSON)?\\s*"), "")
            .replace("```", "")
            .trim()
    }

    private fun extractJsonArray(raw: String): String {
        val clean = stripMarkdownCodeFences(raw)
        val start = clean.indexOf('[')
        val end = clean.lastIndexOf(']')
        return if (start >= 0 && end > start) clean.substring(start, end + 1) else clean
    }

    private fun extractJsonObject(raw: String): String {
        val clean = stripMarkdownCodeFences(raw)
        val start = clean.indexOf('{')
        val end = clean.lastIndexOf('}')
        return if (start >= 0 && end > start) clean.substring(start, end + 1) else clean
    }

    fun buildSrt(scenes: List<ScenePrompt>): String {
        var currentSec = 0
        val sb = StringBuilder()
        scenes.forEachIndexed { idx, scene ->
            val startStr = formatSrtTime(currentSec)
            currentSec += scene.durationSec.coerceAtLeast(5)
            val endStr = formatSrtTime(currentSec)
            val line = when {
                scene.voEnabled && scene.narasiVo.isNotBlank() -> scene.narasiVo
                scene.dialogAktor.isNotBlank() -> scene.dialogAktor
                else -> scene.voiceOverLine
            }
            sb.appendLine("${idx + 1}")
            sb.appendLine("$startStr --> $endStr")
            sb.appendLine(line)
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
        targetEpisode: Int,
        seedHint: String = "",
        previousCastExclusionHint: String = ""
    ): DramaSeriesProfile {
        val isEnglish = audienceTarget == AudienceTarget.GLOBAL_ENGLISH
        val rawSeed = (System.currentTimeMillis() xor UUID.randomUUID().mostSignificantBits xor seedHint.hashCode().toLong()) and 0x7FFFFFFFL
        val castPools = when (storyGenre) {
            StoryGenre.ANIMATION_3D -> listOf(
                listOf("Koko (Lead 1, animated 3D hero, spiky auburn hair, teal vest over cream knit)", "Mira (Lead 2, bright amber eyes, braided chestnut hair, satchel)", "Kapten Aris (Supporting mentor, silver beard, navy explorer coat)"),
                listOf("Nino (Lead 1, animated 3D inventor, round goggles, indigo jacket)", "Lili (Lead 2, starry hairpins, coral poncho over denim)", "Guru Toba (Supporting, warm smile, olive coat)"),
                listOf("Dito (Lead 1, cheerful 3D explorer, messy dark curls, mustard hoodie)", "Zizi (Lead 2, neat bob hair, turquoise scarf)", "Kakek Bima (Supporting, brass monocle, brown vest)"),
                listOf("Piko (Lead 1, curious young apprentice, copper goggles, forest hoodie)", "Tara (Lead 2, wavy amber hair, sky-blue artisan apron)", "Oma Siska (Supporting clockmaker, silver bun, burgundy shawl)"),
                listOf("Gala (Lead 1, brave starlight courier, short indigo hair, saffron cape)", "Kiki (Lead 2, braided dark hair, mint pilot jacket)", "Pak Bram (Supporting stationmaster, bushy mustache, slate uniform)")
            )
            StoryGenre.ACTION -> listOf(
                listOf("Kael (Lead 1, mid-20s, sharp jawline, tactical charcoal utility jacket)", "Raya (Lead 2, late 20s, tied-back dark hair, olive field jacket)", "Vance (Antagonist, mid-30s, sleek dark trench coat)"),
                listOf("Reno (Lead 1, late 20s, cropped dark hair, matte black field vest)", "Kirana (Lead 2, mid-20s, high ponytail, slate grey zip jacket)", "Bram (Antagonist, early 40s, tailored charcoal suit)"),
                listOf("Zane (Lead 1, mid-20s, short fade, navy tactical bomber)", "Tessa (Lead 2, late 20s, dark jacket over crimson top)", "Viktor (Antagonist, 40s, dark leather coat)"),
                listOf("Damar (Lead 1, late 20s, buzz cut, olive cargo jacket over grey tee)", "Sena (Lead 2, mid-20s, sleek bun, matte navy windbreaker)", "Arman (Antagonist, late 30s, black double-breasted coat)"),
                listOf("Gibran (Lead 1, 30yo, rugged stubble, brown leather field jacket)", "Nadia (Lead 2, 27yo, dark bob hair, charcoal tactical parka)", "Reza (Antagonist, 42yo, tailored graphite suit)")
            )
            StoryGenre.HORROR -> listOf(
                listOf("Tari (Lead 1, early 20s, dark ponytail, beige trench coat over burgundy knit)", "Reza (Lead 2, mid-20s, dark denim jacket over grey hoodie)", "Pak Wira (Supporting guard, 50s, dark uniform jacket)"),
                listOf("Alin (Lead 1, mid-20s, shoulder-length black hair, sage cardigan)", "Faris (Lead 2, late 20s, charcoal windbreaker, flashlight)", "Bu Ningsih (Supporting caretaker, 50s, dark shawl)"),
                listOf("Vina (Lead 1, early 20s, tied-back hair, cream wool sweater)", "Ilham (Lead 2, mid-20s, dark flannel shirt)", "Pak Herman (Supporting, late 40s, brown utility jacket)"),
                listOf("Maira (Lead 1, mid-20s, loose dark waves, charcoal cardigan over ivory blouse)", "Yoga (Lead 2, late 20s, olive field coat over black tee)", "Mbah Darso (Supporting custodian, 60s, faded batik vest)"),
                listOf("Klara (Lead 1, 24yo, sleek dark bob, slate turtleneck)", "Bayu (Lead 2, 28yo, dark corduroy jacket)", "Bu Ratna (Supporting archivist, 52yo, maroon knit shawl)")
            )
            StoryGenre.KDRAMA -> listOf(
                listOf("Min-ho (Lead 1, late 20s, neat parted hair, charcoal blazer over ivory shirt)", "Yoo-jin (Lead 2, mid-20s, layered dark hair, camel trench coat)", "Kang-min (Antagonist, early 30s, tailored navy suit)"),
                listOf("Do-hyun (Lead 1, late 20s, soft wavy dark hair, slate wool overcoat)", "Hye-jin (Lead 2, mid-20s, sleek low bun, cream silk blouse)", "Min-seo (Antagonist, late 20s, crimson structured blazer)"),
                listOf("Jae-min (Lead 1, mid-20s, clean side-parted hair, dark espresso coat)", "Eun-bi (Lead 2, mid-20s, soft bangs, pastel ivory cardigan)", "Seok-jin (Antagonist, mid-30s, black turtleneck and grey blazer)"),
                listOf("Si-woo (Lead 1, 29yo, tousled dark hair, beige double-breasted coat)", "Ha-neul (Lead 2, 26yo, silky long hair, sage tailored blouse)", "Dong-ha (Antagonist, 36yo, pinstripe charcoal suit)"),
                listOf("Hyun-woo (Lead 1, 31yo, clean undercut, midnight navy suit)", "Soo-ah (Lead 2, 25yo, warm chestnut waves, champagne satin blouse)", "Joon-hyuk (Antagonist, 34yo, black tailored overcoat)")
            )
            StoryGenre.COMEDY -> listOf(
                listOf("Tio (Lead 1, mid-20s, round glasses, mint cardigan over striped shirt)", "Melly (Lead 2, mid-20s, messy bun, yellow blazer over white tee)", "Pak Rudi (Supporting boss, 40s, crisp white shirt with loosened tie)"),
                listOf("Beni (Lead 1, late 20s, curly hair, sky-blue oxford shirt)", "Cici (Lead 2, mid-20s, short bob, coral knit sweater)", "Bu Asti (Supporting, late 30s, beige blazer)"),
                listOf("Ojan (Lead 1, mid-20s, neat hair, olive overshirt)", "Nisa (Lead 2, mid-20s, dark ponytail, denim jacket)", "Mas Dodi (Supporting, 30s, striped polo shirt)"),
                listOf("Panji (Lead 1, 26yo, expressive grin, mustard hoodie under denim vest)", "Sinta (Lead 2, 25yo, twin hair clips, lavender cardigan)", "Koh Anton (Supporting landlord, 48yo, floral batik shirt)"),
                listOf("Gilang (Lead 1, 28yo, crooked tie, sage chino vest)", "Vivi (Lead 2, 24yo, curly ponytail, terracotta blouse)", "Ibu Linda (Supporting HR, 41yo, crisp teal blazer)")
            )
            StoryGenre.DRAMA_ID -> listOf(
                listOf("Ardi (Lead 1, late 20s, short neat hair, dark navy linen shirt)", "Sekar (Lead 2, mid-20s, sleek low bun, sage blouse over cream trousers)", "Prasetyo (Antagonist, late 40s, tailored charcoal batik outer)"),
                listOf("Bagas (Lead 1, late 20s, clean textured hair, slate grey button-down)", "Cinta (Lead 2, mid-20s, shoulder-length dark hair, ivory blazer)", "Bu Widya (Antagonist, late 40s, maroon kebaya modern outer)"),
                listOf("Fajar (Lead 1, mid-20s, neat side-parted hair, espresso overshirt)", "Ayu (Lead 2, mid-20s, neat dark hair, olive tunic)", "Pak Suryo (Antagonist, 50s, crisp white shirt and dark vest)"),
                listOf("Galih (Lead 1, 30yo, clean fade, camel overshirt over white tee)", "Nadia (Lead 2, 27yo, wavy dark hair, dusty rose tailored blouse)", "Pak Gunawan (Antagonist, 52yo, dark bronze batik blazer)"),
                listOf("Davin (Lead 1, 29yo, neat parted hair, forest green collar shirt)", "Mawar (Lead 2, 26yo, low ponytail, pearl-white silk blouse)", "Ibu Ratih (Antagonist, 49yo, emerald structured outer)")
            )
        }
        val titlePools = if (isEnglish) {
            when (storyGenre) {
                StoryGenre.KDRAMA -> listOf("Rain Over Hangang Bridge", "The Second Contract", "After Last Train", "The Penthouse Ledger", "Midnight Alibi")
                StoryGenre.ACTION -> listOf("Redline Protocol", "Midnight Extraction", "Zero Hour Signal", "Iron Vault Breach", "Ghost Courier")
                StoryGenre.HORROR -> listOf("Basement Ward 9", "The Unanswered Knock", "Dead Frequency", "Room 404 Mirror", "The Silent Watchman")
                StoryGenre.ANIMATION_3D -> listOf("The Brass Compass Guild", "Skyport Lanterns", "Orbit Workshop", "Cloudmill Inventors", "Starlight Post")
                StoryGenre.COMEDY -> listOf("Wrong Desk, Right Boss", "Office Espresso War", "Roommate NDA", "Intern Takes Charge", "Budget Wedding Chaos")
                StoryGenre.DRAMA_ID -> listOf("The Boardroom Letter", "Witness at Table Three", "Midnight Power of Attorney", "The Unsent Envelope", "Price of Loyalty")
            }
        } else {
            when (storyGenre) {
                StoryGenre.KDRAMA -> listOf("Hujan di Atas Jembatan", "Kontrak Kedua Malam Ini", "Kereta Terakhir Jam Dua Belas", "Catatan Lantai Penthouse", "Alibi Tengah Malam")
                StoryGenre.ACTION -> listOf("Protokol Garis Merah", "Evakuasi Tengah Malam", "Sandi Nol Jam", "Celah Brankas Besi", "Kurir Bayangan")
                StoryGenre.HORROR -> listOf("Bangsal Bawah Sembilan", "Ketukan Tanpa Nama", "Frekuensi Mati", "Cermin Kamar 404", "Penjaga Shift Malam")
                StoryGenre.ANIMATION_3D -> listOf("Kompas Kuningan Ajaib", "Lentera Pelabuhan Langit", "Bengkel Bintang", "Penjaga Kincir Awan", "Pos Cahaya Bintang")
                StoryGenre.COMEDY -> listOf("Salah Meja Bos Baru", "Perang Kopi Kantor", "Kontrakan Dua Aturan", "Magang Rasa Direktur", "Panik Catering Dadakan")
                StoryGenre.DRAMA_ID -> listOf("Rahasia di Balik Undangan", "Saksi Meja Nomor Tiga", "Surat Kuasa Malam Itu", "Amplop Tanpa Pengirim", "Harga Sebuah Janji")
            }
        }

        val excludedLower = previousCastExclusionHint.lowercase()
        val nonCollidingIndices = castPools.indices.filter { idx ->
            val namesInPool = castPools[idx].map { it.substringBefore("(").trim().lowercase() }
            val titleInPool = titlePools.getOrElse(idx) { "" }.lowercase()
            namesInPool.none { n -> n.length >= 3 && excludedLower.contains(n) } &&
                (titleInPool.isBlank() || !excludedLower.contains(titleInPool))
        }
        val chosenIdx = if (nonCollidingIndices.isNotEmpty()) {
            nonCollidingIndices[(rawSeed % nonCollidingIndices.size).toInt()]
        } else {
            (rawSeed % castPools.size).toInt()
        }
        val defaultTitle = titlePools.getOrElse(chosenIdx) { titlePools.first() }
        val title = if (isNextEpisode && seriesProfile.seriesTitle.isNotBlank()) {
            seriesProfile.seriesTitle
        } else {
            defaultTitle
        }
        val defaultCast = castPools[chosenIdx]
        val defaultLocation = when (storyGenre) {
            StoryGenre.ANIMATION_3D -> "glowing skyport clocktower workshop with floating golden dust and brass gears"
            StoryGenre.ACTION -> "rain-slicked underground parking deck lit by flickering cyan and amber fluorescent tubes"
            StoryGenre.HORROR -> "dimly lit heritage hospital corridor with pale green walls and emergency red exit light"
            StoryGenre.KDRAMA -> "warm glass-walled corner bistro in Seoul overlooking wet city street lights at dusk"
            StoryGenre.COMEDY -> "bright modern creative office pantry with sunlit windows and coffee counter"
            StoryGenre.DRAMA_ID -> "warm sunlit Indonesian family dining-study room with teak furniture and tall glass doors"
        }
        val finalCast = if (isNextEpisode && seriesProfile.castMembers.isNotEmpty()) {
            seriesProfile.castMembers
        } else {
            defaultCast
        }
        val finalLocation = if (isNextEpisode && seriesProfile.mainLocation.isNotBlank()) {
            seriesProfile.mainLocation
        } else {
            defaultLocation
        }
        val bible = if (isNextEpisode && seriesProfile.characterBible.isNotBlank()) {
            seriesProfile.characterBible
        } else {
            "Cast: ${finalCast.joinToString("; ")}. Location: $finalLocation"
        }
        val synopsis = if (isNextEpisode) {
            val prev = seriesProfile.lastCliffhangerSummary.ifBlank {
                if (isEnglish) "the sudden confession in front of everyone" else "pengakuan mendadak di depan semua orang"
            }
            if (isEnglish) {
                "Picking up 1 second after Episode ${targetEpisode - 1} ended ($prev), an unexpected witness exposes hidden proof before midnight."
            } else {
                "Melanjutkan tepat 1 detik setelah Episode ${targetEpisode - 1} berakhir ($prev), saksi kunci muncul membawa bukti yang membalikkan keadaan."
            }
        } else {
            if (isEnglish) {
                "A quiet evening turns upside down when an unexpected message reveals a secret agreement among three close confidants."
            } else {
                "Pertemuan malam yang tampak tenang mendadak pecah saat pesan rahasia terbongkar di hadapan tiga tokoh utama."
            }
        }
        return DramaSeriesProfile(
            seriesTitle = title,
            episodeNumber = targetEpisode,
            synopsis = synopsis,
            characterBible = bible,
            lastCliffhangerSummary = if (isNextEpisode) "" else seriesProfile.lastCliffhangerSummary,
            mainLocation = finalLocation,
            castMembers = finalCast,
            includeBackgroundExtras = seriesProfile.includeBackgroundExtras
        )
    }

    private fun demoMasterStoryBlueprint(
        niche: String,
        storyGenre: StoryGenre,
        audienceTarget: AudienceTarget,
        customIdeaInput: String,
        existingProfile: DramaSeriesProfile,
        previousCastExclusionHint: String = ""
    ): MasterStoryBlueprint {
        val baseBible = demoDramaBible(
            seriesProfile = DramaSeriesProfile(includeBackgroundExtras = existingProfile.includeBackgroundExtras),
            storyGenre = storyGenre,
            audienceTarget = audienceTarget,
            isNextEpisode = false,
            targetEpisode = 1,
            seedHint = customIdeaInput,
            previousCastExclusionHint = previousCastExclusionHint
        )
        val isEnglish = audienceTarget == AudienceTarget.GLOBAL_ENGLISH
        val resolvedTitle = baseBible.seriesTitle
        val resolvedLoc = baseBible.mainLocation
        val resolvedCast = baseBible.castMembers
        val resolvedBible = "Cast: ${resolvedCast.joinToString("; ")}. Location: $resolvedLoc"
        val mainPremise = customIdeaInput.trim().ifBlank {
            if (isEnglish) {
                "A 90-minute vertical drama chronicling betrayal, hidden identity, and hard-won justice in \"$resolvedTitle\" ($niche)."
            } else {
                "Serial drama 90 menit tentang pengkhianatan, bukti rahasia, dan pembalasan elegan dalam \"$resolvedTitle\"."
            }
        }
        val lead1 = resolvedCast.firstOrNull()?.substringBefore("(")?.trim().orEmpty().ifBlank { "Tokoh Utama 1" }
        val lead2 = resolvedCast.getOrNull(1)?.substringBefore("(")?.trim().orEmpty().ifBlank { "Tokoh Utama 2" }
        val antagonist = resolvedCast.getOrNull(2)?.substringBefore("(")?.trim().orEmpty().ifBlank { "Antagonis" }

        val episodes = (1..90).map { ep ->
            val actLabel = resolveDramaActLabel(ep)
            val (core, cliff) = if (isEnglish) {
                when (ep) {
                    1 -> "Introduces $lead1 and $lead2's long-standing bond before a hidden contract exposes $antagonist's secret plot." to
                        "$lead2 drops the folder as footsteps echo outside the locked door."
                    in 2..20 -> "Episode $ep deepens the early conflict as $lead1 and $lead2 trace missing records while $antagonist sets a trap." to
                        "$antagonist smiles from the doorway holding a forged receipt."
                    in 21..45 -> "Episode $ep escalates the betrayal when a trusted ally flips sides and puts $lead1's family at risk." to
                        "A midnight voice note reveals who really signed the transfer."
                    in 46..75 -> "Episode $ep delivers a major reversal as $lead2 turns $antagonist's own evidence against him in public." to
                        "$antagonist frantically tries to delete the backup drive too late."
                    in 76..89 -> "Episode $ep races toward final reckoning as allies close every escape route around $antagonist." to
                        "The final witness steps into the main room with original documents."
                    else -> "Episode 90 delivers complete closure: all hidden truths are exposed, justice is restored, and $lead1 and $lead2 begin anew." to
                        "FINALE (TAMAT): Peace returns as the door opens to morning sunlight."
                }
            } else {
                when (ep) {
                    1 -> "Memperkenalkan hubungan dekat $lead1 dan $lead2 sebelum sebuah amplop rahasia membongkar rencana $antagonist malam itu." to
                        "$lead2 tertegun menatap bukti saat langkah kaki $antagonist terdengar di depan pintu."
                    in 2..20 -> "Episode $ep menelusuri awal konflik ketika $lead1 dan $lead2 menemukan kejanggalan dokumen yang sengaja disembunyikan $antagonist." to
                        "$antagonist muncul membawa surat kuasa palsu yang membuat semua orang terdiam."
                    in 21..45 -> "Episode $ep memicu eskalasi pengkhianatan saat orang kepercayaan berbalik menekan posisi $lead1 dan $lead2." to
                        "Sebuah rekaman suara tengah malam membongkar siapa dalang sebenarnya di balik tanda tangan itu."
                    in 46..75 -> "Episode $ep menghadirkan plot twist pembalasan ketika $lead2 membalikkan bukti milik $antagonist di hadapan saksi penting." to
                        "$antagonist panik melihat salinan dokumen asli justru tampil di layar utama."
                    in 76..89 -> "Episode $ep memasuki babak klimaks saat semua jalur pelarian $antagonist tertutup dan saksi kunci hadir memberi kesaksian." to
                        "Berkas terakhir diletakkan di atas meja tepat sebelum keputusan final dibacakan."
                    else -> "Episode 90 menjadi penutup tuntas: seluruh kebenaran terbongkar, $antagonist menerima akibatnya, dan $lead1 serta $lead2 melangkah ke babak hidup baru." to
                        "TAMAT: Cahaya pagi masuk ke ruangan saat lembaran baru dimulai dengan tenang."
                }
            }
            val epTitleDemo = if (isEnglish) {
                when (ep) {
                    1 -> "The Night Everything Changed"
                    in 2..20 -> "Hidden Records in the Vault"
                    in 21..45 -> "Betrayal Behind Closed Doors"
                    in 46..75 -> "The Evidence Reversal"
                    in 76..89 -> "No Escape Left"
                    else -> "Truth and Justice Restored"
                }
            } else {
                when (ep) {
                    1 -> "Malam Pengkhianatan Pertama"
                    in 2..20 -> "Jejak Dokumen Tersembunyi"
                    in 21..45 -> "Pengkhianatan Orang Terdekat"
                    in 46..75 -> "Pembalikan Bukti Rahasia"
                    in 76..89 -> "Detik Menuju Kebenaran"
                    else -> "Akhir dari Segala Dusta"
                }
            }
            DramaEpisodeOutline(
                episodeNumber = ep,
                episodeTitle = epTitleDemo,
                actLabel = actLabel,
                coreSummary = core,
                cliffhanger = cliff,
                status = EpisodeProductionStatus.BELUM_DIBUAT
            )
        }

        val finalLocations = resolveBlueprintLocations(
            mainLocation = resolvedLoc,
            explicitLocations = emptyList(),
            storyGenre = storyGenre,
            isEnglish = isEnglish
        )
        val draftBlueprint = MasterStoryBlueprint(
            seriesTitle = resolvedTitle,
            mainPremise = mainPremise,
            characterBible = resolvedBible,
            mainLocation = resolvedLoc,
            locations = finalLocations,
            castMembers = resolvedCast,
            genreName = storyGenre.name,
            totalEpisodes = 90,
            episodes = episodes,
            createdAtMillis = System.currentTimeMillis()
        )
        return draftBlueprint.copy(
            masterVisualAssets = buildMasterVisualAssetsForBlueprint(draftBlueprint)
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

        val demoEpTitle = if (contentGoal == ContentGoal.DRAMA_SERIES) {
            idea.title.substringAfter(":", "").trim().ifBlank {
                if (epNum <= 1) {
                    if (isEnglish) "The Night Everything Changed" else "Malam Pengkhianatan Pertama"
                } else {
                    if (isEnglish) "Unfinished Confrontation" else "Konfrontasi yang Tertunda"
                }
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
            cliffhangerSummary = cliff,
            seriesTitle = dramaSeriesProfile.seriesTitle,
            episodeTitle = demoEpTitle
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
                isDrama && isEnglish -> listOf("Conflict Hook", "Escalation 1", "Escalation 2", "Turning Point / Betrayal", "Climax Reveal", "Cliffhanger")[idx - 1]
                isDrama -> listOf("Hook Konflik", "Eskalasi 1", "Eskalasi 2", "Titik Balik / Pengkhianatan", "Klimaks Pengakuan", "Cliffhanger")[idx - 1]
                isHook -> "Hook"
                isCta -> "CTA"
                isEnglish && contentGoal == ContentGoal.SALES_AFFILIATE -> listOf("Pain & Solution", "Product Demo", "Real Proof", "Daily Outcome", "Comparison", "Value Recap")[(idx - 2) % 6]
                isEnglish -> listOf("Core Problem", "Step 1", "Step 2", "Real Proof", "Daily Result", "Pro Tip")[(idx - 2) % 6]
                contentGoal == ContentGoal.SALES_AFFILIATE -> listOf("Masalah & Solusi", "Demonstrasi Produk", "Bukti Nyata", "Hasil Harian", "Perbandingan", "Nilai Tambah")[(idx - 2) % 6]
                else -> listOf("Masalah Umum", "Langkah 1", "Langkah 2", "Bukti Nyata", "Hasil Harian", "Tips Tambahan")[(idx - 2) % 6]
            }

            val activeCastNames = dramaSeriesProfile.castMembers
                .map { it.substringBefore("(").trim() }
                .filter { it.isNotBlank() }
                .ifEmpty {
                    when (storyGenre) {
                        StoryGenre.KDRAMA -> listOf("Ji-hoon", "Seo-yeon", "Tae-oh")
                        StoryGenre.ACTION -> listOf("Kael", "Raya", "Vance")
                        StoryGenre.HORROR -> listOf("Tari", "Reza", "Pak Wira")
                        StoryGenre.ANIMATION_3D -> listOf("Koko", "Mira", "Kapten Aris")
                        StoryGenre.COMEDY -> listOf("Tio", "Melly", "Pak Rudi")
                        StoryGenre.DRAMA_ID -> listOf("Raka", "Laras", "Hendra")
                    }
                }
            val n1 = activeCastNames.getOrElse(0) { "Tokoh 1" }
            val n2 = activeCastNames.getOrElse(1) { "Tokoh 2" }
            val n3 = activeCastNames.getOrElse(2) { "Tokoh 3" }
            val dramaDialogsId = listOf(
                if (epNum >= 2) {
                    "$n1: 'Jangan diam saja—jelaskan sekarang kenapa kunci kedua itu ada di dalam laci kamu!'"
                } else {
                    "$n1: 'Lima tahun kita membangun usaha ini bersama, tapi malam ini amplop bukti ini membuka semuanya.'"
                },
                "$n2: 'Kita cek catatan pintu sekarang.'",
                "$n1: 'Lalu siapa yang mengganti tanda tangan ini?'",
                "$n3: 'Kalian tak punya bukti sah terhadapku.'",
                "$n2: 'Jadi kamu yang menukar berkas keluarga sejak awal?'",
                "$n1: 'Semua kebenaran terbongkar sekarang—lihat wasiat asli ini!'"
            )
            val dramaDialogsEn = listOf(
                if (epNum >= 2) {
                    "$n1: 'Stop hiding and tell me why that second key was inside your locked drawer!'"
                } else {
                    "$n1: 'Five years building this company together, yet tonight this sealed envelope changes everything.'"
                },
                "$n2: 'Calm down and check the doorway log right now.'",
                "$n1: 'Then who forged the signature inside this contract?'",
                "$n3: 'You hold zero legal proof against me tonight.'",
                "$n2: 'So you betrayed our family from the very start?'",
                "$n1: 'Everyone sees the original will with the red seal now!'"
            )
            val dramaExtrasPool = if (dramaSeriesProfile.includeBackgroundExtras) {
                listOf(
                    "two colleagues whispering near glass partitions in soft bokeh",
                    "quiet cafe patrons seated by distant windows out of focus",
                    "office staff walking past hallway glass panels naturally",
                    "guests conversing softly at background tables",
                    "security staff checking distant doorway without looking at camera",
                    "bystanders pausing near lobby entrance in shallow depth of field"
                )
            } else {
                List(6) { "" }
            }

            val voLine = if (isDrama) {
                if (isEnglish) dramaDialogsEn[idx - 1] else dramaDialogsId[idx - 1]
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

            val narasiDrama = when {
                isDrama && idx == 1 && epNum >= 2 -> ""
                isDrama && idx == 1 -> if (isEnglish) {
                    "For five years, $n1 stood beside $n2 without a single doubt... yet tonight, one hidden document shatters their entire world."
                } else {
                    "Lima tahun $n1 dan $n2 membangun kepercayaan bersama... namun malam ini, satu amplop rahasia membongkar pengkhianatan keji di balik rumah mereka."
                }
                isDrama && idx == 4 -> if (isEnglish) {
                    "Only then did everyone realize... the original copy was hidden in plain sight, all along."
                } else {
                    "Saat itulah ia sadar... salinan aslinya memang sengaja disembunyikan, sejak awal."
                }
                else -> ""
            }

            val rawAction = when {
                isDrama && idx == 1 && epNum >= 2 ->
                    "${modelIdentityLock}medium-wide establishing shot continuing directly from the exact physical action and emotional cliffhanger where Episode ${epNum - 1} ended (NO door-entry filler, NO character re-introduction): $n1 grips the drawer handle as the second key lies exposed while $n2 and $n3 freeze beside the doorway in the exact same outfits and room"
                isDrama && idx == 1 ->
                    "${modelIdentityLock}medium-wide golden hook shot jumping straight into the room conflict (NO walking through doors): 0-5s warm moody establishing shot introducing $n1 and $n2 together at their desk with $GOOGLE_FLOW_NARRATOR_VOCAL_DIRECTIVE explaining tonight's trigger (strictly NO shouting at second 0); 5-10s $n1 slowly opens a wooden evidence box on the table to reveal a missing document while $n2 and $n3 react in stunned silence"
                isDrama && idx == 2 ->
                    "${modelIdentityLock}close-up portrait shot focused sharply on $n2's tense emotional face and glistening eyes with soft bokeh background matching the exact same room"
                isDrama && idx == 3 ->
                    "${modelIdentityLock}reverse-shot close-up reaction on $n1's intense face with opposite eyeline leaning forward pointing to the paper timestamp in the exact same room"
                isDrama && idx == 4 ->
                    "${modelIdentityLock}over-the-shoulder confrontation two-shot framing $n1 and $n3 with subtle supporting reactions in the same room as $n1 reaches into a jacket pocket, pulls out a smartphone, and turns the screen toward $n3"
                isDrama && idx == 5 ->
                    "${modelIdentityLock}tight close-up insert shot on the revealed evidence prop and $n3 backing slightly in shock as $n1 and $n2 remain facing $n3 in disbelief"
                isDrama ->
                    "${modelIdentityLock}dramatic slow push-in camera tightening onto $n2's determined face at the climax cliffhanger as $n2 steps back, opens a leather handbag, pulls out a folded will with a red wax seal, and holds it up toward $n1 while $n3 reacts in the same room"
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

            val castForScene = if (isDrama) {
                dramaSeriesProfile.castMembers.take(5).ifEmpty { listOf("Lead 1", "Lead 2", "Supporting") }
            } else {
                emptyList()
            }
            val extrasForScene = if (isDrama) dramaExtrasPool[idx - 1] else ""
            val visualPromptText = if (isDrama) {
                buildDramaCinematicVisualPrompt(
                    rawActionPrompt = rawAction,
                    dramaProfile = dramaSeriesProfile.copy(characterBible = anchor),
                    castInScene = castForScene,
                    backgroundExtras = extrasForScene,
                    dialogAktor = voLine,
                    sceneIndex = idx,
                    audienceTarget = audienceTarget,
                    aspectRatio = aspectRatio,
                    storyGenre = storyGenre,
                    voEnabled = narasiDrama.isNotBlank()
                )
            } else {
                buildConsistentVisualPrompt(
                    rawPrompt = rawAction,
                    masterVisualAnchor = anchor,
                    sceneIndex = idx,
                    audienceTarget = audienceTarget,
                    aspectRatio = aspectRatio,
                    storyGenre = storyGenre,
                    isDramaSeries = false
                )
            }

            ScenePrompt(
                sceneIndex = idx,
                timeWindow = timeWindow,
                roleLabel = roleLabel,
                referenceType = refType,
                visualPrompt = visualPromptText,
                voiceOverLine = if (isDrama && narasiDrama.isNotBlank()) narasiDrama else voLine,
                durationSec = durSec,
                dialogAktor = if (isDrama) voLine else "",
                narasiVo = if (isDrama) narasiDrama else voLine,
                voEnabled = if (isDrama) narasiDrama.isNotBlank() else true,
                castInScene = castForScene,
                backgroundExtras = extrasForScene,
                cameraShotLabel = if (isDrama) DramaCameraShot.resolveForScene(idx).badgeLabel else ""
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
