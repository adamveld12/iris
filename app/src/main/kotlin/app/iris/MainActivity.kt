package app.iris

import android.Manifest
import android.content.res.Configuration
import android.hardware.display.DisplayManager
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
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
                        val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
                        Viewfinder()
                        StockPicker(landscape)
                        Controls(landscape)
                    }
                    false -> Text("Camera permission is required to use Iris.")
                    null -> Unit
                }
            }
        }
    }

    @Composable
    private fun BoxScope.StockPicker(landscape: Boolean) {
        val chips: @Composable () -> Unit = {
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
        if (landscape) Column(
            Modifier.align(Alignment.CenterStart).safeDrawingPadding().padding(8.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) { chips() }
        else Row(
            Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(8.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) { chips() }
    }

    @Composable
    private fun BoxScope.Controls(landscape: Boolean) {
        val record: @Composable () -> Unit = {
            Button(onClick = { if (state.recording) stopRecording() else startRecording() }) {
                Text(if (state.recording) "Stop" else "Record")
            }
        }
        val formats: @Composable () -> Unit = {
            FORMATS.forEach { format ->
                FilterChip(
                    selected = format == state.format,
                    enabled = !state.recording,
                    onClick = {
                        send(Event.SelectFormat(format))
                        renderer?.setFormat(format)
                    },
                    label = { Text(format.label) }
                )
            }
        }
        if (landscape) Column(
            Modifier.align(Alignment.CenterEnd).safeDrawingPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) { formats(); record() }
        else Row(
            Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) { record(); formats() }
    }

    private fun startRecording() {
        recorder.start(renderer ?: return, state.format.fps, state.micGranted)
        send(Event.Recording(true))
    }

    private fun stopRecording() {
        send(Event.Recording(false))
        recorder.stop { saved ->
            runOnUiThread { Toast.makeText(this, if (saved) "Saved to Movies/Iris" else "Nothing recorded", Toast.LENGTH_SHORT).show() }
        }
    }

    @Suppress("DEPRECATION")
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayChanged(id: Int) {
            val rotation = windowManager.defaultDisplay.rotation
            camera.setRotation(rotation)
            renderer?.setDisplayRotation(rotation)
        }
        override fun onDisplayAdded(id: Int) = Unit
        override fun onDisplayRemoved(id: Int) = Unit
    }

    override fun onResume() {
        super.onResume()
        (getSystemService(DISPLAY_SERVICE) as DisplayManager).registerDisplayListener(displayListener, null)
    }

    override fun onPause() {
        (getSystemService(DISPLAY_SERVICE) as DisplayManager).unregisterDisplayListener(displayListener)
        if (state.recording) stopRecording()
        super.onPause()
    }

    @Composable
    private fun Viewfinder() = AndroidView(
        modifier = Modifier.aspectRatio(4f / 3f),
        factory = {
            SurfaceView(it).apply {
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(h: SurfaceHolder) {
                        renderer = FilmRenderer().also { r ->
                            r.start(h.surface)
                            r.setLut(loadLut())
                            r.setFormat(state.format)
                            r.setDisplayRotation(windowManager.defaultDisplay.rotation)
                            camera.bind(this@MainActivity, r::onSurfaceRequest)
                        }
                    }
                    override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, ht: Int) = Unit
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
