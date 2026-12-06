package app.iris

/** Per-frame random effect values, a pure function of the frame index and session seed. */
data class FrameFx(val weaveX: Float, val weaveY: Float, val flicker: Float,
    val leakDirX: Float, val leakDirY: Float, val leakIntensity: Float, val leakHue: Float, val dustSeed: Float,
    /** Grain texture lookup as (offset x, y in texels, cos, sin of a quarter-turn rotation). */
    val grain: FloatArray,
    /** Three scratch slots as (x, signed opacity, y start, y end); opacity 0 when a slot is off. */
    val scratches: FloatArray,
    /** Exposure drift as (gradient dir x, dir y, gradient strength, overall level). */
    val drift: FloatArray,
    /** Hair in the gate as (x, y, angle, length, signed strength: light +, dark -; curl phase, radius, turns); zeros when absent. */
    val hair: FloatArray,
    /** Steady edge fog as (edge direction x, y, level); the edge is chosen per session. */
    val fog: FloatArray
)

private fun hash(a: Int, b: Int): Float {
    var h = a * 374761393 + b * 668265263
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0xFFFFFF) / 16777216f
}

/** Value noise in 0..1 that drifts smoothly over [t]. */
private fun smoothNoise(t: Float, seed: Int): Float {
    val i = Math.floor(t.toDouble()).toInt()
    val f = t - i
    val s = f * f * (3 - 2 * f)
    return hash(i, seed) * (1 - s) + hash(i + 1, seed) * s
}

private val SCRATCH_FRAMES = intArrayOf(7, 12, 19)

/** Each slot holds one scratch for a whole epoch of [SCRATCH_FRAMES] frames, drifting slowly sideways, then picks again. */
private fun scratches(format: Format, frame: Int, seed: Int): FloatArray = FloatArray(12).also { out ->
    for (k in 0..2) {
        val f = frame + k * 5
        val epoch = f / SCRATCH_FRAMES[k]
        val s = seed + 100 + k * 7
        if (hash(epoch, s) >= 0.5f * format.scratch) continue
        val y0 = hash(epoch, s + 5) * 0.5f
        out[k * 4] = 0.05f + 0.9f * hash(epoch, s + 1) + (hash(epoch, s + 2) - 0.5f) * 0.0008f * (f % SCRATCH_FRAMES[k])
        out[k * 4 + 1] = (if (hash(epoch, s + 3) < 0.8f) 1f else -1f) * (0.12f + 0.25f * hash(epoch, s + 4))
        out[k * 4 + 2] = y0
        out[k * 4 + 3] = y0 + 0.3f + 0.5f * hash(epoch, s + 6)
    }
}

/** Uneven exposure that wanders over seconds: a gradient from a slowly turning direction, plus an overall level. */
private fun drift(format: Format, frame: Int, seed: Int): FloatArray {
    val t = frame.toFloat() / format.fps
    val angle = smoothNoise(t / 4f, seed + 40) * 2f * Math.PI.toFloat()
    return floatArrayOf(
        Math.cos(angle.toDouble()).toFloat(), Math.sin(angle.toDouble()).toFloat(),
        (smoothNoise(t / 3f, seed + 41) - 0.5f) * 0.4f * format.drift, (smoothNoise(t / 5f, seed + 42) - 0.5f) * 0.12f * format.drift
    )
}

private const val HAIR_WINDOW = 30f

/**
 * A hair in the gate: each 30 s window holds one with probability 0.63, lasting 12-27 s (about 40% of the time) within the window
 * near a frame edge. Strength scales with the format's dust.
 */
private fun gateHair(format: Format, seconds: Float, seed: Int, negative: Boolean): FloatArray {
    val epoch = Math.floor((seconds / HAIR_WINDOW).toDouble()).toInt()
    val s = seed + 200
    val duration = 12f + 15f * hash(epoch, s + 1)
    val start = epoch * HAIR_WINDOW + hash(epoch, s) * (HAIR_WINDOW - duration)
    val out = FloatArray(8)
    if (hash(epoch, s + 2) >= 0.63f || seconds < start || seconds > start + duration) return out
    val edge = (hash(epoch, s + 3) * 4).toInt()
    val along = 0.15f + 0.7f * hash(epoch, s + 4)
    val inset = 0.02f + 0.07f * hash(epoch, s + 5)
    out[0] = when (edge) { 0 -> inset; 1 -> 1f - inset; else -> along }
    out[1] = when (edge) { 0, 1 -> along; 2 -> inset; else -> 1f - inset }
    out[2] = (if (edge < 2) Math.PI.toFloat() / 2f else 0f) + (hash(epoch, s + 6) - 0.5f) * 1.2f
    // Negative stocks: a long white hair with one lazy loop (1.25-1.5 turns) and an S-shaped tail; reversal stocks: a shorter dark one.
    out[3] = if (negative) 0.4f + 0.1f * hash(epoch, s + 8) else 0.12f + 0.13f * hash(epoch, s + 8)
    out[4] = (if (negative) 1f else -1f) * 0.9f * (0.75f + 0.25f * format.dust)
    out[5] = hash(epoch, s + 9) * 2f * Math.PI.toFloat()
    out[6] = if (negative) 0.07f + 0.02f * hash(epoch, s + 10) else 0.012f + 0.013f * hash(epoch, s + 10)
    out[7] = 1.25f + 0.25f * hash(epoch, s + 11)
    return out
}

