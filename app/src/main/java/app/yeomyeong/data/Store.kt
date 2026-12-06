package app.yeomyeong.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** 모든 기록은 이 폰 안(앱 전용 저장소)에만 남는다. */
object Store {
    const val DEFAULT_PHRASE = "나는 지금 일어났고 다시 눕지 않을 거예요"
    const val MIN_PHRASE = 10

    private lateinit var prefs: SharedPreferences
    private lateinit var filesDir: File

    private val _alarms = MutableStateFlow<List<Alarm>>(emptyList())
    private val _targets = MutableStateFlow<List<Target>>(emptyList())
    private val _records = MutableStateFlow<List<Record>>(emptyList())
    private val _phrase = MutableStateFlow(DEFAULT_PHRASE)
    private val _lock = MutableStateFlow(LockState())

    val alarms: StateFlow<List<Alarm>> = _alarms
    val targets: StateFlow<List<Target>> = _targets
    val records: StateFlow<List<Record>> = _records
    val phrase: StateFlow<String> = _phrase
    val lock: StateFlow<LockState> = _lock

    @Synchronized
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        val app = context.applicationContext
        prefs = app.getSharedPreferences("yeomyeong", Context.MODE_PRIVATE)
        filesDir = app.filesDir
        _alarms.value = readList("alarms") { Alarm.fromJson(it) }
        _targets.value = readList("targets") { Target.fromJson(it) }
        _records.value = readList("records") { Record.fromJson(it) }
        _phrase.value = prefs.getString("phrase", null) ?: DEFAULT_PHRASE
        _lock.value = prefs.getString("lock", null)
            ?.let { runCatching { LockState.fromJson(JSONObject(it)) }.getOrNull() } ?: LockState()
    }

    fun newId(): String = UUID.randomUUID().toString().substring(0, 8)

    // 알람
    fun alarm(id: String?) = _alarms.value.firstOrNull { it.id == id }

    fun saveAlarm(alarm: Alarm) {
        val list = _alarms.value.filterNot { it.id == alarm.id } + alarm
        _alarms.value = list.sortedWith(compareBy({ it.hour }, { it.minute }))
        writeList("alarms", _alarms.value) { it.toJson() }
    }

    fun deleteAlarm(id: String) {
        _alarms.value = _alarms.value.filterNot { it.id == id }
        writeList("alarms", _alarms.value) { it.toJson() }
    }

    // 미션 사진
    fun target(id: String?) = _targets.value.firstOrNull { it.id == id }

    fun photoFile(id: String): File = File(File(filesDir, "targets").apply { mkdirs() }, "$id.jpg")

    fun saveTarget(target: Target) {
        _targets.value = _targets.value.filterNot { it.id == target.id } + target
        writeList("targets", _targets.value) { it.toJson() }
    }

    fun deleteTarget(id: String) {
        _targets.value = _targets.value.filterNot { it.id == id }
        writeList("targets", _targets.value) { it.toJson() }
        photoFile(id).delete()
        _alarms.value.filter { it.targetId == id }.forEach { saveAlarm(it.copy(targetId = null)) }
    }

    // 기록
    fun addRecord(record: Record) {
        _records.value = (listOf(record) + _records.value).take(400)
        writeList("records", _records.value) { it.toJson() }
    }

    // 긴급 해제 문장
    fun setPhrase(text: String): Boolean {
        val clean = normalize(text)
        if (clean.length < MIN_PHRASE || _lock.value.active) return false
        _phrase.value = clean
        prefs.edit().putString("phrase", clean).apply()
        return true
    }

    fun normalize(text: String) = text.trim().replace(Regex("\\s+"), " ")

    // 잠금 상태 (재시작 후에도 이어지도록 바로 기록)
    fun setLock(state: LockState) {
        _lock.value = state
        prefs.edit().putString("lock", state.toJson().toString()).commit()
    }

    var setupSeen: Boolean
        get() = prefs.getBoolean("setupSeen", false)
        set(v) { prefs.edit().putBoolean("setupSeen", v).apply() }

    private fun <T> readList(key: String, parse: (JSONObject) -> T): List<T> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { runCatching { parse(arr.getJSONObject(it)) }.getOrNull() }
        }.getOrDefault(emptyList())
    }

    private fun <T> writeList(key: String, list: List<T>, toJson: (T) -> JSONObject) {
        val arr = JSONArray()
        list.forEach { arr.put(toJson(it)) }
        prefs.edit().putString(key, arr.toString()).apply()
    }
}
