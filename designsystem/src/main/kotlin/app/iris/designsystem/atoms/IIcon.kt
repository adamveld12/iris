package app.iris.designsystem.atoms

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import app.iris.designsystem.R
import app.iris.designsystem.preview.PreviewBackdrop
import app.iris.designsystem.theme.Iris
import com.airbnb.android.showkase.annotation.ShowkaseComposable

/** A hand-drawn `iris_ic_*` vector, tinted. */
@Composable
fun IIcon(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Iris.colors.content,
    size: Dp = Iris.sizes.icon,
) = Image(painter, contentDescription, modifier.size(size), colorFilter = ColorFilter.tint(tint))

@ShowkaseComposable(name = "IIcon", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun IIconStates() = PreviewBackdrop {
    Row(horizontalArrangement = Arrangement.spacedBy(Iris.spacing.lg)) {
        IIcon(painterResource(R.drawable.iris_ic_chevron_down), null)
        IIcon(painterResource(R.drawable.iris_ic_check), null)
        IIcon(painterResource(R.drawable.iris_ic_check), null, tint = Iris.colors.accent)
        IIcon(painterResource(R.drawable.iris_ic_check), null, tint = Iris.colors.contentDim, size = Iris.sizes.iconSm)
    }
}
