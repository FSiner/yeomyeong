package app.yeomyeong.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import app.yeomyeong.data.Store

@Composable
fun SettingsScreen(nav: NavController) {
    val context = LocalContext.current
    val phrase by Store.phrase.collectAsStateWithLifecycle()
    val lock by Store.lock.collectAsStateWithLifecycle()
    val perms = rememberPerms()
    var text by remember(phrase) { mutableStateOf(phrase) }
    var saved by remember { mutableStateOf(false) }
    val clean = Store.normalize(text)
    val tooShort = clean.length < Store.MIN_PHRASE

    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        TopBar("설정", onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Card {
                Text("긴급 해제 문장", color = Palette.Text, style = MaterialTheme.typography.titleMedium)
                Text(
                    "사진으로 풀 수 없을 때 이 문장을 똑같이 적으면 풀려요. 졸린 머리로 적기 귀찮을 만큼 길게 정해 두세요. ${Store.MIN_PHRASE}자 이상이고, 잠금 중에는 바꿀 수 없어요.",
                    color = Palette.Muted, style = MaterialTheme.typography.bodyMedium,
                )
                Gap(12)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(80); saved = false },
                    enabled = !lock.active,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    isError = tooShort,
                    supportingText = {
                        Text(if (tooShort) "${Store.MIN_PHRASE}자 이상 적어 주세요 (지금 ${clean.length}자)" else "${clean.length}자")
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Palette.Dawn, unfocusedBorderColor = Palette.Line, cursorColor = Palette.Dawn,
                    ),
                )
                Gap(8)
                Button(
                    onClick = { saved = Store.setPhrase(text) },
                    enabled = !lock.active && !tooShort && clean != phrase,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.Dawn, contentColor = Palette.OnDawn),
                ) { Text("문장 저장") }
                if (saved) {
                    Gap(6)
                    Text("저장했어요. 다음 잠금부터 이 문장을 적어야 해요.", color = Palette.Good, style = MaterialTheme.typography.bodyMedium)
                }
                if (lock.active) {
                    Gap(6)
                    Text("지금은 잠금 중이라 바꿀 수 없어요", color = Palette.Rose, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Gap(12)
            Card {
                Row(
                    Modifier.fillMaxWidth().clickable { nav.navigate(Routes.SETUP) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("권한 상태", color = Palette.Text, style = MaterialTheme.typography.titleMedium)
                        Text(
                            when {
                                perms.all -> "모두 켜져 있어요"
                                perms.lockReady -> "필수 권한은 켜져 있어요. 권장 권한을 켜면 더 정확해요"
                                else -> "필수 권한이 꺼져 있어요. 이대로는 잠기지 않아요"
                            },
                            color = if (perms.lockReady) Palette.Muted else Palette.Rose,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Text("보기", color = Palette.Dawn)
                }
            }
            Gap(12)
            Card {
                Text("저장 위치", color = Palette.Text, style = MaterialTheme.typography.titleMedium)
                Text(
                    "미션 사진, 잠금, 기록, 긴급 해제 문장은 이 폰 안에만 있어요. 인터넷으로 보내지 않고, 앱을 지우면 함께 사라져요.",
                    color = Palette.Muted, style = MaterialTheme.typography.bodyMedium,
                )
            }
            Gap(12)
            Text(
                "여명 " + runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrDefault(""),
                color = Palette.Muted, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        }
    }
}
