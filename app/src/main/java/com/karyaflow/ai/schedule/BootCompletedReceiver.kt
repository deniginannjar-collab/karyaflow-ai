package com.karyaflow.ai.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.karyaflow.ai.data.local.PreferencesStore

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val prefs = PreferencesStore(context)
            if (prefs.scheduleAutoUploadEnabled) {
                DailyScheduleManager(context).scheduleAllDailySlots()
            }
        }
    }
}
