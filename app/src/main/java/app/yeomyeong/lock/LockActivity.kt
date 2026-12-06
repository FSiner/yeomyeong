package app.yeomyeong.lock

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yeomyeong.data.Method
import app.yeomyeong.data.Record
import app.yeomyeong.data.Store
import app.yeomyeong.ui.Palette
import app.yeomyeong.ui.TargetPhoto
import app.yeomyeong.ui.YeomyeongTheme
import app.yeomyeong.ui.formatDuration
import app.yeomyeong.ui.loadPhoto
import app.yeomyeong.vision.Features
import app.yeomyeong.vision.Matcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 카메라로 비추거나 긴급 해제 문장을 적는 화면. 이 화면이 앞에 있을 때만 덮개를 치운다. */
class LockActivity : ComponentActivity() {
    private var emergency = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        emergency.value = intent.getBooleanExtra(EXTRA_EMERGENCY, false)
        setContent { YeomyeongTheme { LockScreen(emergency.value, { emergency.value = it }, ::finish) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        emergency.value = intent.getBooleanExtra(EXTRA_EMERGENCY, false)
    }

    override fun onResume() {
        super.onResume()
        visible = true
        LockService.sync()
    }

    override fun onPause() {
        visible = false
        LockService.sync()
        super.onPause()
    }

    companion object {
        private const val EXTRA_EMERGENCY = "emergency"
        @Volatile var visible = false
            private set

        fun intent(context: Context, emergency: Boolean) = Intent(context, LockActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            .putExtra(EXTRA_EMERGENCY, emergency)

        fun open(context: Context, emergency: Boolean) {
            runCatching { context.startActivity(intent(context, emergency)) }
        }
    }
}

@Composable
private fun LockScreen(emergency: Boolean, setEmergency: (Boolean) -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    val lock by Store.lock.collectAsStateWithLifecycle()
    var done by remember { mutableStateOf<Record?>(null) }
    var doneMethod by remember { mutableStateOf(Method.PHOTO) }

    LaunchedEffect(lock.active, done) { if (!lock.active && done == null) close() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Palette.Night)
            .safeDrawingPadding()
            .imePadding(),
    ) {
        val finished = done
        when {
            finished != null -> Morning(finished, doneMethod, lock.practice, close)
            emergency -> EmergencyUnlock(onBack = { setEmergency(false) }) {
                doneMethod = Method.EMERGENCY
                done = LockController.finish(context, Method.EMERGENCY)
            }
            else -> PhotoUnlock(lock.targetId, onEmergency = { setEmergency(true) }) {
                doneMethod = Method.PHOTO
                done = LockController.finish(context, Method.PHOTO)
            }
        }
    }
}

@Composable
private fun PhotoUnlock(targetId: String?, onEmergency: () -> Unit, onMatched: () -> Unit) {
    val context = LocalContext.current
    val target = Store.target(targetId)
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }

    val features by produceState<Features?>(null, targetId) {
        value = targetId?.let { id -> withContext(Dispatchers.Default) { loadPhoto(id, 1280)?.let { Matcher.extract(it) } } }
    }
    var progress by remember { mutableFloatStateOf(0f) }
    val shown by animateFloatAsState(progress, label = "match")

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TargetPhoto(targetId, Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)), maxSide = 300)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("이걸 비춰 주세요", color = Palette.Muted, style = MaterialTheme.typography.labelMedium)
                Text(target?.name ?: "미션 사진", color = Palette.Text, style = MaterialTheme.typography.titleMedium)
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(Palette.Surface),
            contentAlignment = Alignment.Center,
        ) {
            val f = features
            when {
                !granted -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Text("카메라를 허용해야 사진으로 풀 수 있어요", color = Palette.Text)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { ask.launch(Manifest.permission.CAMERA) }) { Text("카메라 허용하기") }
                }
                f == null -> Text("미션 사진을 준비하고 있어요", color = Palette.Muted)
                else -> CameraMatcher(f, onProgress = { progress = it }, onMatched = onMatched)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            if (shown >= 0.99f) "맞아요! 풀고 있어요" else if (shown > 0.35f) "거의 다 왔어요. 그대로 잠깐만요" else "등록할 때와 비슷한 자리에서 비춰 주세요",
            color = if (shown > 0.35f) Palette.DawnSoft else Palette.Muted,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { shown },
            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
            color = Palette.Dawn,
            trackColor = Palette.Surface2,
            drawStopIndicator = {},
        )
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { dialEmergency(context) }) { Text("긴급 전화", color = Palette.Muted) }
            TextButton(onClick = onEmergency) { Text("긴급 해제", color = Palette.Muted) }
        }
    }
}

@Composable
private fun EmergencyUnlock(onBack: () -> Unit, onUnlocked: () -> Unit) {
    val phrase by Store.phrase.collectAsStateWithLifecycle()
    var typed by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    val matches = Store.normalize(typed) == phrase

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Text("긴급 해제", color = Palette.Text, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "사진으로 풀 수 없을 때만 써 주세요. 아래 문장을 띄어쓰기까지 똑같이 적으면 풀려요. 기록에는 '긴급 해제'로 남아요.",
            color = Palette.Muted, style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(20.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Palette.Surface)
                .padding(18.dp),
        ) {
            Text(phrase, color = Palette.DawnSoft, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it; wrong = false },
            label = { Text("문장 적기") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            isError = wrong,
            supportingText = { if (wrong) Text("문장이 달라요. 띄어쓰기와 글자를 다시 봐 주세요") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Palette.Dawn, unfocusedBorderColor = Palette.Line,
                focusedLabelColor = Palette.Dawn, cursorColor = Palette.Dawn,
            ),
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { if (matches) onUnlocked() else wrong = true },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (matches) Palette.Dawn else Palette.Surface2,
                contentColor = if (matches) Palette.OnDawn else Palette.Text,
            ),
        ) { Text("긴급 해제하기") }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("사진으로 풀기로 돌아가기", color = Palette.Muted)
        }
    }
}

@Composable
private fun Morning(record: Record?, method: Method, practice: Boolean, close: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Palette.Horizon).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("좋은 아침이에요", color = Palette.Text, style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(10.dp))
        val how = if (method == Method.PHOTO) "사진으로 풀었어요" else "긴급 해제로 풀었어요"
        val took = record?.let { " · ${formatDuration(it.seconds)} 걸렸어요" } ?: ""
        Text(how + took, color = Palette.DawnSoft, style = MaterialTheme.typography.bodyLarge)
        if (practice) {
            Spacer(Modifier.height(6.dp))
            Text("연습이라 기록에는 남기지 않았어요", color = Palette.Muted, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(36.dp))
        Button(
            onClick = close,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Palette.Dawn, contentColor = Palette.OnDawn),
        ) { Text("닫기") }
    }
}
