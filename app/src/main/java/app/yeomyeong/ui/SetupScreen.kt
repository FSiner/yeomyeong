package app.yeomyeong.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class Step(
    val title: String,
    val why: String,
    val done: Boolean,
    val required: Boolean,
    val action: () -> Unit,
)

@Composable
fun SetupScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    var bump by remember { mutableIntStateOf(0) }
    val perms = rememberPerms()
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { bump++ }
    val notify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { bump++ }
    val fresh = remember(bump, perms) { Perms.read(context) }

    val steps = listOf(
        Step(
            "다른 앱 위에 표시", "잠금 시간에 어떤 앱을 쓰고 있든 그 위를 덮어요. 목록에서 '여명'을 찾아 켜 주세요.",
            fresh.overlay, true,
        ) { PermIntents.open(context, PermIntents.overlay(context)) },
        Step(
            "사용 정보 접근", "잠금 중에 설정 앱이 열리면 잠금 화면을 다시 올리고, 전화 화면은 비켜 주려고 써요. '여명'을 찾아 켜 주세요.",
            fresh.usage, true,
        ) { PermIntents.open(context, PermIntents.usage(context)) },
        Step(
            "카메라", "미션 사진을 찍고, 아침에 비춰서 풀 때 써요. 사진은 폰 밖으로 나가지 않아요.",
            fresh.camera, true,
        ) { camera.launch(Manifest.permission.CAMERA) },
        Step(
            "배터리 절약 예외", "밤새 폰이 절전해도 정해진 시각에 정확히 잠그려면 필요해요.",
            fresh.battery, false,
        ) { PermIntents.open(context, PermIntents.battery(context)) },
        Step(
            "알림", "잠금 중이라는 알림을 상단에 띄워요. 소리는 나지 않아요.",
            fresh.notifications, false,
        ) { if (Build.VERSION.SDK_INT >= 33) notify.launch(Manifest.permission.POST_NOTIFICATIONS) },
        Step(
            "정확한 시각 알람", "몇 분 늦지 않고 정한 시각에 잠그려면 필요해요.",
            fresh.exact, false,
        ) { PermIntents.open(context, PermIntents.exact(context)) },
    ).filter { !(it.title == "정확한 시각 알람" && it.done) }

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 20.dp),
    ) {
        Gap(12)
        Text("여명을 쓰기 전에", style = MaterialTheme.typography.headlineLarge, color = Palette.Text)
        Gap(8)
        Text(
            "정한 시각이 되면 다른 앱을 덮고, 등록한 물건을 비춰야 풀리는 앱이에요. 그러려면 아래 권한이 필요해요. 하나씩 눌러서 켜고 돌아오면 저절로 체크돼요.",
            style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
        )
        Gap(20)
        steps.forEachIndexed { i, step -> StepRow(i + 1, step); Gap(10) }
        Gap(14)
        Button(
            onClick = onDone,
            enabled = fresh.lockReady,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Palette.Dawn, contentColor = Palette.OnDawn),
        ) { Text(if (fresh.lockReady) "다 했어요" else "필수 권한 3개를 먼저 켜 주세요") }
        Gap(10)
        Text(
            "모든 기록과 사진은 이 폰 안에만 저장돼요. 인터넷으로 아무것도 보내지 않아요.",
            style = MaterialTheme.typography.labelMedium, color = Palette.Muted,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun StepRow(n: Int, step: Step) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Palette.Surface)
            .padding(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier.size(30.dp).clip(CircleShape).background(if (step.done) Palette.Good else Palette.Surface2),
            contentAlignment = Alignment.Center,
        ) {
            if (step.done) Icon(Icons.Filled.Check, contentDescription = "켜짐", tint = Palette.Night, modifier = Modifier.size(18.dp))
            else Text("$n", color = Palette.Text, fontSize = 14.sp)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(step.title, style = MaterialTheme.typography.titleMedium, color = Palette.Text)
                Text(if (step.required) "필수" else "권장", style = MaterialTheme.typography.labelMedium,
                    color = if (step.required) Palette.DawnSoft else Palette.Muted)
            }
            Spacer(Modifier.height(4.dp))
            Text(step.why, style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
            if (!step.done) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = step.action, shape = RoundedCornerShape(12.dp)) {
                    Text("켜러 가기", color = Palette.Dawn)
                }
            }
        }
    }
}
