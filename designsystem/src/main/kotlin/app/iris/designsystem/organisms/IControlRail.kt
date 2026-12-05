package app.iris.designsystem.organisms

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.iris.designsystem.molecules.IMeter
import app.iris.designsystem.molecules.IRecordButton
import app.iris.designsystem.molecules.IToggle
import app.iris.designsystem.preview.PreviewBackdrop
import app.iris.designsystem.theme.Iris
import com.airbnb.android.showkase.annotation.ShowkaseComposable

/** One on/off control of the [IControlRail]. */
data class IControlToggle(val label: String, val checked: Boolean, val enabled: Boolean = true, val onChange: (Boolean) -> Unit)

/**
 * The exposure meter and [toggles]. By default a column (the right rail in landscape) that scrolls, with the record button fixed
 * at the bottom. With [horizontal] it is a scrolling row of the meter and toggles only, and the screen places the record button
 * itself (portrait).
 */
@Composable
fun IControlRail(
    meterOffset: Float,
    meterLocked: Boolean,
    toggles: List<IControlToggle>,
    recording: Boolean,
    elapsedSeconds: Int,
    onRecord: () -> Unit,
    modifier: Modifier = Modifier,
    horizontal: Boolean = false,
    recordEnabled: Boolean = true,
) {
    val meter: @Composable () -> Unit = { IMeter(meterOffset, meterLocked) }
    val items: @Composable () -> Unit = { toggles.forEach { IToggle(it.label, it.checked, it.onChange, enabled = it.enabled) } }
    if (horizontal) Row(
        modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Iris.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) { meter(); items() } else Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Iris.spacing.md)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Iris.spacing.sm),
        ) { meter(); items() }
        IRecordButton(recording, elapsedSeconds, onRecord, enabled = recordEnabled)
    }
}

private val toggles = listOf(
    IControlToggle("AE-L", true) {},
    IControlToggle("Backlight +1", false) {},
    IControlToggle("Fade", false, enabled = false) {},
    IControlToggle("85 Daylight", true) {},
    IControlToggle("Film gate", false) {},
)

@ShowkaseComposable(name = "IControlRail", group = "Organisms")
@Preview(widthDp = 480)
@Composable
fun IControlRailStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Iris.spacing.xl)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Iris.spacing.xxl)) {
            Box(Modifier.height(Iris.sizes.sliderLength * 3)) { IControlRail(0.2f, false, toggles, recording = false, elapsedSeconds = 0, onRecord = {}) }
            Box(Modifier.height(Iris.sizes.sliderLength * 3)) { IControlRail(-0.4f, true, toggles, recording = true, elapsedSeconds = 72, onRecord = {}) }
        }
        IControlRail(0f, false, toggles, recording = false, elapsedSeconds = 0, onRecord = {}, horizontal = true)
    }
}
