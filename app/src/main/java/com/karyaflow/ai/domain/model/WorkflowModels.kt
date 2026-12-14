package com.karyaflow.ai.domain.model

enum class WorkflowStep(
    val stepNumber: Int,
    val title: String,
    val description: String,
    val isHumanCheckpoint: Boolean = false
) {
    IDE(1, "Konsep", "Pengaturan studio & riset tren"),
    PILIH_IDE(2, "Tren", "Kurasi ide & sudut pandang viral"),
    NASKAH(3, "Naskah", "Penulisan & kalibrasi alur adegan"),
    CEK_NASKAH(4, "Review", "Tinjau naskah sebelum produksi", isHumanCheckpoint = true),
    PRODUKSI(5, "Produksi", "Render adegan, VO & subtitle"),
    CEK_VIDEO(6, "Pratinjau", "Tinjau kualitas video akhir", isHumanCheckpoint = true),
    POSTING(7, "Publikasi", "Jadwal rilis 06:00 • 13:00 • 18:00 WIB"),
    ANALISA(8, "Analisa", "Catatan metrik & insight tayangan");

    companion object {
        fun fromNumber(number: Int): WorkflowStep =
            entries.firstOrNull { it.stepNumber == number } ?: IDE
    }
}

enum class AspectRatioOption(
    val code: String,
    val label: String,
    val shortLabel: String,
    val ratioFloat: Float,
    val promptPrefix: String,
    val captionSafeZone: String
) {
    VERTICAL_9_16(
        code = "9:16",
        label = "Vertikal 9:16 (TikTok / Reels / Shorts)",
        shortLabel = "9:16 Vertikal",
        ratioFloat = 9f / 16f,
        promptPrefix = "Vertical 9:16 portrait aspect ratio, framed for mobile vertical screen, ",
        captionSafeZone = "lower-center vertical safe zone"
    ),
    HORIZONTAL_16_9(
        code = "16:9",
        label = "Horizontal 16:9 (YouTube / Facebook Landscape)",
        shortLabel = "16:9 Horizontal",
        ratioFloat = 16f / 9f,
        promptPrefix = "Horizontal 16:9 widescreen cinema aspect ratio, wide cinematic framing, ",
        captionSafeZone = "bottom-center widescreen safe zone"
    );

    companion object {
        fun fromCode(code: String?): AspectRatioOption =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) || it.name == code } ?: VERTICAL_9_16
    }
}

enum class StoryGenre(
    val label: String,
    val stylePrompt: String,
    val bgmMood: String,
    val ttsMoodId: String,
    val ttsMoodEn: String,
    val isAnimated3D: Boolean = false
) {
    DRAMA_ID(
        label = "Drama Indonesia",
        stylePrompt = "cinematic Indonesian family/romantic TV drama photography, warm emotional lighting, expressive authentic Indonesian faces, 35mm lens shallow depth of field",
        bgmMood = "warm emotional acoustic piano and gentle Indonesian strings instrumental mood",
        ttsMoodId = "Penuh penghayatan emosional ala sinetron/film drama Indonesia yang hangat, dramatis, dan menyentuh",
        ttsMoodEn = "Warm, heartfelt cinematic drama storytelling tone with expressive emotional pacing"
    ),
    KDRAMA(
        label = "Drama Korea (K-Drama)",
        stylePrompt = "Korean drama (K-Drama) cinematic aesthetic, soft pastel golden-hour rim light, clean romantic urban atmosphere, 50mm anamorphic bokeh, expressive glances",
        bgmMood = "romantic sentimental K-Drama OST piano and delicate strings instrumental mood",
        ttsMoodId = "Gaya penceritaan K-Drama yang lembut, romantis, penuh ketegangan hati, dan ekspresif",
        ttsMoodEn = "Sentimental K-Drama OST narration tone with intimate, emotional cadence"
    ),
    ACTION(
        label = "Film Action / Laga",
        stylePrompt = "high-octane theatrical action cinema look, dynamic tracking camera motion, dramatic high-contrast teal-amber lighting, crisp motion detail, intense expressions",
        bgmMood = "intense rhythmic cinematic action percussion and dark bass pulse instrumental mood",
        ttsMoodId = "Tegas, cepat, penuh adrenalin, berwibawa, dan memacu ketegangan ala trailer film laga",
        ttsMoodEn = "Bold, urgent theatrical action trailer voice with high intensity and punch"
    ),
    HORROR(
        label = "Horor / Misteri",
        stylePrompt = "eerie atmospheric mystery thriller cinematography, moody low-key shadows, cold moonlit blue & dim amber corridor light, suspenseful slow camera push-in",
        bgmMood = "eerie tense mystery suspense drone and subtle haunting strings instrumental mood",
        ttsMoodId = "Pelan, mencekam, misterius, berbisik penuh ketegangan ala cerita horor malam",
        ttsMoodEn = "Low, eerie suspenseful mystery voice with chilling deliberate pauses"
    ),
    ANIMATION_3D(
        label = "Animasi 3D Sinematik",
        stylePrompt = "High-end 3D CGI cinematic animated movie style, Pixar and DreamWorks inspired expressive characters, rich volumetric lighting, finely detailed 3D textures, vibrant colors, 4k CGI animation, no live-action",
        bgmMood = "whimsical sweeping orchestral cinematic 3D animated film score instrumental mood",
        ttsMoodId = "Hidup, ekspresif, ceria dan imajinatif ala pengisi suara film animasi 3D layar lebar",
        ttsMoodEn = "Vibrant, expressive theatrical 3D animated movie storyteller voice",
        isAnimated3D = true
    ),
    COMEDY(
        label = "Komedi / Sketsa",
        stylePrompt = "bright lively modern comedy sketch cinematography, vibrant crisp indoor/outdoor daylight, expressive comedic timing and reaction shots, natural handheld punch",
        bgmMood = "lighthearted bouncy playful pizzicato comedy sketch instrumental mood",
        ttsMoodId = "Santai, jenaka, ekspresif, penuh energi komedi sketsa yang mengundang tawa",
        ttsMoodEn = "Upbeat, witty comedic sketch timing with playful expressive inflection"
    );

    companion object {
        fun fromName(name: String?): StoryGenre =
            entries.firstOrNull {
                it.name.equals(name, ignoreCase = true) || it.label.equals(name, ignoreCase = true)
            } ?: DRAMA_ID
    }
}

