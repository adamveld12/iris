package app.iris.designsystem.atoms

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.iris.designsystem.R
import app.iris.designsystem.preview.PreviewBackdrop
import app.iris.designsystem.theme.Iris
import com.airbnb.android.showkase.annotation.ShowkaseComposable

/**
 * A 48dp circle: red while [active] or held, an outline otherwise. A tap calls [onClick]; [onHold] gets true when a press
 * starts and false when it ends, for controls that act while held (zoom).
 */
@Composable
fun IRoundButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    onHold: ((Boolean) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val click by rememberUpdatedState(onClick)
    val hold by rememberUpdatedState(onHold)
    val filled = active || pressed
    val shape = Iris.shapes.circle
    Box(
        modifier.alpha(if (enabled) 1f else Iris.colors.disabledAlpha).size(Iris.sizes.touchTarget)
            .background(if (filled) Iris.colors.accent else Color.Transparent, shape)
            .border(Iris.sizes.strokeWidth, if (filled) Iris.colors.accent else Iris.colors.outline, shape)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (!enabled) disabled()
                onClick { click(); true }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        pressed = true
                        hold?.invoke(true)
                        tryAwaitRelease()
                        pressed = false
                        hold?.invoke(false)
                    },
                    onTap = { click() },
                )
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@ShowkaseComposable(name = "IRoundButton", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun IRoundButtonStates() = PreviewBackdrop {
    Row(horizontalArrangement = Arrangement.spacedBy(Iris.spacing.md)) {
        IRoundButton(onClick = {}) { IIcon(painterResource(R.drawable.iris_ic_check), null) }
        IRoundButton(onClick = {}, active = true) { IIcon(painterResource(R.drawable.iris_ic_check), null) }
        IRoundButton(onClick = {}, enabled = false) { IIcon(painterResource(R.drawable.iris_ic_check), null) }
        IRoundButton(onClick = {}, onHold = {}) { IText("T", style = Iris.typography.labelLarge) }
    }
}
