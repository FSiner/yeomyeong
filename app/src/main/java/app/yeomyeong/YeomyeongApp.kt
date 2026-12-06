package app.yeomyeong

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import app.yeomyeong.data.Store

class YeomyeongApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_LOCK, "잠금 중 알림", NotificationManager.IMPORTANCE_LOW).apply {
                description = "잠금이 켜져 있는 동안 보여요"
                setShowBadge(false)
            },
        )
    }

    companion object {
        const val CHANNEL_LOCK = "lock"
    }
}