enum class AudienceTarget(
    val code: String,
    val label: String,
    val shortLabel: String,
    val rssUrl: String,
    val geo: String
) {
    INDONESIA(
        code = "ID",
        label = "Target Indonesia (Bahasa Indonesia)",
        shortLabel = "Indonesia (ID)",
        rssUrl = "https://trends.google.co.id/trending/rss?geo=ID",
        geo = "ID"
    ),
    GLOBAL_ENGLISH(
        code = "US",
        label = "Target Luar Negeri / Global (Full English)",
        shortLabel = "Global (Full English)",
        rssUrl = "https://trends.google.com/trending/rss?geo=US",
        geo = "US"
    );

    companion object {
        fun fromCode(code: String?): AudienceTarget =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) || it.name == code } ?: INDONESIA
    }
}

enum class GeminiVoiceOption(
    val voiceName: String,
    val label: String,
    val genderTag: String
) {
    AOEDE("Aoede", "Aoede (Wanita · Emosional)", "Wanita"),
    CHARON("Charon", "Charon (Pria · Berwibawa)", "Pria"),
    PUCK("Puck", "Puck (Pria · Energik)", "Pria"),
    ZEPHYR("Zephyr", "Zephyr (Wanita · Hangat)", "Wanita");

    companion object {
        fun fromVoiceName(name: String?): GeminiVoiceOption =
            entries.firstOrNull { it.voiceName.equals(name, ignoreCase = true) || it.name == name } ?: AOEDE
    }
}

val SCENE_COUNT_OPTIONS: List<Int> = listOf(3, 4, 6, 8, 10, 12)

data class DramaSeriesProfile(
    val seriesTitle: String = "",
    val episodeNumber: Int = 1,
    val synopsis: String = "",
    val characterBible: String = "",
    val lastCliffhangerSummary: String = "",
    val mainLocation: String = "",
    val castMembers: List<String> = emptyList(),
    val includeBackgroundExtras: Boolean = true
)

enum class EpisodeProductionStatus(val label: String) {
    BELUM_DIBUAT("Belum Dibuat"),
    NASKAH_SIAP("Naskah Siap"),
    SELESAI("Selesai");

    companion object {
        fun fromName(name: String?): EpisodeProductionStatus =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) || it.label.equals(name, ignoreCase = true) }
                ?: BELUM_DIBUAT
    }
}

fun resolveDramaActLabel(episodeNumber: Int): String = when (episodeNumber) {
    in 1..20 -> "Babak 1 · Pengenalan & Konflik Awal (Ep 1–20)"
    in 21..45 -> "Babak 2 · Eskalasi & Pengkhianatan (Ep 21–45)"
    in 46..75 -> "Babak 3 · Plot Twist & Pembalasan (Ep 46–75)"
    else -> "Babak 4 · Klimaks & Tamat (Ep 76–90)"
}

