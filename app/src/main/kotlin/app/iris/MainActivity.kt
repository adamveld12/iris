package app.iris

import android.Manifest
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import java.nio.ByteBuffer
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import android.graphics.drawable.ColorDrawable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import android.os.SystemClock

class MainActivity : ComponentActivity() {
    private var state by mutableStateOf(State())
    private var renderer: FilmRenderer? = null
    private var surface: Surface? = null
    private fun send(e: Event) { state = reduce(state, e) }
    private val chipColors @Composable get() = FilterChipDefaults.filterChipColors(
        labelColor = Color.White, selectedLabelColor = Color.White, selectedContainerColor = Color(0xFF8A4B14),
        disabledLabelColor = Color.White.copy(alpha = 0.4f)
    )
    private fun applyCamera() {
        applyFrameRate()
        send(Event.ManualFocus(camera.manualFocus))
        renderer?.setLogInput(camera.logEncoded)
        renderer?.setSplit(state.manualFocus)
        if (state.manualFocus) camera.setFocus(state.focus)
        camera.setDaylight(state.filter85)
        camera.setAeLock(state.aeLock)
        camera.setBacklight(state.backlight)
        camera.setLinearZoom(state.zoom)
    }

    /** Runs the camera and the display at the film frame rate; the exposure limits follow the frame duration. */
    private fun applyFrameRate() {
        camera.setFrameRate(state.format.fps)
        send(Event.Sensor(camera.exposureLimits))
        if (state.limits != null) camera.setExposure(state.exposure)
        if (Build.VERSION.SDK_INT >= 30) surface?.setFrameRate(state.format.fps.toFloat(), Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE)
    }

    /** Auto exposure: steps the loop on a new reading and sends the result to the sensor when it changed. */
    private fun onMeter(grid: FloatArray) {
        val before = state.exposure
        send(Event.Meter(centreWeightedLuma(grid)))
        if (state.exposure != before) camera.setExposure(state.exposure)
    }

    private fun loadLut() = parseCube(assets.open("luts/${state.stock}.cube").bufferedReader().readText())

    private fun loadGrain() = assets.open("grain/grain.rgb").use { it.readBytes().let { b -> ByteBuffer.allocateDirect(b.size).put(b).position(0) as ByteBuffer } }

