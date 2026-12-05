package app.iris.designsystem.molecules

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.iris.designsystem.atoms.IDotDisplay
import app.iris.designsystem.preview.PreviewBackdrop
import app.iris.designsystem.theme.Iris
import com.airbnb.android.showkase.annotation.ShowkaseComposable

private const val STOP_CORNER_PERCENT = 20

private fun mmss(seconds: Int) = "%02d:%02d".format(seconds / 60, seconds % 60)

/** A red disc in a white ring that morphs to a stop square while [recording], with the elapsed time as mm:ss below. */
@Composable
fun IRecordButton(
    recording: Boolean,
    elapsedSeconds: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val inner by animateDpAsState(if (recording) Iris.sizes.stopSquare else Iris.sizes.recordInner, tween(Iris.motion.mediumMillis))
    val corner by animateIntAsState(if (recording) STOP_CORNER_PERCENT else 50, tween(Iris.motion.mediumMillis))
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Iris.spacing.sm)) {
        Box(
            Modifier.alpha(if (enabled) 1f else Iris.colors.disabledAlpha).size(Iris.sizes.recordButton)
                .border(Iris.sizes.ringWidth, Iris.colors.content, Iris.shapes.circle).clip(Iris.shapes.circle)
                .semantics { contentDescription = if (recording) "Stop recording" else "Record" }
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(inner).background(Iris.colors.accent, RoundedCornerShape(percent = corner)))
        }
        IDotDisplay(mmss(elapsedSeconds), style = Iris.typography.dotMedium, color = if (recording) Iris.colors.content else Iris.colors.contentDim)
    }
}

@ShowkaseComposable(name = "IRecordButton", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun IRecordButtonStates() = PreviewBackdrop {
    Row(horizontalArrangement = Arrangement.spacedBy(Iris.spacing.xxl)) {
        IRecordButton(recording = false, elapsedSeconds = 0, onClick = {})
        IRecordButton(recording = true, elapsedSeconds = 72, onClick = {})
        IRecordButton(recording = false, elapsedSeconds = 0, onClick = {}, enabled = false)
    }
}