data class DramaEpisodeOutline(
    val episodeNumber: Int,
    val episodeTitle: String = "",
    val actLabel: String = resolveDramaActLabel(episodeNumber),
    val coreSummary: String = "",
    val cliffhanger: String = "",
    val status: EpisodeProductionStatus = EpisodeProductionStatus.BELUM_DIBUAT,
    val generatedScript: VideoScript? = null
)

enum class MasterVisualAssetType(
    val label: String,
    val badge: String
) {
    CHARACTER("Master Character Sheet", "KARAKTER"),
    LOCATION("Master Location Sheet", "LOKASI");

    companion object {
        fun fromName(name: String?): MasterVisualAssetType =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) || it.label.equals(name, ignoreCase = true) }
                ?: CHARACTER
    }
}

data class MasterVisualAsset(
    val id: String,
    val assetType: MasterVisualAssetType,
    val title: String,
    val subtitle: String = "",
    val storyboardPrompt: String = "",
    val localImagePath: String = "",
    val keywords: List<String> = emptyList()
)

data class MasterStoryBlueprint(
    val seriesTitle: String = "",
    val mainPremise: String = "",
    val characterBible: String = "",
    val mainLocation: String = "",
    val locations: List<String> = emptyList(),
    val castMembers: List<String> = emptyList(),
    val masterVisualAssets: List<MasterVisualAsset> = emptyList(),
    val genreName: String = StoryGenre.DRAMA_ID.name,
    val totalEpisodes: Int = 90,
    val episodes: List<DramaEpisodeOutline> = emptyList(),
    val createdAtMillis: Long = 0L
)

data class TrendingTopic(
    val title: String,
    val approxTraffic: String,
    val pubDate: String = "",
    val newsHint: String = ""
)

data class VideoIdea(
    val id: String,
    val title: String,
    val hookAngle: String,
    val angleTag: String = "Viral",
    val trendSource: String = ""
)

data class VideoScript(
    val hook: String,
    val body: String,
    val cta: String,
    val selfCritiqueNote: String,
    val estimatedSeconds: Int = 30,
    val scenes: List<ScenePrompt> = emptyList(),
    val masterVisualAnchor: String = "",
    val cliffhangerSummary: String = "",
    val seriesTitle: String = "",
    val episodeTitle: String = ""
) {
    val title: String
        get() = seriesTitle
}

data class ScenePrompt(
    val sceneIndex: Int,
    val visualPrompt: String,
    val voiceOverLine: String,
    val durationSec: Int = 5,
    val roleLabel: String = "",
    val referenceType: String = "",
    val timeWindow: String = "",
    val dialogAktor: String = "",
    val narasiVo: String = "",
    val voEnabled: Boolean = false,
    val castInScene: List<String> = emptyList(),
    val backgroundExtras: String = "",
    val cameraShotLabel: String = ""
)

