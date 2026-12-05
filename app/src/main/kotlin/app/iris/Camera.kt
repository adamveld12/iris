package app.iris

import android.content.Context
import androidx.camera.core.CameraSelector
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
}

/** Back camera, 4:3 preview delivered as a [SurfaceRequest]. */
class CameraXSource(private val context: Context) : CameraSource {
    private var provider: ProcessCameraProvider? = null

    override fun bind(owner: LifecycleOwner, onRequest: (SurfaceRequest) -> Unit) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val p = future.get().also { provider = it }
            val preview = Preview.Builder()
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                        .build()
                ).build()
            preview.setSurfaceProvider(ContextCompat.getMainExecutor(context), onRequest)
            p.unbindAll()
            p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview)
        }, ContextCompat.getMainExecutor(context))
    }

    override fun unbind() {
        provider?.unbindAll()
    }
}