    private val recorder by lazy { ClipRecorder(cacheDir, MediaStoreClipStore(contentResolver)) }
    private val camera: CameraSource by lazy { CameraXSource(this) }
    private val permission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        send(Event.Permissions(it[Manifest.permission.CAMERA] == true, it[Manifest.permission.RECORD_AUDIO] == true))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        state = State(latestStocks(assets.list("luts")!!.filter { it.endsWith(".cube") }.map { it.removeSuffix(".cube") }))
        permission.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        enableEdgeToEdge(SystemBarStyle.dark(Color.Black.toArgb()), SystemBarStyle.dark(Color.Black.toArgb()))
        window.setBackgroundDrawable(ColorDrawable(Color.Black.toArgb()))
        send(Event.Interaction(SystemClock.elapsedRealtime()))
        setContent {
            LaunchedEffect(Unit) {
                while (true) {
                    delay(5_000)
                    send(Event.IdleTick(SystemClock.elapsedRealtime()))
                }
            }
            MaterialTheme(darkColorScheme()) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding().pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent(PointerEventPass.Initial)
                                send(Event.Interaction(SystemClock.elapsedRealtime()))
                            }
                        }
                    },
                    Alignment.Center
                ) {
                    when (state.cameraGranted) {
                        true -> if (state.standby) Text("Tap to resume", color = Color.White) else {
                            val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
                            if (landscape) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                                StockPicker(true)
                                Viewfinder(Modifier.weight(1f))
                                Controls(true)
                            } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                                StockPicker(false)
                                Viewfinder(Modifier.weight(1f))
                                Controls(false)
                            }
                        }
                        false -> Text("Camera permission is required to use Iris.", color = Color.White)
                        null -> Unit
                    }
                }
            }
        }
    }

    @Composable
    private fun StockPicker(landscape: Boolean) {
        val chips: @Composable () -> Unit = {
            state.stocks.forEach { stock ->
                FilterChip(
                    selected = stock == state.stock,
                    onClick = {
                        send(Event.SelectStock(stock))
                        renderer?.setLut(loadLut(), stockInfo(state.stock))
                    },
                    colors = chipColors,
                    label = { Text(stockName(stock), maxLines = 1) }
                )
            }
        }
        if (landscape) Column(
            Modifier.padding(8.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) { chips() }
        else Row(
            Modifier.padding(8.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) { chips() }
    }

    @Composable
    private fun Controls(landscape: Boolean) {
        val record: @Composable () -> Unit = {
            Button(enabled = !state.stopping, onClick = { if (state.recording) stopRecording() else startRecording() }) {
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
                        applyFrameRate()
                    },
                    colors = chipColors,
                    label = { Text(format.label) }
                )
            }
            FilterChip(
                selected = state.gate,
                enabled = !state.recording,
                onClick = {
                    send(Event.Gate(!state.gate))
                    renderer?.setGate(state.gate)
                },
                colors = chipColors,
                label = { Text("Film gate", maxLines = 1) }
            )
        }
        val exposure: @Composable () -> Unit = {
            Needle(needlePosition(state), state.aeLock)
            FilterChip(
                selected = state.aeLock,
                onClick = {
                    send(Event.AeLock(!state.aeLock))
                    camera.setAeLock(state.aeLock)
                },
                colors = chipColors,
                label = { Text("AE-L", maxLines = 1) }
            )
            FilterChip(
                selected = state.backlight,
                onClick = {
                    send(Event.Backlight(!state.backlight))
                    camera.setBacklight(state.backlight)
                },
                colors = chipColors,
                label = { Text("Backlight +1", maxLines = 1) }
            )
            FilterChip(
                selected = state.fade,
                enabled = !state.recording,
                onClick = {
                    send(Event.Fade(!state.fade))
                    renderer?.setFade(state.fade)
                },
                colors = chipColors,
                label = { Text("Fade in/out", maxLines = 1) }
            )
            FilterChip(
                selected = state.filter85,
                onClick = {
                    send(Event.Filter85(!state.filter85))
                    camera.setDaylight(state.filter85)
                },
                colors = chipColors,
                label = { Text("85 filter: ${if (state.filter85) "Daylight" else "Tungsten"}", maxLines = 1) }
            )
        }
        val zoom: @Composable () -> Unit = {
            HoldButton("W") { send(Event.ZoomHold(if (it) -1 else 0)) }
            HoldButton("T") { send(Event.ZoomHold(if (it) 1 else 0)) }
            if (state.manualFocus) {
                Text("Focus", color = Color.White)
                Slider(
                    value = state.focus,
                    onValueChange = {
                        send(Event.Focus(it))
                        camera.setFocus(state.focus)
                    },
                    modifier = Modifier.width(140.dp)
                )
            }
        }
        LaunchedEffect(state.zoomDir) {
            var last = System.nanoTime()
            while (state.zoomDir != 0) {
                delay(33)
                val now = System.nanoTime()
                send(Event.ZoomTick((now - last) / 1e9f))
                last = now
                camera.setLinearZoom(state.zoom)
            }
        }
        if (landscape) Column(
            Modifier.padding(8.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) { formats(); exposure(); zoom(); record() }
        else Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (group in listOf<@Composable () -> Unit>({ record(); formats() }, exposure, zoom)) Row(
                Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) { group() }
        }
    }

    /** Button that reports whether it is being held; used for the power zoom. */
    @Composable
    private fun HoldButton(label: String, onHold: (Boolean) -> Unit) {
        val source = remember { MutableInteractionSource() }
        val held by source.collectIsPressedAsState()
        LaunchedEffect(held) { onHold(held) }
        Button(onClick = {}, interactionSource = source) { Text(label) }
    }

    /** Exposure needle at [position] (0..1) on an f/1.2 to f/22 scale with red zones at both ends; amber while the exposure is locked. */
    @Composable
    private fun Needle(position: Float, locked: Boolean) = Canvas(Modifier.size(96.dp, 24.dp)) {
        val red = size.width * NEEDLE_RED
        drawRect(Color(0x99FF3B30), Offset.Zero, Size(red, size.height))
        drawRect(Color(0x99FF3B30), Offset(size.width - red, 0f), Size(red, size.height))
        for (n in listOf(1.4f, 2f, 2.8f, 4f, 5.6f, 8f, 11f, 16f)) {
            val x = size.width * needleFraction(n)
            drawLine(Color.Gray, Offset(x, size.height * 0.55f), Offset(x, size.height), 2f)
        }
        val x = size.width * position
        drawLine(if (locked) Color(0xFFFFB347) else Color.White, Offset(x, 0f), Offset(x, size.height), 4f)
    }

    private fun startRecording() {
        recorder.start(renderer ?: return, state.format.fps, state.micGranted)
        send(Event.Recording(true))
    }

    /** With Fade on, fades to black for [FADE_NANOS] before the clip actually ends. */
    private fun stopRecording(immediately: Boolean = false) {
        if (state.fade && !immediately) {
            send(Event.Stopping)
            renderer?.fadeOut()
            window.decorView.postDelayed({ if (state.recording) stopRecording(true) }, FADE_NANOS / 1_000_000)
            return
        }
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
        send(Event.Interaction(SystemClock.elapsedRealtime()))
        (getSystemService(DISPLAY_SERVICE) as DisplayManager).registerDisplayListener(displayListener, null)
    }

    override fun onPause() {
        (getSystemService(DISPLAY_SERVICE) as DisplayManager).unregisterDisplayListener(displayListener)
        if (state.recording) stopRecording(true)
        super.onPause()
    }

    @Composable
    private fun Viewfinder(slot: Modifier) = Box(slot, Alignment.Center) { ViewfinderSurface() }

    /** The only area the GL surface occupies: 4:3, fit-centred in the slot between the controls. */
    @Composable
    private fun ViewfinderSurface() = AndroidView(
        modifier = Modifier.aspectRatio(4f / 3f),
        factory = {
            SurfaceView(it).apply {
                holder.setFixedSize(VIDEO_W, VIDEO_H)
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(h: SurfaceHolder) {
                        surface = h.surface
                        renderer = FilmRenderer().also { r ->
                            r.start(h.surface)
                            r.setLut(loadLut(), stockInfo(state.stock))
                            r.setGrain(loadGrain())
                            r.setFormat(state.format)
                            r.setGate(state.gate)
                            r.setFade(state.fade)
                            r.setMeterListener { grid -> runOnUiThread { onMeter(grid) } }
                            r.setDisplayRotation(windowManager.defaultDisplay.rotation)
                            camera.bind(this@MainActivity, r::onSurfaceRequest) { applyCamera() }
                        }
                    }
                    override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, ht: Int) = Unit
                    override fun surfaceDestroyed(h: SurfaceHolder) {
                        surface = null
                        camera.unbind()
                        renderer?.release()
                        renderer = null
                    }
                })
            }
        }
    )
}
