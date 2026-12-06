package app.yeomyeong.lock

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.telecom.TelecomManager

/** '사용 정보 접근' 권한으로 지금 맨 앞에 열린 앱이 무엇인지 알아낸다. */
class ForegroundWatcher(private val context: Context) {
    private val usm = context.getSystemService(UsageStatsManager::class.java)
    private var since = System.currentTimeMillis() - 6 * 60 * 60 * 1000L
    var current: String? = null
        private set

    fun poll(): String? {
        val now = System.currentTimeMillis()
        val events = runCatching { usm.queryEvents(since - 2000, now) }.getOrNull() ?: return current
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) current = e.packageName
        }
        since = now
        return current
    }

    private val phonePackages: Set<String> by lazy {
        val dialer = runCatching { context.getSystemService(TelecomManager::class.java).defaultDialerPackage }.getOrNull()
        setOfNotNull(
            dialer,
            "com.android.server.telecom", "com.android.phone", "com.android.incallui", "com.android.dialer",
            "com.google.android.dialer", "com.samsung.android.incallui", "com.samsung.android.dialer",
        )
    }

    /** 잠금 중에도 전화는 받고 걸 수 있게 덮개를 잠시 치운다. */
    fun isPhone(pkg: String?) = pkg != null && pkg in phonePackages

    /**
     * 안드로이드가 다른 앱의 덮개를 치워 버리는 화면들(설정, 권한, 설치 관리자).
     * 여기서는 잠금 화면 자체를 맨 앞으로 다시 올린다.
     */
    fun hidesOverlays(pkg: String?) = pkg != null && (
        pkg == "com.android.settings" || pkg.startsWith("com.samsung.android.settings") ||
            pkg.endsWith("packageinstaller") || pkg.endsWith("permissioncontroller") ||
            pkg == "com.android.vending" || pkg == "com.samsung.android.lool" ||
            pkg == "com.samsung.android.sm.devicesecurity"
        )
}
