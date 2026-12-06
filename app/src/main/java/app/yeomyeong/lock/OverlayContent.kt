package app.yeomyeong.lock

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yeomyeong.data.Store
import app.yeomyeong.ui.Palette
import app.yeomyeong.ui.TargetPhoto
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** 모든 앱 위에 덮이는 화면. 여기서 할 수 있는 건 잠금 화면 열기와 전화뿐이다. */
@Composable
fun OverlayContent() {
    val context = LocalContext.current
    val lock by Store.lock.collectAsStateWithLifecycle()
    val targets by Store.targets.collectAsStateWithLifecycle()
    val target = targets.firstOrNull { it.id == lock.targetId }

    Box(
        Modifier
            .fillMaxSize()
            .background(Palette.Horizon)
            .safeDrawingPadding()
            .padding(horizontal = 28.dp, vertical = 20.dp),
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp))
            Text(
                if (lock.practice) "연습 잠금" else "여명",
                color = Palette.DawnSoft, style = MaterialTheme.typography.labelLarge,
            )
            Clock()
            Text(
                "일어날 시간이에요",
                color = Palette.Text, style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "다른 앱은 이 화면 아래에 있어요.\n미션 사진을 카메라로 비추면 바로 풀려요.",
                color = Palette.Muted, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(1f))
            if (target != null) {
                TargetPhoto(
                    target.id,
                    Modifier
                        .width(220.dp)
                        .aspectRatio(3f / 4f)
                        .clip(RoundedCornerShape(20.dp)),
                    maxSide = 600,
                )
                Spacer(Modifier.height(12.dp))
                Text(target.name, color = Palette.Text, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { LockActivity.open(context, emergency = false) },
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Dawn, contentColor = Palette.OnDawn),
            ) {
                Icon(Icons.Outlined.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text("카메라 켜고 비추기", style = MaterialTheme.typography.labelLarge, fontSize = 17.sp)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { dialEmergency(context) }) {
                    Icon(Icons.Outlined.Phone, contentDescription = null, tint = Palette.Muted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("긴급 전화", color = Palette.Muted)
                }
                TextButton(onClick = { LockActivity.open(context, emergency = true) }) {
                    Text("긴급 해제", color = Palette.Muted)
                }
            }
        }
    }
}

@Composable
private fun Clock() {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val text = remember(now / 1000 / 60) { LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")) }
    Text(
        text, color = Palette.Text, fontSize = 76.sp, fontWeight = FontWeight.Light,
        letterSpacing = (-2).sp, modifier = Modifier.padding(vertical = 4.dp),
    )
}

fun dialEmergency(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:119")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
