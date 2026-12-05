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
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Surface
import androidx.camera.core.SurfaceRequest

private const val VERTEX = """#version 300 es
uniform mat4 uTex;
uniform mat4 uFrame;
uniform vec2 uWeave;
out vec2 vUv;
out vec2 vP;
const vec2 P[4] = vec2[](vec2(-1,-1), vec2(1,-1), vec2(-1,1), vec2(1,1));
void main() {
    vec2 p = P[gl_VertexID];
    vP = p * 0.5 + 0.5;
    gl_Position = vec4(p, 0, 1);
    vUv = (uTex * uFrame * vec4(vP + uWeave, 0, 1)).xy;
}"""

private const val FRAGMENT = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;
uniform samplerExternalOES uCam;
uniform highp sampler3D uLut;
uniform float uLutSize;
uniform float uTime;
uniform float uGrainSize;
uniform float uGrainStrength;
uniform float uSoft;
uniform float uVig;
uniform float uFlicker;
uniform float uHal;
uniform vec4 uLeak;
uniform float uDust;
uniform float uDustSeed;
in vec2 vUv;
in vec2 vP;
out vec4 o;
float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}
void main() {
    vec2 o1 = vec2(uSoft * 0.002);
    vec3 c = texture(uCam, vUv).rgb * 0.4
        + (texture(uCam, vUv + o1).rgb + texture(uCam, vUv - o1).rgb
        + texture(uCam, vUv + vec2(o1.x, -o1.y)).rgb + texture(uCam, vUv + vec2(-o1.x, o1.y)).rgb) * 0.15;
    vec2 h = vec2(0.012, 0.016);
    vec3 glow = max(texture(uCam, vUv + h).rgb - 0.7, 0.0) + max(texture(uCam, vUv - h).rgb - 0.7, 0.0)
        + max(texture(uCam, vUv + vec2(h.x, -h.y)).rgb - 0.7, 0.0) + max(texture(uCam, vUv + vec2(-h.x, h.y)).rgb - 0.7, 0.0);
    c = texture(uLut, clamp(c, 0.0, 1.0) * ((uLutSize - 1.0) / uLutSize) + 0.5 / uLutSize).rgb;
    c += dot(glow, vec3(0.333)) * 0.4 * uHal * vec3(1.0, 0.3, 0.08);
    vec2 d = vP - 0.5;
    c *= (1.0 - uVig * smoothstep(0.35, 0.8, length(d))) * uFlicker;
    float lg = smoothstep(0.0, 0.8, dot(d, uLeak.xy) + 0.1);
    c += mix(vec3(1.0, 0.45, 0.1), vec3(1.0, 0.12, 0.06), uLeak.w) * lg * lg * uLeak.z;
    vec2 cell = floor(vP * vec2(24.0, 18.0));
    vec2 cp = fract(vP * vec2(24.0, 18.0));
    float dh = hash(cell + uDustSeed);
    vec2 spot = 0.25 + 0.5 * vec2(hash(cell + uDustSeed + 7.0), hash(cell + uDustSeed + 13.0));
    float speck = step(dh, 0.012 * uDust) * (1.0 - smoothstep(0.04, 0.1, length((cp - spot) * vec2(1.0, 1.33))));
    c = mix(c, vec3(step(0.5, hash(cell + uDustSeed + 19.0))), speck * 0.7);
    for (int k = 0; k < 2; k++) {
        float sx = hash(vec2(float(k), uDustSeed));
        float sy = hash(vec2(float(k) + 5.0, uDustSeed));
        float on = step(hash(vec2(float(k) + 9.0, uDustSeed)), 0.25 * uDust) * step(vP.y, sy + 0.5) * step(sy - 0.3, vP.y);
        c += on * 0.35 * (1.0 - smoothstep(0.0005, 0.0015, abs(vP.x - sx)));
    }
    float g = hash(gl_FragCoord.xy / uGrainSize + uTime * 61.0) - 0.5;
    c += g * uGrainStrength * (1.0 - abs(dot(c, vec3(0.333)) - 0.5));
    o = vec4(c, 1.0);
}"""

/** Camera orientation inputs that decide the frame rotation. */
data class FrameOrientation(val cameraTransformApplied: Boolean, val rotationDegrees: Int, val displayRotationDegrees: Int)

/**
 * Clockwise rotation to apply on top of the SurfaceTexture transform. With a camera transform the camera has already written
 * the sensor orientation into the Surface (and so into the SurfaceTexture transform), leaving only the display rotation to
 * undo: counter-rotate by it. Otherwise apply CameraX's sensor-to-target [FrameOrientation.rotationDegrees].
 */
fun frameTurn(o: FrameOrientation): Int =
    if (o.cameraTransformApplied) (360 - o.displayRotationDegrees) % 360 else o.rotationDegrees % 360

/**
 * Fills [out] (column-major mat4) with the map from a 4:3 landscape output frame (uv 0..1) to buffer uv before the
 * SurfaceTexture transform: the buffer is rotated clockwise by [frameTurn], then centre-cropped to 4:3.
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
    private var oesTex = 0
    private var lutTex = 0
    private var lutSize = 0
    private val texMatrix = FloatArray(16)
    private val frameMatrix = FloatArray(16)
    private var bufW = 1
    private var bufH = 1
    private var liveOrientation = FrameOrientation(true, 0, 0)
    private var orientation = liveOrientation
    private var config: EGLConfig? = null
    private var encSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var encStartNanos = -1L
    private var lastSlot = -1L
    private var format = MM_16
    private val seed = java.util.Random().nextInt()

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

        program = buildProgram()
        val t = IntArray(2)
        GLES30.glGenTextures(2, t, 0)
        oesTex = t[0]; lutTex = t[1]
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTex)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        cameraTexture = SurfaceTexture(oesTex).apply { setOnFrameAvailableListener({ draw() }, handler) }
    }

    fun setFormat(format: Format) = handler.post { this.format = format }

    fun setLut(lut: Lut) = handler.post {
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

    fun onSurfaceRequest(request: SurfaceRequest) = handler.post {
        val st = cameraTexture ?: return@post
        bufW = request.resolution.width; bufH = request.resolution.height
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
        }
        frameTransform(bufW, bufH, orientation, frameMatrix)
        if (encSurface != EGL14.EGL_NO_SURFACE) {
            if (encStartNanos < 0) encStartNanos = st.timestamp
            val slot = frameSlot(st.timestamp - encStartNanos, format.fps)
            if (slot > lastSlot) {
                lastSlot = slot
                drawTo(encSurface, st.timestamp)
                EGLExt.eglPresentationTimeANDROID(display, encSurface, slot * 1_000_000_000L / format.fps)
                EGL14.eglSwapBuffers(display, encSurface)
            }
        }
        drawTo(previewSurface, st.timestamp)
        EGL14.eglSwapBuffers(display, previewSurface)
    }

    private fun drawTo(surface: EGLSurface, timestamp: Long) {
        EGL14.eglMakeCurrent(display, surface, surface, context)
        val size = IntArray(2)
        EGL14.eglQuerySurface(display, surface, EGL14.EGL_WIDTH, size, 0)
        EGL14.eglQuerySurface(display, surface, EGL14.EGL_HEIGHT, size, 1)
        GLES30.glViewport(0, 0, size[0], size[1])
        GLES30.glUseProgram(program)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTex)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, lutTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uCam"), 0)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uLut"), 1)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uLutSize"), lutSize.toFloat())
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uTime"), (timestamp / 1e9 % 1000).toFloat())
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uGrainSize"), format.grainSize)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uGrainStrength"), format.grainStrength)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uSoft"), format.softness)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uVig"), format.vignette)
        val fx = frameFx(format, (timestamp * format.fps / 1_000_000_000L).toInt(), seed)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(program, "uWeave"), fx.weaveX, fx.weaveY)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uFlicker"), fx.flicker)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uHal"), format.halation)
        GLES30.glUniform4f(GLES30.glGetUniformLocation(program, "uLeak"), fx.leakDirX, fx.leakDirY, fx.leakIntensity, fx.leakHue)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uDust"), format.dust)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uDustSeed"), fx.dustSeed)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(program, "uTex"), 1, false, texMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(program, "uFrame"), 1, false, frameMatrix, 0)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
    }

    private fun buildProgram(): Int {
        fun shader(type: Int, src: String) = GLES30.glCreateShader(type).also {
            GLES30.glShaderSource(it, src)
            GLES30.glCompileShader(it)
            check(IntArray(1).also { s -> GLES30.glGetShaderiv(it, GLES30.GL_COMPILE_STATUS, s, 0) }[0] != 0) {
                GLES30.glGetShaderInfoLog(it)
            }
        }
        return GLES30.glCreateProgram().also {
            GLES30.glAttachShader(it, shader(GLES30.GL_VERTEX_SHADER, VERTEX))
            GLES30.glAttachShader(it, shader(GLES30.GL_FRAGMENT_SHADER, FRAGMENT))
            GLES30.glLinkProgram(it)
        }
    }
}
