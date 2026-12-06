package com.karyaflow.ai.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.karyaflow.ai.data.local.PreferencesStore
import com.karyaflow.ai.domain.model.ScheduleSlot

class DailyScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != DailyScheduleManager.ACTION_DAILY_SLOT_ALARM) return

        val slotNumber = intent.getIntExtra(DailyScheduleManager.EXTRA_SLOT_NUMBER, 1)
        val slot = ScheduleSlot.fromNumber(slotNumber)
        val prefs = PreferencesStore(context)
        val scheduleManager = DailyScheduleManager(context)

        if (prefs.scheduleAutoUploadEnabled) {
            scheduleManager.scheduleSlotAlarm(slot)
        }

        scheduleManager.showSlotNotification(slot = slot)
        scheduleManager.enqueueSlotUploadWork(slot = slot)
    }
}
