package de.solvex.solvexcompanion.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object WatchTransferState {
    private val _statusMessage = MutableStateFlow("Bereit")
    val statusMessage = _statusMessage.asStateFlow()

    private val _isTransferring = MutableStateFlow(false)
    val isTransferring = _isTransferring.asStateFlow()

    fun update(message: String, active: Boolean? = null) {
        _statusMessage.value = message
        active?.let { _isTransferring.value = it }
    }
}
