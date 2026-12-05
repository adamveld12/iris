package app.iris.designsystem.tokens

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A 4dp grid. */
data class IrisSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
)

data class IrisSizes(
    /** The smallest tappable area. */
    val touchTarget: Dp = 48.dp,
    val controlHeight: Dp = 40.dp,
    val iconSm: Dp = 16.dp,
    val icon: Dp = 24.dp,
    val iconLg: Dp = 32.dp,
    val strokeWidth: Dp = 1.dp,
    /** Width of the side rail of controls in landscape. */
    val railWidth: Dp = 72.dp,
    /** The vertical slider's length, track width and thumb diameter. */
    val sliderLength: Dp = 160.dp,
    val sliderTrack: Dp = 4.dp,
    val sliderThumb: Dp = 20.dp,
    /** The record button: ring, red disc and the stop square it morphs into. */
    val recordButton: Dp = 72.dp,
    val recordInner: Dp = 56.dp,
    val stopSquare: Dp = 28.dp,
    val ringWidth: Dp = 3.dp,
    /** The exposure meter's dots; the needle dot is larger. */
    val meterDot: Dp = 6.dp,
    val meterNeedle: Dp = 12.dp,
    val menuMinWidth: Dp = 220.dp,
)

data class IrisShapes(
    val pill: RoundedCornerShape = RoundedCornerShape(percent = 50),
    val circle: RoundedCornerShape = CircleShape,
    val panel: RoundedCornerShape = RoundedCornerShape(16.dp),
)

data class IrisMotion(
    val shortMillis: Int = 120,
    val mediumMillis: Int = 240,
)
