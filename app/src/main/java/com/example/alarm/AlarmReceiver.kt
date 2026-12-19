package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.example.data.local.AlarmDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TRIGGER_ALARM) return
        val alarmId = intent.getIntExtra(EXTRA_ALARM_ID, -1)
        if (alarmId == -1) return

        val snoozeCount = intent.getIntExtra(EXTRA_SNOOZE_COUNT, 0)
        val scheduledMillis = intent.getLongExtra(EXTRA_SCHEDULED_MILLIS, System.currentTimeMillis())

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "KishanAlarmPro::AlarmReceiverWakeLock"
        )
        wakeLock.acquire(20_000L)

        val serviceIntent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_START_ALARM
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_SNOOZE_COUNT, snoozeCount)
            putExtra(EXTRA_SCHEDULED_MILLIS, scheduledMillis)
        }
        ContextCompat.startForegroundService(context, serviceIntent)

        // Reschedule repeating alarm for its next occurrence (offset +61s to avoid OS clock jitter)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AlarmDatabase.getInstance(context).alarmDao()
                val alarm = dao.getAlarmById(alarmId)
                if (alarm != null && alarm.enabled && alarm.repeatDaysMask != 0 && snoozeCount == 0) {
                    val safeNextFrom = maxOf(System.currentTimeMillis(), scheduledMillis) + 61_000L
                    AlarmScheduler(context).scheduleAlarm(alarm, fromMillis = safeNextFrom)
                }
            } finally {
                if (wakeLock.isHeld) wakeLock.release()
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER_ALARM = "com.example.alarm.ACTION_TRIGGER_ALARM"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_SNOOZE_COUNT = "extra_snooze_count"
        const val EXTRA_SCHEDULED_MILLIS = "extra_scheduled_millis"
    }
}
