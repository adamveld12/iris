package app.iris

import android.hardware.camera2.params.TonemapCurve
import kotlin.math.ln

/** Strength of the log tone curve the camera applies, so 8-bit capture keeps shadow detail; [LOG_DECODE] is its inverse. */
const val LOG_A = 64f

/** Scene-linear 0..1 to log-encoded 0..1. */
fun logEncode(x: Float): Float = ln(1f + LOG_A * x) / ln(1f + LOG_A)

/** GLSL `vec3 logDecode(vec3)`: the inverse of [logEncode]. */
const val LOG_DECODE = "vec3 logDecode(vec3 v) { return (exp(v * log(1.0 + $LOG_A)) - 1.0) / $LOG_A; }\n"

/** GLSL `enc`: scene-linear to display encoding (gamma 2.2), clamped; `uLinear` is 0 when lowTex already holds display values (8-bit fallback). */
const val ENCODE = "uniform float uLinear;\nvec3 enc(vec3 x) { return uLinear > 0.5 ? pow(max(x, 0.0), vec3(1.0 / 2.2)) : x; }\nfloat enc(float x) { return uLinear > 0.5 ? pow(max(x, 0.0), 1.0 / 2.2) : x; }\n"

/** The stock LUT input is log exposure: stops [LOG_EXP_RANGE] wide from [LOG_EXP_BELOW] below grey [LOG_EXP_GREY]; `tools/lutgen` mirrors these. */
const val LOG_EXP_GREY = 0.18f
const val LOG_EXP_BELOW = 8f
const val LOG_EXP_RANGE = 14f

/** GLSL `vec3 logExposure(vec3)`: scene-linear light to the stock LUT input coordinate, clamped to 0..1. */
const val LOG_EXPOSURE = "vec3 logExposure(vec3 c) { return clamp((log2(max(c, vec3(exp2(-16.0))) / $LOG_EXP_GREY) + $LOG_EXP_BELOW) / $LOG_EXP_RANGE, 0.0, 1.0); }\n"

/** The log curve as (in, out) pairs for [points] points, denser in the shadows where it is steepest. */
fun logCurve(points: Int): TonemapCurve {
    val xs = FloatArray(points) { val t = it / (points - 1f); t * t }
    val pairs = FloatArray(points * 2) { if (it % 2 == 0) xs[it / 2] else logEncode(xs[it / 2]) }
    return TonemapCurve(pairs, pairs, pairs)
}
