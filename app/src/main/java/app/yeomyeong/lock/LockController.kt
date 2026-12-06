package app.yeomyeong.lock

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import app.yeomyeong.data.LockState
import app.yeomyeong.data.Method
import app.yeomyeong.data.Record
import app.yeomyeong.data.Store

object LockController {
    fun start(context: Context, targetId: String, alarmId: String?, practice: Boolean) {
        Store.init(context)
        if (Store.lock.value.active) return
        Store.setLock(
            LockState(
                active = true, targetId = targetId, alarmId = alarmId,
                practice = practice, startedAt = System.currentTimeMillis(),
            ),
        )
        resume(context)
    }

    fun resume(context: Context) {
        runCatching {
            ContextCompat.startForegroundService(context, Intent(context, LockService::class.java))
        }.onFailure {
            // 서비스를 못 띄우는 드문 경우에도 잠금 화면은 직접 연다.
            LockActivity.open(context, emergency = false)
        }
    }

    /** 사진이 맞았거나 긴급 해제 문장이 맞았을 때만 부른다. */
    fun finish(context: Context, method: Method): Record? {
        val state = Store.lock.value
        if (!state.active) return null
        val now = System.currentTimeMillis()
        val record = Record(
            id = Store.newId(), startedAt = state.startedAt, endedAt = now, method = method,
            targetName = Store.target(state.targetId)?.name ?: "",
        )
        if (!state.practice) Store.addRecord(record)
        Store.setLock(LockState())
        context.stopService(Intent(context, LockService::class.java))
        return record
    }
}
