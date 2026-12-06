package app.yeomyeong.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import app.yeomyeong.alarm.Scheduler
import app.yeomyeong.data.Alarm
import app.yeomyeong.data.Method
import app.yeomyeong.data.Store
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZonedDateTime

@Composable
fun HomeScreen(nav: NavController) {
    val context = LocalContext.current
    val alarms by Store.alarms.collectAsStateWithLifecycle()
    val targets by Store.targets.collectAsStateWithLifecycle()
    val records by Store.records.collectAsStateWithLifecycle()
    val perms = rememberPerms()
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = ZonedDateTime.now() } }

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("여명", style = MaterialTheme.typography.headlineSmall, color = Palette.DawnSoft, modifier = Modifier.weight(1f))
            IconButton(onClick = { nav.navigate(Routes.SETTINGS) }) {
                Icon(Icons.Outlined.Settings, contentDescription = "설정", tint = Palette.Muted)
            }
        }

        if (!perms.lockReady) {
            Gap(10)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Palette.Rose.copy(alpha = 0.14f))
                    .clickable { nav.navigate(Routes.SETUP) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = Palette.Rose)
                Spacer(Modifier.width(10.dp))
                Text("잠금에 필요한 권한이 꺼져 있어요. 눌러서 켜 주세요", color = Palette.Text,
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
        }

        if (targets.isEmpty() && alarms.isEmpty()) {
            EmptyGuide(onPhoto = { nav.navigate(Routes.targetNew()) })
            return@Column
        }

        NextLockCard(alarms, now, onAdd = { nav.navigate(Routes.alarm(null)) })

        SectionTitle("잠금") {
            TextButton(onClick = {
                nav.navigate(if (targets.isEmpty()) Routes.targetNew() else Routes.alarm(null))
            }) { Text("+ 추가", color = Palette.Dawn) }
        }
        if (alarms.isEmpty()) {
            Text("아직 잠금이 없어요. '+ 추가'로 깨고 싶은 시각을 정해 주세요.", color = Palette.Muted, style = MaterialTheme.typography.bodyMedium)
        }
        alarms.forEach { alarm ->
            AlarmRow(
                alarm,
                targetName = targets.firstOrNull { it.id == alarm.targetId }?.name,
                onClick = { nav.navigate(Routes.alarm(alarm.id)) },
                onToggle = { on ->
                    val next = alarm.copy(enabled = on)
                    Store.saveAlarm(next)
                    Scheduler.schedule(context, next)
                },
            )
            Gap(10)
        }

        SectionTitle("미션 사진")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            targets.forEach { t ->
                Column(Modifier.width(112.dp).clickable { nav.navigate(Routes.target(t.id)) }) {
                    TargetPhoto(t.id, Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(14.dp)), maxSide = 360, version = t.createdAt)
                    Spacer(Modifier.height(6.dp))
                    Text(t.name, color = Palette.Text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
            Box(
                Modifier
                    .width(112.dp)
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, Palette.Line, RoundedCornerShape(14.dp))
                    .clickable { nav.navigate(Routes.targetNew()) },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Add, contentDescription = null, tint = Palette.Muted)
                    Text("새로 찍기", color = Palette.Muted, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        SectionTitle("이번 주") {
            TextButton(onClick = { nav.navigate(Routes.HISTORY) }) { Text("기록 전체", color = Palette.Dawn) }
        }
        WeekStrip(records)
    }
}

