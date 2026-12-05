package app.iris

import android.Manifest
import android.os.Bundle
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

private const val DEFAULT_STOCK = "vision3_50d@1"

class MainActivity : ComponentActivity() {
    private var state by mutableStateOf(State())
    private fun send(e: Event) { state = reduce(state, e) }

    private val camera: CameraSource by lazy { CameraXSource(this) }
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        send(Event.CameraPermission(it))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        permission.launch(Manifest.permission.CAMERA)
        setContent {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                when (state.cameraGranted) {
                    true -> Viewfinder()
                    false -> Text("Camera permission is required to use Iris.")
                    null -> Unit
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Viewfinder() = AndroidView(
        modifier = Modifier.aspectRatio(4f / 3f),
        factory = {
            SurfaceView(it).apply {
                var renderer: FilmRenderer? = null
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(h: SurfaceHolder) = Unit
                    override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, ht: Int) {
                        renderer?.release()
                        renderer = FilmRenderer().also { r ->
                            r.start(h.surface, w, ht)
                            r.setLut(parseCube(assets.open("luts/$DEFAULT_STOCK.cube").bufferedReader().readText()))
                            camera.bind(this@MainActivity, r::onSurfaceRequest)
                        }
                    }
                    override fun surfaceDestroyed(h: SurfaceHolder) {
                        camera.unbind()
                        renderer?.release()
                        renderer = null
                    }
                })
            }
        }
    )
}
