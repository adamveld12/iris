package app.iris.designsystem.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.iris.designsystem.atoms.IDotDisplay
import app.iris.designsystem.atoms.IRoundButton
import app.iris.designsystem.atoms.IText
import app.iris.designsystem.preview.PreviewBackdrop
import app.iris.designsystem.theme.Iris
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import java.util.Locale

/** A vertical zoom rocker: T (tele) above and W (wide) below, both act while held, with the [zoom] readout between. */
@Composable
fun IZoomRocker(
    zoom: Float,
    onZoomIn: (Boolean) -> Unit,
    onZoomOut: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Iris.spacing.sm)) {
    IRoundButton(onClick = {}, enabled = enabled, onHold = onZoomIn) { IText("T", style = Iris.typography.labelLarge) }
    IDotDisplay(String.format(Locale.US, "%.1f×", zoom), style = Iris.typography.dotSmall)
    IRoundButton(onClick = {}, enabled = enabled, onHold = onZoomOut) { IText("W", style = Iris.typography.labelLarge) }
}

@ShowkaseComposable(name = "IZoomRocker", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun IZoomRockerStates() = PreviewBackdrop {
    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(Iris.spacing.xxl)) {
        IZoomRocker(zoom = 1f, onZoomIn = {}, onZoomOut = {})
        IZoomRocker(zoom = 1.8f, onZoomIn = {}, onZoomOut = {}, enabled = false)
    }
}
