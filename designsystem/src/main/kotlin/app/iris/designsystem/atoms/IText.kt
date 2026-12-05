package app.iris.designsystem.atoms

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import app.iris.designsystem.preview.PreviewBackdrop
import app.iris.designsystem.theme.Iris
import com.airbnb.android.showkase.annotation.ShowkaseComposable

/** Text in an Iris style and colour; white by default, as text is information. */
@Composable
fun IText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = Iris.typography.body,
    color: Color = Iris.colors.content,
    maxLines: Int = 1,
) = BasicText(text, modifier, style.copy(color = color), maxLines = maxLines, overflow = TextOverflow.Ellipsis)

@ShowkaseComposable(name = "IText", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun ITextStates() = PreviewBackdrop {
    Column {
        IText("Body")
        IText("Label large", style = Iris.typography.labelLarge)
        IText("Label medium, dim", style = Iris.typography.labelMedium, color = Iris.colors.contentDim)
        IText("Accent", style = Iris.typography.labelLarge, color = Iris.colors.accent)
    }
}
