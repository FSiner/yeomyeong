package app.yeomyeong.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yeomyeong.data.Method
import app.yeomyeong.data.Store
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun HistoryScreen(onBack: () -> Unit) {
    val records by Store.records.collectAsStateWithLifecycle()
    val month = LocalDate.now().withDayOfMonth(1)
    val thisMonth = records.filter { !it.date().isBefore(month) }
    val photo = thisMonth.filter { it.method == Method.PHOTO }
    val avg = photo.map { it.seconds }.takeIf { it.isNotEmpty() }?.average()?.toLong()
    val byDay = records.groupBy { it.date() }.toSortedMap(compareByDescending { it })

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar("기상 기록", onBack = onBack)
        LazyColumn(Modifier.weight(1f).padding(horizontal = 20.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat("연속 성공", "${streak(records)}일", Modifier.weight(1f))
                    Stat("이번 달 사진으로", "${photo.size}번", Modifier.weight(1f))
                    Stat("평균 걸린 시간", avg?.let { formatDuration(it) } ?: "-", Modifier.weight(1f))
                }
                Spacer(Modifier.size(8.dp))
                Text(
                    "긴급 해제한 날은 연속 성공이 끊겨요. 연습은 기록하지 않아요.",
                    color = Palette.Muted, style = MaterialTheme.typography.labelMedium,
                )
                if (records.isEmpty()) {
                    Spacer(Modifier.size(40.dp))
                    Text("아직 기록이 없어요. 첫 아침을 기다리고 있어요.", color = Palette.Muted,
                        style = MaterialTheme.typography.bodyLarge)
                }
            }
            byDay.forEach { (day, list) ->
                item(key = day.toString()) {
                    SectionTitle("${day.monthValue}월 ${day.dayOfMonth}일 (${DAY_NAMES[day.dayOfWeek.value - 1]})")
                }
                items(list, key = { it.id }) { r ->
                    val t = Instant.ofEpochMilli(r.endedAt).atZone(ZoneId.systemDefault())
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Palette.Surface)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(12.dp).clip(CircleShape)
                                .background(if (r.method == Method.PHOTO) Palette.Dawn else Palette.Rose),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (r.method == Method.PHOTO) "사진으로 풂" else "긴급 해제",
                                color = Palette.Text, style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "${formatTime(t.hour, t.minute)}에 풂 · ${r.targetName}",
                                color = Palette.Muted, style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Text(formatDuration(r.seconds), color = Palette.DawnSoft, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            item { Spacer(Modifier.size(24.dp)) }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(Palette.Surface).padding(14.dp),
    ) {
        Text(label, color = Palette.Muted, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.size(4.dp))
        Text(value, color = Palette.Text, fontSize = 20.sp, style = MaterialTheme.typography.titleMedium)
    }
}
