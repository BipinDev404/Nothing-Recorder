package com.example.recorder

import com.example.data.model.RecordingState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single source of truth for the active recording state shared across
 * ScreenRecorderService, UI ViewModels, Quick Settings tiles, Glance widgets,
 * and the floating overlay bubble.
 */
object RecordingStateHolder {
    private val _state = MutableStateFlow<RecordingState>(RecordingState.Idle)
    val state: StateFlow<RecordingState> = _state.asStateFlow()

    private val _isOverlayVisible = MutableStateFlow(false)
    val isOverlayVisible: StateFlow<Boolean> = _isOverlayVisible.asStateFlow()

    private val _isFaceCamVisible = MutableStateFlow(false)
    val isFaceCamVisible: StateFlow<Boolean> = _isFaceCamVisible.asStateFlow()

    private val _faceCamError = MutableStateFlow<String?>(null)
    val faceCamError: StateFlow<String?> = _faceCamError.asStateFlow()

    private val _lastAudioTestResult = MutableStateFlow<String?>(null)
    val lastAudioTestResult: StateFlow<String?> = _lastAudioTestResult.asStateFlow()

    fun update(newState: RecordingState) {
        _state.value = newState
    }

    fun setOverlayVisible(visible: Boolean) {
        _isOverlayVisible.value = visible
    }

    fun setFaceCamVisible(visible: Boolean) {
        _isFaceCamVisible.value = visible
    }

    fun setFaceCamError(message: String?) {
        _faceCamError.value = message
    }

    fun setAudioTestResult(message: String?) {
        _lastAudioTestResult.value = message
    }

    val isActive: Boolean
        get() = _state.value is RecordingState.Recording ||
            _state.value is RecordingState.Paused ||
            _state.value is RecordingState.Countdown
}