/** One steady orange-red fog along an edge picked per session, slowly breathing between 60% and 100%. */
private fun edgeFog(format: Format, seconds: Float, seed: Int): FloatArray {
    val edge = (hash(0, seed + 300) * 4).toInt()
    return floatArrayOf(
        if (edge < 2) 0f else if (edge == 2) 1f else -1f, if (edge >= 2) 0f else if (edge == 0) 1f else -1f,
        format.edgeFog * (0.6f + 0.4f * smoothNoise(seconds / 6f, seed + 301))
    )
}

private const val FLARE_THRESHOLD = 0.75f

/** The brightest region of the 4x3 luminance grid as (x, y, intensity), all 0..1: the centroid of the cells above the threshold. */
fun flareSpot(grid: FloatArray): FloatArray {
    var weight = 0f; var x = 0f; var y = 0f
    grid.forEachIndexed { i, v ->
        val w = Math.max(v - FLARE_THRESHOLD, 0f).let { it * it }
        weight += w; x += w * (i % 4 + 0.5f) / 4f; y += w * (i / 4 + 0.5f) / 3f
    }
    return if (weight == 0f) FloatArray(3) else floatArrayOf(x / weight, y / weight, ((grid.max() - FLARE_THRESHOLD) / (1f - FLARE_THRESHOLD)).coerceIn(0f, 1f))
}

/** A new grain lookup every frame: random offset into the tiling texture and a random quarter-turn, so the tiling is never visible. */
private fun grainFx(frame: Int, seed: Int): FloatArray {
    val turn = (hash(frame, seed + 33) * 4).toInt() * Math.PI / 2
    return floatArrayOf(hash(frame, seed + 31) * 256f, hash(frame, seed + 32) * 256f, Math.cos(turn).toFloat(), Math.sin(turn).toFloat())
}

fun frameFx(format: Format, frame: Int, seed: Int, negative: Boolean, hair: Boolean): FrameFx {
    // Weave: slow drift plus a little per-frame jitter, in output-frame uv units.
    fun weave(axis: Int) = ((smoothNoise(frame / 6f, seed + axis) - 0.5f) * 1.4f + (hash(frame, seed + axis + 10) - 0.5f) * 0.6f) * format.weave
    // Leaks: ~30% of 3 s windows hold one 0.4-1.2 s flash with a sin^2 envelope, from a random direction.
    val window = 3 * format.fps
    val w = frame / window
    val x = (frame % window - hash(w, seed + 20) * window * 0.5f) / (format.fps * (0.4f + 0.8f * hash(w, seed + 21)))
    val on = hash(w, seed + 22) < 0.3f && x in 0f..1f
    val env = if (on) Math.sin(Math.PI * x).let { (it * it).toFloat() } else 0f
    val angle = hash(w, seed + 23) * 2f * Math.PI.toFloat()
    return FrameFx(
        weave(1), weave(2), 1f + (hash(frame, seed + 3) - 0.5f) * 2f * format.flicker,
        Math.cos(angle.toDouble()).toFloat(), Math.sin(angle.toDouble()).toFloat(),
        env * (0.5f + 0.5f * hash(w, seed + 24)) * format.leak, hash(w, seed + 25), hash(frame, seed + 30) * 64f,
        grainFx(frame, seed),
        scratches(format, frame, seed), drift(format, frame, seed), if (hair) gateHair(format, frame.toFloat() / format.fps, seed, negative) else FloatArray(8),
        edgeFog(format, frame.toFloat() / format.fps, seed)
    )
}

const val FADE_NANOS = 1_000_000_000L

/** Brightness gain 0..1: ramps up over [FADE_NANOS] from clip start and down over it from the stop request. */
fun fadeGain(sinceStartNanos: Long, sinceStopNanos: Long?): Float =
    minOf(sinceStartNanos.toFloat() / FADE_NANOS, 1f - (sinceStopNanos ?: 0L).toFloat() / FADE_NANOS).coerceIn(0f, 1f)
