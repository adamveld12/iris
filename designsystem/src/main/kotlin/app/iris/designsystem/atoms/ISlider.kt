package app.iris.designsystem.atoms

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.tooling.preview.Preview
import app.iris.designsystem.preview.PreviewBackdrop
import app.iris.designsystem.theme.Iris
import com.airbnb.android.showkase.annotation.ShowkaseComposable

/** A vertical slider, 0 at the bottom to 1 at the top: a red active track and a white thumb. Touch anywhere on it to set the value. */
@Composable
fun ISlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val onChange by rememberUpdatedState(onValueChange)
    val fraction = value.coerceIn(MIN_WEIGHT, 1f - MIN_WEIGHT)
    val pill = Iris.shapes.pill
    Box(
        modifier.alpha(if (enabled) 1f else Iris.colors.disabledAlpha).width(Iris.sizes.touchTarget).height(Iris.sizes.sliderLength)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                val set = { y: Float -> onChange(1f - (y / size.height).coerceIn(0f, 1f)) }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    set(down.position.y)
                    drag(down.id) { set(it.position.y); it.consume() }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.width(Iris.sizes.sliderTrack).fillMaxHeight().background(Iris.colors.surfaceRaised, pill))
        Box(Modifier.width(Iris.sizes.sliderTrack).fillMaxHeight(fraction).align(Alignment.BottomCenter).background(Iris.colors.accent, pill))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(1f - fraction))
            Box(Modifier.size(Iris.sizes.sliderThumb).background(Iris.colors.content, Iris.shapes.circle))
            Spacer(Modifier.weight(fraction))
        }
    }
}

private const val MIN_WEIGHT = 0.001f

@ShowkaseComposable(name = "ISlider", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun ISliderStates() = PreviewBackdrop {
    Row(horizontalArrangement = Arrangement.spacedBy(Iris.spacing.lg)) {
        ISlider(0f, {})
        ISlider(0.35f, {})
        ISlider(1f, {})
        ISlider(0.6f, {}, enabled = false)
    }
}
