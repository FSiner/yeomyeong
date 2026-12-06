package app.yeomyeong.lock

import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.yeomyeong.vision.Features
import app.yeomyeong.vision.Matcher
import java.util.concurrent.Executors

/**
 * 셔터 없이 카메라 화면을 계속 보며 미션 사진과 비교한다.
 * 두 번 연달아 맞거나 한 번 아주 확실히 맞으면 풀린다.
 */
@Composable
fun CameraMatcher(target: Features, onProgress: (Float) -> Unit, onMatched: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val progress by rememberUpdatedState(onProgress)
    val matched by rememberUpdatedState(onMatched)
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }

    DisposableEffect(target, lifecycleOwner) {
        val executor = Executors.newSingleThreadExecutor()
        val main = ContextCompat.getMainExecutor(context)
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        var streak = 0
        var lastRun = 0L
        var done = false

        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                    ).build(),
            )
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        analysis.setAnalyzer(executor) { image ->
            try {
                val now = System.currentTimeMillis()
                if (done || now - lastRun < 180) return@setAnalyzer
                lastRun = now
                val frame = Matcher.extract(image)
                val result = Matcher.compare(target, frame)
                frame.release()
                streak = if (result.pass) streak + 1 else 0
                val ok = result.strong || streak >= 2
                main.execute { progress(if (ok) 1f else result.progress) }
                if (ok) {
                    done = true
                    main.execute { matched() }
                }
            } finally {
                image.close()
            }
        }

        future.addListener({
            val p = future.get()
            provider = p
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            runCatching {
                p.unbindAll()
                p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            }
        }, main)

        onDispose {
            done = true
            runCatching { provider?.unbindAll() }
            analysis.clearAnalyzer()
            executor.shutdown()
        }
    }

    AndroidView({ previewView }, Modifier.fillMaxSize())
}
