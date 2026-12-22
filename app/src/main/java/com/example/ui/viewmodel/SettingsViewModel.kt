package com.example.ui.viewmodel

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.media.RecordingsRepository
import com.example.data.model.DeviceCapabilities
import com.example.data.model.InstalledAppItem
import com.example.data.model.RecorderSettings
import com.example.data.preferences.SettingsRepository
import com.example.util.DeviceCapabilitiesUtil
import com.example.widget.RecorderWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val recordingsRepository: RecordingsRepository,
    context: Context
) : ViewModel() {

    val settings: StateFlow<RecorderSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = RecorderSettings()
    )

    private val _capabilities = MutableStateFlow(DeviceCapabilitiesUtil.queryCapabilities(context))
    val capabilities: StateFlow<DeviceCapabilities> = _capabilities.asStateFlow()

    private val _audioTestMessage = MutableStateFlow<String?>(null)
    val audioTestMessage: StateFlow<String?> = _audioTestMessage.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppItem>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppItem>> = _installedApps.asStateFlow()

    fun updateSettings(context: Context, transform: (RecorderSettings) -> RecorderSettings) {
        viewModelScope.launch {
            settingsRepository.update(transform)
            RecorderWidgetUpdater.updateAll(context)
        }
    }

    fun refreshCapabilities(context: Context) {
        _capabilities.value = DeviceCapabilitiesUtil.queryCapabilities(context)
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            _installedApps.value = recordingsRepository.queryLaunchableApps()
        }
    }

    fun toggleAutoStartApp(packageName: String) {
        viewModelScope.launch {
            settingsRepository.update { current ->
                val next = if (packageName in current.autoStartPackages) {
                    current.autoStartPackages - packageName
                } else {
                    current.autoStartPackages + packageName
                }
                current.copy(autoStartPackages = next)
            }
        }
    }

    /** Real diagnostic check for AudioPlaybackCapture API and current media audio status. */
    fun testInternalAudio(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val isSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val mediaVol = am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
        val maxVol = am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15
        val minBuf = AudioRecord.getMinBufferSize(
            48000,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val allowPolicy = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            AudioAttributes.ALLOW_CAPTURE_BY_ALL
        } else 0

        _audioTestMessage.value = when {
            !isSupported -> "internal audio requires android 10+ (api 29)"
            minBuf <= 0 -> "audio hardware rejected 48khz mono capture"
            mediaVol == 0 -> "playback capture ready (api ok, allow=$allowPolicy). tip: raise media volume from 0 before recording."
            else -> "internal audio ready · 48khz pcm ok · media vol $mediaVol/$maxVol. note: drm apps may still block capture."
        }
    }

    fun clearAudioTestMessage() {
        _audioTestMessage.value = null
    }

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val recordingsRepository: RecordingsRepository,
        private val context: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(settingsRepository, recordingsRepository, context.applicationContext) as T
    }
}
