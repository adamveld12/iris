package app.iris.designsystem.molecules

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.iris.designsystem.preview.PreviewBackdrop
import app.iris.designsystem.theme.Iris
import com.airbnb.android.showkase.annotation.ShowkaseComposable

/**
 * The exposure needle as a row of [dots]; the dot at [offset] (-1 under to 1 over, 0 correct) is lit white, or red when [locked].
 * The middle dot is brighter, as the reference.
 */
@Composable
fun IMeter(offset: Float, locked: Boolean, modifier: Modifier = Modifier, dots: Int = 13) {
    val needle = ((offset.coerceIn(-1f, 1f) + 1f) / 2f * (dots - 1)).let { Math.round(it) }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Iris.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        repeat(dots) { index ->
            val lit = index == needle
            val size = if (lit) Iris.sizes.meterNeedle else Iris.sizes.meterDot
            val color = when {
                lit && locked -> Iris.colors.accent
                lit -> Iris.colors.content
                index == dots / 2 -> Iris.colors.contentDim
                else -> Iris.colors.outline
            }
            Box(Modifier.size(size).background(color, Iris.shapes.circle))
        }
    }
}

@ShowkaseComposable(name = "IMeter", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun IMeterStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Iris.spacing.md)) {
        IMeter(offset = -1f, locked = false)
        IMeter(offset = 0f, locked = false)
        IMeter(offset = 0.5f, locked = false)
        IMeter(offset = 0.5f, locked = true)
    }
}
