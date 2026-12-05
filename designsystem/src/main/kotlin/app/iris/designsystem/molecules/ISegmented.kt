package app.iris.designsystem.molecules

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import app.iris.designsystem.atoms.IText
import app.iris.designsystem.preview.PreviewBackdrop
import app.iris.designsystem.theme.Iris
import com.airbnb.android.showkase.annotation.ShowkaseComposable

/** Two or more options in one outlined pill; the selected one is red. Dimmed and inert while not [enabled]. */
@Composable
fun ISegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = Iris.shapes.pill
    Row(
        modifier.alpha(if (enabled) 1f else Iris.colors.disabledAlpha).height(Iris.sizes.touchTarget).border(Iris.sizes.strokeWidth, Iris.colors.outline, shape).padding(Iris.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Iris.spacing.xs),
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            Box(
                Modifier.fillMaxHeight().clip(shape).background(if (selected) Iris.colors.accent else Color.Transparent, shape)
                    .clickable(enabled = enabled, role = Role.RadioButton) { onSelect(index) }.padding(horizontal = Iris.spacing.lg),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                IText(option, style = Iris.typography.labelLarge, color = if (selected) Iris.colors.content else Iris.colors.contentDim)
            }
        }
    }
}

@ShowkaseComposable(name = "ISegmented", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun ISegmentedStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Iris.spacing.sm)) {
        ISegmented(listOf("Super 8", "16mm"), selectedIndex = 0, onSelect = {})
        ISegmented(listOf("Super 8", "16mm"), selectedIndex = 1, onSelect = {})
        ISegmented(listOf("A", "B", "C"), selectedIndex = 1, onSelect = {})
        ISegmented(listOf("Super 8", "16mm"), selectedIndex = 1, onSelect = {}, enabled = false)
    }
}
