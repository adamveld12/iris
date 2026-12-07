package app.iris

import android.Manifest
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.iris.ui.IrisScreen
import app.iris.ui.ScreenActions
import kotlinx.coroutines.delay
import java.nio.ByteBuffer
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private var state by mutableStateOf(State())
    private var renderer: FilmRenderer? = null
    private var surface: Surface? = null
    private fun send(e: Event) {
        state = reduce(state, e)
        if (e is Event.ZoomTick) camera.setLinearZoom(state.zoom)
        if (e is Event.Watermark || state.watermark) applyWatermark()
    }
    /** Sends the current watermark lines to the renderer, or null while it is off. */
    private fun applyWatermark() {
        renderer?.setWatermark(if (state.watermark) watermarkLines(state.stock, state.format, state.exposure, LocalDate.now()) else null)
    }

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
        enableEdgeToEdge(SystemBarStyle.dark(Color.BLACK), SystemBarStyle.dark(Color.BLACK))
        window.setBackgroundDrawable(ColorDrawable(Color.BLACK))
        send(Event.Interaction(SystemClock.elapsedRealtime()))
        setContent {
            LaunchedEffect(Unit) {
                while (true) {
                    delay(5_000)
                    send(Event.IdleTick(SystemClock.elapsedRealtime()))
                }
            }
            IrisScreen(state, ::send, actions)
        }
    }

    private val actions = ScreenActions(
        onStock = {
            send(Event.SelectStock(it))
            renderer?.setLut(loadLut(), stockInfo(state.stock))
        },
        onFormat = {
            send(Event.SelectFormat(it))
            renderer?.setFormat(it)
            applyFrameRate()
        },
        onGate = {
            send(Event.Gate(it))
            renderer?.setGate(state.gate)
        },
        onHair = {
            send(Event.Hair(it))
            renderer?.setHair(state.hair)
        },
        onWatermark = {
            send(Event.Watermark(it))
        },
        onAeLock = {
            send(Event.AeLock(it))
            camera.setAeLock(state.aeLock)
        },
        onBacklight = {
            send(Event.Backlight(it))
            camera.setBacklight(state.backlight)
        },
        onFade = {
            send(Event.Fade(it))
            renderer?.setFade(state.fade)
        },
        onFilter85 = {
            send(Event.Filter85(it))
            camera.setDaylight(state.filter85)
        },
        onFocusMode = {
            send(Event.FocusMode(it))
            renderer?.setSplit(state.manualFocus)
            if (state.manualFocus) camera.setFocus(state.focus) else camera.setAutoFocus()
        },
        onFocus = {
            send(Event.Focus(it))
            camera.setFocus(state.focus)
        },
        onRecord = { if (state.recording) stopRecording() else startRecording() },
        onInteraction = { send(Event.Interaction(SystemClock.elapsedRealtime())) },
        createViewfinder = ::createViewfinder,
    )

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

    /** The GL surface the screen places in the 4:3 viewfinder area. */
    private fun createViewfinder(context: Context) =
            SurfaceView(context).apply {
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
                            r.setHair(state.hair)
                            r.setWatermarkRaster(DotWatermarkRaster(this@MainActivity))
                            applyWatermark()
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
