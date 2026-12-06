package app.yeomyeong.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import app.yeomyeong.data.Alarm
import app.yeomyeong.data.Store
import app.yeomyeong.ui.MainActivity
import java.time.ZonedDateTime

object Scheduler {
    const val ACTION = "app.yeomyeong.ALARM"
    const val EXTRA_ID = "alarmId"

    fun nextTrigger(alarm: Alarm, now: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime? {
        for (i in 0..7) {
            val candidate = now.toLocalDate().plusDays(i.toLong())
                .atTime(alarm.hour, alarm.minute).atZone(now.zone)
            if (!candidate.isAfter(now)) continue
            if (alarm.once || candidate.dayOfWeek.value in alarm.days) return candidate
        }
        return null
    }

    /** 켜진 알람 중 가장 먼저 오는 것. */
    fun nextOverall(alarms: List<Alarm>, now: ZonedDateTime = ZonedDateTime.now()) =
        alarms.filter { it.enabled && it.targetId != null }
            .mapNotNull { a -> nextTrigger(a, now)?.let { a to it } }
            .minByOrNull { it.second }

    fun rescheduleAll(context: Context) {
        Store.init(context)
        Store.alarms.value.forEach { schedule(context, it) }
    }

    fun schedule(context: Context, alarm: Alarm) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pending(context, alarm.id)
        am.cancel(pi)
        if (!alarm.enabled || alarm.targetId == null) return
        val at = nextTrigger(alarm)?.toInstant()?.toEpochMilli() ?: return
        if (canExact(context)) {
            val show = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun cancel(context: Context, id: String) {
        context.getSystemService(AlarmManager::class.java).cancel(pending(context, id))
    }

    fun canExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun pending(context: Context, id: String): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java)
            .setAction(ACTION)
            .setData(Uri.parse("yeomyeong://alarm/$id"))
            .putExtra(EXTRA_ID, id)
        return PendingIntent.getBroadcast(
            context, id.hashCode(), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
