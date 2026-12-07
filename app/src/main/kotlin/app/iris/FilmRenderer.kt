package app.iris

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLUtils
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Surface
import java.nio.ByteBuffer
import androidx.camera.core.SurfaceRequest

/** Side of the grain texture in texels. */
const val GRAIN_SIZE = 256

/** Film resolution before [Format.resDiv]; the camera image is rendered at this size divided by it. */
private const val FILM_W = 960f
private const val FILM_H = 720f

/** Film rendition of detail (Montmea 2023, Vision3 500T): adjacency sharpening in log light, Gaussian radius in mm of film and strength. */
private const val ADJ_MM = 0.063f
private const val ADJ_D = 0.18f

/** Height of one watermark line in frame-height units. */
private const val WATERMARK_HEIGHT = 0.03f

/** The camera image is metered on a grid of this many cells, about every [METER_NANOS] of frame time. */
private const val METER_W = 4
private const val METER_H = 3
private const val METER_NANOS = 333_000_000L

/** Camera orientation inputs that decide the frame rotation. */
data class FrameOrientation(val cameraTransformApplied: Boolean, val rotationDegrees: Int, val displayRotationDegrees: Int)

/**
 * Clockwise rotation to apply on top of the SurfaceTexture transform. With a camera transform the camera has already written
 * the sensor orientation into the Surface (and so into the SurfaceTexture transform), leaving only the display rotation to
 * undo: counter-rotate by it. Otherwise apply CameraX's sensor-to-target [FrameOrientation.rotationDegrees].
 */
fun frameTurn(o: FrameOrientation): Int =
    if (o.cameraTransformApplied) (360 - o.displayRotationDegrees) % 360 else o.rotationDegrees % 360

/** True when the SurfaceTexture transform [m] (column-major mat4) contains a quarter turn, so its input space has width and height swapped. */
fun hasQuarterTurn(m: FloatArray): Boolean = Math.abs(m[0]) < Math.abs(m[1])

/**
 * Fills [out] (column-major mat4) with the map from a 4:3 landscape output frame (uv 0..1) to the uv the SurfaceTexture
 * transform takes as input, whose image is [bufW]x[bufH] (the buffer size, swapped when that transform has a quarter turn):
 * the image is rotated clockwise by [frameTurn], then centre-cropped to 4:3.
 * The same matrix feeds the viewfinder and the encoder, so they always show the same frame.
 */
fun frameTransform(bufW: Int, bufH: Int, orientation: FrameOrientation, out: FloatArray) {
    val turn = frameTurn(orientation)
    val quarter = turn / 90 % 2 == 1
    val upW = (if (quarter) bufH else bufW).toFloat()
    val upH = (if (quarter) bufW else bufH).toFloat()
    val crop = (4f / 3f) / (upW / upH)
    val sx = upW * minOf(1f, crop)
    val sy = upH * minOf(1f, 1f / crop)
    val rad = Math.toRadians(turn.toDouble())
    val c = Math.round(Math.cos(rad)).toFloat()
    val s = Math.round(Math.sin(rad)).toFloat()
    // uv = diag(1/bufW, 1/bufH) * R(turn) * diag(sx, sy) * (p - 0.5) + 0.5
    val a = c * sx / bufW; val b = -s * sy / bufW
    val d = s * sx / bufH; val e = c * sy / bufH
    out.fill(0f)
    out[0] = a; out[1] = d; out[4] = b; out[5] = e; out[10] = 1f; out[15] = 1f
    out[12] = 0.5f - (a + b) / 2; out[13] = 0.5f - (d + e) / 2
}

/** Renders the camera feed through the film look. Everything runs on its own GL thread. */
class FilmRenderer {
    private val thread = HandlerThread("film-gl").apply { start() }
    private val handler = Handler(thread.looper)

