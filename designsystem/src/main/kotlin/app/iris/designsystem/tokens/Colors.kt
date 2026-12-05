package app.iris.designsystem.tokens

import androidx.compose.ui.graphics.Color

/** Black viewfinder chrome with one red accent, which marks a control that is on or active. */
data class IrisColors(
    val bg: Color = Color(0xFF000000),
    val surface: Color = Color(0xFF161616),
    val surfaceRaised: Color = Color(0xFF242424),
    val accent: Color = Color(0xFFE5231B),
    /** Text and info. */
    val content: Color = Color(0xFFFFFFFF),
    val contentDim: Color = Color(0x8CFFFFFF),
    val outline: Color = Color(0x1FFFFFFF),
    /** Opacity of a control that cannot be used. */
    val disabledAlpha: Float = 0.38f,
)
