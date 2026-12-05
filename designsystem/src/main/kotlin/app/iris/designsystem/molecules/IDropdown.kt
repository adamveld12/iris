package app.iris.designsystem.molecules

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import app.iris.designsystem.R
import app.iris.designsystem.atoms.IDotDisplay
import app.iris.designsystem.atoms.IIcon
import app.iris.designsystem.atoms.IPill
import app.iris.designsystem.atoms.IText
import app.iris.designsystem.preview.PreviewBackdrop
import app.iris.designsystem.preview.PreviewedBy
import app.iris.designsystem.theme.Iris
import com.airbnb.android.showkase.annotation.ShowkaseComposable

/** Opens below the anchor, or above when it would run off the window, and stays inside the window horizontally. */
private object BelowAnchor : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = anchorBounds.left.coerceAtMost(windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val below = anchorBounds.bottom
        val y = if (below + popupContentSize.height <= windowSize.height) below else (anchorBounds.top - popupContentSize.height).coerceAtLeast(0)
        return IntOffset(x, y)
    }
}

@Composable
internal fun <T> IDropdownPanel(items: List<T>, selected: T, onSelect: (T) -> Unit, title: (T) -> String, detail: (T) -> String?, modifier: Modifier = Modifier) {
    Column(modifier.widthIn(min = Iris.sizes.menuMinWidth).background(Iris.colors.surfaceRaised, Iris.shapes.panel).padding(vertical = Iris.spacing.sm)) {
        items.forEach { item ->
            val isSelected = item == selected
            val color = if (isSelected) Iris.colors.accent else Iris.colors.content
            Row(
                Modifier.fillMaxWidth().heightIn(min = Iris.sizes.touchTarget).clickable(role = Role.Button) { onSelect(item) }
                    .padding(horizontal = Iris.spacing.lg, vertical = Iris.spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(Iris.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    IText(title(item), style = Iris.typography.labelLarge, color = color)
                    detail(item)?.let { IDotDisplay(it, style = Iris.typography.dotSmall, color = if (isSelected) Iris.colors.accent else Iris.colors.contentDim) }
                }
                if (isSelected) IIcon(painterResource(R.drawable.iris_ic_check), null, tint = Iris.colors.accent)
            }
        }
    }
}

/**
 * A pill showing the [selected] item and a chevron; while [expanded] a dark menu of [items] opens over the content, each with a
 * [title] and an optional dot-matrix [detail] line. Choosing an item calls [onSelect] and then closes the menu.
 */
@PreviewedBy("IDropdownStates")
@Composable
fun <T> IDropdown(
    items: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    title: (T) -> String,
    modifier: Modifier = Modifier,
    detail: (T) -> String? = { null },
    enabled: Boolean = true,
) {
    Box(modifier) {
        IPill(
            title(selected), selected = expanded, onClick = { onExpandedChange(!expanded) }, enabled = enabled,
            trailing = { IIcon(painterResource(R.drawable.iris_ic_chevron_down), null, tint = if (expanded) Iris.colors.content else Iris.colors.contentDim, size = Iris.sizes.iconSm) },
        )
        if (expanded) Popup(BelowAnchor, onDismissRequest = { onExpandedChange(false) }) {
            IDropdownPanel(items, selected, { onSelect(it); onExpandedChange(false) }, title, detail)
        }
    }
}

private val stocks = listOf("Vision3 500T" to "500 · T", "Vision3 50D" to "50 · D", "Tri-X" to "400 · BW")

/** Renders the panel that IDropdown opens: a Popup window does not render cleanly in screenshot tests, so no anchor is expanded here. */
@ShowkaseComposable(name = "IDropdown", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun IDropdownStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Iris.spacing.sm)) {
        IDropdown(stocks, stocks[0], {}, expanded = false, onExpandedChange = {}, title = { it.first })
        IDropdown(stocks, stocks[0], {}, expanded = false, onExpandedChange = {}, title = { it.first }, enabled = false)
        IDropdownPanel(stocks, stocks[1], {}, { it.first }, { it.second })
    }
}
