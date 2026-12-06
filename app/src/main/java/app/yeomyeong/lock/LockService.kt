package app.yeomyeong.lock

import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import app.yeomyeong.R
import app.yeomyeong.YeomyeongApp
import app.yeomyeong.data.Store

/**
 * 잠금이 켜져 있는 동안 살아 있는 서비스.
 * 다른 앱을 밀어내지 않고 모든 앱 위에 덮개(overlay) 한 장을 계속 덮어 둔다.
 * 그래서 홈 버튼이나 다른 앱을 눌러도 덮개 아래에서만 바뀌고 화면은 깜빡이지 않는다.
 */
class LockService : LifecycleService() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var overlay: OverlayWindow
    private lateinit var watcher: ForegroundWatcher
    private var lastBounce = 0L

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 300)
        }
    }

    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        instance = this
        startInForeground()
        overlay = OverlayWindow(this)
        watcher = ForegroundWatcher(this)
        handler.post(tick)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (!Store.lock.value.active) stopSelf()
        return START_STICKY
    }

    /** 지금 무엇이 맨 앞인지 보고 덮개를 덮거나 치운다. */
    fun refresh() {
        if (!Store.lock.value.active) {
            overlay.hide()
            stopSelf()
            return
        }
        if (LockActivity.visible) {
            overlay.hide()
            return
        }
        val fg = watcher.poll()
        when {
            watcher.isPhone(fg) -> overlay.hide()
            watcher.hidesOverlays(fg) || !Settings.canDrawOverlays(this) -> {
                overlay.show()
                bounce()
            }
            else -> overlay.show()
        }
    }

    private fun bounce() {
        val now = System.currentTimeMillis()
        if (now - lastBounce < 1200) return
        lastBounce = now
        LockActivity.open(this, emergency = false)
    }

    private fun startInForeground() {
        val open = PendingIntent.getActivity(
            this, 1, LockActivity.intent(this, emergency = false),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val practice = Store.lock.value.practice
        val notification: Notification = NotificationCompat.Builder(this, YeomyeongApp.CHANNEL_LOCK)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(if (practice) "여명 연습 잠금 중" else "여명 잠금 중")
            .setContentText("미션 사진을 비추면 풀려요")
            .setContentIntent(open)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        overlay.destroy()
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 7
        @Volatile var instance: LockService? = null
            private set

        /** 잠금 화면(activity)이 열리고 닫힐 때 바로 덮개를 맞춘다. */
        fun sync() {
            val s = instance ?: return
            if (Looper.myLooper() == Looper.getMainLooper()) s.refresh() else s.handler.post { s.refresh() }
        }
    }
}
