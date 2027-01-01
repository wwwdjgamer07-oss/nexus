package org.nexus.app.ui.chats

import android.util.Log
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.nexus.app.R
import org.nexus.app.mesh.TAG
import org.nexus.app.ui.Glyph
import org.nexus.app.ui.theme.palette
import java.util.concurrent.Executors

/** The text of a QR code, whichever way up it is, or null. [luma] is the brightness of each pixel. */
fun decodeQr(luma: ByteArray, stride: Int, width: Int, height: Int): String? = try {
    val source = PlanarYUVLuminanceSource(luma, stride, height, 0, 0, width, height, false)
    QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source)), mapOf(DecodeHintType.TRY_HARDER to true)).text
} catch (_: ReaderException) {
    null
}

private fun ImageProxy.readQr(): String? {
    val plane = planes[0]
    // The last row may end early.
    val luma = ByteArray(plane.rowStride * height)
    plane.buffer.get(luma, 0, minOf(luma.size, plane.buffer.remaining()))
    return decodeQr(luma, plane.rowStride, width, height)
}

/** Needs the camera permission. [problem] says why a code cannot be used, or null if it can. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(problem: (String) -> String?, onFound: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var error by remember { mutableStateOf<String?>(null) }
    var torch by remember { mutableStateOf(false) }
    var hasTorch by remember { mutableStateOf(false) }
    val check by rememberUpdatedState(problem)
    val found by rememberUpdatedState(onFound)
    val camera = remember { LifecycleCameraController(context) }
    DisposableEffect(camera, owner) {
        val main = ContextCompat.getMainExecutor(context)
        val worker = Executors.newSingleThreadExecutor()
        var open = true
        camera.setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        camera.imageAnalysisBackpressureStrategy = ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
        // A contact code has small squares; the usual 640 x 480 would need a very steady hand.
        camera.imageAnalysisResolutionSelector = ResolutionSelector.Builder()
            .setResolutionStrategy(ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build()
        camera.setImageAnalysisAnalyzer(worker) { image ->
            val text = image.use { it.readQr() } ?: return@setImageAnalysisAnalyzer
            val reason = check(text)
            main.execute {
                if (!open) return@execute
                error = reason
                if (reason == null) {
                    open = false // only once
                    found(text)
                }
            }
        }
        camera.initializationFuture.addListener({
            if (open) try {
                if (!camera.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) camera.cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
                camera.bindToLifecycle(owner)
                hasTorch = camera.cameraInfo?.hasFlashUnit() == true
            } catch (e: Exception) { // no camera at all, or it is broken
                Log.w(TAG, "Camera did not open: $e")
                error = "The camera does not work. Paste the code instead."
            }
        }, main)
        onDispose {
            open = false
            camera.clearImageAnalysisAnalyzer()
            camera.unbind()
            worker.shutdown()
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Scan QR code", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = { IconButton(onBack) { Glyph(R.drawable.ic_back, "Back", tint = MaterialTheme.colorScheme.onSurface) } },
                actions = {
                    if (hasTorch) IconButton({
                        torch = !torch
                        camera.enableTorch(torch)
                    }) { Glyph(R.drawable.ic_torch, if (torch) "Turn light off" else "Turn light on", tint = if (torch) palette.warn else MaterialTheme.colorScheme.onSurface) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        containerColor = Color.Black,
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            AndroidView({ PreviewView(it).apply { controller = camera } }, Modifier.fillMaxSize())
            Canvas(Modifier.fillMaxSize()) {
                val side = size.minDimension * 0.75f
                val hole = RoundRect(Rect(Offset((size.width - side) / 2, (size.height - side) / 2), androidx.compose.ui.geometry.Size(side, side)), CornerRadius(24.dp.toPx()))
                drawPath(
                    Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRect(Rect(Offset.Zero, size))
                        addRoundRect(hole)
                    },
                    Color.Black.copy(alpha = 0.5f),
                )
                drawPath(Path().apply { addRoundRect(hole) }, Color.White, style = Stroke(3.dp.toPx()))
            }
            Text(
                error ?: "Point at your friend's Nexus QR code",
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(24.dp)
                    .fillMaxWidth()
                    .background(if (error != null) palette.warnSurface else Color.Black.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .padding(16.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                color = if (error != null) palette.warn else Color.White,
                textAlign = TextAlign.Center,
            )
        }
    }
}
