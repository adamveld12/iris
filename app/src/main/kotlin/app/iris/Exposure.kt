package app.iris

import android.util.Range
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Sensor sensitivity and exposure time requested from the camera. */
data class Exposure(val iso: Int, val nanos: Long)

/** What the sensor allows for manual exposure, and the lens's fixed [aperture] as an f-number. */
data class ExposureLimits(val minIso: Int, val maxIso: Int, val minNanos: Long, val maxNanos: Long, val aperture: Float)

/** The camera runs at the film frame rate, so an exposure can be at most one frame long. */
fun frameNanos(fps: Int): Long = 1_000_000_000L / fps

/** The camera's AE target range for [fps]: the available range containing it with the smallest upper bound, else the one nearest; (fps, fps) when none are listed. */
fun fpsRange(available: Array<Range<Int>>?, fps: Int): Range<Int> =
    available?.filter { fps in it }?.minWithOrNull(compareBy({ it.upper }, { -it.lower }))
        ?: available?.minByOrNull { abs(it.upper - fps) } ?: Range(fps, fps)

/** Gamma-encoded luma of 18% grey (0.18^(1/2.2)), the exposure target; the meter pass display-encodes the linear luma, so this holds for linear capture too. */
private const val GREY_LUMA = 0.4586f
private const val GAMMA = 2.2f

/** Fraction of the exposure error corrected per metering reading, in log space. */
private const val AE_RATE = 0.5f

/** Errors smaller than this (EV) are left alone so the exposure does not pump. */
private const val AE_DEADBAND_EV = 0.1f

/** Limits for manual exposure, or null when the sensor cannot be controlled manually. The longest exposure is one frame at [fps]. [aperture] falls back to f/1.8. */
fun exposureLimits(manualSensor: Boolean, iso: Range<Int>?, nanos: Range<Long>?, apertures: FloatArray?, fps: Int): ExposureLimits? =
    if (!manualSensor || iso == null || nanos == null) null
    else ExposureLimits(iso.lower, iso.upper, nanos.lower, minOf(nanos.upper, frameNanos(fps)), apertures?.firstOrNull() ?: 1.8f)

fun shutterNanos(format: Format): Long = (format.shutterSeconds * 1e9f).toLong()

/** Centre-weighted mean of the 4x3 luminance grid (row-major): the two centre cells count three times. */
fun centreWeightedLuma(grid: FloatArray): Float {
    var sum = 0f
    var weights = 0f
    grid.forEachIndexed { i, v ->
        val w = if (i == 5 || i == 6) 3f else 1f
        sum += v * w; weights += w
    }
    return sum / weights
}

/** How far above (+) the target the picture is, in EV: 18% grey plus [compensation] EV. */
fun exposureErrorEv(luma: Float, compensation: Float): Float =
    GAMMA * log2(max(luma, 1f / 255f) / GREY_LUMA) - compensation

/**
 * Iris's auto exposure, one step. The error moves [AE_RATE] of the way per reading by changing the ISO x time budget.
 * The budget goes to ISO at the film [shutter]; if ISO is already at its minimum and the picture is still too bright,
 * the exposure time shortens instead (down to the device minimum), so the motion blur fades in bright light.
 * Locked exposures are returned unchanged.
 */
fun nextExposure(cur: Exposure, luma: Float, compensation: Float, locked: Boolean, limits: ExposureLimits, shutter: Long): Exposure {
    if (locked) return cur
    val err = exposureErrorEv(luma, compensation)
    val budget = cur.iso.toDouble() * cur.nanos * 2.0.pow(if (abs(err) < AE_DEADBAND_EV) 0.0 else (-AE_RATE * err).toDouble())
    val nanos = shutter.coerceIn(limits.minNanos, limits.maxNanos)
    val iso = (budget / nanos).roundToInt()
    return if (iso >= limits.minIso) Exposure(iso.coerceAtMost(limits.maxIso), nanos)
    else Exposure(limits.minIso, (budget / limits.minIso).toLong().coerceIn(limits.minNanos, nanos))
}

/** The scene's EV at ISO 100 as the camera should meter it: from the applied exposure plus what is left of the exposure error. */
fun meterEv100(exposure: Exposure, limits: ExposureLimits, luma: Float, compensation: Float): Float =
    log2(limits.aperture * limits.aperture / (exposure.nanos / 1e9f)) - log2(exposure.iso / 100f) + exposureErrorEv(luma, compensation)

/** The f-number a film camera with a [shutterSeconds] shutter and [speed] film would set for [ev100]. */
fun fNumber(ev100: Float, shutterSeconds: Float, speed: Int): Float = sqrt(2f.pow(ev100) * shutterSeconds * speed / 100f)

private const val F_MIN = 1.2f
private const val F_MAX = 22f

/** Share of the needle track taken by each red zone beyond the scale ends. */
const val NEEDLE_RED = 0.1f

/** Needle position 0..1 on the track for f-number [n]: f/1.2 to f/22 on a log scale between two red zones. */
fun needleFraction(n: Float): Float = (NEEDLE_RED + (1f - 2f * NEEDLE_RED) * log2(n / F_MIN) / log2(F_MAX / F_MIN)).coerceIn(0f, 1f)

/** Needle position for [state]; rests at the centre without a manual sensor. */
fun needlePosition(state: State): Float = state.limits?.let {
    needleFraction(fNumber(meterEv100(state.exposure, it, state.luma, compensationEv(state)), state.format.shutterSeconds, stockInfo(state.stock).speed))
} ?: 0.5f
