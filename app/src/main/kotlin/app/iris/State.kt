package app.iris

data class State(val stocks: List<String> = emptyList(), val stock: String = stocks.firstOrNull().orEmpty(), val cameraGranted: Boolean? = null,
    val micGranted: Boolean = false,
    val recording: Boolean = false,
    val format: Format = MM_16,
    val gate: Boolean = false
)

sealed interface Event {
    data class Permissions(val camera: Boolean, val mic: Boolean) : Event
    data class Recording(val on: Boolean) : Event
    data class SelectFormat(val format: Format) : Event
    data class Gate(val on: Boolean) : Event
    data class SelectStock(val stock: String) : Event
}

fun reduce(state: State, event: Event): State = when (event) {
    is Event.Permissions -> state.copy(cameraGranted = event.camera, micGranted = event.mic)
    is Event.Recording -> state.copy(recording = event.on)
    is Event.SelectFormat -> state.copy(format = event.format)
    is Event.Gate -> state.copy(gate = event.on)
    is Event.SelectStock -> state.copy(stock = event.stock)
}
