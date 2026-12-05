package app.iris.designsystem.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.iris.designsystem.theme.Iris
import app.iris.designsystem.theme.IrisTheme

/** Previews sit on the app's black background. */
@Composable
internal fun PreviewBackdrop(content: @Composable () -> Unit) = IrisTheme {
    Box(Modifier.background(Iris.colors.bg).padding(Iris.spacing.lg)) { content() }
}
