package com.karyaflow.ai.domain.model

enum class WorkflowStep(
    val stepNumber: Int,
    val title: String,
    val description: String,
    val isHumanCheckpoint: Boolean = false
) {
    IDE(1, "Ide", "5 ide video dikirim tiap pagi"),
    PILIH_IDE(2, "Pilih ide", "Ide #1 dipilih otomatis dalam 1 detik"),
    NASKAH(3, "Naskah", "Ditulis lalu diperiksa sendiri oleh AI"),
    CEK_NASKAH(4, "Cek naskah", "Tombol setuju atau ulang", isHumanCheckpoint = true),
    PRODUKSI(5, "Produksi", "Meta AI video 9:16 + suara & teks"),
    CEK_VIDEO(6, "Cek video", "Tonton dulu sebelum tayang", isHumanCheckpoint = true),
    POSTING(7, "Posting", "Jadwal 06:00 • 13:00 • 18:00 WIB"),
    ANALISA(8, "Analisa", "Hasilnya dicatat untuk ide berikutnya");

    companion object {
        fun fromNumber(number: Int): WorkflowStep =
            entries.firstOrNull { it.stepNumber == number } ?: IDE
    }
}

data class VideoIdea(
    val id: String,
    val title: String,
    val hookAngle: String,
    val angleTag: String = "Viral"
)

data class VideoScript(
    val hook: String,
    val body: String,
    val cta: String,
    val selfCritiqueNote: String,
    val estimatedSeconds: Int = 30,
    val scenes: List<ScenePrompt> = emptyList(),
    val masterVisualAnchor: String = ""
)

data class ScenePrompt(
    val sceneIndex: Int,
    val visualPrompt: String,
    val voiceOverLine: String,
    val durationSec: Int = 5,
    val roleLabel: String = "",
    val referenceType: String = "",
    val timeWindow: String = ""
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
    SALES_AFFILIATE("Konten Jualan (Produk & Affiliate)");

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

