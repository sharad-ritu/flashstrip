package io.github.sharadritu.flashstrip

import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.view.LifecycleCameraController
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

internal data class PreviewRequest(val options: EditOptions, val ratio: Float, val front: Boolean)

internal data class LiveFrame(val bitmap: Bitmap, val request: PreviewRequest)

/** One worker, latest-frame backpressure, and a bounded preview size keep capture responsive. */
internal class LiveCameraPreview(
    private val controller: LifecycleCameraController,
    private val renderer: PhotoRenderer,
    private val main: Executor,
    initial: PreviewRequest,
    private val onFrame: (LiveFrame) -> Unit,
    private val onFailure: () -> Unit,
) : AutoCloseable {
    private val worker = Executors.newSingleThreadExecutor()
    private val active = AtomicBoolean(true)
    private val request = AtomicReference(initial)
    private var last = 0L
    private var failures = 0

    fun update(value: PreviewRequest) {
        request.set(value)
    }

    init {
        controller.setImageAnalysisAnalyzer(worker) { proxy ->
            try {
                val now = SystemClock.elapsedRealtime()
                if (!active.get() || now - last < 125) return@setImageAnalysisAnalyzer
                last = now
                val current = request.get()
                // Original uses CameraX's native preview at the camera's frame rate.
                if (
                    (current.options.look == Look.Original || current.options.strength == 0f) &&
                        current.options.leak == LightLeak.None
                )
                    return@setImageAnalysisAnalyzer
                val raw = proxy.toBitmap()
                var oriented: Bitmap? = null
                var cropped: Bitmap? = null
                try {
                    val crop = proxy.cropRect
                    cropped =
                        Bitmap.createBitmap(raw, crop.left, crop.top, crop.width(), crop.height())
                    val matrix =
                        Matrix().apply {
                            postRotate(proxy.imageInfo.rotationDegrees.toFloat())
                            if (current.front) postScale(-1f, 1f)
                        }
                    oriented =
                        Bitmap.createBitmap(
                            cropped,
                            0,
                            0,
                            cropped.width,
                            cropped.height,
                            matrix,
                            true,
                        )
                    val bitmap = renderer.preview(oriented, current.options, current.ratio, 640)
                    failures = 0
                    main.execute {
                        if (active.get() && request.get() == current)
                            onFrame(LiveFrame(bitmap, current))
                        else bitmap.recycle()
                    }
                } finally {
                    if (oriented !== raw && oriented !== cropped) oriented?.recycle()
                    if (cropped !== raw) cropped?.recycle()
                    raw.recycle()
                }
            } catch (_: Exception) {
                failures++
                if (failures == 3) main.execute { if (active.get()) onFailure() }
            } finally {
                proxy.close()
            }
        }
    }

    override fun close() {
        active.set(false)
        controller.clearImageAnalysisAnalyzer()
        worker.shutdown()
    }
}
