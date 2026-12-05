package app.iris

data class State(val stocks: List<String> = emptyList(), val stock: String = stocks.firstOrNull().orEmpty(), val cameraGranted: Boolean? = null)

sealed interface Event {
    data class CameraPermission(val granted: Boolean) : Event
    data class SelectStock(val stock: String) : Event
}

fun reduce(state: State, event: Event): State = when (event) {
    is Event.CameraPermission -> state.copy(cameraGranted = event.granted)
    is Event.SelectStock -> state.copy(stock = event.stock)
}