enum class DramaCameraShot(
    val sceneNumber: Int,
    val badgeLabel: String,
    val arcStageLabel: String,
    val directorDirectiveEn: String
) {
    MEDIUM_WIDE_SHOT(
        sceneNumber = 1,
        badgeLabel = "MEDIUM-WIDE SHOT",
        arcStageLabel = "Golden Hook & Establishing (00–10s)",
        directorDirectiveEn = "MEDIUM-WIDE SHOT (35mm lens): establish lead characters and locked room together jumping straight into the emotional conflict trigger (zero slow door-entry filler), clear spatial blocking and eyeline"
    ),
    CLOSE_UP_PORTRAIT(
        sceneNumber = 2,
        badgeLabel = "CLOSE-UP PORTRAIT",
        arcStageLabel = "Shot Tokoh A (10–20s)",
        directorDirectiveEn = "CLOSE-UP PORTRAIT (50mm-85mm shallow depth of field): crisp sharp focus on Speaker A's face, tears, and raw emotion with soft bokeh background matching exact same room lighting"
    ),
    CLOSE_UP_REACTION(
        sceneNumber = 3,
        badgeLabel = "REVERSE CLOSE-UP",
        arcStageLabel = "Reverse-Shot Tokoh B (20–30s)",
        directorDirectiveEn = "CLOSE-UP REACTION & DIALOGUE REVERSE-SHOT (50mm-85mm shallow bokeh): opposite eyeline framing highlighting Counter-Speaker B reacting and replying intensely in the same room"
    ),
    OVER_THE_SHOULDER_TWO_SHOT(
        sceneNumber = 4,
        badgeLabel = "OVER-THE-SHOULDER",
        arcStageLabel = "Eskalasi & Figuran (30–40s)",
        directorDirectiveEn = "OVER-THE-SHOULDER TWO-SHOT (35mm-50mm): dynamic confrontation across the room showing Speaker, foreground shoulder, and subtle reactions of other cast/extras in the same room"
    ),
    TIGHT_CLOSE_UP_INSERT(
        sceneNumber = 5,
        badgeLabel = "TIGHT INSERT / REACTION",
        arcStageLabel = "Plot Twist / Bukti (40–50s)",
        directorDirectiveEn = "TIGHT CLOSE-UP / INSERT SHOT (85mm macro-cinema): tight framing on the retrieved physical evidence prop (envelope, contract, ultrasound, phone, or ring), stunned facial gasp, or sudden 3rd character entrance"
    ),
    DRAMATIC_SLOW_PUSH_IN(
        sceneNumber = 6,
        badgeLabel = "DRAMATIC SLOW PUSH-IN",
        arcStageLabel = "Cliffhanger Gantung (50–60s)",
        directorDirectiveEn = "DRAMATIC SLOW PUSH-IN CAMERA: steady cinematic dolly push-in tightening onto lead character's shocked/determined face at the climax cliffhanger cut off cleanly at 60s"
    );

    companion object {
        fun resolveForScene(sceneIndex: Int): DramaCameraShot {
            val slotZeroBased = (sceneIndex - 1).coerceAtLeast(0) % entries.size
            return entries.getOrElse(slotZeroBased) { MEDIUM_WIDE_SHOT }
        }
    }
}

enum class DramaBgmMood(
    val code: String,
    val label: String,
    val description: String
) {
    TEGANG_MISTERI(
        code = "TEGANG_MISTERI",
        label = "Tegang & Misteri",
        description = "Drone gelap & ketegangan suspens dramatis"
    ),
    SEDIH_PENGKHIANATAN(
        code = "SEDIH_PENGKHIANATAN",
        label = "Sedih & Pengkhianatan",
        description = "Nada minor menyentuh penuh luka batin"
    ),
    ROMANTIS_EMOSIONAL(
        code = "ROMANTIS_EMOSIONAL",
        label = "Romantis Emosional",
        description = "Pad hangat & melodi lembut menyayat hati"
    ),
    KONFLIK_CEO(
        code = "KONFLIK_CEO",
        label = "Konflik Keluarga / CEO",
        description = "Strum orkestra tegang & wibawa korporat"
    ),
    CUSTOM_MP3(
        code = "CUSTOM_MP3",
        label = "Pilih File Audio Sendiri (MP3)",
        description = "Gunakan file audio pilihan dari penyimpanan HP"
    ),
    NONE(
        code = "NONE",
        label = "Tanpa Musik",
        description = "Hanya Voice-Over, dialog klip, & SFX klimaks"
    );

    companion object {
        fun fromCode(code: String?): DramaBgmMood =
            entries.firstOrNull {
                it.code.equals(code, ignoreCase = true) ||
                    it.name.equals(code, ignoreCase = true) ||
                    it.label.equals(code, ignoreCase = true)
            } ?: TEGANG_MISTERI
    }
}

