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
import android.opengl.Matrix
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import androidx.camera.core.SurfaceRequest

private const val VERTEX = """#version 300 es
uniform mat4 uTex;
uniform mat4 uRot;
out vec2 vUv;
const vec2 P[4] = vec2[](vec2(-1,-1), vec2(1,-1), vec2(-1,1), vec2(1,1));
void main() {
    vec2 p = P[gl_VertexID];
    vUv = p * 0.5 + 0.5;
    gl_Position = uRot * vec4(p, 0, 1);
    vUv = (uTex * vec4(vUv, 0, 1)).xy;
}"""

private const val FRAGMENT = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;
uniform samplerExternalOES uCam;
uniform highp sampler3D uLut;
uniform float uLutSize;
uniform float uTime;
in vec2 vUv;
out vec4 o;
float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}
void main() {
    vec3 c = texture(uCam, vUv).rgb;
    c = texture(uLut, clamp(c, 0.0, 1.0) * ((uLutSize - 1.0) / uLutSize) + 0.5 / uLutSize).rgb;
    float g = hash(gl_FragCoord.xy * 0.5 + uTime * 61.0) - 0.5;
    c += g * 0.10 * (1.0 - abs(dot(c, vec3(0.333)) - 0.5));
    vec2 d = vUv - 0.5;
    c *= 1.0 - smoothstep(0.35, 0.8, length(d));
    o = vec4(c, 1.0);
}"""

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
    private val rotMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private var config: EGLConfig? = null
    private var encSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var encStartNanos = -1L
    private var lastSlot = -1L
    private var width = 0
    private var height = 0

    fun start(surface: Surface, w: Int, h: Int) = handler.post {
        width = w; height = h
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
        st.setDefaultBufferSize(request.resolution.width, request.resolution.height)
        val s = Surface(st)
        request.provideSurface(s, { handler.post(it) }) { s.release() }
        request.setTransformationInfoListener({ handler.post(it) }) {
            Matrix.setRotateM(rotMatrix, 0, -it.rotationDegrees.toFloat(), 0f, 0f, 1f)
        }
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
        if (encSurface != EGL14.EGL_NO_SURFACE) {
            if (encStartNanos < 0) encStartNanos = st.timestamp
            val slot = frameSlot(st.timestamp - encStartNanos)
            if (slot > lastSlot) {
                lastSlot = slot
                drawTo(encSurface, VIDEO_W, VIDEO_H, st.timestamp)
                EGLExt.eglPresentationTimeANDROID(display, encSurface, slot * FRAME_NANOS)
                EGL14.eglSwapBuffers(display, encSurface)
            }
        }
        drawTo(previewSurface, width, height, st.timestamp)
        EGL14.eglSwapBuffers(display, previewSurface)
    }

    private fun drawTo(surface: EGLSurface, w: Int, h: Int, timestamp: Long) {
        EGL14.eglMakeCurrent(display, surface, surface, context)
        GLES30.glViewport(0, 0, w, h)
        GLES30.glUseProgram(program)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTex)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, lutTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uCam"), 0)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uLut"), 1)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uLutSize"), lutSize.toFloat())
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uTime"), (timestamp / 1e9 % 1000).toFloat())
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(program, "uTex"), 1, false, texMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(program, "uRot"), 1, false, rotMatrix, 0)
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