    private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private var previewSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var cameraTexture: SurfaceTexture? = null
    private var program = 0
    private var lowProgram = 0
    private var meterProgram = 0
    private var meterFbo = 0
    private var meterListener: ((FloatArray) -> Unit)? = null
    private var lastMeterNanos = Long.MIN_VALUE / 2
    private val meterBytes = ByteBuffer.allocateDirect(METER_W * METER_H * 4)
    private var oesTex = 0
    private var lutTex = 0
    private var grainTex = 0
    private var lowTex = 0
    private var lowFbo = 0
    private var filmFbo = 0
    private var halfFloat = false
    private var logInput = false
    private var lowW = 0
    private var lowH = 0
    private var lutSize = 0
    private val texMatrix = FloatArray(16)
    private val frameMatrix = FloatArray(16)
    private var bufW = 1
    private var bufH = 1
    private var logPending = true
    private var liveOrientation = FrameOrientation(true, 0, 0)
    private var orientation = liveOrientation
    private var config: EGLConfig? = null
    private var encSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var encStartNanos = -1L
    private var lastSlot = -1L
    private var format = MM_16
    private var gate = false
    private var hair = true
    private var watermarkRaster: WatermarkRaster? = null
    private var watermarkLines: List<String>? = null
    private var watermarkTex = 0
    /** Mask size in frame-height units, matching the last uploaded mask. */
    private var watermarkSize = floatArrayOf(0f, 0f)
    private var split = false
    private var fadeOn = false
    private var fadeOutRequested = false
    private var fadeOutNanos = -1L
    private var gain = 1f
    private var flare = FloatArray(3)
    private var negative = false
    private var halation = StockInfo(100).halation
    private var halationMm = StockInfo(100).halationMm
    private var grainUm = StockInfo(100).grainUm
    private var grainStops = StockInfo(100).grainStops
    private var mono = false
    private var rim = rimColour(StockInfo(100))
    private val seed = java.util.Random().nextInt()
    /** Gate tilt for the session: about 0.3 degrees either way. */
    private val tilt = (if (seed % 2 == 0) 1f else -1f) * 0.0052f

