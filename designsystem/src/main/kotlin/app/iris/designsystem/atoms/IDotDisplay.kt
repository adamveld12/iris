package app.iris.designsystem.atoms

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import app.iris.designsystem.preview.PreviewBackdrop
import app.iris.designsystem.theme.Iris
import com.airbnb.android.showkase.annotation.ShowkaseComposable

/** A dot-matrix readout for numbers and status. */
@Composable
fun IDotDisplay(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = Iris.typography.dotMedium,
    color: Color = Iris.colors.content,
) = IText(text, modifier, style, color)

@ShowkaseComposable(name = "IDotDisplay", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun IDotDisplayStates() = PreviewBackdrop {
    Column {
        IDotDisplay("1/48 f/5.6", style = Iris.typography.dotLarge)
        IDotDisplay("ISO 500")
        IDotDisplay("00:12", style = Iris.typography.dotSmall, color = Iris.colors.contentDim)
        IDotDisplay("REC", style = Iris.typography.dotSmall, color = Iris.colors.accent)
    }
}
