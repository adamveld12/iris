package app.iris

data class State(val cameraGranted: Boolean? = null)

sealed interface Event {
    data class CameraPermission(val granted: Boolean) : Event
}

fun reduce(state: State, event: Event): State = when (event) {
    is Event.CameraPermission -> state.copy(cameraGranted = event.granted)
}
