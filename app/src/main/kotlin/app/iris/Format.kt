package app.iris

/** Film format look: [fps] is the encoder rate and frame-drop grid; the rest feed the shader uniforms. */
data class Format(
    val label: String, val fps: Int, val grainSize: Float, val grainStrength: Float, val softness: Float, val vignette: Float,
    val weave: Float, val flicker: Float, val halation: Float,
    val leak: Float, val dust: Float
)

val SUPER_8 = Format("Super 8", 18, 4f, 0.18f, 2f, 1f, 0.004f, 0.06f, 0.5f, 1f, 1f)
val MM_16 = Format("16mm", 24, 2f, 0.10f, 0.5f, 0.5f, 0.0012f, 0.02f, 0.25f, 0.4f, 0.5f)
val FORMATS = listOf(MM_16, SUPER_8)
