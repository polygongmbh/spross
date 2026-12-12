package net.spross.app.ui

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The back camera's picture, read for QR codes on the device itself — CameraX and ZXing, nothing from Play services.
 * Each code read goes to [onText] until it answers true; [onUnavailable] where no camera could be opened.
 * The CAMERA permission is the caller's to have asked for.
 */
@Composable
internal fun QrScanner(onText: (String) -> Boolean, onUnavailable: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val found by rememberUpdatedState(onText)
    val failed by rememberUpdatedState(onUnavailable)
    val view = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    AndroidView(factory = { view }, modifier = modifier)
    DisposableEffect(owner) {
        val main = ContextCompat.getMainExecutor(context)
        val decoding = Executors.newSingleThreadExecutor()
        val done = AtomicBoolean(false)
        val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
            .also { use ->
                use.setAnalyzer(decoding, QrAnalyzer { text ->
                    main.execute { if (!done.get() && found(text)) done.set(true) }
                })
            }
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching {
                future.get().bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            }.onFailure { failed() }
        }, main)
        onDispose {
            if (future.isDone) runCatching { future.get().unbind(preview, analysis) }
            analysis.clearAnalyzer()
            decoding.shutdown()
        }
    }
}

/** Reads the luminance plane of each frame; a frame with no QR in it passes silently. */
private class QrAnalyzer(private val onText: (String) -> Unit) : ImageAnalysis.Analyzer {

    private val reader = MultiFormatReader().apply {
        setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)))
    }

    override fun analyze(image: ImageProxy) {
        image.use {
            val plane = image.planes[0]
            val buffer = plane.buffer
            // why: the plane's last row may stop short of its stride; ZXing reads full strides.
            val luminance = ByteArray(plane.rowStride * image.height)
            buffer.get(luminance, 0, minOf(buffer.remaining(), luminance.size))
            val source = PlanarYUVLuminanceSource(luminance, plane.rowStride, image.height, 0, 0, image.width, image.height, false)
            try {
                onText(reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text)
            } catch (_: ReaderException) {
            } finally {
                reader.reset()
            }
        }
    }
}
