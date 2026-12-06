package com.karyaflow.ai.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import com.karyaflow.ai.domain.model.ContentGoal
import com.karyaflow.ai.domain.model.NichePreset
import com.karyaflow.ai.domain.model.SalesProductBrief
import com.karyaflow.ai.domain.model.ScheduleSlot
import com.karyaflow.ai.domain.model.ScheduleSlotStatus

class PreferencesStore(context: Context) {
    private val appContext = context.applicationContext

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("karyaflow_prefs", Context.MODE_PRIVATE)

    private val securePrefs: SharedPreferences by lazy {
        runCatching {
            val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
            EncryptedSharedPreferences.create(
                "karyaflow_secure_prefs",
                masterKeyAlias,
                appContext,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            appContext.getSharedPreferences("karyaflow_secure_fallback", Context.MODE_PRIVATE)
        }
    }

    var selectedNichePreset: String
        get() = prefs.getString(KEY_NICHE_PRESET, NichePreset.TECH.label) ?: NichePreset.TECH.label
        set(value) = prefs.edit().putString(KEY_NICHE_PRESET, value).apply()

    var customNicheText: String
        get() = prefs.getString(KEY_CUSTOM_NICHE, "Kuliner UMKM & Resep Kilat") ?: "Kuliner UMKM & Resep Kilat"
        set(value) = prefs.edit().putString(KEY_CUSTOM_NICHE, value).apply()

    var isDemoMode: Boolean
        get() = prefs.getBoolean(KEY_DEMO_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_DEMO_MODE, value).apply()

    var autoSelectBestIdea: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SELECT_BEST_IDEA, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_SELECT_BEST_IDEA, value).apply()

    var contentGoal: ContentGoal
        get() = ContentGoal.fromName(prefs.getString(KEY_CONTENT_GOAL, ContentGoal.EDUCATION_VIRAL.name))
        set(value) = prefs.edit().putString(KEY_CONTENT_GOAL, value.name).apply()

    var salesProductName: String
        get() = prefs.getString(KEY_SALES_PRODUCT_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SALES_PRODUCT_NAME, value).apply()

    var salesMainBenefitPromo: String
        get() = prefs.getString(KEY_SALES_BENEFIT_PROMO, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SALES_BENEFIT_PROMO, value).apply()

    var salesTargetProblem: String
        get() = prefs.getString(KEY_SALES_TARGET_PROBLEM, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SALES_TARGET_PROBLEM, value).apply()

    var autoDriveBackup: Boolean
        get() = prefs.getBoolean(KEY_AUTO_DRIVE_BACKUP, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_DRIVE_BACKUP, value).apply()

    var driveFolderUri: String?
        get() = prefs.getString(KEY_DRIVE_FOLDER_URI, null)
        set(value) = prefs.edit().putString(KEY_DRIVE_FOLDER_URI, value).apply()

    var modelPhotoUri: String?
        get() = prefs.getString(KEY_MODEL_PHOTO_URI, null)
        set(value) = prefs.edit().putString(KEY_MODEL_PHOTO_URI, value).apply()

