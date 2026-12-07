package app.yeomyeong.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.util.Log
import app.yeomyeong.alarm.Scheduler
import app.yeomyeong.data.Alarm
import app.yeomyeong.data.Store
import app.yeomyeong.data.Target
import app.yeomyeong.lock.LockActivity
import app.yeomyeong.lock.LockController
import app.yeomyeong.vision.Matcher

/** 시험용 빌드 전용. 가상 폰 점검 스크립트가 adb로 부른다. */
class DebugReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Store.init(context)
        when (intent.action) {
            "app.yeomyeong.debug.SEED" -> seed(context)
            "app.yeomyeong.debug.MATCH" -> {
                val pending = goAsync()
                Thread { runCatching { match(context) }.onFailure { Log.e(TAG, "match failed", it) }; pending.finish() }.start()
            }
            "app.yeomyeong.debug.LOCK" -> Store.targets.value.firstOrNull()?.let {
                LockController.start(context, it.id, null, practice = true)
            }
            "app.yeomyeong.debug.OPEN_EMERGENCY" -> LockActivity.open(context, emergency = true)
            "app.yeomyeong.debug.OPEN_CAMERA" -> LockActivity.open(context, emergency = false)
            "app.yeomyeong.debug.STATE" -> Log.i(TAG, "STATE lock=${Store.lock.value.active} records=${Store.records.value.size}")
        }
    }

    private fun seed(context: Context) {
        fun add(asset: String, name: String): String {
            val id = Store.newId()
            context.assets.open("test/$asset").use { input ->
                Store.photoFile(id).outputStream().use { input.copyTo(it) }
            }
            Store.saveTarget(Target(id, name, System.currentTimeMillis()))
            return id
        }
        if (Store.targets.value.isEmpty()) {
            val sink = add("sinkA.jpg", "세면대")
            add("coffeeA.jpg", "커피머신")
            val alarm = Alarm(Store.newId(), 7, 0, setOf(1, 2, 3, 4, 5), true, sink)
            Store.saveAlarm(alarm)
            Scheduler.schedule(context, alarm)
        }
        if (Store.records.value.isEmpty()) {
            val zone = java.time.ZoneId.systemDefault()
            val today = java.time.LocalDate.now()
            for (ago in 40 downTo 1) {
                if (ago % 7 == 3) continue
                val day = today.minusDays(ago.toLong())
                val weekend = day.dayOfWeek.value >= 6
                val start = day.atTime(if (weekend) 8 else 7, if (weekend) 30 else 0).atZone(zone).toInstant().toEpochMilli()
                val took = (60 + (ago * 37) % 540) * 1000L
                val method = if (ago % 11 == 5) app.yeomyeong.data.Method.EMERGENCY else app.yeomyeong.data.Method.PHOTO
                Store.addRecord(app.yeomyeong.data.Record(Store.newId(), start, start + took, method, if (ago % 2 == 0) "세면대" else "커피머신"))
            }
        }
        Store.setPhrase("wake up now please")
        Store.setupSeen = true
        Log.i(TAG, "SEED done targets=${Store.targets.value.size}")
    }

    private fun match(context: Context) {
        fun load(name: String) = context.assets.open("test/$name").use { BitmapFactory.decodeStream(it) }
        val pairs = listOf(
            Triple("sinkA.jpg", "sinkA_dark.jpg", true),
            Triple("coffeeA.jpg", "coffeeA_dark.jpg", true),
            Triple("sinkA.jpg", "sinkB.jpg", false),
            Triple("coffeeA.jpg", "coffeeB.jpg", false),
            Triple("sinkA.jpg", "coffeeA.jpg", false),
        )
        var ok = 0
        for ((a, b, same) in pairs) {
            val fa = Matcher.extract(load(a))
            val fb = Matcher.extract(load(b))
            val r = Matcher.compare(fa, fb)
            val right = r.pass == same
            if (right) ok++
            Log.i(TAG, "MATCH $a vs $b expect=${if (same) "same" else "diff"} good=${r.good} inliers=${r.inliers} pass=${r.pass} ${if (right) "OK" else "WRONG"}")
            fa.release(); fb.release()
        }
        val d = Matcher.distinctiveness(load("sinkA.jpg"))
        Log.i(TAG, "DISTINCT sinkA=$d")
        Log.i(TAG, "MATCH_SUMMARY $ok/${pairs.size}")
    }

    companion object {
        const val TAG = "YM_TEST"
    }
}