    fun start(surface: Surface) = handler.post {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        EGL14.eglInitialize(display, null, 0, null, 0)
        val config = arrayOfNulls<EGLConfig>(1)
        EGL14.eglChooseConfig(
            display,
            intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, 0x40, EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, 0x3142, 1, EGL14.EGL_NONE
            ), 0, config, 0, 1, IntArray(1), 0
        )
        this.config = config[0]
        context = EGL14.eglCreateContext(
            display, config[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0
        )
        previewSurface = EGL14.eglCreateWindowSurface(display, config[0], surface, intArrayOf(EGL14.EGL_NONE), 0)
        EGL14.eglMakeCurrent(display, previewSurface, previewSurface, context)

        // Scene-linear lowTex needs half-float rendering; without it the low-res image holds display values (8-bit).
        val extensions = GLES30.glGetString(GLES30.GL_EXTENSIONS).orEmpty()
        halfFloat = "GL_EXT_color_buffer_half_float" in extensions || "GL_EXT_color_buffer_float" in extensions
        program = buildProgram(VERTEX, FRAGMENT)
        lowProgram = buildProgram(VERTEX_LOW, FRAGMENT_LOW)
        meterProgram = buildProgram(VERTEX, FRAGMENT_METER)
        val t = IntArray(6)
        GLES30.glGenTextures(6, t, 0)
        oesTex = t[0]; lutTex = t[1]; lowTex = t[2]; grainTex = t[4]
        val filmTex = t[5]
        val meterTex = t[3]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, meterTex)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, METER_W, METER_H, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        // The shaded film frame while recording: drawn once, then copied to the encoder and the viewfinder.
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, filmTex)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, VIDEO_W, VIDEO_H, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
        GLES30.glGenFramebuffers(3, t, 0)
        lowFbo = t[0]; meterFbo = t[1]; filmFbo = t[2]
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, filmFbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, filmTex, 0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, meterFbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, meterTex, 0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTex)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        cameraTexture = SurfaceTexture(oesTex).apply { setOnFrameAvailableListener({ draw() }, handler) }
    }

    /** Whether the camera frames are log-encoded ([logCurve]) rather than its normal sRGB-ish output. */
    fun setLogInput(on: Boolean) = handler.post { logInput = on }

    fun setFormat(format: Format) = handler.post { this.format = format }

    fun setGate(on: Boolean) = handler.post { gate = on }

    fun setHair(on: Boolean) = handler.post { hair = on }

    fun setWatermarkRaster(raster: WatermarkRaster) = handler.post { watermarkRaster = raster }

    /** Burns [lines] into the frame; null turns the watermark off. The mask is rasterised and uploaded only when the lines change. */
    fun setWatermark(lines: List<String>?) = handler.post {
        if (lines == watermarkLines) return@post
        watermarkLines = lines
        val raster = watermarkRaster
        if (lines == null || raster == null) return@post
        val bitmap = raster.raster(lines)
        if (watermarkTex == 0) watermarkTex = IntArray(1).also { GLES30.glGenTextures(1, it, 0) }[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, watermarkTex)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        val height = WATERMARK_HEIGHT * lines.size
        watermarkSize = floatArrayOf(height * bitmap.width / bitmap.height, height)
        bitmap.recycle()
    }

    /** Shows the split-image focusing aid in the viewfinder (never in the recording). */
    fun setSplit(on: Boolean) = handler.post { split = on }

    fun setFade(on: Boolean) = handler.post { fadeOn = on }

    /** [listener] gets the 4x3 luminance grid (row-major, bottom row first) of the camera image, on the GL thread. */
    fun setMeterListener(listener: (FloatArray) -> Unit) = handler.post { meterListener = listener }

    /** Starts the fade to black; the caller stops encoding once it has finished. */
    fun fadeOut() = handler.post { fadeOutRequested = true }

    /** Loads the stock's LUT and look: its halation, and [StockInfo.negative] stocks show dirt as white. */
    fun setLut(lut: Lut, stock: StockInfo) = handler.post {
        negative = stock.negative
        halation = stock.halation
        halationMm = stock.halationMm
        grainUm = stock.grainUm
        grainStops = stock.grainStops
        mono = stock.mono
        rim = rimColour(stock)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, lutTex)
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1)
        GLES30.glTexImage3D(
            GLES30.GL_TEXTURE_3D, 0, GLES30.GL_RGB8, lut.size, lut.size, lut.size, 0,
            GLES30.GL_RGB, GLES30.GL_UNSIGNED_BYTE, lut.rgb
        )
        for (p in intArrayOf(GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_TEXTURE_MAG_FILTER))
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, p, GLES30.GL_LINEAR)
        for (p in intArrayOf(GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_TEXTURE_WRAP_R))
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, p, GLES30.GL_CLAMP_TO_EDGE)
        lutSize = lut.size
    }

    /** Loads the tileable [GRAIN_SIZE]x[GRAIN_SIZE] RGB grain texture (see tools/graingen). */
    fun setGrain(rgb: ByteBuffer) = handler.post {
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, grainTex)
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGB8, GRAIN_SIZE, GRAIN_SIZE, 0, GLES30.GL_RGB, GLES30.GL_UNSIGNED_BYTE, rgb)
        for (p in intArrayOf(GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_TEXTURE_MAG_FILTER))
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, p, GLES30.GL_LINEAR)
        for (p in intArrayOf(GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_TEXTURE_WRAP_T))
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, p, GLES30.GL_REPEAT)
    }

    fun onSurfaceRequest(request: SurfaceRequest) = handler.post {
        val st = cameraTexture ?: return@post
        bufW = request.resolution.width; bufH = request.resolution.height
        logPending = true
        st.setDefaultBufferSize(bufW, bufH)
        val s = Surface(st)
        request.provideSurface(s, { handler.post(it) }) { s.release() }
        request.setTransformationInfoListener({ handler.post(it) }) {
            liveOrientation = liveOrientation.copy(cameraTransformApplied = it.hasCameraTransform(), rotationDegrees = it.rotationDegrees)
        }
    }

    /** Display rotation as a [android.view.Surface] ROTATION_* constant. */
    fun setDisplayRotation(rotation: Int) = handler.post {
        liveOrientation = liveOrientation.copy(displayRotationDegrees = rotation * 90)
    }

    fun release() = handler.post {
        cameraTexture?.release()
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(display, previewSurface)
        EGL14.eglDestroyContext(display, context)
        EGL14.eglTerminate(display)
        thread.quitSafely()
    }

    fun startEncoding(surface: Surface) = handler.post {
        encSurface = EGL14.eglCreateWindowSurface(display, config, surface, intArrayOf(EGL14.EGL_NONE), 0)
        encStartNanos = -1L
        lastSlot = -1L
        fadeOutRequested = false
        fadeOutNanos = -1L
    }

    /** Stops feeding the encoder; [onDone] runs on the GL thread once no more frames will be submitted. */
    fun stopEncoding(onDone: () -> Unit) = handler.post {
        EGL14.eglMakeCurrent(display, previewSurface, previewSurface, context)
        EGL14.eglDestroySurface(display, encSurface)
        encSurface = EGL14.EGL_NO_SURFACE
        onDone()
    }

    private fun draw() {
        val st = cameraTexture ?: return
        st.updateTexImage()
        if (lutSize == 0) return
        st.getTransformMatrix(texMatrix)
        if (encSurface == EGL14.EGL_NO_SURFACE && orientation != liveOrientation) { // locked while recording
            orientation = liveOrientation
            if (BuildConfig.DEBUG) Log.d("IrisRotation", "$orientation turn=${frameTurn(orientation)}")
            logPending = true
        }
        val quarter = hasQuarterTurn(texMatrix)
        val inW = if (quarter) bufH else bufW
        val inH = if (quarter) bufW else bufH
        frameTransform(inW, inH, orientation, frameMatrix)
        if (logPending) { logPending = false; logFrame(inW, inH, quarter) }
        EGL14.eglMakeCurrent(display, previewSurface, previewSurface, context)
        renderLow()
        if (st.timestamp - lastMeterNanos >= METER_NANOS) { lastMeterNanos = st.timestamp; meter() }
        gain = 1f
        var shaded = false
        if (encSurface != EGL14.EGL_NO_SURFACE) {
            if (encStartNanos < 0) encStartNanos = st.timestamp
            if (fadeOutRequested && fadeOutNanos < 0) fadeOutNanos = st.timestamp
            if (fadeOn) gain = fadeGain(st.timestamp - encStartNanos, if (fadeOutNanos < 0) null else st.timestamp - fadeOutNanos)
            val slot = frameSlot(st.timestamp - encStartNanos, format.fps)
            if (slot > lastSlot) {
                lastSlot = slot
                if (split) drawTo(encSurface, st.timestamp, false) // the focus aid is viewfinder-only, so it needs its own pass
                else { shadeToFilm(st.timestamp); blitTo(encSurface); shaded = true }
                EGLExt.eglPresentationTimeANDROID(display, encSurface, slot * 1_000_000_000L / format.fps)
                EGL14.eglSwapBuffers(display, encSurface)
            }
        }
        if (shaded) blitTo(previewSurface) else drawTo(previewSurface, st.timestamp, true)
        EGL14.eglSwapBuffers(display, previewSurface)
    }

    /** One-off diagnostic of the frame geometry, for `adb logcat -s Iris`. */
    private fun logFrame(inW: Int, inH: Int, quarter: Boolean) {
        val size = IntArray(2)
        EGL14.eglQuerySurface(display, previewSurface, EGL14.EGL_WIDTH, size, 0)
        EGL14.eglQuerySurface(display, previewSurface, EGL14.EGL_HEIGHT, size, 1)
        val sx = Math.hypot((frameMatrix[0] * inW).toDouble(), (frameMatrix[1] * inH).toDouble())
        val sy = Math.hypot((frameMatrix[4] * inW).toDouble(), (frameMatrix[5] * inH).toDouble())
        Log.i("Iris", "frame buffer=${bufW}x$bufH cameraTransform=${orientation.cameraTransformApplied} rotation=${orientation.rotationDegrees} " +
            "display=${orientation.displayRotationDegrees} tex2x2=[${texMatrix[0]} ${texMatrix[4]}; ${texMatrix[1]} ${texMatrix[5]}] quarter=$quarter " +
            "viewfinder=${size[0]}x${size[1]} crop=${sx.toInt()}x${sy.toInt()} of ${inW}x$inH")
    }

    private fun shadeToFilm(timestamp: Long) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, filmFbo)
        shade(VIDEO_W, VIDEO_H, timestamp, false)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    /** Copies the shaded film frame to [surface] (same [VIDEO_W]x[VIDEO_H] size), leaving it current. */
    private fun blitTo(surface: EGLSurface) {
        EGL14.eglMakeCurrent(display, surface, surface, context)
        GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, filmFbo)
        GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, 0)
        GLES30.glBlitFramebuffer(0, 0, VIDEO_W, VIDEO_H, 0, 0, VIDEO_W, VIDEO_H, GLES30.GL_COLOR_BUFFER_BIT, GLES30.GL_NEAREST)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    /** Renders the camera image into the low-res film texture (and its mips) shared by the preview and encoder passes. */
    private fun renderLow() {
        val w = (FILM_W / format.resDiv).toInt()
        val h = (FILM_H / format.resDiv).toInt()
        if (w != lowW || h != lowH) {
            lowW = w; lowH = h
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, lowTex)
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, if (halfFloat) GLES30.GL_RGBA16F else GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, if (halfFloat) GLES30.GL_HALF_FLOAT else GLES30.GL_UNSIGNED_BYTE, null)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, lowFbo)
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, lowTex, 0)
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, lowFbo)
        GLES30.glViewport(0, 0, w, h)
        GLES30.glUseProgram(lowProgram)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(lowProgram, "uCam"), 0)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(lowProgram, "uLowSize"), w.toFloat(), h.toFloat())
        GLES30.glUniform1f(GLES30.glGetUniformLocation(lowProgram, "uLogInput"), if (logInput) 1f else 0f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(lowProgram, "uLinear"), if (halfFloat) 1f else 0f)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(lowProgram, "uTex"), 1, false, texMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(lowProgram, "uFrame"), 1, false, frameMatrix, 0)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, lowTex)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
    }

    /** Reads the mean luminance of each cell of a coarse grid from the low-res image: 12 pixels, so cheap. */
    private fun meter() {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, meterFbo)
        GLES30.glViewport(0, 0, METER_W, METER_H)
        GLES30.glUseProgram(meterProgram)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, lowTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(meterProgram, "uLow"), 0)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(meterProgram, "uLinear"), if (halfFloat) 1f else 0f)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glReadPixels(0, 0, METER_W, METER_H, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, meterBytes)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        val grid = FloatArray(METER_W * METER_H) { (meterBytes.get(it * 4).toInt() and 0xFF) / 255f }
        flare = flareSpot(grid)
        meterListener?.invoke(grid)
    }

    private fun drawTo(surface: EGLSurface, timestamp: Long, preview: Boolean) {
        EGL14.eglMakeCurrent(display, surface, surface, context)
        val size = IntArray(2)
        EGL14.eglQuerySurface(display, surface, EGL14.EGL_WIDTH, size, 0)
        EGL14.eglQuerySurface(display, surface, EGL14.EGL_HEIGHT, size, 1)
        shade(size[0], size[1], timestamp, preview)
    }

    /** Runs the film shader over a [w]x[h] viewport into the framebuffer that is bound. */
    private fun shade(w: Int, h: Int, timestamp: Long, preview: Boolean) {
        GLES30.glViewport(0, 0, w, h)
        GLES30.glUseProgram(program)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, lowTex)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, lutTex)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, grainTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uGrain"), 2)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, watermarkTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uMark"), 3)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(program, "uMarkSize"), watermarkSize[0], watermarkSize[1], if (watermarkLines != null && watermarkTex != 0) 1f else 0f)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uLow"), 0)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uLut"), 1)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uLinear"), if (halfFloat) 1f else 0f)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(program, "uLowSize"), lowW.toFloat(), lowH.toFloat())
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uLutSize"), lutSize.toFloat())
        // Grain texel size in output pixels: the stock's grain size in mm of film times the format's pixels per mm.
        GLES30.glUniform3f(GLES30.glGetUniformLocation(program, "uGrainK"), grainUm / 1000f * format.pxPerMm, grainStops, if (mono) 1f else 0f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uVig"), format.vignette)
        val fx = frameFx(format, (timestamp * format.fps / 1_000_000_000L).toInt(), seed, negative, hair)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(program, "uWeave"), fx.weaveX, fx.weaveY)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uFlicker"), fx.flicker)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uFade"), format.fade)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uGate"), if (gate) 1f else 0f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uGain"), gain)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uSplit"), if (preview && split) 1f else 0f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uFringe"), format.fringe)
        GLES30.glUniform4fv(GLES30.glGetUniformLocation(program, "uGrainFx"), 1, fx.grain, 0)
        GLES30.glUniform4fv(GLES30.glGetUniformLocation(program, "uDrift"), 1, fx.drift, 0)
        GLES30.glUniform4f(GLES30.glGetUniformLocation(program, "uLeak"), fx.leakDirX, fx.leakDirY, fx.leakIntensity, fx.leakHue)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uDust"), format.dust)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uDustSeed"), fx.dustSeed)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uTilt"), tilt)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uNegative"), if (negative) 1f else 0f)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(program, "uHalK"), 1, halation, 0)
        // Blur radii in low-res texels: the stock's radius in mm of film, times the red, green and blue layer factors.
        val texels = halationMm * format.pxPerMm / format.resDiv
        GLES30.glUniform3f(GLES30.glGetUniformLocation(program, "uHalSigma"), 1.4f * texels, texels, 0.7f * texels)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(program, "uAdj"), ADJ_MM * format.pxPerMm / format.resDiv, ADJ_D)
        GLES30.glUniform4f(GLES30.glGetUniformLocation(program, "uFlare"), flare[0], flare[1], flare[2], format.flare)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(program, "uFog"), 1, fx.fog, 0)
        GLES30.glUniform4fv(GLES30.glGetUniformLocation(program, "uHair"), 2, fx.hair, 0)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uHairOn"), if (hair) 1f else 0f)
        GLES30.glUniform4fv(GLES30.glGetUniformLocation(program, "uHole"), 1, format.hole, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(program, "uRim"), 1, rim, 0)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
    }

    private fun buildProgram(vertex: String, fragment: String): Int {
        fun shader(type: Int, src: String) = GLES30.glCreateShader(type).also {
            GLES30.glShaderSource(it, src)
            GLES30.glCompileShader(it)
            check(IntArray(1).also { s -> GLES30.glGetShaderiv(it, GLES30.GL_COMPILE_STATUS, s, 0) }[0] != 0) {
                GLES30.glGetShaderInfoLog(it)
            }
        }
        return GLES30.glCreateProgram().also {
            GLES30.glAttachShader(it, shader(GLES30.GL_VERTEX_SHADER, vertex))
            GLES30.glAttachShader(it, shader(GLES30.GL_FRAGMENT_SHADER, fragment))
            GLES30.glLinkProgram(it)
        }
    }
}