    var productPhotoUris: List<String>
        get() {
            val raw = prefs.getString(KEY_PRODUCT_PHOTO_URIS, null) ?: return emptyList()
            return runCatching {
                val arr = org.json.JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i)
                        if (item.isNotBlank()) add(item)
                    }
                }.take(3)
            }.getOrDefault(emptyList())
        }
        set(value) {
            val arr = org.json.JSONArray()
            value.filter { it.isNotBlank() }.distinct().take(3).forEach { arr.put(it) }
            prefs.edit().putString(KEY_PRODUCT_PHOTO_URIS, arr.toString()).apply()
        }

    var scheduleAutoUploadEnabled: Boolean
        get() = prefs.getBoolean(KEY_SCHEDULE_AUTO_UPLOAD, true)
        set(value) = prefs.edit().putBoolean(KEY_SCHEDULE_AUTO_UPLOAD, value).apply()

    var webhookUrl: String
        get() = prefs.getString(KEY_WEBHOOK_URL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_WEBHOOK_URL, value.trim()).apply()

    fun getSlotStatus(slot: ScheduleSlot): ScheduleSlotStatus {
        val statusText = prefs.getString("${KEY_SLOT_STATUS_PREFIX}${slot.slotNumber}", "Siap Tayang")
            ?: "Siap Tayang"
        val lastTriggered = prefs.getString("${KEY_SLOT_LAST_PREFIX}${slot.slotNumber}", "") ?: ""
        val webhookSent = prefs.getBoolean("${KEY_SLOT_WEBHOOK_PREFIX}${slot.slotNumber}", false)
        return ScheduleSlotStatus(
            slot = slot,
            statusText = statusText,
            lastTriggeredLabel = lastTriggered,
            webhookSent = webhookSent
        )
    }

    fun getAllSlotStatuses(): List<ScheduleSlotStatus> =
        ScheduleSlot.entries.map { getSlotStatus(it) }

    fun setSlotStatus(
        slot: ScheduleSlot,
        statusText: String,
        lastTriggeredLabel: String,
        webhookSent: Boolean
    ) {
        prefs.edit()
            .putString("${KEY_SLOT_STATUS_PREFIX}${slot.slotNumber}", statusText)
            .putString("${KEY_SLOT_LAST_PREFIX}${slot.slotNumber}", lastTriggeredLabel)
            .putBoolean("${KEY_SLOT_WEBHOOK_PREFIX}${slot.slotNumber}", webhookSent)
            .apply()
    }

    fun getEffectiveNiche(): String {
        return if (selectedNichePreset == NichePreset.CUSTOM.label) {
            customNicheText.ifBlank { NichePreset.TECH.label }
        } else {
            selectedNichePreset
        }
    }

    fun getSalesBrief(): SalesProductBrief {
        return SalesProductBrief(
            productName = salesProductName,
            mainBenefitPromo = salesMainBenefitPromo,
            targetProblem = salesTargetProblem
        )
    }

    var metaAiLoginEmail: String
        get() = securePrefs.getString(KEY_META_LOGIN_EMAIL, "") ?: ""
        set(value) = securePrefs.edit().putString(KEY_META_LOGIN_EMAIL, value.trim()).apply()

    var metaAiLoginPassword: String
        get() = securePrefs.getString(KEY_META_LOGIN_PASSWORD, "") ?: ""
        set(value) = securePrefs.edit().putString(KEY_META_LOGIN_PASSWORD, value).apply()

    fun saveMetaAiLoginCredentials(email: String, password: String) {
        securePrefs.edit()
            .putString(KEY_META_LOGIN_EMAIL, email.trim())
            .putString(KEY_META_LOGIN_PASSWORD, password)
            .apply()
    }

    fun clearMetaAiLoginCredentials() {
        securePrefs.edit()
            .remove(KEY_META_LOGIN_EMAIL)
            .remove(KEY_META_LOGIN_PASSWORD)
            .apply()
    }

    companion object {
        private const val KEY_NICHE_PRESET = "niche_preset"
        private const val KEY_CUSTOM_NICHE = "custom_niche"
        private const val KEY_DEMO_MODE = "demo_mode"
        private const val KEY_AUTO_SELECT_BEST_IDEA = "auto_select_best_idea"
        private const val KEY_CONTENT_GOAL = "content_goal"
        private const val KEY_SALES_PRODUCT_NAME = "sales_product_name"
        private const val KEY_SALES_BENEFIT_PROMO = "sales_benefit_promo"
        private const val KEY_SALES_TARGET_PROBLEM = "sales_target_problem"
        private const val KEY_AUTO_DRIVE_BACKUP = "auto_drive_backup"
        private const val KEY_DRIVE_FOLDER_URI = "drive_folder_uri"
        private const val KEY_MODEL_PHOTO_URI = "model_photo_uri"
        private const val KEY_PRODUCT_PHOTO_URIS = "product_photo_uris"
        private const val KEY_SCHEDULE_AUTO_UPLOAD = "schedule_auto_upload_enabled"
        private const val KEY_WEBHOOK_URL = "webhook_url"
        private const val KEY_SLOT_STATUS_PREFIX = "slot_status_"
        private const val KEY_SLOT_LAST_PREFIX = "slot_last_"
        private const val KEY_SLOT_WEBHOOK_PREFIX = "slot_webhook_"
        private const val KEY_META_LOGIN_EMAIL = "meta_ai_login_email"
        private const val KEY_META_LOGIN_PASSWORD = "meta_ai_login_password"
    }
}
