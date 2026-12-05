package app.iris.designsystem.atoms

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import app.iris.designsystem.preview.PreviewBackdrop
import app.iris.designsystem.theme.Iris
import com.airbnb.android.showkase.annotation.ShowkaseComposable

/** A tappable pill: red when [selected] (on), an outline with dim text when not. The tap area is at least 48dp tall. */
@Composable
fun IPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: Role = Role.Button,
    trailing: (@Composable () -> Unit)? = null,
) {
    val shape = Iris.shapes.pill
    Box(
        modifier.alpha(if (enabled) 1f else Iris.colors.disabledAlpha).heightIn(min = Iris.sizes.touchTarget)
            .clickable(enabled = enabled, role = role, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.height(Iris.sizes.controlHeight)
                .background(if (selected) Iris.colors.accent else Color.Transparent, shape)
                .border(Iris.sizes.strokeWidth, if (selected) Iris.colors.accent else Iris.colors.outline, shape)
                .padding(horizontal = Iris.spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(Iris.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IText(label, style = Iris.typography.labelLarge, color = if (selected) Iris.colors.content else Iris.colors.contentDim)
            trailing?.invoke()
        }
    }
}

@ShowkaseComposable(name = "IPill", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun IPillStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Iris.spacing.sm)) {
        IPill("Selected", selected = true, onClick = {})
        IPill("Unselected", selected = false, onClick = {})
        IPill("Disabled", selected = false, onClick = {}, enabled = false)
        IPill("Disabled on", selected = true, onClick = {}, enabled = false)
    }
}
