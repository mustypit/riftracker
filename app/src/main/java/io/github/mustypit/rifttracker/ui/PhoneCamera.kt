package io.github.mustypit.rifttracker.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.mustypit.rifttracker.game.Picture
import java.util.concurrent.Executors

/** Where the scanner's frames come from. */
interface CameraView {
    fun allowed(context: Context): Boolean

    /** The live picture, 3:4 upright, filling [modifier]; [onFrame] gets small frames of the same view, off the main thread. */
    @Composable
    fun Show(torch: Boolean, onFrame: (Picture) -> Unit, modifier: Modifier)
}

/** The phone's back camera (CameraX). Frames are looked at one at a time, the newest one, and dropped. */
object PhoneCamera : CameraView {
    override fun allowed(context: Context) = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    @Composable
    override fun Show(torch: Boolean, onFrame: (Picture) -> Unit, modifier: Modifier) {
        val context = LocalContext.current
        val owner = LocalLifecycleOwner.current
        val frame by rememberUpdatedState(onFrame)
        val view = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER; implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
        var camera by remember { mutableStateOf<Camera?>(null) }
        DisposableEffect(owner) {
            val worker = Executors.newSingleThreadExecutor()
            // Preview and frames in the same shape, so the guide covers the same part of both.
            fun shape(size: Size? = null) = ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .apply { size?.let { setResolutionStrategy(ResolutionStrategy(it, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)) } }.build()
            val preview = Preview.Builder().setResolutionSelector(shape()).build().also { it.surfaceProvider = view.surfaceProvider }
            val frames = ImageAnalysis.Builder().setResolutionSelector(shape(Size(640, 480)))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888).setOutputImageRotationEnabled(true).build()
            frames.setAnalyzer(worker) { image -> image.use { frame(small(it)) } }
            var provider: ProcessCameraProvider? = null
            var closed = false
            val starting = ProcessCameraProvider.getInstance(context)
            starting.addListener({
                if (!closed) runCatching {
                    provider = starting.get()
                    camera = provider?.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, frames)
                }
            }, ContextCompat.getMainExecutor(context))
            onDispose {
                closed = true
                provider?.unbind(preview, frames)
                frames.clearAnalyzer()
                worker.shutdown()
            }
        }
        LaunchedEffect(torch, camera) { camera?.takeIf { it.cameraInfo.hasFlashUnit() }?.cameraControl?.enableTorch(torch) }
        AndroidView({ view }, modifier)
    }

    private const val WIDTH = 240

    /** The frame at [WIDTH] pixels wide, each one the average of the square it covers. */
    private fun small(image: ImageProxy): Picture {
        val plane = image.planes[0]
        val step = maxOf(1, image.width / WIDTH)
        val w = image.width / step; val h = image.height / step
        val buffer = plane.buffer
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            var r = 0; var g = 0; var b = 0
            for (dy in 0 until step) for (dx in 0 until step) {
                val i = (y * step + dy) * plane.rowStride + (x * step + dx) * plane.pixelStride
                r += buffer.get(i).toInt() and 255; g += buffer.get(i + 1).toInt() and 255; b += buffer.get(i + 2).toInt() and 255
            }
            val n = step * step
            out[y * w + x] = (r / n shl 16) or (g / n shl 8) or (b / n)
        }
        return Picture(w, h, out)
    }
}
