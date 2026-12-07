package app.iris

data class State(val stocks: List<String> = emptyList(), val stock: String = stocks.firstOrNull().orEmpty(), val cameraGranted: Boolean? = null,
    val micGranted: Boolean = false,
    val recording: Boolean = false,
    val format: Format = MM_16,
    val gate: Boolean = false,
    val hair: Boolean = true,
    /** Burn the stock, format, exposure and date into the frame, in the bottom-left. */
    val watermark: Boolean = false,
    val aeLock: Boolean = false,
    val backlight: Boolean = false,
    val fade: Boolean = false,
    val stopping: Boolean = false,
    val zoom: Float = 0f,
    val zoomDir: Int = 0,
    /** Whether the lens focus distance can be set; known once the camera is bound. */
    val focusSupported: Boolean = false,
    /** Manual focus is engaged (autofocus off); the focus slider acts only then. */
    val manualFocus: Boolean = false,
    val focus: Float = 1f,
    val filter85: Boolean = true,
    /** Sensor limits for manual exposure; null while unknown or when the device has no manual sensor. */
    val limits: ExposureLimits? = null,
    val exposure: Exposure = Exposure(100, 25_000_000L),
    /** Last metered centre-weighted luminance of the camera image. */
    val luma: Float = 0.4586f,
    /** Clock time (millis) of the last touch or of the last idle check made while recording. */
    val lastInteraction: Long = 0L,
    /** Camera and rendering are stopped after [IDLE_MILLIS] without touch; any touch resumes. */
    val standby: Boolean = false,
    /** The stock dropdown is open. */
    val stockMenu: Boolean = false,
    /** Whole seconds of the current recording. */
    val elapsedSeconds: Int = 0
)

/** Idle time without touch (while not recording) before standby. */
const val IDLE_MILLIS = 120_000L

/** Power zoom speed in linear-zoom units per second. */
const val ZOOM_PER_SECOND = 0.25f

sealed interface Event {
    data class Permissions(val camera: Boolean, val mic: Boolean) : Event
    data class Recording(val on: Boolean) : Event
    data class SelectFormat(val format: Format) : Event
    data class Gate(val on: Boolean) : Event
    data class Hair(val on: Boolean) : Event
    data class Watermark(val on: Boolean) : Event
    data class AeLock(val on: Boolean) : Event
    data class Backlight(val on: Boolean) : Event
    data class Fade(val on: Boolean) : Event
    data object Stopping : Event
    /** Power zoom button held: -1 wide, 1 tele, 0 released. */
    data class ZoomHold(val dir: Int) : Event
    data class ZoomTick(val seconds: Float) : Event
    data class ManualFocus(val supported: Boolean) : Event
    /** AF/MF toggle. */
    data class FocusMode(val manual: Boolean) : Event
    data class StockMenu(val open: Boolean) : Event
    /** One second of recording passed. */
    data object SecondTick : Event
    /** Focus position from 0 (near) to 1 (infinity). */
    data class Focus(val position: Float) : Event
    data class Filter85(val on: Boolean) : Event
    data class SelectStock(val stock: String) : Event
    /** Sensor limits once the camera is bound; null when it cannot be exposed manually. */
    data class Sensor(val limits: ExposureLimits?) : Event
    /** Centre-weighted luminance of the camera image, 0..1. */
    data class Meter(val luma: Float) : Event
    /** Touch anywhere (or the activity resuming) at clock time [nowMillis]. */
    data class Interaction(val nowMillis: Long) : Event
    /** Periodic check at clock time [nowMillis]; recording keeps the screen awake by refreshing the idle timer. */
    data class IdleTick(val nowMillis: Long) : Event
}

fun reduce(state: State, event: Event): State = when (event) {
    is Event.Permissions -> state.copy(cameraGranted = event.camera, micGranted = event.mic)
    is Event.Recording -> state.copy(recording = event.on, stopping = false, elapsedSeconds = 0)
    is Event.SecondTick -> state.copy(elapsedSeconds = state.elapsedSeconds + 1)
    is Event.StockMenu -> state.copy(stockMenu = event.open)
    is Event.FocusMode -> state.copy(manualFocus = event.manual && state.focusSupported)
    is Event.Stopping -> state.copy(stopping = true)
    is Event.Fade -> state.copy(fade = event.on)
    is Event.SelectFormat -> state.copy(format = event.format)
    is Event.Gate -> state.copy(gate = event.on)
    is Event.Hair -> state.copy(hair = event.on)
    is Event.Watermark -> state.copy(watermark = event.on)
    is Event.AeLock -> state.copy(aeLock = event.on)
    is Event.Backlight -> state.copy(backlight = event.on)
    is Event.ZoomHold -> state.copy(zoomDir = event.dir)
    is Event.ZoomTick -> state.copy(zoom = (state.zoom + state.zoomDir * ZOOM_PER_SECOND * event.seconds).coerceIn(0f, 1f))
    is Event.ManualFocus -> state.copy(focusSupported = event.supported, manualFocus = state.manualFocus && event.supported)
    is Event.Focus -> state.copy(focus = event.position)
    is Event.Filter85 -> state.copy(filter85 = event.on)
    is Event.SelectStock -> state.copy(stock = event.stock, stockMenu = false)
    is Event.Sensor -> state.copy(limits = event.limits, exposure = event.limits?.let { Exposure(it.minIso, shutterNanos(state.format).coerceIn(it.minNanos, it.maxNanos)) } ?: state.exposure)
    is Event.Interaction -> state.copy(lastInteraction = event.nowMillis, standby = false)
    is Event.IdleTick -> when {
        state.recording -> state.copy(lastInteraction = event.nowMillis)
        event.nowMillis - state.lastInteraction >= IDLE_MILLIS -> state.copy(standby = true)
        else -> state
    }
    is Event.Meter -> state.copy(luma = event.luma, exposure = state.limits?.let {
        nextExposure(state.exposure, event.luma, compensationEv(state), state.aeLock, it, shutterNanos(state.format))
    } ?: state.exposure)
}

/** Exposure compensation in EV the camera is metering with (backlight is +1 EV). */
fun compensationEv(state: State): Float = if (state.backlight) 1f else 0f
