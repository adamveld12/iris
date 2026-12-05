package app.iris

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner

interface CameraSource {
    fun bind(owner: LifecycleOwner, onRequest: (SurfaceRequest) -> Unit)
    fun unbind()
    /** Display rotation as a [android.view.Surface] ROTATION_* constant. */
    fun setRotation(rotation: Int)
}

/** Back camera, 4:3 preview delivered as a [SurfaceRequest]. */
class CameraXSource(private val context: Context) : CameraSource {
    private var provider: ProcessCameraProvider? = null
    private var preview: Preview? = null

    override fun bind(owner: LifecycleOwner, onRequest: (SurfaceRequest) -> Unit) {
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
            p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview)
        }, ContextCompat.getMainExecutor(context))
    }

    override fun setRotation(rotation: Int) {
        preview?.targetRotation = rotation
    }

    override fun unbind() {
        provider?.unbindAll()
    }
}
