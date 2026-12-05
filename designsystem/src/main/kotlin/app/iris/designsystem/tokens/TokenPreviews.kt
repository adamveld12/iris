package app.iris.designsystem.tokens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.iris.designsystem.preview.PreviewBackdrop
import app.iris.designsystem.theme.Iris
import com.airbnb.android.showkase.annotation.ShowkaseComposable

@ShowkaseComposable(name = "Colors", group = "Tokens")
@Preview(widthDp = 360)
@Composable
fun ColorSwatches() = PreviewBackdrop {
    val c = Iris.colors
    val swatches = listOf(
        "bg" to c.bg, "surface" to c.surface, "surfaceRaised" to c.surfaceRaised, "accent" to c.accent,
        "content" to c.content, "contentDim" to c.contentDim, "outline" to c.outline,
    )
    Column(verticalArrangement = Arrangement.spacedBy(Iris.spacing.sm)) {
        swatches.forEach { (name, color) ->
            Row(horizontalArrangement = Arrangement.spacedBy(Iris.spacing.md)) {
                Box(Modifier.size(Iris.sizes.touchTarget).background(color, Iris.shapes.pill))
                BasicText(name, style = Iris.typography.body.copy(color = c.content))
            }
        }
    }
}

@ShowkaseComposable(name = "Type", group = "Tokens")
@Preview(widthDp = 360)
@Composable
fun TypeSwatches() = PreviewBackdrop {
    val t = Iris.typography
    Column(verticalArrangement = Arrangement.spacedBy(Iris.spacing.sm)) {
        listOf(
            "dotLarge 0123" to t.dotLarge, "dotMedium 1/48 f/5.6" to t.dotMedium, "dotSmall REC 00:12" to t.dotSmall,
            "labelLarge" to t.labelLarge, "labelMedium" to t.labelMedium, "body" to t.body,
        ).forEach { (name, style) -> BasicText(name, style = style.copy(color = Iris.colors.content)) }
    }
}

@ShowkaseComposable(name = "Layout", group = "Tokens")
@Preview(widthDp = 360)
@Composable
fun LayoutSwatches() = PreviewBackdrop {
    val s = Iris.spacing
    Column(verticalArrangement = Arrangement.spacedBy(Iris.spacing.sm)) {
        listOf("xs" to s.xs, "sm" to s.sm, "md" to s.md, "lg" to s.lg, "xl" to s.xl, "xxl" to s.xxl).forEach { (name, size) ->
            Row(horizontalArrangement = Arrangement.spacedBy(Iris.spacing.md)) {
                Box(Modifier.size(size).background(Iris.colors.accent))
                BasicText(name, style = Iris.typography.body.copy(color = Iris.colors.content))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Iris.spacing.md)) {
            Box(Modifier.size(Iris.sizes.touchTarget, Iris.sizes.controlHeight).background(Iris.colors.surfaceRaised, Iris.shapes.pill))
            Box(Modifier.size(Iris.sizes.touchTarget).background(Iris.colors.surfaceRaised, Iris.shapes.circle))
        }
    }
}
