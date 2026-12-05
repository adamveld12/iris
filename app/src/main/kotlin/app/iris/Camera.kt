package app.iris

import android.content.Context
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.util.Range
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
    /** Holds the exposure in CameraX auto exposure; with manual exposure Iris's own loop does it. */
    fun setAeLock(on: Boolean)
    /** +1 EV exposure compensation while on, in CameraX auto exposure; with manual exposure Iris's own loop does it. */
    fun setBacklight(on: Boolean)
    /** Fixed white balance like film: daylight (85 filter in) or tungsten (out); never automatic. */
    fun setDaylight(on: Boolean)
    /** Linear zoom, 0 (wide) to 1 (tele). */
    fun setLinearZoom(zoom: Float)
    /** Limits for manual exposure, or null when the sensor cannot be controlled manually (CameraX auto exposure stays on); valid once bound. */
    val exposureLimits: ExposureLimits?
    /** Manual sensor: automatic exposure off, fixed 30 fps, this ISO and exposure time. */
    fun setExposure(exposure: Exposure)
    /** Whether the lens focus distance can be set; valid once bound. */
    val manualFocus: Boolean
    /** Whether the camera delivers log-encoded frames (see [logCurve]) rather than its normal output; valid once bound. */
    val logEncoded: Boolean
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
    override var logEncoded = false
        private set
    override var exposureLimits: ExposureLimits? = null
        private set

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
            val info = Camera2CameraInfo.from(camera!!.cameraInfo)
            minDiopters = info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
            exposureLimits = exposureLimits(
                info.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
                    ?.contains(CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR) == true,
                info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE),
                info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE),
                info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
            )
            val points = (info.getCameraCharacteristic(CameraCharacteristics.TONEMAP_MAX_CURVE_POINTS) ?: 0).coerceAtMost(64)
            logEncoded = points >= 2 && info.supports(CameraCharacteristics.TONEMAP_AVAILABLE_TONE_MAP_MODES, CameraMetadata.TONEMAP_MODE_CONTRAST_CURVE)
            // Scene-linear capture: no ISP sharpening or noise reduction, and a log tone curve when the camera honours one.
            val capture = mutableMapOf<CaptureRequest.Key<*>, Any>()
            if (info.supports(CameraCharacteristics.EDGE_AVAILABLE_EDGE_MODES, CameraMetadata.EDGE_MODE_OFF)) capture[CaptureRequest.EDGE_MODE] = CameraMetadata.EDGE_MODE_OFF
            capture[CaptureRequest.NOISE_REDUCTION_MODE] =
                if (info.supports(CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES, CameraMetadata.NOISE_REDUCTION_MODE_MINIMAL)) CameraMetadata.NOISE_REDUCTION_MODE_MINIMAL
                else CameraMetadata.NOISE_REDUCTION_MODE_OFF
            if (logEncoded) {
                capture[CaptureRequest.TONEMAP_MODE] = CameraMetadata.TONEMAP_MODE_CONTRAST_CURVE
                capture[CaptureRequest.TONEMAP_CURVE] = logCurve(points)
            }
            options(capture)
            onBound()
        }, ContextCompat.getMainExecutor(context))
    }

    private fun Camera2CameraInfo.supports(key: CameraCharacteristics.Key<IntArray>, mode: Int) =
        getCameraCharacteristic(key)?.contains(mode) == true

    override fun setRotation(rotation: Int) {
        preview?.targetRotation = rotation
    }

    /** Applies all [values] in one request update. */
    @Suppress("UNCHECKED_CAST")
    private fun options(values: Map<CaptureRequest.Key<*>, Any>) {
        val control = camera?.cameraControl ?: return
        val builder = CaptureRequestOptions.Builder()
        values.forEach { (key, value) -> builder.setCaptureRequestOption(key as CaptureRequest.Key<Any>, value) }
        Camera2CameraControl.from(control).addCaptureRequestOptions(builder.build())
    }

    private fun <T : Any> option(key: CaptureRequest.Key<T>, value: T) = options(mapOf(key to value))

    override fun setExposure(exposure: Exposure) = options(mapOf(
        CaptureRequest.CONTROL_AE_MODE to CaptureRequest.CONTROL_AE_MODE_OFF,
        CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE to Range(30, 30),
        CaptureRequest.SENSOR_FRAME_DURATION to FRAME_NANOS,
        CaptureRequest.SENSOR_SENSITIVITY to exposure.iso,
        CaptureRequest.SENSOR_EXPOSURE_TIME to exposure.nanos
    ))

    override fun setAeLock(on: Boolean) {
        if (exposureLimits == null) option(CaptureRequest.CONTROL_AE_LOCK, on)
    }

    override fun setBacklight(on: Boolean) {
        if (exposureLimits != null) return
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
