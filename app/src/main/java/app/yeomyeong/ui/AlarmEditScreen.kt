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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import app.yeomyeong.alarm.Scheduler
import app.yeomyeong.data.Alarm
import app.yeomyeong.data.Store

private val PRESETS = listOf(
    "매일" to (1..7).toSet(),
    "평일" to setOf(1, 2, 3, 4, 5),
    "주말" to setOf(6, 7),
    "한 번만" to emptySet(),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmEditScreen(id: String?, nav: NavController) {
    val context = LocalContext.current
    val existing = remember(id) { Store.alarm(id) }
    val targets by Store.targets.collectAsStateWithLifecycle()
    val time = rememberTimePickerState(existing?.hour ?: 7, existing?.minute ?: 0, is24Hour = false)
    var days by remember { mutableStateOf(existing?.days ?: setOf(1, 2, 3, 4, 5)) }
    var targetId by remember { mutableStateOf(existing?.targetId ?: targets.firstOrNull()?.id) }
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(targets) {
        if (targets.none { it.id == targetId }) targetId = targets.lastOrNull()?.id
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar(if (existing == null) "새 잠금" else "잠금 고치기", onBack = { nav.popBackStack() })
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimePicker(
                    state = time,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = Palette.Surface,
                        selectorColor = Palette.Dawn,
                        clockDialSelectedContentColor = Palette.OnDawn,
                        clockDialUnselectedContentColor = Palette.Text,
                        periodSelectorSelectedContainerColor = Palette.Dawn,
                        periodSelectorSelectedContentColor = Palette.OnDawn,
                        periodSelectorUnselectedContentColor = Palette.Muted,
                        periodSelectorBorderColor = Palette.Line,
                        timeSelectorSelectedContainerColor = Palette.Dawn,
                        timeSelectorSelectedContentColor = Palette.OnDawn,
                        timeSelectorUnselectedContainerColor = Palette.Surface,
                        timeSelectorUnselectedContentColor = Palette.Text,
                    ),
                )
            }

            SectionTitle("반복")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PRESETS.forEach { (label, set) ->
                    Chip(label, selected = days == set) { days = set }
                }
            }
            Gap(10)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                DAY_NAMES.forEachIndexed { i, name ->
                    val d = i + 1
                    val on = d in days
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (on) Palette.Dawn else Palette.Surface)
                            .clickable { days = if (on) days - d else days + d },
                        contentAlignment = Alignment.Center,
                    ) { Text(name, color = if (on) Palette.OnDawn else Palette.Muted) }
                }
            }
            Gap(8)
            Text(
                if (days.isEmpty()) "한 번 잠그고 나면 저절로 꺼져요" else "${daysLabel(days)} 이 시각에 잠가요",
                color = Palette.Muted, style = MaterialTheme.typography.bodyMedium,
            )

            SectionTitle("아침에 비출 미션 사진")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                targets.forEach { t ->
                    val selected = t.id == targetId
                    Column(Modifier.width(104.dp).clickable { targetId = t.id }) {
                        TargetPhoto(
                            t.id,
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(3f / 4f)
                                .clip(RoundedCornerShape(14.dp))
                                .border(if (selected) 3.dp else 0.dp, if (selected) Palette.Dawn else Palette.Night, RoundedCornerShape(14.dp)),
                            maxSide = 360, version = t.createdAt,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(t.name, maxLines = 1, color = if (selected) Palette.Dawn else Palette.Muted,
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
                Box(
                    Modifier
                        .width(104.dp)
                        .aspectRatio(3f / 4f)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, Palette.Line, RoundedCornerShape(14.dp))
                        .clickable { nav.navigate(Routes.targetNew()) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Add, contentDescription = "새 미션 사진 찍기", tint = Palette.Muted) }
            }
            if (targets.isEmpty()) {
                Gap(8)
                Text("먼저 미션 사진을 한 장 찍어 주세요", color = Palette.Rose, style = MaterialTheme.typography.bodyMedium)
            }
            Gap(24)
            if (existing != null) {
                TextButton(onClick = { confirmDelete = true }) { Text("이 잠금 지우기", color = Palette.Rose) }
            }
            Gap(16)
        }
        Button(
            onClick = {
                val alarm = Alarm(
                    id = existing?.id ?: Store.newId(), hour = time.hour, minute = time.minute,
                    days = days, enabled = true, targetId = targetId,
                )
                Store.saveAlarm(alarm)
                Scheduler.schedule(context, alarm)
                nav.popBackStack()
            },
            enabled = targetId != null && Store.target(targetId) != null,
            modifier = Modifier.fillMaxWidth().padding(20.dp).height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Palette.Dawn, contentColor = Palette.OnDawn),
        ) { Text("저장") }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("이 잠금을 지울까요?") },
            text = { Text("${formatTime(existing.hour, existing.minute)} · ${daysLabel(existing.days)} 잠금이 사라져요.") },
            confirmButton = {
                TextButton(onClick = {
                    Scheduler.cancel(context, existing.id)
                    Store.deleteAlarm(existing.id)
                    confirmDelete = false
                    nav.popBackStack()
                }) { Text("지우기", color = Palette.Rose) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("그대로 두기") } },
            containerColor = Palette.Surface,
        )
    }
}

@Composable
fun TopBar(title: String, onBack: () -> Unit, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "뒤로", tint = Palette.Text)
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Text, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Palette.Dawn else Palette.Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) { Text(label, color = if (selected) Palette.OnDawn else Palette.Text, style = MaterialTheme.typography.labelLarge) }
}
