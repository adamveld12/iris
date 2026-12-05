package app.iris

/** Per-frame random effect values, a pure function of the frame index and session seed. */
data class FrameFx(val weaveX: Float, val weaveY: Float, val flicker: Float)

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

fun frameFx(format: Format, frame: Int, seed: Int): FrameFx {
    // Weave: slow drift plus a little per-frame jitter, in output-frame uv units.
    fun weave(axis: Int) = ((smoothNoise(frame / 6f, seed + axis) - 0.5f) * 1.4f + (hash(frame, seed + axis + 10) - 0.5f) * 0.6f) * format.weave
    return FrameFx(weave(1), weave(2), 1f + (hash(frame, seed + 3) - 0.5f) * 2f * format.flicker)
}
