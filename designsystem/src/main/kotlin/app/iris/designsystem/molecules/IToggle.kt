package app.iris.designsystem.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import app.iris.designsystem.atoms.IPill
import app.iris.designsystem.preview.PreviewBackdrop
import app.iris.designsystem.theme.Iris
import com.airbnb.android.showkase.annotation.ShowkaseComposable

/** A labelled on/off pill: red when [checked]. */
@Composable
fun IToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = IPill(label, checked, { onCheckedChange(!checked) }, modifier, enabled, Role.Switch)

@ShowkaseComposable(name = "IToggle", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun IToggleStates() = PreviewBackdrop {
    Row(horizontalArrangement = Arrangement.spacedBy(Iris.spacing.sm)) {
        IToggle("AE-L", checked = true, onCheckedChange = {})
        IToggle("Fade", checked = false, onCheckedChange = {})
        IToggle("85", checked = false, onCheckedChange = {}, enabled = false)
    }
}
