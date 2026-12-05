package app.iris.designsystem.molecules

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.iris.designsystem.atoms.IRoundButton
import app.iris.designsystem.atoms.IText
import app.iris.designsystem.preview.PreviewBackdrop
import app.iris.designsystem.theme.Iris
import com.airbnb.android.showkase.annotation.ShowkaseComposable

private const val ZOOM_DOTS = 5

/** A vertical zoom rocker: T (tele) above and W (wide) below, both act while held, with a column of dots between that fills from W to T with the linear [zoom] (0..1). */
@Composable
fun IZoomRocker(
    zoom: Float,
    onZoomIn: (Boolean) -> Unit,
    onZoomOut: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Iris.spacing.sm)) {
    IRoundButton(onClick = {}, enabled = enabled, onHold = onZoomIn) { IText("T", style = Iris.typography.labelLarge) }
    Column(verticalArrangement = Arrangement.spacedBy(Iris.spacing.xs), horizontalAlignment = Alignment.CenterHorizontally) {
        for (index in ZOOM_DOTS - 1 downTo 0) {
            val lit = zoom * ZOOM_DOTS > index || index == 0
            Box(Modifier.size(Iris.sizes.meterDot).background(if (lit) Iris.colors.content else Iris.colors.outline, Iris.shapes.circle))
        }
    }
    IRoundButton(onClick = {}, enabled = enabled, onHold = onZoomOut) { IText("W", style = Iris.typography.labelLarge) }
}

@ShowkaseComposable(name = "IZoomRocker", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun IZoomRockerStates() = PreviewBackdrop {
    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(Iris.spacing.xxl)) {
        IZoomRocker(zoom = 0f, onZoomIn = {}, onZoomOut = {})
        IZoomRocker(zoom = 0.6f, onZoomIn = {}, onZoomOut = {}, enabled = false)
    }
}
