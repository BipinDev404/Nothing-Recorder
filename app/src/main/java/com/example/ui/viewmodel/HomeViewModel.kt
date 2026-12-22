package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.FaceCamSettings
import com.example.data.model.RecorderPreset
import com.example.data.model.RecorderSettings
import com.example.data.model.RecordingState
import com.example.data.preferences.SettingsRepository
import com.example.recorder.RecordingStateHolder
import com.example.recorder.ScreenRecorderService
import com.example.util.HapticsUtil
import com.example.widget.RecorderWidgetUpdater
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<RecorderSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = RecorderSettings()
    )

    val recordingState: StateFlow<RecordingState> = RecordingStateHolder.state
    val isOverlayVisible: StateFlow<Boolean> = RecordingStateHolder.isOverlayVisible
    val isFaceCamVisible: StateFlow<Boolean> = RecordingStateHolder.isFaceCamVisible
    val faceCamError: StateFlow<String?> = RecordingStateHolder.faceCamError

    fun toggleInternalAudio(context: Context) {
        viewModelScope.launch {
            settingsRepository.toggleInternalAudio()
            HapticsUtil.tick(context, settings.value.hapticFeedback, settings.value.tickSounds)
            RecorderWidgetUpdater.updateAll(context)
        }
    }

    fun toggleMicAudio(context: Context) {
        viewModelScope.launch {
            settingsRepository.toggleMicAudio()
            HapticsUtil.tick(context, settings.value.hapticFeedback, settings.value.tickSounds)
            RecorderWidgetUpdater.updateAll(context)
        }
    }

    fun toggleShowTouches(context: Context) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(showTouches = !it.showTouches) }
            HapticsUtil.tick(context, settings.value.hapticFeedback, settings.value.tickSounds)
        }
    }

    fun toggleFaceCam(context: Context) {
        viewModelScope.launch {
            if (RecordingStateHolder.isActive) {
                context.startService(
                    ScreenRecorderService.actionIntent(context, ScreenRecorderService.ACTION_TOGGLE_FACE_CAM)
                )
            } else {
                settingsRepository.toggleFaceCam()
            }
            HapticsUtil.tick(context, settings.value.hapticFeedback, settings.value.tickSounds)
            RecorderWidgetUpdater.updateAll(context)
        }
    }

    fun updateFaceCam(context: Context, transform: (FaceCamSettings) -> FaceCamSettings) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(faceCam = transform(it.faceCam)) }
            RecorderWidgetUpdater.updateAll(context)
        }
    }

    fun clearFaceCamError() {
        RecordingStateHolder.setFaceCamError(null)
    }

    fun cycleCountdown(context: Context) {
        viewModelScope.launch {
            settingsRepository.cycleCountdown()
            HapticsUtil.tick(context, settings.value.hapticFeedback, settings.value.tickSounds)
        }
    }

    fun applyPreset(context: Context, preset: RecorderPreset) {
        viewModelScope.launch {
            settingsRepository.applyPreset(preset)
            HapticsUtil.heavyClick(context, settings.value.hapticFeedback, settings.value.tickSounds)
            RecorderWidgetUpdater.updateAll(context)
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            settingsRepository.update { it.copy(onboardingCompleted = true) }
        }
    }

    class Factory(private val settingsRepository: SettingsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HomeViewModel(settingsRepository) as T
    }
}
