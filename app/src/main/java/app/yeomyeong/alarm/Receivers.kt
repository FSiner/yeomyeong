package app.yeomyeong.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.yeomyeong.data.Store
import app.yeomyeong.lock.LockController

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Store.init(context)
        val alarm = Store.alarm(intent.getStringExtra(Scheduler.EXTRA_ID)) ?: return
        if (!alarm.enabled) return
        if (alarm.once) {
            Store.saveAlarm(alarm.copy(enabled = false))
        } else {
            Scheduler.schedule(context, alarm)
        }
        val target = Store.target(alarm.targetId) ?: return
        if (Store.lock.value.active) return
        LockController.start(context, target.id, alarm.id, practice = false)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Store.init(context)
        Scheduler.rescheduleAll(context)
        if (Store.lock.value.active) LockController.resume(context)
    }
}
