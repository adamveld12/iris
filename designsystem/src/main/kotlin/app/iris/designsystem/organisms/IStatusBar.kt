package app.iris.designsystem.organisms

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.iris.designsystem.atoms.IDotDisplay
import app.iris.designsystem.molecules.IDropdown
import app.iris.designsystem.molecules.ISegmented
import app.iris.designsystem.preview.PreviewBackdrop
import app.iris.designsystem.preview.PreviewedBy
import app.iris.designsystem.theme.Iris
import com.airbnb.android.showkase.annotation.ShowkaseComposable

/**
 * The bar above the viewfinder: a dropdown of [stocks] (each with a [title] and a dot-matrix [detail]), the [formats] as a segmented
 * control and the frame rate as a dot-matrix readout. The format control is disabled while [formatEnabled] is false (recording).
 */
@PreviewedBy("IStatusBarStates")
@Composable
fun <T> IStatusBar(
    stocks: List<T>,
    stock: T,
    onStock: (T) -> Unit,
    stockMenuOpen: Boolean,
    onStockMenuOpen: (Boolean) -> Unit,
    title: (T) -> String,
    formats: List<String>,
    formatIndex: Int,
    onFormat: (Int) -> Unit,
    fps: Int,
    modifier: Modifier = Modifier,
    detail: (T) -> String? = { null },
    formatEnabled: Boolean = true,
) = Row(
    modifier.horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(Iris.spacing.md),
    verticalAlignment = Alignment.CenterVertically,
) {
    IDropdown(stocks, stock, onStock, stockMenuOpen, onStockMenuOpen, title, detail = detail)
    ISegmented(formats, formatIndex, onFormat, enabled = formatEnabled)
    IDotDisplay("$fps FPS", style = Iris.typography.dotSmall, color = Iris.colors.contentDim)
}

private val stocks = listOf("Vision3 500T" to "ISO 500", "Vision3 50D" to "ISO 50", "Tri-X" to "ISO 400")

@ShowkaseComposable(name = "IStatusBar", group = "Organisms")
@Preview(widthDp = 480)
@Composable
fun IStatusBarStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Iris.spacing.md)) {
        IStatusBar(stocks, stocks[1], {}, false, {}, { it.first }, listOf("Super 8", "16mm"), 1, {}, fps = 24, detail = { it.second })
        IStatusBar(stocks, stocks[2], {}, false, {}, { it.first }, listOf("Super 8", "16mm"), 0, {}, fps = 18, detail = { it.second }, formatEnabled = false)
    }
}
