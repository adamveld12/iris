package app.iris

/**
 * Film format look: [fps] is the encoder rate and frame-drop grid; [resDiv] divides the 960x720 film resolution the camera
 * image is rendered at; [shutterSeconds] is the fixed exposure time; the rest feed the shader uniforms.
 */
data class Format(
    val label: String, val fps: Int, val grainSize: Float, val grainStrength: Float, val resDiv: Float, val vignette: Float,
    val weave: Float, val flicker: Float,
    val leak: Float, val dust: Float, val scratch: Float, val fade: Float, val drift: Float, val fringe: Float,
    /** Fixed exposure time, like the shutter of a film camera. */
    val shutterSeconds: Float,
    /** Strength of lens flare ghosts and of the steady edge fog. */
    val flare: Float, val edgeFog: Float,
    /** Output pixels (of the 960x720 film resolution) per millimetre of film, from the frame width. */
    val pxPerMm: Float
)

val SUPER_8 = Format("Super 8", 18, 4f, 0.18f, 3f, 1f, 0.004f, 0.06f, 1f, 1f, 1f, 1f, 1f, 0.8f, 1f / 40f, 1f, 1f, 960f / 5.79f)
val MM_16 = Format("16mm", 24, 2f, 0.10f, 2f, 0.5f, 0.0012f, 0.02f, 0.4f, 0.15f, 0.4f, 0.35f, 0.4f, 0.3f, 1f / 50f, 0.4f, 0.15f, 960f / 10.26f)
val FORMATS = listOf(MM_16, SUPER_8)
