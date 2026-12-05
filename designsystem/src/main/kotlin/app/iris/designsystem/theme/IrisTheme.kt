package app.iris.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import app.iris.designsystem.tokens.IrisColors
import app.iris.designsystem.tokens.IrisMotion
import app.iris.designsystem.tokens.IrisShapes
import app.iris.designsystem.tokens.IrisSizes
import app.iris.designsystem.tokens.IrisSpacing
import app.iris.designsystem.tokens.IrisTypography

private val LocalColors = staticCompositionLocalOf { IrisColors() }
private val LocalTypography = staticCompositionLocalOf { IrisTypography() }
private val LocalSpacing = staticCompositionLocalOf { IrisSpacing() }
private val LocalSizes = staticCompositionLocalOf { IrisSizes() }
private val LocalShapes = staticCompositionLocalOf { IrisShapes() }
private val LocalMotion = staticCompositionLocalOf { IrisMotion() }

/** Token access: `Iris.colors.accent`. Defaults apply outside an [IrisTheme]. */
object Iris {
    val colors @Composable @ReadOnlyComposable get() = LocalColors.current
    val typography @Composable @ReadOnlyComposable get() = LocalTypography.current
    val spacing @Composable @ReadOnlyComposable get() = LocalSpacing.current
    val sizes @Composable @ReadOnlyComposable get() = LocalSizes.current
    val shapes @Composable @ReadOnlyComposable get() = LocalShapes.current
    val motion @Composable @ReadOnlyComposable get() = LocalMotion.current
}

@Composable
fun IrisTheme(
    colors: IrisColors = IrisColors(),
    typography: IrisTypography = IrisTypography(),
    spacing: IrisSpacing = IrisSpacing(),
    sizes: IrisSizes = IrisSizes(),
    shapes: IrisShapes = IrisShapes(),
    motion: IrisMotion = IrisMotion(),
    content: @Composable () -> Unit,
) = CompositionLocalProvider(
    LocalColors provides colors, LocalTypography provides typography, LocalSpacing provides spacing,
    LocalSizes provides sizes, LocalShapes provides shapes, LocalMotion provides motion,
    content = content,
)
