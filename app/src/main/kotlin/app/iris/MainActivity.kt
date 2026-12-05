package app.iris

import android.Manifest
import android.os.Bundle
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

class MainActivity : ComponentActivity() {
    private var state by mutableStateOf(State())
    private var renderer: FilmRenderer? = null
    private fun send(e: Event) { state = reduce(state, e) }
    private fun loadLut() = parseCube(assets.open("luts/${state.stock}.cube").bufferedReader().readText())

    private val recorder by lazy { ClipRecorder(cacheDir, MediaStoreClipStore(contentResolver)) }
    private val camera: CameraSource by lazy { CameraXSource(this) }
    private val permission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        send(Event.Permissions(it[Manifest.permission.CAMERA] == true, it[Manifest.permission.RECORD_AUDIO] == true))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        state = State(assets.list("luts")!!.filter { it.endsWith(".cube") }.map { it.removeSuffix(".cube") }.sorted())
        permission.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        setContent {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                when (state.cameraGranted) {
                    true -> {
                        Viewfinder()
                        StockPicker()
                        RecordButton()
                    }
                    false -> Text("Camera permission is required to use Iris.")
                    null -> Unit
                }
            }
        }
    }

    @Composable
    private fun BoxScope.StockPicker() = Row(
        Modifier.align(Alignment.BottomCenter).padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        state.stocks.forEach { stock ->
            FilterChip(
                selected = stock == state.stock,
                onClick = {
                    send(Event.SelectStock(stock))
                    renderer?.setLut(loadLut())
                },
                label = { Text(stock) }
            )
        }
    }

    @Composable
    private fun BoxScope.RecordButton() = Button(
        onClick = { if (state.recording) stopRecording() else startRecording() },
        modifier = Modifier.align(Alignment.CenterEnd).padding(16.dp)
    ) { Text(if (state.recording) "Stop" else "Record") }

    private fun startRecording() {
        recorder.start(renderer ?: return, state.micGranted)
        send(Event.Recording(true))
    }

    private fun stopRecording() {
        send(Event.Recording(false))
        recorder.stop { saved ->
            runOnUiThread { Toast.makeText(this, if (saved) "Saved to Movies/Iris" else "Nothing recorded", Toast.LENGTH_SHORT).show() }
        }
    }

    override fun onPause() {
        if (state.recording) stopRecording()
        super.onPause()
    }

    @Composable
    private fun Viewfinder() = AndroidView(
        modifier = Modifier.aspectRatio(4f / 3f),
        factory = {
            SurfaceView(it).apply {
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(h: SurfaceHolder) = Unit
                    override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, ht: Int) {
                        renderer?.release()
                        renderer = FilmRenderer().also { r ->
                            r.start(h.surface, w, ht)
                            r.setLut(loadLut())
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
