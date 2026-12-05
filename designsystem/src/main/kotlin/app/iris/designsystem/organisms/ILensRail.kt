package app.iris.designsystem.organisms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.iris.designsystem.atoms.ISlider
import app.iris.designsystem.molecules.IToggle
import app.iris.designsystem.molecules.IZoomRocker
import app.iris.designsystem.preview.PreviewBackdrop
import app.iris.designsystem.theme.Iris
import com.airbnb.android.showkase.annotation.ShowkaseComposable

/**
 * The lens controls: the zoom rocker, an AF/MF toggle and the focus slider, which stays visible but dims while autofocus is on.
 * A column by default (the left rail in landscape); [horizontal] lays them out in a row for the bottom of a portrait screen.
 */
@Composable
fun ILensRail(
    zoom: Float,
    onZoomIn: (Boolean) -> Unit,
    onZoomOut: (Boolean) -> Unit,
    manualFocus: Boolean,
    onManualFocus: (Boolean) -> Unit,
    focus: Float,
    onFocus: (Float) -> Unit,
    modifier: Modifier = Modifier,
    horizontal: Boolean = false,
    manualFocusEnabled: Boolean = true,
) {
    val rocker: @Composable () -> Unit = { IZoomRocker(zoom, onZoomIn, onZoomOut) }
    val mode: @Composable () -> Unit = { IToggle(if (manualFocus) "MF" else "AF", manualFocus, onManualFocus, enabled = manualFocusEnabled) }
    val slider: @Composable () -> Unit = { ISlider(focus, onFocus, enabled = manualFocus && manualFocusEnabled) }
    if (horizontal) Row(modifier, horizontalArrangement = Arrangement.spacedBy(Iris.spacing.lg), verticalAlignment = Alignment.CenterVertically) {
        rocker(); mode(); slider()
    } else Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Iris.spacing.md)) {
        rocker(); mode(); slider()
    }
}

@ShowkaseComposable(name = "ILensRail", group = "Organisms")
@Preview(widthDp = 360)
@Composable
fun ILensRailStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Iris.spacing.xl)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Iris.spacing.xxl)) {
            ILensRail(0f, {}, {}, manualFocus = false, onManualFocus = {}, focus = 0.5f, onFocus = {})
            ILensRail(0.6f, {}, {}, manualFocus = true, onManualFocus = {}, focus = 0.5f, onFocus = {})
            ILensRail(0f, {}, {}, manualFocus = false, onManualFocus = {}, focus = 0.5f, onFocus = {}, manualFocusEnabled = false)
        }
        ILensRail(0.6f, {}, {}, manualFocus = true, onManualFocus = {}, focus = 0.3f, onFocus = {}, horizontal = true)
    }
}
