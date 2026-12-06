package app.yeomyeong.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import app.yeomyeong.data.Store
import app.yeomyeong.data.Target
import app.yeomyeong.lock.LockController
import app.yeomyeong.vision.Matcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileOutputStream

@Composable
fun TargetNewScreen(replaceId: String?, onBack: () -> Unit, onSaved: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val replacing = remember(replaceId) { Store.target(replaceId) }
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }

    var shot by remember { mutableStateOf<Bitmap?>(null) }
    var score by remember { mutableStateOf<Int?>(null) }
    var name by remember { mutableStateOf(replacing?.name ?: "") }
    var saving by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        TopBar(if (replacing != null) "미션 사진 다시 찍기" else "미션 사진 찍기", onBack = onBack)
        val photo = shot
        if (photo == null) {
            Column(Modifier.weight(1f).padding(horizontal = 20.dp)) {
                Text(
                    "침대에서 먼 곳의, 늘 그 자리에 있는 물건이나 장소를 찍어 주세요. 무늬나 물건이 여럿 보일수록 아침에 빨리 알아봐요.",
                    color = Palette.Muted, style = MaterialTheme.typography.bodyMedium,
                )
                Gap(14)
                Box(
                    Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(22.dp)).background(Palette.Surface),
                    contentAlignment = Alignment.Center,
                ) {
                    if (granted) {
                        CaptureCamera(onCaptured = { bmp ->
                            shot = bmp
                            score = null
                            scope.launch { score = withContext(Dispatchers.Default) { Matcher.distinctiveness(bmp) } }
                        })
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                            Text("카메라를 허용해야 찍을 수 있어요", color = Palette.Text)
                            Gap(12)
                            Button(onClick = { ask.launch(Manifest.permission.CAMERA) }) { Text("카메라 허용하기") }
                        }
                    }
                }
                Gap(20)
            }
        } else {
            val s = score
            val weak = s != null && s < Matcher.MIN_DISTINCT
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            ) {
                Image(
                    photo.asImageBitmap(), contentDescription = "찍은 사진",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(22.dp)),
                )
                Gap(14)
                when {
                    s == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Palette.Dawn)
                        Spacer(Modifier.width(10.dp))
                        Text("아침에 알아볼 수 있는 사진인지 보고 있어요", color = Palette.Muted)
                    }
                    weak -> Text(
                        "특징이 너무 적어요. 물건이 더 보이게 다시 찍어 주세요. 흰 벽이나 천장처럼 밋밋한 곳은 알아보기 어려워요.",
                        color = Palette.Rose, style = MaterialTheme.typography.bodyMedium,
                    )
                    else -> Text("좋아요. 아침에 잘 알아볼 수 있는 사진이에요.", color = Palette.Good, style = MaterialTheme.typography.bodyMedium)
                }
                if (!weak && s != null) {
                    Gap(14)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(20) },
                        label = { Text("이름 (예: 세면대)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Palette.Dawn, unfocusedBorderColor = Palette.Line,
                            focusedLabelColor = Palette.Dawn, cursorColor = Palette.Dawn,
                        ),
                    )
                }
                Gap(16)
            }
            Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { shot = null; score = null },
                    modifier = Modifier.weight(1f).height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                ) { Text("다시 찍기", color = Palette.Text) }
                Button(
                    onClick = {
                        saving = true
                        scope.launch {
                            val id = replacing?.id ?: Store.newId()
                            withContext(Dispatchers.IO) {
                                FileOutputStream(Store.photoFile(id)).use { photo.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                            }
                            val finalName = name.trim().ifEmpty { "미션 사진 ${Store.targets.value.size + 1}" }
                            Store.saveTarget(Target(id, finalName, System.currentTimeMillis()))
                            onSaved(id)
                        }
                    },
                    enabled = s != null && !weak && !saving,
                    modifier = Modifier.weight(1f).height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.Dawn, contentColor = Palette.OnDawn),
                ) { Text("저장") }
            }
        }
    }
}

@Composable
private fun CaptureCamera(onCaptured: (Bitmap) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val capture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
    }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            val p = future.get()
            provider = p
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            runCatching {
                p.unbindAll()
                p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
            }.onFailure { error = "카메라를 열 수 없어요" }
        }, ContextCompat.getMainExecutor(context))
        onDispose { runCatching { provider?.unbindAll() } }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView({ previewView }, Modifier.fillMaxSize())
        error?.let { Text(it, color = Palette.Rose, modifier = Modifier.align(Alignment.Center)) }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 22.dp)
                .size(76.dp)
                .clip(CircleShape)
                .border(4.dp, Palette.Text, CircleShape)
                .padding(7.dp)
                .clip(CircleShape)
                .background(if (busy) Palette.Muted else Palette.Dawn)
                .clickable(enabled = !busy) {
                    busy = true
                    capture.takePicture(
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                val bmp = runCatching { toUprightBitmap(image) }.getOrNull()
                                image.close()
                                busy = false
                                if (bmp != null) onCaptured(bmp) else error = "사진을 읽지 못했어요. 다시 찍어 주세요"
                            }

                            override fun onError(exception: ImageCaptureException) {
                                busy = false
                                error = "사진을 찍지 못했어요. 다시 눌러 주세요"
                            }
                        },
                    )
                },
        )
    }
}

