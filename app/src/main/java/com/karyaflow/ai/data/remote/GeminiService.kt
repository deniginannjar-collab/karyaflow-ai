package com.karyaflow.ai.data.remote

import com.karyaflow.ai.BuildConfig
import com.karyaflow.ai.data.local.entity.AnalyticsInsightEntity
import com.karyaflow.ai.domain.model.CaptionOption
import com.karyaflow.ai.domain.model.ContentGoal
import com.karyaflow.ai.domain.model.SalesProductBrief
import com.karyaflow.ai.domain.model.ScenePrompt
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
import java.util.concurrent.TimeUnit

class GeminiService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    val hasApiKey: Boolean
        get() = BuildConfig.GEMINI_API_KEY.isNotBlank()

    companion object {
        const val PHOTOREALISTIC_KEYWORDS =
            "Photorealistic raw candid footage, real Indonesian person, natural skin texture with pores, shot on 35mm lens, natural lighting, slight handheld camera movement, 4k realistic video, no 3D render, no cartoon, no CGI"
    }

    private fun ensurePhotorealisticPrompt(prompt: String): String {
        val cleaned = prompt.trim()
        return if (cleaned.contains("Photorealistic raw candid footage", ignoreCase = true)) {
            cleaned
        } else {
            val base = if (cleaned.endsWith(",")) cleaned.dropLast(1).trim() else cleaned
            "$base, $PHOTOREALISTIC_KEYWORDS"
        }
    }

    suspend fun generateDailyIdeas(
        niche: String,
        contentGoal: ContentGoal,
        salesBrief: SalesProductBrief,
        recentInsights: List<AnalyticsInsightEntity>,
        useDemoMode: Boolean
    ): Result<List<VideoIdea>> = withContext(Dispatchers.IO) {
        if (useDemoMode || !hasApiKey) {
            return@withContext Result.success(
                demoIdeas(niche, contentGoal, salesBrief, recentInsights)
            )
        }

        val insightContext = if (recentInsights.isEmpty()) {
            "Belum ada data performa sebelumnya."
        } else {
            recentInsights.joinToString("\n") {
                "- \"${it.ideaTitle}\" (${it.niche}): ${it.views} views, ${it.likes} likes. Catatan: ${it.notes}"
            }
        }

        val modeDirective = if (contentGoal == ContentGoal.SALES_AFFILIATE) {
            val product = salesBrief.productName.ifBlank { "Produk Unggulan ($niche)" }
            val benefit = salesBrief.mainBenefitPromo.ifBlank { "Promo spesial hari ini & bergaransi" }
            val problem = salesBrief.targetProblem.ifBlank { "Masalah harian calon pembeli di niche $niche" }
            """
                MODE TUJUAN: KONTEN JUALAN (PRODUK & AFFILIATE).
                Detail Produk/Jasa: "$product"
                Keunggulan Utama / Promo: "$benefit"
                Target Pembeli / Masalah: "$problem"
                Fokuskan 5 ide pada sudut pandang jualan soft-selling & hard-selling:
                1. Problem-Agitate-Solve
                2. Review Jujur
                3. Sebelum vs Sesudah
                4. Unboxing / Demo Hasil
                5. Promo Terbatas (Urgency)
            """.trimIndent()
        } else {
            """
                MODE TUJUAN: KONTEN BIASA (EDUKASI & VIRAL).
                Fokus menghasilkan 5 ide yang memancing rasa penasaran tinggi, save/share, dan komentar aktif dari audiens niche "$niche".
            """.trimIndent()
        }

        val prompt = """
            Kamu adalah Kepala Strategi Konten AI di KARYAFLOW AI.
            Tugas: Buat tepat 5 ide video pendek vertikal (TikTok / Instagram Reels / YouTube Shorts) dalam Bahasa Indonesia untuk niche: "$niche".
            $modeDirective
            Konteks analisa performa sebelumnya:
            $insightContext

            Balas HANYA dalam JSON valid array of objects dengan format:
            [
              {
                "id": "idea_1",
                "title": "Judul singkat maksimal 12 kata",
                "hookAngle": "Kalimat hook 3 detik pertama yang memancing perhatian",
                "angleTag": "Problem-Agitate-Solve / Review Jujur / Edukasi / dll"
              }
            ]
        """.trimIndent()

        runCatching {
            val raw = callGeminiJson(prompt)
            val cleaned = extractJsonArray(raw)
            val arr = JSONArray(cleaned)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        VideoIdea(
                            id = obj.optString("id", "idea_${i + 1}"),
                            title = obj.optString("title"),
                            hookAngle = obj.optString("hookAngle"),
                            angleTag = obj.optString("angleTag", "Viral")
                        )
                    )
                }
            }.ifEmpty { demoIdeas(niche, contentGoal, salesBrief, recentInsights) }
        }.recoverCatching {
            if (useDemoMode) demoIdeas(niche, contentGoal, salesBrief, recentInsights) else throw it
        }
    }

    suspend fun generateAndPolishScript(
        niche: String,
        contentGoal: ContentGoal,
        salesBrief: SalesProductBrief,
        idea: VideoIdea,
        revisionNote: String?,
        useDemoMode: Boolean
    ): Result<VideoScript> = withContext(Dispatchers.IO) {
        if (useDemoMode || !hasApiKey) {
            return@withContext Result.success(
                demoScript(niche, contentGoal, salesBrief, idea, revisionNote)
            )
        }

        val noteSection = if (revisionNote.isNullOrBlank()) {
            "Tidak ada catatan revisi khusus."
        } else {
            "Catatan revisi pengguna yang WAJIB diterapkan: $revisionNote"
        }

        val formulaInstruction = if (contentGoal == ContentGoal.SALES_AFFILIATE) {
            val product = salesBrief.productName.ifBlank { "Produk Unggulan ($niche)" }
            val benefit = salesBrief.mainBenefitPromo.ifBlank { "Promo spesial & bergaransi" }
            val problem = salesBrief.targetProblem.ifBlank { "Masalah utama pembeli di niche $niche" }
            """
                MODE: KONTEN JUALAN (PRODUK & AFFILIATE).
                Produk/Jasa: "$product" | Keunggulan/Promo: "$benefit" | Target Masalah: "$problem".
                WAJIB gunakan formula copywriting jualan berdurasi tepat 30 detik (6 Scene × 5 detik):
                - Hook Masalah (Scene 1 · 0-5 dtk): Sentuh langsung masalah "$problem".
                - Isi / Demonstrasi (Scene 2-5 · 5-25 dtk): 4 poin ringkas solusi "$product" + bukti/keunggulan "$benefit".
                - CTA Keras (Scene 6 · 25-30 dtk): Ajakan aksi tegas seperti "Klik Keranjang Kuning sekarang atau hubungi WA mumpung promo masih aktif!".
            """.trimIndent()
        } else {
            """
                MODE: KONTEN BIASA (EDUKASI & VIRAL).
                WAJIB gunakan formula berdurasi tepat 30 detik (6 Scene × 5 detik):
                - Hook (Scene 1 · 0-5 dtk): Kalimat pembuka memancing rasa penasaran.
                - Isi / Demonstrasi (Scene 2-5 · 5-25 dtk): 4 langkah/fakta ringkas yang padat dan mudah dipahami.
                - CTA (Scene 6 · 25-30 dtk): Ajakan Follow, Simpan, dan Komentar untuk menaikkan engagement.
            """.trimIndent()
        }

        val prompt = """
            Kamu adalah Penulis Naskah + Editor Self-Critique AI untuk video pendek TEPAT 30 DETIK (6 Scene × 5 detik, rasio 9:16).
            Niche: "$niche"
            Judul Ide: "${idea.title}"
            Hook Angle: "${idea.hookAngle}"
            $formulaInstruction
            $noteSection

            Langkah 1: Tulis naskah berbahasa Indonesia natural, padat, dan pas dibacakan Voice Over selama ~30 detik (~65-75 kata total).
            Langkah 2: Periksa sendiri naskah tersebut agar sesuai ritme 6 adegan × 5 detik, dan tulis ringkasan pemeriksaan diri AI di field "selfCritiqueNote".

            Balas HANYA dalam JSON object valid:
            {
              "hook": "...",
              "body": "...",
              "cta": "...",
              "selfCritiqueNote": "...",
              "estimatedSeconds": 30
            }
        """.trimIndent()

        runCatching {
            val raw = callGeminiJson(prompt)
            val cleaned = extractJsonObject(raw)
            val obj = JSONObject(cleaned)
            VideoScript(
                hook = obj.optString("hook"),
                body = obj.optString("body"),
                cta = obj.optString("cta"),
                selfCritiqueNote = obj.optString("selfCritiqueNote"),
                estimatedSeconds = 30
            )
        }
    }

    private fun resolveSceneReferenceType(
        sceneIndex: Int,
        contentGoal: ContentGoal,
        hasModelPhoto: Boolean,
        productPhotoCount: Int
    ): String {
        val hasProduct = contentGoal == ContentGoal.SALES_AFFILIATE && productPhotoCount > 0
        return when (sceneIndex) {
            1, 2 -> if (hasModelPhoto) "MODEL" else ""
            3, 4, 5 -> if (hasProduct) "PRODUCT" else ""
            6 -> when {
                hasModelPhoto && hasProduct -> "MODEL_AND_PRODUCT"
                hasModelPhoto -> "MODEL"
                hasProduct -> "PRODUCT"
                else -> ""
            }
            else -> ""
        }
    }

    suspend fun generateProductionPack(
        niche: String,
        contentGoal: ContentGoal,
        salesBrief: SalesProductBrief,
        idea: VideoIdea,
        script: VideoScript,
        useDemoMode: Boolean,
        hasModelPhoto: Boolean = false,
        productPhotoCount: Int = 0
    ): Result<Pair<List<ScenePrompt>, String>> = withContext(Dispatchers.IO) {
        if (useDemoMode || !hasApiKey) {
            val scenes = demoScenes(
                niche = niche,
                contentGoal = contentGoal,
                salesBrief = salesBrief,
                idea = idea,
                script = script,
                hasModelPhoto = hasModelPhoto,
                productPhotoCount = productPhotoCount
            )
            return@withContext Result.success(scenes to buildSrt(scenes))
        }

        val modelDirective = if (hasModelPhoto) {
            """
                REFERENSI FOTO MODEL DIUNGGAH:
                - Pada Scene 1, Scene 2 (Hook), dan Scene 6 (CTA), WAJIB sertakan instruksi eksplisit dalam bahasa Inggris:
                  "Keep the exact same face, hairstyle, skin tone, and character identity matching the attached Model reference photo" agar wajah karakter konsisten 100%.
            """.trimIndent()
        } else {
            """
                TIDAK ADA FOTO MODEL DIUNGGAH:
                - Gunakan deskripsi manusia Indonesia nyata yang natural & fotorealistik pada Scene 1, 2, dan 6.
            """.trimIndent()
        }

        val productDirective = if (contentGoal == ContentGoal.SALES_AFFILIATE && productPhotoCount > 0) {
            """
                REFERENSI FOTO PRODUK ASLI DIUNGGAH ($productPhotoCount foto):
                - Pada Scene 3, Scene 4, Scene 5, dan Scene 6, WAJIB sertakan instruksi eksplisit dalam bahasa Inggris:
                  "Keep the exact shape, color, texture, label, and packaging 100% identical to the attached real Product reference photo(s) without distortion".
            """.trimIndent()
        } else {
            ""
        }

        val visualDirection = if (contentGoal == ContentGoal.SALES_AFFILIATE) {
            val product = salesBrief.productName.ifBlank { "featured product" }
            val benefit = salesBrief.mainBenefitPromo.ifBlank { "guaranteed benefit" }
            val problem = salesBrief.targetProblem.ifBlank { "daily user frustration" }
            """
                MODE: KONTEN JUALAN (PRODUK & AFFILIATE) — WAJIB 6 SCENE × 5 DETIK = 30 DETIK UTUH.
                - Scene 1 (Hook 0-5s): Orang mengalami masalah ($problem) dengan ekspresi kaget/kesal melihat HP atau situasi nyata.
                - Scene 2 (Isi/Demo 1 · 5-10s): Karakter melihat dan mulai memegang produk/jasa ($product) secara natural.
                - Scene 3 (Isi/Demo 2 · 10-15s): Close-up nyata produk "$product" yang langsung menunjukkan keunggulan ($benefit).
                - Scene 4 (Isi/Demo 3 · 15-20s): Detail hasil nyata / perbandingan sebelum vs sesudah memakai $product di lingkungan sehari-hari.
                - Scene 5 (Isi/Demo 4 · 20-25s): Produk $product digunakan dengan mulus dalam aktivitas harian dengan pencahayaan alami.
                - Scene 6 (CTA 25-30s): Karakter yang sama tersenyum puas sambil memegang/menggunakan $product dengan meyakinkan (tanpa bicara ke kamera).
            """.trimIndent()
        } else {
            """
                MODE: KONTEN BIASA (EDUKASI & VIRAL) — WAJIB 6 SCENE × 5 DETIK = 30 DETIK UTUH.
                - Scene 1 (Hook 0-5s): Ekspresi kaget/penasaran alami melihat layar HP terkait topik "$niche".
                - Scene 2 (Isi/Demo 1 · 5-10s): Karakter yang sama berinteraksi atau memperhatikan kondisi masalah di topik "$niche".
                - Scene 3 (Isi/Demo 2 · 10-15s): Langkah praktis pertama dalam aktivitas nyata (tanpa talking head).
                - Scene 4 (Isi/Demo 3 · 15-20s): Close-up detail proses/bukti nyata yang relevan dengan isi naskah.
                - Scene 5 (Isi/Demo 4 · 20-25s): Hasil perubahan positif yang langsung terlihat di aktivitas harian.
                - Scene 6 (CTA 25-30s): Karakter yang sama tersenyum puas dan mengangguk meyakinkan sambil memegang HP/catatan (tanpa bicara ke kamera).
            """.trimIndent()
        }

        val prompt = """
            Kamu adalah Sutradara Produksi AI untuk Meta AI Video Generator (rasio 9:16 vertical, TEPAT 6 adegan × 5 detik = 30 detik utuh).
            Niche: "$niche"
            Ide: "${idea.title}"
            Hook: "${script.hook}"
            Body: "${script.body}"
            CTA: "${script.cta}"
            $visualDirection
            $modelDirective
            $productDirective

            ATURAN WAJIB:
            1. JUMLAH & DURASI: Wajib menghasilkan TEPAT 6 scene (sceneIndex 1..6), masing-masing durationSec = 5 (total 30 detik tanpa slow-motion atau looping). Scene 1 = Hook, Scene 2-5 = Isi/Demonstrasi, Scene 6 = CTA.
            2. HINDARI LIP-SYNC KAKU (GAYA B-ROLL CINEMATIC): Audio memakai Voice Over TTS terpisah 30 detik, jadi karakter DILARANG berbicara langsung menghadap kamera (no talking head, no lip-sync, mouth closed or natural reactions only).
            3. KATA KUNCI WAJIB: Setiap "visualPrompt" dalam Bahasa Inggris WAJIB dimulai dengan "Vertical 9:16 aspect ratio" dan WAJIB menyertakan persis kalimat kata kunci ini: "$PHOTOREALISTIC_KEYWORDS".

            Balas HANYA dalam JSON array valid (TEPAT 6 item):
            [
              {
                "sceneIndex": 1,
                "roleLabel": "Hook (0-5d)",
                "visualPrompt": "Vertical 9:16 aspect ratio, ..., $PHOTOREALISTIC_KEYWORDS",
                "voiceOverLine": "Kalimat VO 5 detik Bahasa Indonesia ...",
                "durationSec": 5
              }
            ]
        """.trimIndent()

        runCatching {
            val raw = callGeminiJson(prompt)
            val cleaned = extractJsonArray(raw)
            val arr = JSONArray(cleaned)
            val defaultRoles = listOf(
                "Hook (0–5d)",
                "Isi / Demo 1 (5–10d)",
                "Isi / Demo 2 (10–15d)",
                "Isi / Demo 3 (15–20d)",
                "Isi / Demo 4 (20–25d)",
                "CTA (25–30d)"
            )
            val parsed = buildList {
                for (i in 0 until minOf(arr.length(), 6)) {
                    val obj = arr.getJSONObject(i)
                    val sceneNum = i + 1
                    add(
                        ScenePrompt(
                            sceneIndex = sceneNum,
                            visualPrompt = ensurePhotorealisticPrompt(obj.optString("visualPrompt")),
                            voiceOverLine = obj.optString("voiceOverLine"),
                            durationSec = 5,
                            roleLabel = obj.optString("roleLabel").ifBlank { defaultRoles[i] },
                            referenceType = resolveSceneReferenceType(
                                sceneIndex = sceneNum,
                                contentGoal = contentGoal,
                                hasModelPhoto = hasModelPhoto,
                                productPhotoCount = productPhotoCount
                            )
                        )
                    )
                }
            }
            val fallback = demoScenes(
                niche = niche,
                contentGoal = contentGoal,
                salesBrief = salesBrief,
                idea = idea,
                script = script,
                hasModelPhoto = hasModelPhoto,
                productPhotoCount = productPhotoCount
            )
            val scenes = if (parsed.size == 6) {
                parsed
            } else {
                (parsed + fallback.drop(parsed.size)).take(6)
            }
            scenes to buildSrt(scenes)
        }
    }

    suspend fun generateCaptions(
        niche: String,
        contentGoal: ContentGoal,
        salesBrief: SalesProductBrief,
        idea: VideoIdea,
        script: VideoScript,
        useDemoMode: Boolean
    ): Result<List<CaptionOption>> = withContext(Dispatchers.IO) {
        if (useDemoMode || !hasApiKey) {
            return@withContext Result.success(demoCaptions(niche, contentGoal, salesBrief, idea))
        }

        val captionStyle = if (contentGoal == ContentGoal.SALES_AFFILIATE) {
            val product = salesBrief.productName.ifBlank { idea.title }
            val benefit = salesBrief.mainBenefitPromo.ifBlank { "Promo terbatas hari ini" }
            """
                MODE: KONTEN JUALAN (PRODUK & AFFILIATE).
                Buat 3 caption jualan persuasif untuk "$product" lengkap dengan poin manfaat ($benefit), ajakan beli ber-urgency (Klik Keranjang Kuning / Chat WA sekarang), dan hashtag jualan/affiliate.
            """.trimIndent()
        } else {
            """
                MODE: KONTEN BIASA (EDUKASI & VIRAL).
                Buat 3 variasi caption yang memancing diskusi, save, share, dan komentar aktif beserta hashtag relevan.
            """.trimIndent()
        }

        val prompt = """
            $captionStyle
            Niche: "$niche"
            Judul: "${idea.title}"
            CTA Naskah: "${script.cta}"

            Balas HANYA dalam JSON array valid (3 item):
            [
              {
                "label": "Nama gaya caption",
                "caption": "Isi caption siap posting...",
                "hashtags": "#karyaflow #..."
              }
            ]
        """.trimIndent()

        runCatching {
            val raw = callGeminiJson(prompt)
            val cleaned = extractJsonArray(raw)
            val arr = JSONArray(cleaned)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        CaptionOption(
                            label = obj.optString("label", "Opsi ${i + 1}"),
                            caption = obj.optString("caption"),
                            hashtags = obj.optString("hashtags")
                        )
                    )
                }
            }.ifEmpty { demoCaptions(niche, contentGoal, salesBrief, idea) }
        }
    }

    private fun callGeminiJson(prompt: String): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"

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
            put(
                "generationConfig",
                JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.7)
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
                throw IllegalStateException("Gemini API error (${response.code}): ${rawBody.take(180)}")
            }
            val root = JSONObject(rawBody)
            val candidates = root.optJSONArray("candidates")
                ?: throw IllegalStateException("Respons Gemini kosong.")
            val first = candidates.getJSONObject(0)
            val parts = first.getJSONObject("content").getJSONArray("parts")
            return parts.getJSONObject(0).getString("text")
        }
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

    private fun demoIdeas(
        niche: String,
        contentGoal: ContentGoal,
        salesBrief: SalesProductBrief,
        insights: List<AnalyticsInsightEntity>
    ): List<VideoIdea> {
        val insightHint = insights.firstOrNull()?.let { " (Terinspirasi '${it.ideaTitle}')" } ?: ""
        if (contentGoal == ContentGoal.SALES_AFFILIATE) {
            val product = salesBrief.productName.ifBlank { "Produk Unggulan $niche" }
            val benefit = salesBrief.mainBenefitPromo.ifBlank { "hemat waktu & bergaransi" }
            val problem = salesBrief.targetProblem.ifBlank { "masalah harian yang bikin repot" }
            return listOf(
                VideoIdea("idea_1", "Solusi Cepat $problem Pakai $product$insightHint", "Masih sering pusing gara-gara $problem? Ini jalan keluar tercepatnya!", "Problem-Agitate-Solve"),
                VideoIdea("idea_2", "Review Jujur $product Setelah Pemakaian Nyata", "Awalnya ragu, tapi pas tahu $benefit langsung nggak mau ganti!", "Review Jujur"),
                VideoIdea("idea_3", "Sebelum vs Sesudah Pakai $product: Bedanya Kelihatan Banget", "Lihat perbandingan langsung sebelum dan sesudah pakai $product dalam 15 detik!", "Sebelum vs Sesudah"),
                VideoIdea("idea_4", "Demo & Unboxing $product — Sekeren Ini Ternyata!", "Baru datang langsung kita tes fitur utamanya: beneran $benefit!", "Unboxing / Demo"),
                VideoIdea("idea_5", "Promo Terbatas $product: Jangan Sampai Kehabisan Hari Ini", "Khusus hari ini lagi ada $benefit—cek keranjang sebelum stok habis!", "Promo Terbatas")
            )
        }

        return when {
            niche.contains("Teknologi", ignoreCase = true) -> listOf(
                VideoIdea("idea_1", "3 Setting HP Android yang Bikin Baterai Awet 2x Lipat$insightHint", "Jangan charger sembarangan sebelum cek 1 menu tersembunyi ini!", "Tutorial Cepat"),
                VideoIdea("idea_2", "HP Rp2 Jutaan vs Flagship: Kamera Malamnya Bikin Kaget", "Tes langsung di minim cahaya—hasilnya hampir nggak kelihatan beda!", "Perbandingan"),
                VideoIdea("idea_3", "Cara Hapus File Sampah Tersembunyi Tanpa Aplikasi Tambahan", "Memori penuh padahal foto sedikit? Ini biang keroknya.", "Edukasi"),
                VideoIdea("idea_4", "Fitur AI Gratis di HP yang Jarang Orang Pakai Padahal Keren", "Cukup 10 detik ubah foto biasa jadi kualitas studio.", "Tips AI"),
                VideoIdea("idea_5", "Kesalahan Fatal Saat Beli Kabel Charger Murah", "Bukan cuma lambat, komponen ini yang diam-diam rusak duluan.", "Mitos vs Fakta")
            )
            niche.contains("Motivasi", ignoreCase = true) -> listOf(
                VideoIdea("idea_1", "Aturan 15 Menit Sehari untuk Bangun Bisnis Sampingan$insightHint", "Nggak perlu resign dulu—mulai dari 15 menit setelah kerja.", "Strategi"),
                VideoIdea("idea_2", "Kenapa Bisnis Kecil Ramai Tapi Untungnya Tipis?", "Omzet gede belum tentu cuan kalau 1 pos biaya ini bocor.", "Studi Kasus"),
                VideoIdea("idea_3", "3 Kalimat Closing yang Bikin Pembeli Nggak Jadi Nunda", "Ganti kata 'tertarik?' dengan pertanyaan ini.", "Sales Script"),
                VideoIdea("idea_4", "Cara Mulai Konten Jualan Meski Masih Malu di Depan Kamera", "Format tanpa wajah ini justru paling gampang FYP.", "Pemula"),
                VideoIdea("idea_5", "Kebiasaan Pagi Pengusaha Konsisten Tanpa Burnout", "Bukan bangun jam 4 pagi, tapi fokus di 1 hal terpenting.", "Mindset")
            )
            else -> listOf(
                VideoIdea("idea_1", "Fakta Unik $niche yang Baru Terungkap Tahun Ini$insightHint", "99% orang masih percaya versi lamanya, padahal faktanya begini!", "Fakta Unik"),
                VideoIdea("idea_2", "3 Rahasia Kecil di Balik $niche Sehari-hari", "Hal sepele yang sering kamu lihat tiap hari ternyata punya fungsi ini.", "Edukasi"),
                VideoIdea("idea_3", "Kenapa $niche Bisa Viral Cepat di Awal Bulan?", "Pola sederhana ini dipakai kreator top buat narik penonton baru.", "Analisis"),
                VideoIdea("idea_4", "Eksperimen Singkat 30 Detik Seputar $niche", "Kita buktikan langsung apakah trik ini beneran berhasil.", "Eksperimen"),
                VideoIdea("idea_5", "Mitos vs Fakta $niche yang Sering Bikin Salah Paham", "Jangan langsung percaya sebelum dengar penjelasan singkat ini.", "Mitos vs Fakta")
            )
        }
    }

    private fun demoScript(
        niche: String,
        contentGoal: ContentGoal,
        salesBrief: SalesProductBrief,
        idea: VideoIdea,
        revisionNote: String?
    ): VideoScript {
        val revisionTail = if (!revisionNote.isNullOrBlank()) " [Revisi diterapkan: $revisionNote]" else ""
        if (contentGoal == ContentGoal.SALES_AFFILIATE) {
            val product = salesBrief.productName.ifBlank { "Produk Unggulan $niche" }
            val benefit = salesBrief.mainBenefitPromo.ifBlank { "proses cepat, praktis, dan bergaransi resmi" }
            val problem = salesBrief.targetProblem.ifBlank { "masalah harian yang bikin boros waktu" }
            return VideoScript(
                hook = idea.hookAngle,
                body = "Kalau kamu sering mengalami $problem, stop pakai cara lama. Pakai $product—solusi praktis dengan $benefit. Cara pakainya simpel, hasilnya langsung kelihatan rapi, hemat waktu, dan terasa bedanya sejak hari pertama.$revisionTail",
                cta = "Klik Keranjang Kuning sekarang atau chat WA di bio mumpung promo masih aktif!",
                selfCritiqueNote = "AI Copywriter: Naskah dipadatkan tepat 30 detik (6 Scene × 5 detik: Scene 1 Hook, Scene 2–5 Isi/Demo $product, Scene 6 CTA Keras).",
                estimatedSeconds = 30
            )
        }

        return VideoScript(
            hook = idea.hookAngle,
            body = "Banyak orang di topik $niche masih memakai cara lama yang makan waktu. Pertama, kenali titik masalah utamanya. Kedua, terapkan langkah ringkasnya langsung. Ketiga, lihat bukti perubahannya dalam hitungan detik agar hasil lebih konsisten.$revisionTail",
            cta = "Follow dan simpan video ini, lalu tulis pendapatmu di komentar!",
            selfCritiqueNote = "AI Editor: Ritme naskah dikunci tepat 30 detik untuk 6 Scene × 5 detik (Scene 1 Hook, Scene 2–5 Isi/Demo, Scene 6 CTA).",
            estimatedSeconds = 30
        )
    }

    private fun demoScenes(
        niche: String,
        contentGoal: ContentGoal,
        salesBrief: SalesProductBrief,
        idea: VideoIdea,
        script: VideoScript,
        hasModelPhoto: Boolean = false,
        productPhotoCount: Int = 0
    ): List<ScenePrompt> {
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

        if (contentGoal == ContentGoal.SALES_AFFILIATE) {
            val product = salesBrief.productName.ifBlank { "featured consumer product" }
            val benefit = salesBrief.mainBenefitPromo.ifBlank { "fast guaranteed result" }
            val problem = salesBrief.targetProblem.ifBlank { "daily issue with a device at home" }
            return listOf(
                ScenePrompt(
                    sceneIndex = 1,
                    roleLabel = "Hook (0–5d)",
                    referenceType = resolveSceneReferenceType(1, contentGoal, hasModelPhoto, productPhotoCount),
                    visualPrompt = ensurePhotorealisticPrompt(
                        "Vertical 9:16 aspect ratio, ${modelIdentityLock}candid B-roll action of a person looking at a smartphone screen with a surprised and frustrated expression while experiencing problem: $problem, not speaking to camera, no talking head, no lip-sync"
                    ),
                    voiceOverLine = script.hook,
                    durationSec = 5
                ),
                ScenePrompt(
                    sceneIndex = 2,
                    roleLabel = "Isi / Demo 1 (5–10d)",
                    referenceType = resolveSceneReferenceType(2, contentGoal, hasModelPhoto, productPhotoCount),
                    visualPrompt = ensurePhotorealisticPrompt(
                        "Vertical 9:16 aspect ratio, ${modelIdentityLock}candid B-roll of the same person picking up and inspecting $product naturally indoors, not speaking to camera, no talking head, no lip-sync"
                    ),
                    voiceOverLine = "Stop pakai cara lama—saatnya beralih ke $product.",
                    durationSec = 5
                ),
                ScenePrompt(
                    sceneIndex = 3,
                    roleLabel = "Isi / Demo 2 (10–15d)",
                    referenceType = resolveSceneReferenceType(3, contentGoal, hasModelPhoto, productPhotoCount),
                    visualPrompt = ensurePhotorealisticPrompt(
                        "Vertical 9:16 aspect ratio, ${productLock}candid close-up B-roll demonstrating key feature of $product highlighting $benefit during real everyday use, focused hands in motion, no talking head, no lip-sync"
                    ),
                    voiceOverLine = "Keunggulan utamanya: $benefit.",
                    durationSec = 5
                ),
                ScenePrompt(
                    sceneIndex = 4,
                    roleLabel = "Isi / Demo 3 (15–20d)",
                    referenceType = resolveSceneReferenceType(4, contentGoal, hasModelPhoto, productPhotoCount),
                    visualPrompt = ensurePhotorealisticPrompt(
                        "Vertical 9:16 aspect ratio, ${productLock}natural before-and-after B-roll comparison showing $product solving $problem smoothly and cleanly on a sunlit table, person focused on task without speaking to camera"
                    ),
                    voiceOverLine = "Cara pakainya simpel dan hasilnya langsung kelihatan rapi.",
                    durationSec = 5
                ),
                ScenePrompt(
                    sceneIndex = 5,
                    roleLabel = "Isi / Demo 4 (20–25d)",
                    referenceType = resolveSceneReferenceType(5, contentGoal, hasModelPhoto, productPhotoCount),
                    visualPrompt = ensurePhotorealisticPrompt(
                        "Vertical 9:16 aspect ratio, ${productLock}everyday candid B-roll showing comfortable stress-free daily use of $product at home, warm natural window daylight, no talking head, no lip-sync"
                    ),
                    voiceOverLine = "Hemat waktu, praktis, dan langsung terasa bedanya sejak hari pertama.",
                    durationSec = 5
                ),
                ScenePrompt(
                    sceneIndex = 6,
                    roleLabel = "CTA (25–30d)",
                    referenceType = resolveSceneReferenceType(6, contentGoal, hasModelPhoto, productPhotoCount),
                    visualPrompt = ensurePhotorealisticPrompt(
                        "Vertical 9:16 aspect ratio, ${modelIdentityLock}${productLock}candid lifestyle B-roll of the satisfied character smiling warmly and convincingly while holding $product comfortably by a window, mouth closed without talking to camera, no lip-sync"
                    ),
                    voiceOverLine = script.cta,
                    durationSec = 5
                )
            )
        }

        return listOf(
            ScenePrompt(
                sceneIndex = 1,
                roleLabel = "Hook (0–5d)",
                referenceType = resolveSceneReferenceType(1, contentGoal, hasModelPhoto, productPhotoCount),
                visualPrompt = ensurePhotorealisticPrompt(
                    "Vertical 9:16 aspect ratio, ${modelIdentityLock}candid B-roll of a person reacting with genuine surprise while looking down at a glowing smartphone screen on a wooden desk in an Indonesian home, not talking to camera, no talking head, no lip-sync, topic: ${idea.title}"
                ),
                voiceOverLine = script.hook,
                durationSec = 5
            ),
            ScenePrompt(
                sceneIndex = 2,
                roleLabel = "Isi / Demo 1 (5–10d)",
                referenceType = resolveSceneReferenceType(2, contentGoal, hasModelPhoto, productPhotoCount),
                visualPrompt = ensurePhotorealisticPrompt(
                    "Vertical 9:16 aspect ratio, ${modelIdentityLock}candid B-roll of the same person pausing during a busy daily routine related to $niche and noticing a common mistake, natural indoor daylight, no talking head, no lip-sync"
                ),
                voiceOverLine = "Banyak orang di topik $niche masih memakai cara lama yang makan waktu.",
                durationSec = 5
            ),
            ScenePrompt(
                sceneIndex = 3,
                roleLabel = "Isi / Demo 2 (10–15d)",
                referenceType = resolveSceneReferenceType(3, contentGoal, hasModelPhoto, productPhotoCount),
                visualPrompt = ensurePhotorealisticPrompt(
                    "Vertical 9:16 aspect ratio, natural over-the-shoulder B-roll showing hands demonstrating the first practical step for $niche at a sunlit wooden desk, no talking head, no lip-sync"
                ),
                voiceOverLine = "Pertama, kenali titik masalah utamanya sebelum mulai.",
                durationSec = 5
            ),
            ScenePrompt(
                sceneIndex = 4,
                roleLabel = "Isi / Demo 3 (15–20d)",
                referenceType = resolveSceneReferenceType(4, contentGoal, hasModelPhoto, productPhotoCount),
                visualPrompt = ensurePhotorealisticPrompt(
                    "Vertical 9:16 aspect ratio, close-up candid B-roll of fingers tapping a smartphone and adjusting settings cleanly in real-world Indonesian room lighting, focused action without speaking to camera"
                ),
                voiceOverLine = "Kedua, terapkan langkah ringkasnya langsung tanpa ribet.",
                durationSec = 5
            ),
            ScenePrompt(
                sceneIndex = 5,
                roleLabel = "Isi / Demo 4 (20–25d)",
                referenceType = resolveSceneReferenceType(5, contentGoal, hasModelPhoto, productPhotoCount),
                visualPrompt = ensurePhotorealisticPrompt(
                    "Vertical 9:16 aspect ratio, candid B-roll showing clear visible improvement and smooth workflow results in daily Indonesian life, relaxed natural motion, no talking head, no lip-sync"
                ),
                voiceOverLine = "Ketiga, lihat bukti perubahannya dalam hitungan detik agar lebih konsisten.",
                durationSec = 5
            ),
            ScenePrompt(
                sceneIndex = 6,
                roleLabel = "CTA (25–30d)",
                referenceType = resolveSceneReferenceType(6, contentGoal, hasModelPhoto, productPhotoCount),
                visualPrompt = ensurePhotorealisticPrompt(
                    "Vertical 9:16 aspect ratio, ${modelIdentityLock}candid B-roll of the satisfied person smiling warmly and nodding convincingly while holding a smartphone or notebook by a sunlit window, mouth closed without talking to camera, no lip-sync"
                ),
                voiceOverLine = script.cta,
                durationSec = 5
            )
        )
    }

    private fun demoCaptions(
        niche: String,
        contentGoal: ContentGoal,
        salesBrief: SalesProductBrief,
        idea: VideoIdea
    ): List<CaptionOption> {
        val cleanTag = niche.lowercase().replace(Regex("[^a-z0-9]"), "")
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
