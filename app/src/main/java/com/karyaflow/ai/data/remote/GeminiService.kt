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
        const val DEFAULT_MASTER_VISUAL_ANCHOR =
            "Indonesian young person in early 20s, short textured black hair, wearing a clean navy blue crewneck t-shirt and dark grey chinos, seated in a warm sunlit modern minimalist Indonesian workspace with light wooden desk and indoor green plant, natural warm daylight from side window, 35mm lens, candid angle"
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

    private fun buildConsistentVisualPrompt(
        rawPrompt: String,
        masterVisualAnchor: String,
        sceneIndex: Int
    ): String {
        val anchor = masterVisualAnchor.ifBlank { DEFAULT_MASTER_VISUAL_ANCHOR }.trim().trimEnd('.')
        var base = rawPrompt.trim()
        base = base.replace(Regex("^Vertical 9:16 aspect ratio,?\\s*", RegexOption.IGNORE_CASE), "")
        base = base.replace(Regex(",?\\s*Photorealistic raw candid footage.*$", RegexOption.IGNORE_CASE), "").trim()
        base = base.replace(Regex("^Master Visual Anchor:?\\s*[^.]+\\.\\s*", RegexOption.IGNORE_CASE), "").trim()
        base = base.replace(Regex("^Continuing smoothly from previous scene[^:]*:\\s*", RegexOption.IGNORE_CASE), "").trim()

        val transition = if (sceneIndex > 1) {
            "Continuing smoothly from Scene ${sceneIndex - 1} end position with exact same character, identical outfit, same room, and consistent lighting angle: "
        } else {
            "Scene 1 Hook setup: "
        }

        return "Vertical 9:16 aspect ratio, Master Visual Anchor: $anchor. $transition$base, $PHOTOREALISTIC_KEYWORDS"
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
        useDemoMode: Boolean,
        hasModelPhoto: Boolean = false,
        productPhotoCount: Int = 0
    ): Result<VideoScript> = withContext(Dispatchers.IO) {
        if (useDemoMode || !hasApiKey) {
            return@withContext Result.success(
                demoScript(
                    niche = niche,
                    contentGoal = contentGoal,
                    salesBrief = salesBrief,
                    idea = idea,
                    revisionNote = revisionNote,
                    hasModelPhoto = hasModelPhoto,
                    productPhotoCount = productPhotoCount
                )
            )
        }

        val noteSection = if (revisionNote.isNullOrBlank()) {
            "Tidak ada catatan revisi khusus."
        } else {
            "Catatan revisi pengguna yang WAJIB diterapkan: $revisionNote"
        }

        val modelDirective = if (hasModelPhoto) {
            "Pada Scene 1, 2, dan 6, WAJIB sertakan di visualPrompt: \"Keep the exact same face, hairstyle, skin tone, and character identity matching the attached Model reference photo\"."
        } else {
            "Gunakan deskripsi manusia Indonesia nyata yang natural & fotorealistik pada Scene 1, 2, dan 6."
        }

        val productDirective = if (contentGoal == ContentGoal.SALES_AFFILIATE && productPhotoCount > 0) {
            "Pada Scene 3, 4, 5, dan 6, WAJIB sertakan di visualPrompt: \"Keep the exact shape, color, texture, label, and packaging 100% identical to the attached real Product reference photo(s) without distortion\"."
        } else {
            ""
        }

        val formulaInstruction = if (contentGoal == ContentGoal.SALES_AFFILIATE) {
            val product = salesBrief.productName.ifBlank { "Produk Unggulan ($niche)" }
            val benefit = salesBrief.mainBenefitPromo.ifBlank { "Promo spesial & bergaransi" }
            val problem = salesBrief.targetProblem.ifBlank { "Masalah utama pembeli di niche $niche" }
            """
                MODE: KONTEN JUALAN (PRODUK & AFFILIATE).
                Produk/Jasa: "$product" | Keunggulan/Promo: "$benefit" | Target Masalah: "$problem".
                WAJIB gunakan formula copywriting jualan TEPAT 30 DETIK (6 Scene × 5 detik):
                - Scene 1 (00:00 - 00:05) Hook: Sentuh langsung masalah "$problem" agar penonton berhenti scroll.
                - Scene 2 (00:05 - 00:10) Masalah & Solusi: Perkenalkan "$product" sebagai solusi cepat.
                - Scene 3 (00:10 - 00:15) Demonstrasi Produk: Tunjukkan fitur/aksi nyata "$product".
                - Scene 4 (00:15 - 00:20) Bukti Nyata: Highlight keunggulan "$benefit" & perbandingan sebelum-sesudah.
                - Scene 5 (00:20 - 00:25) Hasil Harian: Nyaman dipakai sehari-hari tanpa ribet.
                - Scene 6 (00:25 - 00:30) CTA: Ajakan aksi tegas ("Klik Keranjang Kuning sekarang atau chat WA di bio mumpung promo masih aktif!").
            """.trimIndent()
        } else {
            """
                MODE: KONTEN BIASA (EDUKASI & VIRAL).
                WAJIB gunakan formula TEPAT 30 DETIK (6 Scene × 5 detik):
                - Scene 1 (00:00 - 00:05) Hook: Kalimat pembuka memancing rasa penasaran tinggi.
                - Scene 2 (00:05 - 00:10) Masalah Umum: Kesalahan/kebiasaan yang sering dialami audiens "$niche".
                - Scene 3 (00:10 - 00:15) Langkah 1: Penjelasan praktis pertama yang langsung bisa dicoba.
                - Scene 4 (00:15 - 00:20) Langkah 2: Detail teknik/fakta penting agar hasilnya maksimal.
                - Scene 5 (00:20 - 00:25) Hasil Nyata: Dampak positif yang langsung terasa dalam aktivitas harian.
                - Scene 6 (00:25 - 00:30) CTA: Ajakan Follow, Simpan, dan tulis komentar untuk menaikkan interaksi.
            """.trimIndent()
        }

        val prompt = """
            Kamu adalah Penulis Naskah, Sutradara Visual, + Editor Self-Critique AI untuk video pendek TEPAT 30 DETIK (6 Scene × 5 detik, rasio 9:16).
            Niche: "$niche"
            Judul Ide: "${idea.title}"
            Hook Angle: "${idea.hookAngle}"
            $formulaInstruction
            $noteSection
            $modelDirective
            $productDirective

            KUNCI KONSISTENSI VISUAL (MASTER VISUAL ANCHOR):
            Tentukan SATU "masterVisualAnchor" di awal dalam Bahasa Inggris yang sangat spesifik dan konsisten untuk seluruh video 30 detik:
            - Tokoh/Karakter: usia spesifik, ras/etnis Indonesia, bentuk dan gaya rambut detail.
            - Pakaian/Outfit LENGKAP dengan warna spesifik (contoh: "wearing a navy blue plain cotton crewneck t-shirt and charcoal grey chinos").
            - Latar & Ruangan spesifik (contoh: "in a warm sunlit modern minimalist Indonesian home room with light wooden desk, indoor monstera plant, warm side window daylight").
            - Pencahayaan: "natural warm daylight, soft ambient shadows, shot on 35mm lens, candid angle".

            ATURAN WAJIB SETIAP SCENE (1 sampai 6):
            1. Wajib hasilkan TEPAT 6 objek dalam array "scenes" (sceneIndex 1..6).
            2. "timeWindow": wajib tepat "00:00 - 00:05", "00:05 - 00:10", "00:10 - 00:15", "00:15 - 00:20", "00:20 - 00:25", "00:25 - 00:30".
            3. "voiceOverLine": WAJIB berisi kalimat dialog / narasi Voice Over Bahasa Indonesia yang natural, hidup, dan siap diucapkan pengisi suara (MINIMAL 10–15 kata per scene, DILARANG KOSONG atau hanya deskripsi aksi kamera).
            4. "visualPrompt": WAJIB prompt sinematik Bahasa Inggris rasio 9:16 bergaya B-Roll realistis (NO talking head, NO lip-sync). SETIAP scene WAJIB memuat Master Visual Anchor yang SAMA PERSIS dan Scene 2–6 memuat kalimat transisi aksi berlanjut ("Continuing smoothly from previous scene..."), diakhiri dengan: "$PHOTOREALISTIC_KEYWORDS".

            Balas HANYA dalam JSON object valid:
            {
              "masterVisualAnchor": "Indonesian young person in early 20s, short textured black hair, wearing a clean navy blue crewneck t-shirt and dark grey chinos, in a warm sunlit modern minimalist Indonesian room with wooden desk and indoor plant, natural daylight from window",
              "hook": "Ringkasan dialog Scene 1",
              "body": "Gabungan dialog Scene 2-5",
              "cta": "Ringkasan dialog Scene 6",
              "selfCritiqueNote": "Ringkasan pemeriksaan mandiri AI terhadap ritme 6 scene × 5 detik & kejelasan dialog VO",
              "estimatedSeconds": 30,
              "scenes": [
                {
                  "sceneIndex": 1,
                  "timeWindow": "00:00 - 00:05",
                  "roleLabel": "Hook",
                  "voiceOverLine": "Kalimat ucapan VO Bahasa Indonesia minimal 10-15 kata...",
                  "visualPrompt": "Vertical 9:16 aspect ratio, Master Visual Anchor: ..., Scene 1 Hook setup: ..., $PHOTOREALISTIC_KEYWORDS"
                }
              ]
            }
        """.trimIndent()

        runCatching {
            val raw = callGeminiJson(prompt)
            val cleaned = extractJsonObject(raw)
            val obj = JSONObject(cleaned)
            val fallbackScript = demoScript(
                niche = niche,
                contentGoal = contentGoal,
                salesBrief = salesBrief,
                idea = idea,
                revisionNote = revisionNote,
                hasModelPhoto = hasModelPhoto,
                productPhotoCount = productPhotoCount
            )
            val masterAnchor = obj.optString("masterVisualAnchor").trim().ifBlank {
                fallbackScript.masterVisualAnchor.ifBlank { DEFAULT_MASTER_VISUAL_ANCHOR }
            }
            val arr = obj.optJSONArray("scenes")
            val parsedScenes = buildList {
                if (arr != null) {
                    for (i in 0 until minOf(arr.length(), 6)) {
                        val sObj = arr.getJSONObject(i)
                        val idx = i + 1
                        val fb = fallbackScript.scenes[i]
                        val vo = sObj.optString("voiceOverLine").trim()
                        val vp = sObj.optString("visualPrompt").trim()
                        val finalVp = buildConsistentVisualPrompt(
                            rawPrompt = if (vp.isNotBlank()) vp else fb.visualPrompt,
                            masterVisualAnchor = masterAnchor,
                            sceneIndex = idx
                        )
                        add(
                            ScenePrompt(
                                sceneIndex = idx,
                                timeWindow = sObj.optString("timeWindow").ifBlank { fb.timeWindow },
                                roleLabel = sObj.optString("roleLabel").ifBlank { fb.roleLabel },
                                voiceOverLine = if (vo.split(Regex("\\s+")).size >= 6) vo else fb.voiceOverLine,
                                visualPrompt = finalVp,
                                durationSec = 5,
                                referenceType = resolveSceneReferenceType(idx, contentGoal, hasModelPhoto, productPhotoCount)
                            )
                        )
                    }
                }
            }
            val finalScenes = if (parsedScenes.size == 6) {
                parsedScenes
            } else {
                (parsedScenes + fallbackScript.scenes.drop(parsedScenes.size)).take(6)
            }
            val hookText = obj.optString("hook").ifBlank { finalScenes.first().voiceOverLine }
            val bodyText = obj.optString("body").ifBlank {
                finalScenes.drop(1).take(4).joinToString(" ") { it.voiceOverLine }
            }
            val ctaText = obj.optString("cta").ifBlank { finalScenes.last().voiceOverLine }
            VideoScript(
                hook = hookText,
                body = bodyText,
                cta = ctaText,
                selfCritiqueNote = obj.optString("selfCritiqueNote").ifBlank { fallbackScript.selfCritiqueNote },
                estimatedSeconds = 30,
                scenes = finalScenes,
                masterVisualAnchor = masterAnchor
            )
        }
    }

    private fun defaultTimeWindow(sceneIndex: Int): String = when (sceneIndex) {
        1 -> "00:00 - 00:05"
        2 -> "00:05 - 00:10"
        3 -> "00:10 - 00:15"
        4 -> "00:15 - 00:20"
        5 -> "00:20 - 00:25"
        else -> "00:25 - 00:30"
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
        idea: VideoIdea,
        script: VideoScript,
        useDemoMode: Boolean,
        hasModelPhoto: Boolean = false,
        productPhotoCount: Int = 0
    ): Result<Pair<List<ScenePrompt>, String>> = withContext(Dispatchers.IO) {
        val masterAnchor = script.masterVisualAnchor.ifBlank { DEFAULT_MASTER_VISUAL_ANCHOR }
        if (script.scenes.size == 6) {
            val preserved = script.scenes.mapIndexed { idx, scene ->
                val sceneNum = idx + 1
                scene.copy(
                    sceneIndex = sceneNum,
                    timeWindow = scene.timeWindow.ifBlank { defaultTimeWindow(sceneNum) },
                    durationSec = 5,
                    visualPrompt = buildConsistentVisualPrompt(scene.visualPrompt, masterAnchor, sceneNum),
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
                - Scene 1 (00:00 - 00:05 · Hook): Orang mengalami masalah ($problem) dengan ekspresi kaget/kesal melihat HP atau situasi nyata.
                - Scene 2 (00:05 - 00:10 · Masalah & Solusi): Karakter melihat dan mulai memegang produk/jasa ($product) secara natural.
                - Scene 3 (00:10 - 00:15 · Demonstrasi Produk): Close-up nyata produk "$product" yang langsung menunjukkan keunggulan ($benefit).
                - Scene 4 (00:15 - 00:20 · Bukti Nyata): Detail hasil nyata / perbandingan sebelum vs sesudah memakai $product di lingkungan sehari-hari.
                - Scene 5 (00:20 - 00:25 · Hasil Harian): Produk $product digunakan dengan mulus dalam aktivitas harian dengan pencahayaan alami.
                - Scene 6 (00:25 - 00:30 · CTA): Karakter yang sama tersenyum puas sambil memegang/menggunakan $product dengan meyakinkan (tanpa bicara ke kamera).
            """.trimIndent()
        } else {
            """
                MODE: KONTEN BIASA (EDUKASI & VIRAL) — WAJIB 6 SCENE × 5 DETIK = 30 DETIK UTUH.
                - Scene 1 (00:00 - 00:05 · Hook): Ekspresi kaget/penasaran alami melihat layar HP terkait topik "$niche".
                - Scene 2 (00:05 - 00:10 · Masalah Umum): Karakter yang sama berinteraksi atau memperhatikan kondisi masalah di topik "$niche".
                - Scene 3 (00:10 - 00:15 · Langkah 1): Langkah praktis pertama dalam aktivitas nyata (tanpa talking head).
                - Scene 4 (00:15 - 00:20 · Langkah 2): Close-up detail proses/bukti nyata yang relevan dengan isi naskah.
                - Scene 5 (00:20 - 00:25 · Hasil Nyata): Hasil perubahan positif yang langsung terlihat di aktivitas harian.
                - Scene 6 (00:25 - 00:30 · CTA): Karakter yang sama tersenyum puas dan mengangguk meyakinkan sambil memegang HP/catatan (tanpa bicara ke kamera).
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
            1. JUMLAH & DURASI: Wajib menghasilkan TEPAT 6 scene (sceneIndex 1..6), masing-masing durationSec = 5 (total 30 detik tanpa slow-motion atau looping).
            2. HINDARI LIP-SYNC KAKU (GAYA B-ROLL CINEMATIC): Audio memakai Voice Over TTS terpisah 30 detik, jadi karakter DILARANG berbicara langsung menghadap kamera (no talking head, no lip-sync, mouth closed or natural reactions only).
            3. DIALOG VO WAJIB LENGKAP: Setiap "voiceOverLine" wajib minimal 10–15 kata Bahasa Indonesia yang siap diucapkan pengisi suara.
            4. KATA KUNCI WAJIB: Setiap "visualPrompt" dalam Bahasa Inggris WAJIB dimulai dengan "Vertical 9:16 aspect ratio" dan WAJIB menyertakan persis kalimat kata kunci ini: "$PHOTOREALISTIC_KEYWORDS".

            Balas HANYA dalam JSON array valid (TEPAT 6 item):
            [
              {
                "sceneIndex": 1,
                "timeWindow": "00:00 - 00:05",
                "roleLabel": "Hook",
                "visualPrompt": "Vertical 9:16 aspect ratio, ..., $PHOTOREALISTIC_KEYWORDS",
                "voiceOverLine": "Kalimat ucapan VO 5 detik Bahasa Indonesia minimal 10-15 kata...",
                "durationSec": 5
              }
            ]
        """.trimIndent()

        runCatching {
            val raw = callGeminiJson(prompt)
            val cleaned = extractJsonArray(raw)
            val arr = JSONArray(cleaned)
            val fallback = demoScenes(
                niche = niche,
                contentGoal = contentGoal,
                salesBrief = salesBrief,
                idea = idea,
                script = script,
                hasModelPhoto = hasModelPhoto,
                productPhotoCount = productPhotoCount
            )
            val parsed = buildList {
                for (i in 0 until minOf(arr.length(), 6)) {
                    val obj = arr.getJSONObject(i)
                    val sceneNum = i + 1
                    val fb = fallback[i]
                    val vo = obj.optString("voiceOverLine").trim()
                    add(
                        ScenePrompt(
                            sceneIndex = sceneNum,
                            timeWindow = obj.optString("timeWindow").ifBlank { defaultTimeWindow(sceneNum) },
                            visualPrompt = ensurePhotorealisticPrompt(obj.optString("visualPrompt").ifBlank { fb.visualPrompt }),
                            voiceOverLine = if (vo.split(Regex("\\s+")).size >= 6) vo else fb.voiceOverLine,
                            durationSec = 5,
                            roleLabel = obj.optString("roleLabel").ifBlank { fb.roleLabel },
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
        revisionNote: String?,
        hasModelPhoto: Boolean = false,
        productPhotoCount: Int = 0
    ): VideoScript {
        val revisionTail = if (!revisionNote.isNullOrBlank()) " (${revisionNote.trim()})" else ""
        val draftHook: String
        val draftCta: String
        val critique: String

        if (contentGoal == ContentGoal.SALES_AFFILIATE) {
            val product = salesBrief.productName.ifBlank { "Produk Unggulan $niche" }
            val problem = salesBrief.targetProblem.ifBlank { "masalah harian yang bikin boros waktu" }
            draftHook = "${idea.hookAngle} Kalau kamu sering kesal gara-gara $problem, tonton video singkat ini sampai selesai."
            draftCta = "Jangan tunggu stoknya habis lagi, klik Keranjang Kuning sekarang atau chat admin lewat bio mumpung promo aktif!"
            critique = "AI Copywriter: Naskah lengkap 6 Scene × 5 detik = 30 detik dengan dialog VO 11–16 kata per adegan & prompt visual Meta AI fotorealistik ($product)."
        } else {
            draftHook = "${idea.hookAngle} Banyak orang belum sadar kalau kebiasaan kecil di topik $niche ini sering bikin rugi."
            draftCta = "Yuk simpan video ini biar gampang dipraktekin nanti, follow akun ini, dan tulis pengalamanmu di kolom komentar!"
            critique = "AI Editor: Naskah lengkap 6 Scene × 5 detik = 30 detik; setiap adegan memiliki dialog VO natural 11–16 kata dan prompt B-Roll sinematik."
        }

        val placeholderScript = VideoScript(
            hook = draftHook,
            body = "",
            cta = draftCta,
            selfCritiqueNote = critique,
            estimatedSeconds = 30
        )

        val scenes = demoScenes(
            niche = niche,
            contentGoal = contentGoal,
            salesBrief = salesBrief,
            idea = idea,
            script = placeholderScript,
            hasModelPhoto = hasModelPhoto,
            productPhotoCount = productPhotoCount,
            revisionTail = revisionTail
        )

        return VideoScript(
            hook = scenes.first().voiceOverLine,
            body = scenes.drop(1).take(4).joinToString(" ") { it.voiceOverLine },
            cta = scenes.last().voiceOverLine,
            selfCritiqueNote = critique,
            estimatedSeconds = 30,
            scenes = scenes,
            masterVisualAnchor = DEFAULT_MASTER_VISUAL_ANCHOR
        )
    }

    private fun demoScenes(
        niche: String,
        contentGoal: ContentGoal,
        salesBrief: SalesProductBrief,
        idea: VideoIdea,
        script: VideoScript,
        hasModelPhoto: Boolean = false,
        productPhotoCount: Int = 0,
        revisionTail: String = ""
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
            val productId = salesBrief.productName.ifBlank { "Produk Unggulan $niche" }
            val benefitId = salesBrief.mainBenefitPromo.ifBlank { "proses cepat, praktis, dan bergaransi resmi" }
            val problemId = salesBrief.targetProblem.ifBlank { "masalah harian yang bikin boros waktu" }

            val productEn = salesBrief.productName.ifBlank { "featured consumer product" }
            val benefitEn = salesBrief.mainBenefitPromo.ifBlank { "fast guaranteed result" }
            val problemEn = salesBrief.targetProblem.ifBlank { "daily frustration at home" }

            return listOf(
                ScenePrompt(
                    sceneIndex = 1,
                    timeWindow = "00:00 - 00:05",
                    roleLabel = "Hook",
                    referenceType = resolveSceneReferenceType(1, contentGoal, hasModelPhoto, productPhotoCount),
                    visualPrompt = buildConsistentVisualPrompt(
                        "${modelIdentityLock}candid B-roll action of a person looking at a smartphone screen with a surprised and frustrated expression while experiencing problem: $problemEn, not speaking to camera, no talking head, no lip-sync",
                        DEFAULT_MASTER_VISUAL_ANCHOR,
                        1
                    ),
                    voiceOverLine = script.hook.ifBlank {
                        "Masih sering pusing gara-gara $problemId tiap hari? Coba deh lihat cara paling gampang buat beresin masalah ini."
                    },
                    durationSec = 5
                ),
                ScenePrompt(
                    sceneIndex = 2,
                    timeWindow = "00:05 - 00:10",
                    roleLabel = "Masalah & Solusi",
                    referenceType = resolveSceneReferenceType(2, contentGoal, hasModelPhoto, productPhotoCount),
                    visualPrompt = buildConsistentVisualPrompt(
                        "${modelIdentityLock}candid B-roll of the same person picking up and inspecting $productEn naturally indoors, not speaking to camera, no talking head, no lip-sync",
                        DEFAULT_MASTER_VISUAL_ANCHOR,
                        2
                    ),
                    voiceOverLine = "Stop buang tenaga pakai cara lama yang ribet, sekarang kamu bisa langsung andalkan $productId setiap hari.$revisionTail",
                    durationSec = 5
                ),
                ScenePrompt(
                    sceneIndex = 3,
                    timeWindow = "00:10 - 00:15",
                    roleLabel = "Demonstrasi Produk",
                    referenceType = resolveSceneReferenceType(3, contentGoal, hasModelPhoto, productPhotoCount),
                    visualPrompt = buildConsistentVisualPrompt(
                        "${productLock}candid close-up B-roll demonstrating key feature of $productEn highlighting $benefitEn during real everyday use, focused hands in motion, no talking head, no lip-sync",
                        DEFAULT_MASTER_VISUAL_ANCHOR,
                        3
                    ),
                    voiceOverLine = "Yang bikin banyak orang langsung suka karena punya keunggulan nyata yaitu $benefitId tanpa harus keluar biaya besar.",
                    durationSec = 5
                ),
                ScenePrompt(
                    sceneIndex = 4,
                    timeWindow = "00:15 - 00:20",
                    roleLabel = "Bukti Nyata",
                    referenceType = resolveSceneReferenceType(4, contentGoal, hasModelPhoto, productPhotoCount),
                    visualPrompt = buildConsistentVisualPrompt(
                        "${productLock}natural before-and-after B-roll comparison showing $productEn solving $problemEn smoothly and cleanly on a sunlit table, person focused on task without speaking to camera",
                        DEFAULT_MASTER_VISUAL_ANCHOR,
                        4
                    ),
                    voiceOverLine = "Coba lihat perbedaannya sebelum dan sesudah dipakai, cara pakainya super simpel dan hasilnya langsung kelihatan rapi banget.",
                    durationSec = 5
                ),
                ScenePrompt(
                    sceneIndex = 5,
                    timeWindow = "00:20 - 00:25",
                    roleLabel = "Hasil Harian",
                    referenceType = resolveSceneReferenceType(5, contentGoal, hasModelPhoto, productPhotoCount),
                    visualPrompt = buildConsistentVisualPrompt(
                        "${productLock}everyday candid B-roll showing comfortable stress-free daily use of $productEn at home, warm natural window daylight, no talking head, no lip-sync",
                        DEFAULT_MASTER_VISUAL_ANCHOR,
                        5
                    ),
                    voiceOverLine = "Aktivitas harian jadi jauh lebih hemat waktu, lebih tenang, dan kualitasnya beneran terasa sejak pemakaian hari pertama.",
                    durationSec = 5
                ),
                ScenePrompt(
                    sceneIndex = 6,
                    timeWindow = "00:25 - 00:30",
                    roleLabel = "CTA",
                    referenceType = resolveSceneReferenceType(6, contentGoal, hasModelPhoto, productPhotoCount),
                    visualPrompt = buildConsistentVisualPrompt(
                        "${modelIdentityLock}${productLock}candid lifestyle B-roll of the satisfied character smiling warmly and convincingly while holding $productEn comfortably by a window, mouth closed without talking to camera, no lip-sync",
                        DEFAULT_MASTER_VISUAL_ANCHOR,
                        6
                    ),
                    voiceOverLine = script.cta.ifBlank {
                        "Mumpung promo hari ini masih aktif dan stoknya aman, buruan klik Keranjang Kuning atau hubungi link bio sekarang!"
                    },
                    durationSec = 5
                )
            )
        }

        return listOf(
            ScenePrompt(
                sceneIndex = 1,
                timeWindow = "00:00 - 00:05",
                roleLabel = "Hook",
                referenceType = resolveSceneReferenceType(1, contentGoal, hasModelPhoto, productPhotoCount),
                visualPrompt = buildConsistentVisualPrompt(
                    "${modelIdentityLock}candid B-roll of a person reacting with genuine surprise while looking down at a glowing smartphone screen on a wooden desk in an Indonesian home, not talking to camera, no talking head, no lip-sync, topic: ${idea.title}",
                    DEFAULT_MASTER_VISUAL_ANCHOR,
                    1
                ),
                voiceOverLine = script.hook.ifBlank {
                    "Pernah nggak kamu merasa hasil di topik $niche masih mentok padahal sudah coba macam-macam cara setiap hari?"
                },
                durationSec = 5
            ),
            ScenePrompt(
                sceneIndex = 2,
                timeWindow = "00:05 - 00:10",
                roleLabel = "Masalah Umum",
                referenceType = resolveSceneReferenceType(2, contentGoal, hasModelPhoto, productPhotoCount),
                visualPrompt = buildConsistentVisualPrompt(
                    "${modelIdentityLock}candid B-roll of the same person pausing during a busy daily routine related to $niche and noticing a common mistake, natural indoor daylight, no talking head, no lip-sync",
                    DEFAULT_MASTER_VISUAL_ANCHOR,
                    2
                ),
                voiceOverLine = "Faktanya banyak pemula di topik $niche masih terjebak kebiasaan lama yang bikin tenaga habis tapi hasilnya lambat.$revisionTail",
                durationSec = 5
            ),
            ScenePrompt(
                sceneIndex = 3,
                timeWindow = "00:10 - 00:15",
                roleLabel = "Langkah 1",
                referenceType = resolveSceneReferenceType(3, contentGoal, hasModelPhoto, productPhotoCount),
                visualPrompt = buildConsistentVisualPrompt(
                    "natural over-the-shoulder B-roll showing hands demonstrating the first practical step for $niche at a sunlit wooden desk, no talking head, no lip-sync",
                    DEFAULT_MASTER_VISUAL_ANCHOR,
                    3
                ),
                voiceOverLine = "Langkah pertama yang wajib kamu ubah adalah mengenali akar masalahnya dulu sebelum asal meniru trik yang lagi ramai.",
                durationSec = 5
            ),
            ScenePrompt(
                sceneIndex = 4,
                timeWindow = "00:15 - 00:20",
                roleLabel = "Langkah 2",
                referenceType = resolveSceneReferenceType(4, contentGoal, hasModelPhoto, productPhotoCount),
                visualPrompt = buildConsistentVisualPrompt(
                    "close-up candid B-roll of fingers tapping a smartphone and adjusting settings cleanly in real-world Indonesian room lighting, focused action without speaking to camera",
                    DEFAULT_MASTER_VISUAL_ANCHOR,
                    4
                ),
                voiceOverLine = "Kedua, langsung terapkan satu pengaturan inti yang paling berpengaruh supaya proses harianmu jadi jauh lebih cepat dan ringan.",
                durationSec = 5
            ),
            ScenePrompt(
                sceneIndex = 5,
                timeWindow = "00:20 - 00:25",
                roleLabel = "Hasil Nyata",
                referenceType = resolveSceneReferenceType(5, contentGoal, hasModelPhoto, productPhotoCount),
                visualPrompt = buildConsistentVisualPrompt(
                    "candid B-roll showing clear visible improvement and smooth workflow results in daily Indonesian life, relaxed natural motion, no talking head, no lip-sync",
                    DEFAULT_MASTER_VISUAL_ANCHOR,
                    5
                ),
                voiceOverLine = "Kalau dilakukan konsisten seminggu saja, perubahan hasilnya langsung kelihatan jelas dan kerjaanmu terasa jauh lebih santai.",
                durationSec = 5
            ),
            ScenePrompt(
                sceneIndex = 6,
                timeWindow = "00:25 - 00:30",
                roleLabel = "CTA",
                referenceType = resolveSceneReferenceType(6, contentGoal, hasModelPhoto, productPhotoCount),
                visualPrompt = buildConsistentVisualPrompt(
                    "${modelIdentityLock}candid B-roll of the satisfied person smiling warmly and nodding convincingly while holding a smartphone or notebook by a sunlit window, mouth closed without talking to camera, no lip-sync",
                    DEFAULT_MASTER_VISUAL_ANCHOR,
                    6
                ),
                voiceOverLine = script.cta.ifBlank {
                    "Simpan video ini sekarang biar nggak lupa, tekan follow, lalu tulis di komentar poin mana yang mau kamu coba!"
                },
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
