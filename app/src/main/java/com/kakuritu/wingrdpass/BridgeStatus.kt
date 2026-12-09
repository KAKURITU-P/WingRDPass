package com.kakuritu.wingrdpass

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class BridgeConnectionState {
    IDLE,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    ERROR,
}

data class BridgeStatusSnapshot(
    val state: BridgeConnectionState = BridgeConnectionState.IDLE,
    val message: String = "Standby",
)

object BridgeStatus {
    private val mutableState = MutableStateFlow(BridgeStatusSnapshot())
    val state: StateFlow<BridgeStatusSnapshot> = mutableState.asStateFlow()

    fun update(state: BridgeConnectionState, message: String) {
        mutableState.value = BridgeStatusSnapshot(state, message)
    }

    fun idle(message: String = "Standby") {
        update(BridgeConnectionState.IDLE, message)
    }

    fun error(message: String) {
        update(BridgeConnectionState.ERROR, message)
    }
}
