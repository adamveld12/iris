package app.iris

import android.content.Context
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CameraCharacteristics
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner

/** Lens focus distance in diopters for a focus [position] from 0 (nearest the lens can focus) to 1 (infinity). */
fun focusDiopters(position: Float, minDiopters: Float): Float = minDiopters * (1f - position)

interface CameraSource {
    /** Binds the camera; [onBound] runs on the main thread once the controls below can be used. */
    fun bind(owner: LifecycleOwner, onRequest: (SurfaceRequest) -> Unit, onBound: () -> Unit)
    fun unbind()
    /** Display rotation as a [android.view.Surface] ROTATION_* constant. */
    fun setRotation(rotation: Int)
    fun setAeLock(on: Boolean)
    /** +1 EV exposure compensation while on. */
    fun setBacklight(on: Boolean)
    /** Linear zoom, 0 (wide) to 1 (tele). */
    /** Fixed white balance like film: daylight (85 filter in) or tungsten (out); never automatic. */
    fun setDaylight(on: Boolean)
    fun setLinearZoom(zoom: Float)
    /** Whether the lens focus distance can be set; valid once bound. */
    val manualFocus: Boolean
    /** Switches autofocus off and focuses at [position]: 0 near to 1 infinity. */
    fun setFocus(position: Float)
}

/** Back camera, 4:3 preview delivered as a [SurfaceRequest]. */
@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
class CameraXSource(private val context: Context) : CameraSource {
    private var provider: ProcessCameraProvider? = null
    private var preview: Preview? = null
    private var camera: Camera? = null
    private var minDiopters = 0f

    override val manualFocus get() = minDiopters > 0f

    override fun bind(owner: LifecycleOwner, onRequest: (SurfaceRequest) -> Unit, onBound: () -> Unit) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val p = future.get().also { provider = it }
            val preview = Preview.Builder()
                .setDynamicRange(DynamicRange.SDR)
                .setPreviewStabilizationEnabled(false)
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                        .build()
                ).build().also { this.preview = it }
            preview.setSurfaceProvider(ContextCompat.getMainExecutor(context), onRequest)
            p.unbindAll()
            camera = p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview)
            minDiopters = Camera2CameraInfo.from(camera!!.cameraInfo)
                .getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
            onBound()
        }, ContextCompat.getMainExecutor(context))
    }

    override fun setRotation(rotation: Int) {
        preview?.targetRotation = rotation
    }

    private fun <T : Any> option(key: CaptureRequest.Key<T>, value: T) {
        val control = camera?.cameraControl ?: return
        Camera2CameraControl.from(control)
            .addCaptureRequestOptions(CaptureRequestOptions.Builder().setCaptureRequestOption(key, value).build())
    }

    override fun setAeLock(on: Boolean) = option(CaptureRequest.CONTROL_AE_LOCK, on)

    override fun setBacklight(on: Boolean) {
        val c = camera ?: return
        val ev = c.cameraInfo.exposureState
        val index = if (on) Math.round(1f / ev.exposureCompensationStep.toFloat()) else 0
        c.cameraControl.setExposureCompensationIndex(index.coerceIn(ev.exposureCompensationRange.lower, ev.exposureCompensationRange.upper))
    }

    override fun setDaylight(on: Boolean) = option(
        CaptureRequest.CONTROL_AWB_MODE,
        if (on) CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT else CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
    )

    override fun setLinearZoom(zoom: Float) {
        camera?.cameraControl?.setLinearZoom(zoom)
    }

    override fun setFocus(position: Float) {
        option(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
        option(CaptureRequest.LENS_FOCUS_DISTANCE, focusDiopters(position, minDiopters))
    }

    override fun unbind() {
        provider?.unbindAll()
    }
}
