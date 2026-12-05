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
)

data class IrisShapes(
    val pill: RoundedCornerShape = RoundedCornerShape(percent = 50),
    val circle: RoundedCornerShape = CircleShape,
)

data class IrisMotion(
    val shortMillis: Int = 120,
    val mediumMillis: Int = 240,
)
