package app.yeomyeong.data

import org.json.JSONArray
import org.json.JSONObject

/** days: 1=월 … 7=일. 비어 있으면 한 번만. */
data class Alarm(
    val id: String,
    val hour: Int,
    val minute: Int,
    val days: Set<Int>,
    val enabled: Boolean,
    val targetId: String?,
) {
    val once get() = days.isEmpty()

    fun toJson() = JSONObject()
        .put("id", id).put("hour", hour).put("minute", minute)
        .put("days", JSONArray(days.sorted()))
        .put("enabled", enabled).put("targetId", targetId ?: JSONObject.NULL)

    companion object {
        fun fromJson(o: JSONObject): Alarm {
            val arr = o.optJSONArray("days") ?: JSONArray()
            return Alarm(
                id = o.getString("id"),
                hour = o.getInt("hour"),
                minute = o.getInt("minute"),
                days = (0 until arr.length()).map { arr.getInt(it) }.toSet(),
                enabled = o.optBoolean("enabled", true),
                targetId = if (o.isNull("targetId")) null else o.optString("targetId"),
            )
        }
    }
}

data class Target(
    val id: String,
    val name: String,
    val createdAt: Long,
) {
    fun toJson() = JSONObject().put("id", id).put("name", name).put("createdAt", createdAt)

    companion object {
        fun fromJson(o: JSONObject) = Target(o.getString("id"), o.getString("name"), o.getLong("createdAt"))
    }
}

enum class Method { PHOTO, EMERGENCY }

data class Record(
    val id: String,
    val startedAt: Long,
    val endedAt: Long,
    val method: Method,
    val targetName: String,
) {
    val seconds get() = ((endedAt - startedAt) / 1000).coerceAtLeast(0)

    fun toJson() = JSONObject()
        .put("id", id).put("startedAt", startedAt).put("endedAt", endedAt)
        .put("method", method.name).put("targetName", targetName)

    companion object {
        fun fromJson(o: JSONObject) = Record(
            o.getString("id"), o.getLong("startedAt"), o.getLong("endedAt"),
            runCatching { Method.valueOf(o.getString("method")) }.getOrDefault(Method.PHOTO),
            o.optString("targetName"),
        )
    }
}

data class LockState(
    val active: Boolean = false,
    val targetId: String? = null,
    val alarmId: String? = null,
    val practice: Boolean = false,
    val startedAt: Long = 0,
) {
    fun toJson() = JSONObject()
        .put("active", active).put("targetId", targetId ?: JSONObject.NULL)
        .put("alarmId", alarmId ?: JSONObject.NULL).put("practice", practice).put("startedAt", startedAt)

    companion object {
        fun fromJson(o: JSONObject) = LockState(
            active = o.optBoolean("active"),
            targetId = if (o.isNull("targetId")) null else o.optString("targetId"),
            alarmId = if (o.isNull("alarmId")) null else o.optString("alarmId"),
            practice = o.optBoolean("practice"),
            startedAt = o.optLong("startedAt"),
        )
    }
}
