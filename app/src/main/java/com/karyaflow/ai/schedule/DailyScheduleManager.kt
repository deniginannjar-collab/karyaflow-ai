package com.karyaflow.ai.schedule

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.karyaflow.ai.MainActivity
import com.karyaflow.ai.data.local.PreferencesStore
import com.karyaflow.ai.domain.model.ScheduleSlot
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class DailyScheduleManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val workManager = WorkManager.getInstance(appContext)
    private val prefs = PreferencesStore(appContext)

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun syncSchedules(enabled: Boolean = prefs.scheduleAutoUploadEnabled) {
        if (enabled) {
            scheduleAllDailySlots()
        } else {
            cancelAllDailySlots()
        }
    }

    fun scheduleDriveAutoCleanup() {
        DriveAutoCleanupHelper.schedulePeriodicCleanup(appContext)
    }

    suspend fun runDriveAutoCleanupIfNeeded(
        forceCheck: Boolean = false
    ): DriveAutoCleanupHelper.CleanupSummary {
        return DriveAutoCleanupHelper.runCleanupIfNeeded(
            context = appContext,
            forceCheck = forceCheck
        )
    }

    fun scheduleAllDailySlots() {
        ScheduleSlot.entries.forEach { slot ->
            scheduleSlotAlarm(slot)
        }
        val periodic = PeriodicWorkRequestBuilder<ScheduleUploadWorker>(12, TimeUnit.HOURS)
            .addTag(WORK_TAG_PERIODIC)
            .build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            periodic
        )
    }

    fun scheduleSlotAlarm(slot: ScheduleSlot) {
        val pendingIntent = buildAlarmPendingIntent(slot)
        alarmManager.cancel(pendingIntent)

        val triggerAtMillis = computeNextTriggerMillis(slot.hour, slot.minute)
        if (canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    fun cancelAllDailySlots() {
        ScheduleSlot.entries.forEach { slot ->
            val pendingIntent = buildAlarmPendingIntent(slot)
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
        workManager.cancelUniqueWork(UNIQUE_PERIODIC_NAME)
        workManager.cancelAllWorkByTag(WORK_TAG_SLOT)
    }

    fun enqueueSlotUploadWork(slot: ScheduleSlot, videoFileName: String? = null) {
        val data = workDataOf(
            ScheduleUploadWorker.KEY_SLOT_NUMBER to slot.slotNumber,
            ScheduleUploadWorker.KEY_VIDEO_FILE_NAME to (videoFileName ?: "")
        )
        val request = OneTimeWorkRequestBuilder<ScheduleUploadWorker>()
            .setInputData(data)
            .addTag(WORK_TAG_SLOT)
            .build()
        workManager.enqueueUniqueWork(
            "karyaflow_slot_${slot.slotNumber}",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun showSlotNotification(
        slot: ScheduleSlot,
        videoFileName: String? = null,
        webhookDispatched: Boolean = false
    ) {
        ensureNotificationChannel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openAppIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra(EXTRA_OPEN_STEP, 7)
            putExtra(EXTRA_SLOT_NUMBER, slot.slotNumber)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            appContext,
            NOTIFICATION_BASE_ID + slot.slotNumber,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = "Waktunya Tayang Slot ${slot.periodName}! Video 30 detik siap di-upload ke Facebook, TikTok & YouTube"
        val expandedText = buildString {
            append(bodyText)
            if (!videoFileName.isNullOrBlank()) {
                append("\nFile: Movies/KARYAFLOW_AI/$videoFileName")
            }
            if (webhookDispatched) {
                append("\nWebhook Make.com/n8n berhasil dipicu di latar belakang.")
            } else {
                append("\nKetuk untuk menyalin caption otomatis & pilih Facebook, TikTok, atau YouTube.")
            }
        }

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("${slot.title} (${slot.timeLabel})")
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(appContext)
                .notify(NOTIFICATION_BASE_ID + slot.slotNumber, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = appContext.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Jadwal Tayang Harian 3x",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifikasi jadwal upload otomatis pukul 06:00, 13:00, dan 18:00 WIB."
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun buildAlarmPendingIntent(slot: ScheduleSlot): PendingIntent {
        val intent = Intent(appContext, DailyScheduleReceiver::class.java).apply {
            action = ACTION_DAILY_SLOT_ALARM
            putExtra(EXTRA_SLOT_NUMBER, slot.slotNumber)
        }
        return PendingIntent.getBroadcast(
            appContext,
            ALARM_REQUEST_BASE + slot.slotNumber,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun computeNextTriggerMillis(hour: Int, minute: Int): Long {
        val wib = TimeZone.getTimeZone("Asia/Jakarta")
        val now = Calendar.getInstance(wib)
        val target = Calendar.getInstance(wib).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis + 1_500L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return target.timeInMillis
    }

    companion object {
        const val CHANNEL_ID = "karyaflow_daily_schedule_v1"
        const val ACTION_DAILY_SLOT_ALARM = "com.karyaflow.ai.action.DAILY_SLOT_ALARM"
        const val EXTRA_SLOT_NUMBER = "extra_slot_number"
        const val EXTRA_OPEN_STEP = "extra_open_step"
        private const val ALARM_REQUEST_BASE = 7000
        private const val NOTIFICATION_BASE_ID = 8100
        private const val WORK_TAG_PERIODIC = "karyaflow_daily_periodic_tag"
        private const val WORK_TAG_SLOT = "karyaflow_slot_work_tag"
        private const val UNIQUE_PERIODIC_NAME = "karyaflow_daily_periodic_work"

        fun formatWibTimestamp(millis: Long = System.currentTimeMillis()): String {
            val sdf = SimpleDateFormat("HH:mm 'WIB' · dd MMM", Locale("id", "ID")).apply {
                timeZone = TimeZone.getTimeZone("Asia/Jakarta")
            }
            return sdf.format(Date(millis))
        }
    }
}
