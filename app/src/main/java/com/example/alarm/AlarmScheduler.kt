package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.local.AlarmEntity
import java.util.Calendar

class AlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canScheduleExact(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleAlarm(alarm: AlarmEntity, fromMillis: Long = System.currentTimeMillis()): Long? {
        if (!alarm.enabled) {
            cancelAlarm(alarm.id)
            return null
        }

        val triggerAtMillis = computeNextTriggerMillis(alarm, fromMillis) ?: run {
            cancelAlarm(alarm.id)
            return null
        }

        scheduleAt(
            alarmId = alarm.id,
            triggerAtMillis = triggerAtMillis,
            snoozeCount = 0,
            scheduledTimeMillis = triggerAtMillis
        )
        return triggerAtMillis
    }

    fun scheduleSnooze(alarmId: Int, snoozeMinutes: Int, nextSnoozeCount: Int, originalScheduledMillis: Long): Long {
        val triggerAtMillis = System.currentTimeMillis() + snoozeMinutes.coerceAtLeast(1) * 60_000L
        scheduleAt(
            alarmId = alarmId,
            triggerAtMillis = triggerAtMillis,
            snoozeCount = nextSnoozeCount,
            scheduledTimeMillis = originalScheduledMillis
        )
        return triggerAtMillis
    }

    private fun scheduleAt(
        alarmId: Int,
        triggerAtMillis: Long,
        snoozeCount: Int,
        scheduledTimeMillis: Long
    ) {
        val triggerIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_TRIGGER_ALARM
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmReceiver.EXTRA_SNOOZE_COUNT, snoozeCount)
            putExtra(AlarmReceiver.EXTRA_SCHEDULED_MILLIS, scheduledTimeMillis)
        }

        val operationPendingIntent = PendingIntent.getBroadcast(
            context,
            alarmId,
            triggerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showIntent = PendingIntent.getActivity(
            context,
            alarmId + 100_000,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (canScheduleExact()) {
            val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
            alarmManager.setAlarmClock(info, operationPendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                operationPendingIntent
            )
        }
    }

    fun cancelAlarm(alarmId: Int) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_TRIGGER_ALARM
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            alarmId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    companion object {
        /**
         * Computes the next trigger timestamp in epoch millis.
         * repeatDaysMask bits: 0=Mon, 1=Tue, 2=Wed, 3=Thu, 4=Fri, 5=Sat, 6=Sun.
         */
        fun computeNextTriggerMillis(alarm: AlarmEntity, nowMillis: Long = System.currentTimeMillis()): Long? {
            if (alarm.specificDateMillis != null && alarm.repeatDaysMask == 0) {
                val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                    timeInMillis = alarm.specificDateMillis
                }
                val cal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                    set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                    set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                    set(Calendar.HOUR_OF_DAY, alarm.hour)
                    set(Calendar.MINUTE, alarm.minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (cal.timeInMillis > nowMillis) {
                    return cal.timeInMillis
                }
            }

            val base = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, alarm.hour)
                set(Calendar.MINUTE, alarm.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            if (alarm.repeatDaysMask == 0) {
                if (base.timeInMillis <= nowMillis) {
                    base.add(Calendar.DAY_OF_YEAR, 1)
                }
                return base.timeInMillis
            }

            for (offset in 0..7) {
                val candidate = (base.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, offset)
                }
                if (candidate.timeInMillis <= nowMillis) continue
                val bitIndex = calendarDayToBitIndex(candidate.get(Calendar.DAY_OF_WEEK))
                if ((alarm.repeatDaysMask and (1 shl bitIndex)) != 0) {
                    return candidate.timeInMillis
                }
            }
            return null
        }

        fun calendarDayToBitIndex(dayOfWeek: Int): Int = when (dayOfWeek) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6
            else -> 0
        }

        fun formatRepeatSummary(mask: Int): String {
            if (mask == 0) return "Once"
            if (mask == 127) return "Every day"
            if (mask == 31) return "Weekdays"
            if (mask == 96) return "Weekends"
            val names = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            return names.mapIndexedNotNull { index, name ->
                if ((mask and (1 shl index)) != 0) name else null
            }.joinToString(", ")
        }

        fun format12HourTime(hour24: Int, minute: Int): Pair<String, String> {
            val h = hour24.coerceIn(0, 23)
            val m = minute.coerceIn(0, 59)
            val period = if (h < 12) "AM" else "PM"
            val h12 = when {
                h == 0 -> 12
                h > 12 -> h - 12
                else -> h
            }
            return String.format(java.util.Locale.US, "%02d:%02d", h12, m) to period
        }

        fun formatDurationDelta(millis: Long): String {
            if (millis <= 0L) return "now"
            if (millis < 60_000L) {
                val secs = (millis / 1000L).coerceAtLeast(1L)
                return "${secs}s"
            }
            val totalMinutes = (millis / 60_000L).coerceAtLeast(1L)
            val days = totalMinutes / (24 * 60)
            val hours = (totalMinutes % (24 * 60)) / 60
            val mins = totalMinutes % 60
            return buildString {
                if (days > 0) append("${days}d ")
                if (hours > 0 || days > 0) append("${hours}h ")
                append("${mins}m")
            }.trim()
        }

        fun formatNextRingPreview(alarm: AlarmEntity, nowMillis: Long = System.currentTimeMillis()): String {
            val trigger = computeNextTriggerMillis(alarm, nowMillis) ?: return "Alarm disabled"
            val delta = formatDurationDelta(trigger - nowMillis)
            val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val trigCal = Calendar.getInstance().apply { timeInMillis = trigger }
            val dayTag = when {
                nowCal.get(Calendar.YEAR) == trigCal.get(Calendar.YEAR) &&
                    nowCal.get(Calendar.DAY_OF_YEAR) == trigCal.get(Calendar.DAY_OF_YEAR) -> "Today"
                nowCal.apply { add(Calendar.DAY_OF_YEAR, 1) }.let {
                    it.get(Calendar.YEAR) == trigCal.get(Calendar.YEAR) &&
                        it.get(Calendar.DAY_OF_YEAR) == trigCal.get(Calendar.DAY_OF_YEAR)
                } -> "Tomorrow"
                else -> java.text.SimpleDateFormat("EEE, MMM d", java.util.Locale.getDefault())
                    .format(java.util.Date(trigger))
            }
            val (tStr, period) = format12HourTime(alarm.hour, alarm.minute)
            return "Rings in $delta • $dayTag $tStr $period"
        }
    }
}
