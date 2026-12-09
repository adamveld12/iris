package app.iris.ui

import android.content.Context
import android.content.res.Configuration
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import app.iris.Event
import app.iris.FORMATS
import app.iris.State
import app.iris.designsystem.atoms.IText
import app.iris.designsystem.molecules.IRecordButton
import app.iris.designsystem.organisms.IControlRail
import app.iris.designsystem.organisms.IControlToggle
import app.iris.designsystem.organisms.ILensRail
import app.iris.designsystem.organisms.IStatusBar
import app.iris.designsystem.theme.Iris
import app.iris.designsystem.theme.IrisTheme
import app.iris.needlePosition
import app.iris.stockDetail
import app.iris.stockName
import kotlinx.coroutines.delay

/** What the screen asks of the activity beyond state changes: camera and renderer calls, recording and the viewfinder surface. */
class ScreenActions(
    val onStock: (String) -> Unit,
    val onFormat: (app.iris.Format) -> Unit,
    val onGate: (Boolean) -> Unit,
    val onHair: (Boolean) -> Unit,
    val onWatermark: (Boolean) -> Unit,
    val onAeLock: (Boolean) -> Unit,
    val onBacklight: (Boolean) -> Unit,
    val onFade: (Boolean) -> Unit,
    val onFilter85: (Boolean) -> Unit,
    val onFocusMode: (Boolean) -> Unit,
    val onFocus: (Float) -> Unit,
    val onRecord: () -> Unit,
    val onInteraction: () -> Unit,
    /** Creates the GL surface view the camera image is drawn on. */
    val createViewfinder: (Context) -> View,
)

/** The whole screen. Landscape: lens rail, status bar over the viewfinder, control rail. Portrait: status bar, viewfinder, then controls. */
@Composable
fun IrisScreen(state: State, send: (Event) -> Unit, actions: ScreenActions) = IrisTheme {
    Box(
        Modifier.fillMaxSize().background(Iris.colors.bg).safeDrawingPadding().pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial)
                    actions.onInteraction()
                }
            }
        },
        Alignment.Center,
    ) {
        when (state.cameraGranted) {
            true -> if (state.standby) IText("Tap to resume") else Viewfinding(state, send, actions)
            false -> IText("Camera permission is required to use Iris.")
            null -> Unit
        }
    }
}

@Composable
private fun Viewfinding(state: State, send: (Event) -> Unit, actions: ScreenActions) {
    LaunchedEffect(state.zoomDir) {
        var last = System.nanoTime()
        while (state.zoomDir != 0) {
            delay(33)
            val now = System.nanoTime()
            send(Event.ZoomTick((now - last) / 1e9f))
            last = now
        }
    }
    val view = LocalView.current
    LaunchedEffect(state.recording) {
        view.keepScreenOn = state.recording
        while (state.recording) {
            delay(1_000)
            send(Event.SecondTick)
        }
    }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val lens: @Composable (Boolean, Modifier) -> Unit = { horizontal, modifier ->
        ILensRail(
            zoom = state.zoom,
            onZoomIn = { send(Event.ZoomHold(if (it) 1 else 0)) },
            onZoomOut = { send(Event.ZoomHold(if (it) -1 else 0)) },
            manualFocus = state.manualFocus,
            onManualFocus = actions.onFocusMode,
            focus = state.focus,
            onFocus = actions.onFocus,
            modifier = modifier,
            horizontal = horizontal,
            manualFocusEnabled = state.focusSupported,
        )
    }
    val status: @Composable () -> Unit = {
        IStatusBar(
            stocks = state.stocks,
            stock = state.stock,
            onStock = actions.onStock,
            stockMenuOpen = state.stockMenu,
            onStockMenuOpen = { send(Event.StockMenu(it)) },
            title = ::stockName,
            detail = ::stockDetail,
            formats = FORMATS.map { it.label },
            formatIndex = FORMATS.indexOf(state.format),
            onFormat = { actions.onFormat(FORMATS[it]) },
            fps = state.format.fps,
            formatEnabled = !state.recording,
            modifier = Modifier.padding(Iris.spacing.sm),
        )
    }
    val toggles = listOf(
        IControlToggle("AE-L", state.aeLock, onChange = actions.onAeLock),
        IControlToggle("Backlight +1", state.backlight, onChange = actions.onBacklight),
        IControlToggle("Fade", state.fade, !state.recording, actions.onFade),
        IControlToggle("85 ${if (state.filter85) "Daylight" else "Tungsten"}", state.filter85, onChange = actions.onFilter85),
        IControlToggle("Film gate", state.gate, !state.recording, actions.onGate),
        IControlToggle("Hair", state.hair, onChange = actions.onHair),
        IControlToggle("Date stamp", state.watermark, onChange = actions.onWatermark),
    )
    val meter = needlePosition(state) * 2f - 1f
    val viewfinder: @Composable (Modifier) -> Unit = { slot ->
        Box(slot, Alignment.Center) { AndroidView(factory = actions.createViewfinder, modifier = Modifier.aspectRatio(VIEWFINDER_ASPECT)) }
    }
    if (landscape) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        lens(false, Modifier.padding(Iris.spacing.sm))
        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            status()
            viewfinder(Modifier.weight(1f))
        }
        IControlRail(
            meter, state.aeLock, toggles, state.recording, state.elapsedSeconds, actions.onRecord,
            Modifier.fillMaxHeight().padding(Iris.spacing.sm), recordEnabled = !state.stopping,
        )
    } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        status()
        viewfinder(Modifier.weight(1f))
        IControlRail(
            meter, state.aeLock, toggles, state.recording, state.elapsedSeconds, actions.onRecord,
            Modifier.padding(Iris.spacing.sm), horizontal = true,
        )
        Row(Modifier.fillMaxWidth().padding(Iris.spacing.sm), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            lens(true, Modifier)
            Spacer(Modifier.weight(1f))
            IRecordButton(state.recording, state.elapsedSeconds, actions.onRecord, enabled = !state.stopping)
            Spacer(Modifier.weight(1f))
        }
    }
}

private const val VIEWFINDER_ASPECT = 4f / 3f