private fun toUprightBitmap(image: ImageProxy, maxSide: Int = 1280): Bitmap {
    val src = image.toBitmap()
    val scale = minOf(1f, maxSide.toFloat() / maxOf(src.width, src.height))
    val m = Matrix().apply {
        postScale(scale, scale)
        postRotate(image.imageInfo.rotationDegrees.toFloat())
    }
    return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
}

@Composable
fun TargetDetailScreen(id: String, nav: NavController) {
    val context = LocalContext.current
    val targets by Store.targets.collectAsStateWithLifecycle()
    val alarms by Store.alarms.collectAsStateWithLifecycle()
    val lock by Store.lock.collectAsStateWithLifecycle()
    val target = targets.firstOrNull { it.id == id }
    val perms = rememberPerms()
    var confirmDelete by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }

    if (target == null) {
        LaunchedEffect(Unit) { nav.popBackStack() }
        return
    }
    val used = alarms.filter { it.targetId == id }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar(target.name, onBack = { nav.popBackStack() }) {
            TextButton(onClick = { renaming = true }) { Text("이름 바꾸기", color = Palette.Muted) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            TargetPhoto(
                target.id,
                Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(22.dp)),
                maxSide = 1280, version = target.createdAt,
            )
            Gap(14)
            Text(
                if (used.isEmpty()) "아직 이 사진을 쓰는 잠금이 없어요"
                else "이 사진을 쓰는 잠금: " + used.joinToString(", ") { formatTime(it.hour, it.minute) },
                color = Palette.Muted, style = MaterialTheme.typography.bodyMedium,
            )
            Gap(20)
            Card {
                Text("지금 잠가 보기", color = Palette.Text, style = MaterialTheme.typography.titleMedium)
                Gap(4)
                Text(
                    "실제 아침처럼 바로 폰을 잠가요. 이 사진을 비추거나 긴급 해제 문장을 적어야 풀려요. 연습이라 기록에는 남지 않아요.",
                    color = Palette.Muted, style = MaterialTheme.typography.bodyMedium,
                )
                Gap(12)
                if (!perms.lockReady) {
                    Text("먼저 필수 권한을 켜 주세요", color = Palette.Rose, style = MaterialTheme.typography.bodyMedium)
                    Gap(8)
                    OutlinedButton(onClick = { nav.navigate(Routes.SETUP) }, shape = RoundedCornerShape(12.dp)) {
                        Text("권한 켜러 가기", color = Palette.Dawn)
                    }
                } else {
                    Button(
                        onClick = { LockController.start(context, target.id, null, practice = true) },
                        enabled = !lock.active,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Palette.Dawn, contentColor = Palette.OnDawn),
                    ) { Text("지금 잠가 보기") }
                }
            }
            Gap(12)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { nav.navigate(Routes.targetNew(target.id)) }, shape = RoundedCornerShape(12.dp)) {
                    Text("다시 찍기", color = Palette.Text)
                }
                TextButton(onClick = { confirmDelete = true }) { Text("지우기", color = Palette.Rose) }
            }
            Gap(24)
        }
    }

    if (renaming) {
        var text by remember { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("이름 바꾸기") },
            text = {
                OutlinedTextField(value = text, onValueChange = { text = it.take(20) }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    if (text.isNotBlank()) Store.saveTarget(target.copy(name = text.trim()))
                    renaming = false
                }) { Text("저장", color = Palette.Dawn) }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("취소") } },
            containerColor = Palette.Surface,
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("이 미션 사진을 지울까요?") },
            text = {
                Text(
                    if (used.isEmpty()) "사진이 이 폰에서 사라져요."
                    else "이 사진을 쓰던 잠금 ${used.size}개는 사진을 새로 고를 때까지 잠그지 않아요.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    used.forEach { app.yeomyeong.alarm.Scheduler.cancel(context, it.id) }
                    Store.deleteTarget(target.id)
                    confirmDelete = false
                }) { Text("지우기", color = Palette.Rose) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("그대로 두기") } },
            containerColor = Palette.Surface,
        )
    }
}
