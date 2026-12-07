package app.yeomyeong.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yeomyeong.data.Method
import app.yeomyeong.data.Record
import app.yeomyeong.data.Store
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private fun Record.wakeMinutes(): Int {
    val t = Instant.ofEpochMilli(endedAt).atZone(ZoneId.systemDefault())
    return t.hour * 60 + t.minute
}

private fun minutesLabel(m: Int) = formatTime(m / 60, m % 60)

@Composable
fun HistoryScreen(onBack: () -> Unit) {
    val records by Store.records.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var selected by remember { mutableStateOf<LocalDate?>(null) }

    val inMonth = records.filter { YearMonth.from(it.date()) == month }
    val photo = inMonth.filter { it.method == Method.PHOTO }
    val avg = photo.map { it.seconds }.takeIf { it.isNotEmpty() }?.average()?.toLong()
    val shown = if (selected != null) inMonth.filter { it.date() == selected } else inMonth
    val byDay = shown.groupBy { it.date() }.toSortedMap(compareByDescending { it })

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar("기상 기록", onBack = onBack)
        LazyColumn(Modifier.weight(1f).padding(horizontal = 20.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat("연속 성공", "${streak(records)}일", Modifier.weight(1f))
                    Stat("${month.monthValue}월 사진으로", "${photo.size}번", Modifier.weight(1f))
                    Stat("평균 걸린 시간", avg?.let { formatDuration(it) } ?: "-", Modifier.weight(1f))
                }
                Gap(12)
                MonthCalendar(
                    month = month,
                    records = inMonth,
                    today = today,
                    selected = selected,
                    onMonth = { month = it; selected = null },
                    onDay = { selected = if (selected == it) null else it },
                )
                Gap(12)
                WeekdayChart(records, today)
                Gap(8)
                Text(
                    "긴급 해제한 날은 연속 성공이 끊겨요. 연습은 기록하지 않아요.",
                    color = Palette.Muted, style = MaterialTheme.typography.labelMedium,
                )
            }
            if (byDay.isEmpty()) {
                item {
                    Gap(28)
                    Text(
                        when {
                            records.isEmpty() -> "아직 기록이 없어요. 첫 아침을 기다리고 있어요."
                            selected != null -> "이날은 기록이 없어요."
                            else -> "${month.monthValue}월에는 기록이 없어요."
                        },
                        color = Palette.Muted, style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            byDay.forEach { (day, list) ->
                item(key = day.toString()) {
                    SectionTitle("${day.monthValue}월 ${day.dayOfMonth}일 (${DAY_NAMES[day.dayOfWeek.value - 1]})")
                }
                items(list, key = { it.id }) { r -> RecordRow(r) }
            }
            item { Spacer(Modifier.size(24.dp)) }
        }
    }
}

@Composable
private fun MonthCalendar(
    month: YearMonth,
    records: List<Record>,
    today: LocalDate,
    selected: LocalDate?,
    onMonth: (YearMonth) -> Unit,
    onDay: (LocalDate) -> Unit,
) {
    val byDay = records.groupBy { it.date() }
    val first = month.atDay(1)
    val lead = first.dayOfWeek.value - 1
    val cells = (0 until lead).map { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
    val canNext = month < YearMonth.from(today)

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Palette.Surface).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onMonth(month.minusMonths(1)) }) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "이전 달", tint = Palette.Text)
            }
            Text(
                "${month.year}년 ${month.monthValue}월",
                color = Palette.Text, style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onMonth(month.plusMonths(1)) }, enabled = canNext) {
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "다음 달",
                    tint = if (canNext) Palette.Text else Palette.Line,
                )
            }
        }
        Gap(6)
        Row(Modifier.fillMaxWidth()) {
            DAY_NAMES.forEach {
                Text(
                    it, color = Palette.Muted, style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
            }
        }
        Gap(4)
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                (0 until 7).forEach { i ->
                    val day = week.getOrNull(i)
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp), contentAlignment = Alignment.Center) {
                        if (day != null) {
                            val list = byDay[day].orEmpty()
                            val bg = when {
                                list.any { it.method == Method.PHOTO } && list.none { it.method == Method.EMERGENCY } -> Palette.Dawn
                                list.any { it.method == Method.EMERGENCY } -> Palette.Rose
                                else -> Color.Transparent
                            }
                            val fg = if (bg == Color.Transparent) {
                                if (day.isAfter(today)) Palette.Line else Palette.Muted
                            } else Palette.OnDawn
                            val ring = when {
                                day == selected -> Modifier.border(2.dp, Palette.Text, CircleShape)
                                day == today -> Modifier.border(1.dp, Palette.DawnSoft, CircleShape)
                                else -> Modifier
                            }
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(bg)
                                    .then(ring)
                                    .clickable(enabled = list.isNotEmpty()) { onDay(day) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("${day.dayOfMonth}", color = fg, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
        Gap(8)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Legend(Palette.Dawn, "사진으로 풂")
            Legend(Palette.Rose, "긴급 해제")
        }
        Gap(4)
        Text("기록이 있는 날짜를 누르면 그날 기록만 보여요", color = Palette.Muted, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, color = Palette.Muted, style = MaterialTheme.typography.labelMedium)
    }
}

/** 최근 8주 동안 요일마다 평균 몇 시에 풀었는지. 늦을수록 막대가 길다. */
@Composable
private fun WeekdayChart(records: List<Record>, today: LocalDate) {
    val from = today.minusWeeks(8)
    val recent = records.filter { it.date().isAfter(from) }
    val avgByDay = (1..7).map { d ->
        recent.filter { it.date().dayOfWeek.value == d }.map { it.wakeMinutes() }
            .takeIf { it.isNotEmpty() }?.average()?.toInt()
    }
    val known = avgByDay.filterNotNull()

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Palette.Surface).padding(18.dp),
    ) {
        Text("요일별로 일어난 시각", color = Palette.Text, style = MaterialTheme.typography.titleMedium)
        Text(
            "최근 8주 동안 잠금을 푼 시각의 평균이에요. 늦을수록 막대가 길어요.",
            color = Palette.Muted, style = MaterialTheme.typography.labelMedium,
        )
        Gap(12)
        if (known.isEmpty()) {
            Text("기록이 쌓이면 여기에 보여요", color = Palette.Muted, style = MaterialTheme.typography.bodyMedium)
            return@Column
        }
        val lo = known.min() - 20
        val hi = maxOf(known.max(), lo + 40)
        val earliest = known.min()
        avgByDay.forEachIndexed { i, m ->
            Row(Modifier.fillMaxWidth().height(30.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(DAY_NAMES[i], color = Palette.Muted, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(22.dp))
                Box(
                    Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(Palette.Surface2),
                ) {
                    if (m != null) {
                        val f = ((m - lo).toFloat() / (hi - lo)).coerceIn(0.06f, 1f)
                        Box(
                            Modifier.fillMaxHeight().fillMaxWidth(f).clip(RoundedCornerShape(6.dp))
                                .background(if (m == earliest) Palette.DawnSoft else Palette.Dawn),
                        )
                    }
                }
                Text(
                    m?.let { minutesLabel(it) } ?: "-",
                    color = if (m == null) Palette.Line else Palette.Text,
                    style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End,
                    modifier = Modifier.width(78.dp),
                )
            }
        }
        Gap(6)
        val all = recent.map { it.wakeMinutes() }
        Text(
            "평균 ${minutesLabel(all.average().toInt())} · 가장 이른 아침 ${minutesLabel(all.min())}",
            color = Palette.DawnSoft, style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun RecordRow(r: Record) {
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
