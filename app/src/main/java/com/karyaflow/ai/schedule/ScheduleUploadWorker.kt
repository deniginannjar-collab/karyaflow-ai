package com.karyaflow.ai.schedule

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.karyaflow.ai.data.local.JsonMapper
import com.karyaflow.ai.data.local.KaryaFlowDatabase
import com.karyaflow.ai.data.local.PreferencesStore
import com.karyaflow.ai.domain.model.ScheduleSlot
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.util.Locale
import java.util.concurrent.TimeUnit

class ScheduleUploadWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    override suspend fun doWork(): Result {
        val prefs = PreferencesStore(applicationContext)
        val slotNumber = inputData.getInt(KEY_SLOT_NUMBER, 0)
        if (slotNumber !in 1..3) {
            // Periodic safety net: ensure all AlarmManager slots remain registered if enabled.
            if (prefs.scheduleAutoUploadEnabled) {
                DailyScheduleManager(applicationContext).scheduleAllDailySlots()
            }
            return Result.success()
        }

        val slot = ScheduleSlot.fromNumber(slotNumber)
        val db = KaryaFlowDatabase.getInstance(applicationContext)
        val latestProject = db.contentProjectDao().getLatestProjectOnce()
        val bestCaption = latestProject?.let { JsonMapper.jsonToCaptions(it.captionsJson).firstOrNull() }
        val ideas = latestProject?.let { JsonMapper.jsonToIdeas(it.ideasJson) }.orEmpty()
        val selectedIdea = ideas.firstOrNull { it.id == latestProject?.selectedIdeaId }
        val inputFileName = inputData.getString(KEY_VIDEO_FILE_NAME).orEmpty()
        val videoFileName = latestProject?.finalVideoFileName
            ?.takeIf { it.isNotBlank() }
            ?: inputFileName.ifBlank { "FINAL_30s.mp4" }

        val fullCaption = bestCaption?.let { "${it.caption}\n\n${it.hashtags}".trim() }.orEmpty()
        val webhookUrl = prefs.webhookUrl.trim()
        var webhookDispatched = false

        if (webhookUrl.isNotBlank() && isAllowedHttpsWebhook(webhookUrl)) {
            val payload = JSONObject().apply {
                put("event", "karyaflow_scheduled_upload")
                put("slotNumber", slot.slotNumber)
                put("slotTitle", slot.title)
                put("slotPeriod", slot.periodName)
                put("scheduleTimeWib", slot.timeLabel)
                put("niche", latestProject?.niche ?: prefs.getEffectiveNiche())
                put("ideaTitle", selectedIdea?.title ?: "Video KARYAFLOW AI")
                put("videoFileName", videoFileName)
                put("videoLocalUri", latestProject?.finalVideoUri ?: "")
                put("caption", bestCaption?.caption ?: "")
                put("hashtags", bestCaption?.hashtags ?: "")
                put("fullCaption", fullCaption)
                put("platforms", JSONArray(listOf("facebook", "tiktok", "youtube")))
                put("triggeredAt", DailyScheduleManager.formatWibTimestamp())
            }

            val req = Request.Builder()
                .url(webhookUrl)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            webhookDispatched = runCatching {
                httpClient.newCall(req).execute().use { resp -> resp.isSuccessful }
            }.getOrDefault(false)
        }

        val timestamp = DailyScheduleManager.formatWibTimestamp()
        val statusText = when {
            webhookDispatched -> "Webhook Terkirim • Siap Upload"
            webhookUrl.isNotBlank() -> "Siap Upload (Webhook gagal, pakai tombol app)"
            else -> "Notifikasi Terkirim • Siap Upload"
        }

        prefs.setSlotStatus(
            slot = slot,
            statusText = statusText,
            lastTriggeredLabel = timestamp,
            webhookSent = webhookDispatched
        )

        DailyScheduleManager(applicationContext).showSlotNotification(
            slot = slot,
            videoFileName = videoFileName,
            webhookDispatched = webhookDispatched
        )

        return Result.success()
    }

    private fun isAllowedHttpsWebhook(rawUrl: String): Boolean {
        val parsed = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase(Locale.ROOT) ?: return false
        if (scheme != "https") return false
        val host = parsed.host?.lowercase(Locale.ROOT)?.trim() ?: return false
        if (host.isBlank() || host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) {
            return false
        }
        return runCatching {
            val addresses = InetAddress.getAllByName(host)
            addresses.isNotEmpty() && addresses.none { addr ->
                addr.isLoopbackAddress ||
                    addr.isLinkLocalAddress ||
                    addr.isSiteLocalAddress ||
                    addr.isAnyLocalAddress ||
                    addr.isMulticastAddress
            }
        }.getOrDefault(false)
    }

    companion object {
        const val KEY_SLOT_NUMBER = "slot_number"
        const val KEY_VIDEO_FILE_NAME = "video_file_name"
    }
}