data class SavedDramaProjectSummary(
    val projectId: String,
    val seriesTitle: String,
    val genreName: String = StoryGenre.DRAMA_ID.name,
    val activeEpisodeNumber: Int = 1,
    val mainPremise: String = "",
    val mainLocation: String = "",
    val castMembers: List<String> = emptyList(),
    val savedAssetCount: Int = 0,
    val totalAssetCount: Int = 0,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class DownloadedClip(
    val sceneIndex: Int,
    val fileName: String,
    val localUri: String,
    val localPath: String = "",
    val driveBackedUp: Boolean = false
)

data class CaptionOption(
    val label: String,
    val caption: String,
    val hashtags: String
)

enum class NichePreset(val label: String) {
    TECH("Teknologi & HP"),
    MOTIVATION("Motivasi & Bisnis"),
    FUN_FACTS("Fakta Unik"),
    CUSTOM("Custom Niche")
}

enum class ContentGoal(val label: String) {
    EDUCATION_VIRAL("Konten Biasa (Edukasi & Viral)"),
    SALES_AFFILIATE("Konten Jualan (Produk & Affiliate)"),
    DRAMA_SERIES("Drama Series (1 Menit / 6×10s)");

    companion object {
        fun fromName(name: String?): ContentGoal =
            entries.firstOrNull { it.name == name } ?: EDUCATION_VIRAL
    }
}

data class SalesProductBrief(
    val productName: String = "",
    val mainBenefitPromo: String = "",
    val targetProblem: String = ""
)

enum class ScheduleSlot(
    val slotNumber: Int,
    val title: String,
    val periodName: String,
    val hour: Int,
    val minute: Int,
    val timeLabel: String
) {
    MORNING(1, "Slot 1 — Jadwal Pagi", "Pagi", 6, 0, "06:00 WIB"),
    NOON(2, "Slot 2 — Jadwal Siang", "Siang", 13, 0, "13:00 WIB"),
    EVENING(3, "Slot 3 — Jadwal Sore", "Sore", 18, 0, "18:00 WIB");

    companion object {
        fun fromNumber(number: Int): ScheduleSlot =
            entries.firstOrNull { it.slotNumber == number } ?: MORNING
    }
}

enum class SocialPlatform(
    val displayName: String,
    val packageName: String
) {
    FACEBOOK("Facebook", "com.facebook.katana"),
    TIKTOK("TikTok", "com.zhiliaoapp.musically"),
    YOUTUBE("YouTube", "com.google.android.youtube")
}

data class ScheduleSlotStatus(
    val slot: ScheduleSlot,
    val statusText: String = "Menunggu Jam Tayang",
    val lastTriggeredLabel: String = "",
    val webhookSent: Boolean = false
)

enum class VideoRenderEngine(
    val badgeLabel: String,
    val shortName: String,
    val targetUrl: String,
    val hostDomain: String
) {
    GOOGLE_FLOW(
        badgeLabel = "[GOOGLE FLOW]",
        shortName = "Google Flow",
        targetUrl = "https://labs.google/fx/tools/flow",
        hostDomain = "labs.google"
    ),
    META_AI(
        badgeLabel = "[META AI]",
        shortName = "Meta AI",
        targetUrl = "https://www.meta.ai",
        hostDomain = "meta.ai"
    )
}

fun resolveEpisodeSlotIndex(
    sceneIndex: Int,
    isDramaSeries: Boolean = true
): Int {
    if (!isDramaSeries) return sceneIndex.coerceIn(1, 12)
    return ((sceneIndex - 1).coerceAtLeast(0) % 6) + 1
}

fun resolveGlobalSceneNumber(
    sceneIndex: Int,
    episodeNumber: Int,
    isDramaSeries: Boolean
): Int {
    if (!isDramaSeries) return sceneIndex.coerceAtLeast(1)
    val safeEpisode = episodeNumber.coerceAtLeast(1)
    val slot = resolveEpisodeSlotIndex(sceneIndex, true)
    return ((safeEpisode - 1) * 6) + slot
}

fun formatGlobalSceneNumber2(globalNumber: Int): String =
    globalNumber.coerceAtLeast(1).toString().padStart(2, '0')

fun formatGlobalSceneNumber3(globalNumber: Int): String =
    globalNumber.coerceAtLeast(1).toString().padStart(3, '0')

fun resolveEpisodeGlobalSceneRange(
    episodeNumber: Int,
    sceneCount: Int = 6
): IntRange {
    val safeEp = episodeNumber.coerceAtLeast(1)
    val safeCount = sceneCount.coerceAtLeast(1)
    val start = ((safeEp - 1) * safeCount) + 1
    return start..(start + safeCount - 1)
}

fun buildEpisodeSceneClipFileName(
    episodeNumber: Int,
    sceneIndex: Int,
    isDramaSeries: Boolean = true
): String {
    if (!isDramaSeries) {
        return "karyaflow_scene_${sceneIndex.coerceIn(1, 12)}.mp4"
    }
    val safeEp = episodeNumber.coerceAtLeast(1)
    val globalNum = resolveGlobalSceneNumber(sceneIndex, safeEp, true)
    return "ep${safeEp}_scene_${formatGlobalSceneNumber3(globalNum)}.mp4"
}

fun resolveRenderEngineForScene(
    sceneIndex: Int,
    autoHybridMode: Boolean
): VideoRenderEngine {
    if (!autoHybridMode) return VideoRenderEngine.META_AI
    val slot = resolveEpisodeSlotIndex(sceneIndex, isDramaSeries = true)
    return when (slot) {
        1, 5, 6 -> VideoRenderEngine.GOOGLE_FLOW
        else -> VideoRenderEngine.META_AI
    }
}