@Composable
private fun EmptyGuide(onPhoto: () -> Unit) {
    Gap(28)
    Text("내일 아침,\n이불 밖에서 만나요", style = MaterialTheme.typography.headlineLarge, color = Palette.Text)
    Gap(12)
    Text(
        "정한 시각이 되면 폰이 잠기고, 미리 찍어 둔 물건이나 장소를 카메라로 비춰야 다시 쓸 수 있어요.",
        style = MaterialTheme.typography.bodyLarge, color = Palette.Muted,
    )
    Gap(24)
    listOf(
        "미션 사진 찍기" to "세면대, 커피포트처럼 침대에서 멀고 늘 그 자리에 있는 것",
        "잠금 시각 정하기" to "요일별로 반복하거나 한 번만",
        "아침에 비추기" to "그 물건 앞에 가서 카메라로 비추면 저절로 풀려요",
    ).forEachIndexed { i, (title, desc) ->
        Row(Modifier.padding(vertical = 8.dp)) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(Palette.Surface2), contentAlignment = Alignment.Center) {
                Text("${i + 1}", color = Palette.DawnSoft, fontSize = 14.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, color = Palette.Text, style = MaterialTheme.typography.titleMedium)
                Text(desc, color = Palette.Muted, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    Gap(24)
    Button(
        onClick = onPhoto,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Palette.Dawn, contentColor = Palette.OnDawn),
    ) {
        Icon(Icons.Outlined.CameraAlt, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("미션 사진 찍기")
    }
}

@Composable
private fun NextLockCard(alarms: List<Alarm>, now: ZonedDateTime, onAdd: () -> Unit) {
    val next = Scheduler.nextOverall(alarms, now)
    Gap(14)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Palette.Horizon)
            .border(1.dp, Palette.Line, RoundedCornerShape(22.dp))
            .padding(22.dp),
    ) {
        if (next == null) {
            Text("다음 잠금 없음", color = Palette.Muted, style = MaterialTheme.typography.labelLarge)
            Gap(6)
            Text("켜진 잠금이 없어요", color = Palette.Text, style = MaterialTheme.typography.headlineSmall)
            Gap(12)
            TextButton(onClick = onAdd, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                Text("잠금 시각 정하기", color = Palette.Dawn)
            }
        } else {
            val (alarm, at) = next
            Text("다음 잠금 · ${dayWord(at)}", color = Palette.DawnSoft, style = MaterialTheme.typography.labelLarge)
            Text(formatTime(alarm.hour, alarm.minute), color = Palette.Text, fontSize = 44.sp,
                style = MaterialTheme.typography.headlineLarge)
            Text("${untilLabel(at, now)} · ${Store.target(alarm.targetId)?.name ?: ""}", color = Palette.Muted,
                style = MaterialTheme.typography.bodyMedium)
            Gap(10)
            Text("그 시각엔 폰을 켜 두지 않아도 돼요. 화면을 켜면 잠금 화면이 보여요.",
                color = Palette.Muted, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun AlarmRow(alarm: Alarm, targetName: String?, onClick: () -> Unit, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Palette.Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(formatTime(alarm.hour, alarm.minute), fontSize = 26.sp,
                color = if (alarm.enabled) Palette.Text else Palette.Muted, style = MaterialTheme.typography.headlineSmall)
            Text(
                "${daysLabel(alarm.days)} · ${targetName ?: "미션 사진 없음"}",
                color = if (targetName == null) Palette.Rose else Palette.Muted,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Switch(
            checked = alarm.enabled && targetName != null,
            onCheckedChange = { if (targetName != null) onToggle(it) },
            colors = SwitchDefaults.colors(
                checkedTrackColor = Palette.Dawn, checkedThumbColor = Palette.OnDawn,
                uncheckedTrackColor = Palette.Surface2, uncheckedThumbColor = Palette.Muted, uncheckedBorderColor = Palette.Line,
            ),
        )
    }
}

@Composable
fun WeekStrip(records: List<app.yeomyeong.data.Record>) {
    val today = LocalDate.now()
    val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val s = streak(records)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        (0..6).forEach { i ->
            val day = monday.plusDays(i.toLong())
            val dayRecords = records.filter { it.date() == day }
            val color = when {
                dayRecords.any { it.method == Method.PHOTO } -> Palette.Dawn
                dayRecords.any { it.method == Method.EMERGENCY } -> Palette.Rose
                else -> Palette.Surface2
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(color)
                        .then(if (day == today) Modifier.border(2.dp, Palette.Text, CircleShape) else Modifier),
                )
                Spacer(Modifier.height(6.dp))
                Text(DAY_NAMES[i], color = if (day == today) Palette.Text else Palette.Muted,
                    style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    Gap(12)
    Text(
        if (s > 0) "사진으로 ${s}일 연속 일어났어요" else "사진으로 풀면 여기 해가 떠요",
        color = Palette.Muted, style = MaterialTheme.typography.bodyMedium,
    )
}
