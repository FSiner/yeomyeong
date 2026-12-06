package app.yeomyeong.ui

import app.yeomyeong.data.Method
import app.yeomyeong.data.Record
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

val DAY_NAMES = listOf("월", "화", "수", "목", "금", "토", "일")

fun formatTime(hour: Int, minute: Int): String {
    val ampm = if (hour < 12) "오전" else "오후"
    val h = when (val x = hour % 12) { 0 -> 12; else -> x }
    return "$ampm $h:${minute.toString().padStart(2, '0')}"
}

fun daysLabel(days: Set<Int>): String = when {
    days.isEmpty() -> "한 번만"
    days.size == 7 -> "매일"
    days == setOf(1, 2, 3, 4, 5) -> "평일"
    days == setOf(6, 7) -> "주말"
    else -> days.sorted().joinToString(" ") { DAY_NAMES[it - 1] }
}

fun formatDuration(seconds: Long): String = when {
    seconds < 60 -> "${seconds}초"
    seconds < 3600 -> "${seconds / 60}분 ${seconds % 60}초"
    else -> "${seconds / 3600}시간 ${(seconds % 3600) / 60}분"
}

fun untilLabel(at: ZonedDateTime, now: ZonedDateTime = ZonedDateTime.now()): String {
    val mins = Duration.between(now, at).toMinutes().coerceAtLeast(0)
    return when {
        mins < 1 -> "곧"
        mins < 60 -> "${mins}분 뒤"
        else -> "${mins / 60}시간 ${mins % 60}분 뒤"
    }
}

fun dayWord(at: ZonedDateTime, today: LocalDate = LocalDate.now()): String {
    val d = at.toLocalDate()
    return when (d) {
        today -> "오늘"
        today.plusDays(1) -> "내일"
        else -> "${d.monthValue}월 ${d.dayOfMonth}일 (${DAY_NAMES[d.dayOfWeek.value - 1]})"
    }
}

fun Record.date(): LocalDate = Instant.ofEpochMilli(startedAt).atZone(ZoneId.systemDefault()).toLocalDate()

/** 오늘(또는 아직 오늘 기록이 없으면 어제)부터 거꾸로, 사진으로 푼 날이 이어진 일수. */
fun streak(records: List<Record>, today: LocalDate = LocalDate.now()): Int {
    val photoDays = records.filter { it.method == Method.PHOTO }.map { it.date() }.toSet()
    val emergencyDays = records.filter { it.method == Method.EMERGENCY }.map { it.date() }.toSet()
    var day = if (today in photoDays || today in emergencyDays) today else today.minusDays(1)
    var n = 0
    while (day in photoDays && day !in emergencyDays) {
        n++
        day = day.minusDays(1)
    }
    return n
}
