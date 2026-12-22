package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AudioSourceOption
import com.example.data.model.AutoStopOption
import com.example.data.model.BitratePreset
import com.example.data.model.CountdownOption
import com.example.data.model.FaceCamBorder
import com.example.data.model.FaceCamFilter
import com.example.data.model.FaceCamLens
import com.example.data.model.FaceCamQuality
import com.example.data.model.FaceCamSettings
import com.example.data.model.FaceCamShape
import com.example.data.model.FpsOption
import com.example.data.model.OrientationOption
import com.example.data.model.RecorderPreset
import com.example.data.model.RecorderSettings
import com.example.data.model.ResolutionOption
import com.example.data.model.ThemeMode
import com.example.data.model.VideoCodecOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nothing_recorder_prefs")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val RESOLUTION = stringPreferencesKey("resolution")
        val FPS = intPreferencesKey("fps")
        val BITRATE_PRESET = stringPreferencesKey("bitrate_preset")
        val CUSTOM_BITRATE_MBPS = intPreferencesKey("custom_bitrate_mbps")
        val CODEC = stringPreferencesKey("codec")
        val ORIENTATION = stringPreferencesKey("orientation")
        val AUDIO_SOURCE = stringPreferencesKey("audio_source")
        val INTERNAL_VOLUME = floatPreferencesKey("internal_volume")
        val MIC_VOLUME = floatPreferencesKey("mic_volume")
        val COUNTDOWN = intPreferencesKey("countdown")
        val SHOW_TOUCHES = booleanPreferencesKey("show_touches")
        val HIDE_APP = booleanPreferencesKey("hide_app")
        val FLOATING_BUBBLE = booleanPreferencesKey("floating_bubble")
        val AUTO_STOP = intPreferencesKey("auto_stop")
        val STOP_ON_SCREEN_OFF = booleanPreferencesKey("stop_on_screen_off")
        val SHAKE_TO_STOP = booleanPreferencesKey("shake_to_stop")
        val VOLUME_KEY_SHORTCUT = booleanPreferencesKey("volume_key_shortcut")
        val HAPTICS = booleanPreferencesKey("haptics")
        val TICK_SOUNDS = booleanPreferencesKey("tick_sounds")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SAVE_FOLDER = stringPreferencesKey("save_folder")
        val AUTO_START_PACKAGES = stringSetPreferencesKey("auto_start_packages")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val LAST_REC_TITLE = stringPreferencesKey("last_rec_title")
        val LAST_REC_DURATION = longPreferencesKey("last_rec_duration")
        val LAST_REC_URI = stringPreferencesKey("last_rec_uri")
        val FC_ENABLED = booleanPreferencesKey("fc_enabled")
        val FC_SHAPE = stringPreferencesKey("fc_shape")
        val FC_BORDER = stringPreferencesKey("fc_border")
        val FC_BORDER_THICKNESS = floatPreferencesKey("fc_border_thickness")
        val FC_SIZE = floatPreferencesKey("fc_size")
        val FC_OPACITY = floatPreferencesKey("fc_opacity")
        val FC_LENS = stringPreferencesKey("fc_lens")
        val FC_MIRROR = booleanPreferencesKey("fc_mirror")
        val FC_FLIP_H = booleanPreferencesKey("fc_flip_h")
        val FC_ROTATION = intPreferencesKey("fc_rotation")
        val FC_BRIGHTNESS = floatPreferencesKey("fc_brightness")
        val FC_FILTER = stringPreferencesKey("fc_filter")
        val FC_QUALITY = stringPreferencesKey("fc_quality")
        val FC_EDGE_SNAP = booleanPreferencesKey("fc_edge_snap")
        val FC_MAGNET_CORNER = booleanPreferencesKey("fc_magnet_corner")
        val FC_SEPARATE_TRACK = booleanPreferencesKey("fc_separate_track")
        val FC_PORTRAIT_X = floatPreferencesKey("fc_portrait_x")
        val FC_PORTRAIT_Y = floatPreferencesKey("fc_portrait_y")
        val FC_LANDSCAPE_X = floatPreferencesKey("fc_landscape_x")
        val FC_LANDSCAPE_Y = floatPreferencesKey("fc_landscape_y")
    }

    private fun readFromPrefs(prefs: Preferences): RecorderSettings = RecorderSettings(
        resolution = prefs[Keys.RESOLUTION]?.let { name -> ResolutionOption.entries.firstOrNull { it.name == name } } ?: ResolutionOption.P1080,
        fps = prefs[Keys.FPS]?.let { v -> FpsOption.entries.firstOrNull { it.value == v } } ?: FpsOption.FPS_60,
        bitratePreset = prefs[Keys.BITRATE_PRESET]?.let { name -> BitratePreset.entries.firstOrNull { it.name == name } } ?: BitratePreset.HIGH,
        customBitrateMbps = (prefs[Keys.CUSTOM_BITRATE_MBPS] ?: 20).coerceIn(2, 40),
        codec = prefs[Keys.CODEC]?.let { name -> VideoCodecOption.entries.firstOrNull { it.name == name } } ?: VideoCodecOption.H264,
        orientation = prefs[Keys.ORIENTATION]?.let { name -> OrientationOption.entries.firstOrNull { it.name == name } } ?: OrientationOption.AUTO,
        audioSource = prefs[Keys.AUDIO_SOURCE]?.let { name -> AudioSourceOption.entries.firstOrNull { it.name == name } } ?: AudioSourceOption.INTERNAL,
        internalVolume = (prefs[Keys.INTERNAL_VOLUME] ?: 1.0f).coerceIn(0f, 1.5f),
        micVolume = (prefs[Keys.MIC_VOLUME] ?: 1.0f).coerceIn(0f, 1.5f),
        countdown = prefs[Keys.COUNTDOWN]?.let { sec -> CountdownOption.entries.firstOrNull { it.seconds == sec } } ?: CountdownOption.SEC_3,
        showTouches = prefs[Keys.SHOW_TOUCHES] ?: false,
        hideAppFromRecording = prefs[Keys.HIDE_APP] ?: false,
        floatingBubbleEnabled = prefs[Keys.FLOATING_BUBBLE] ?: false,
        autoStop = prefs[Keys.AUTO_STOP]?.let { min -> AutoStopOption.entries.firstOrNull { it.minutes == min } } ?: AutoStopOption.OFF,
        stopOnScreenOff = prefs[Keys.STOP_ON_SCREEN_OFF] ?: false,
        shakeToStop = prefs[Keys.SHAKE_TO_STOP] ?: false,
        volumeKeyShortcut = prefs[Keys.VOLUME_KEY_SHORTCUT] ?: false,
        hapticFeedback = prefs[Keys.HAPTICS] ?: true,
        tickSounds = prefs[Keys.TICK_SOUNDS] ?: false,
        themeMode = prefs[Keys.THEME_MODE]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } } ?: ThemeMode.DARK,
        saveFolderName = prefs[Keys.SAVE_FOLDER]?.takeIf { it.isNotBlank() } ?: "NothingRecorder",
        autoStartPackages = prefs[Keys.AUTO_START_PACKAGES] ?: emptySet(),
        onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
        lastRecordingTitle = prefs[Keys.LAST_REC_TITLE] ?: "",
        lastRecordingDurationMs = prefs[Keys.LAST_REC_DURATION] ?: 0L,
        lastRecordingUri = prefs[Keys.LAST_REC_URI] ?: "",
        faceCam = FaceCamSettings(
            enabled = prefs[Keys.FC_ENABLED] ?: false,
            shape = prefs[Keys.FC_SHAPE]?.let { n -> FaceCamShape.entries.firstOrNull { it.name == n } } ?: FaceCamShape.CIRCLE,
            border = prefs[Keys.FC_BORDER]?.let { n -> FaceCamBorder.entries.firstOrNull { it.name == n } } ?: FaceCamBorder.DOTTED,
            borderThicknessDp = (prefs[Keys.FC_BORDER_THICKNESS] ?: 2f).coerceIn(1f, 6f),
            sizeDp = (prefs[Keys.FC_SIZE] ?: 132f).coerceIn(80f, 240f),
            opacity = (prefs[Keys.FC_OPACITY] ?: 1f).coerceIn(0.3f, 1f),
            lens = prefs[Keys.FC_LENS]?.let { n -> FaceCamLens.entries.firstOrNull { it.name == n } } ?: FaceCamLens.FRONT,
            mirrorFront = prefs[Keys.FC_MIRROR] ?: true,
            flipHorizontal = prefs[Keys.FC_FLIP_H] ?: false,
            rotationDegrees = prefs[Keys.FC_ROTATION] ?: 0,
            brightnessBoost = (prefs[Keys.FC_BRIGHTNESS] ?: 0f).coerceIn(-0.3f, 0.4f),
            colorFilter = prefs[Keys.FC_FILTER]?.let { n -> FaceCamFilter.entries.firstOrNull { it.name == n } } ?: FaceCamFilter.NONE,
            quality = prefs[Keys.FC_QUALITY]?.let { n -> FaceCamQuality.entries.firstOrNull { it.name == n } } ?: FaceCamQuality.P720,
            edgeSnap = prefs[Keys.FC_EDGE_SNAP] ?: true,
            magnetToCorner = prefs[Keys.FC_MAGNET_CORNER] ?: false,
            recordSeparateTrack = prefs[Keys.FC_SEPARATE_TRACK] ?: false,
            portraitXFraction = (prefs[Keys.FC_PORTRAIT_X] ?: 0.94f).coerceIn(0f, 1f),
            portraitYFraction = (prefs[Keys.FC_PORTRAIT_Y] ?: 0.80f).coerceIn(0f, 1f),
            landscapeXFraction = (prefs[Keys.FC_LANDSCAPE_X] ?: 0.94f).coerceIn(0f, 1f),
            landscapeYFraction = (prefs[Keys.FC_LANDSCAPE_Y] ?: 0.82f).coerceIn(0f, 1f)
        )
    )

    val settings: Flow<RecorderSettings> = context.dataStore.data.map { prefs ->
        readFromPrefs(prefs)
    }

    suspend fun getCurrent(): RecorderSettings = settings.first()

    suspend fun update(transform: (RecorderSettings) -> RecorderSettings) {
        context.dataStore.edit { prefs ->
            val current = readFromPrefs(prefs)
            val next = transform(current)
            prefs[Keys.RESOLUTION] = next.resolution.name
            prefs[Keys.FPS] = next.fps.value
            prefs[Keys.BITRATE_PRESET] = next.bitratePreset.name
            prefs[Keys.CUSTOM_BITRATE_MBPS] = next.customBitrateMbps.coerceIn(2, 40)
            prefs[Keys.CODEC] = next.codec.name
            prefs[Keys.ORIENTATION] = next.orientation.name
            prefs[Keys.AUDIO_SOURCE] = next.audioSource.name
            prefs[Keys.INTERNAL_VOLUME] = next.internalVolume.coerceIn(0f, 1.5f)
            prefs[Keys.MIC_VOLUME] = next.micVolume.coerceIn(0f, 1.5f)
            prefs[Keys.COUNTDOWN] = next.countdown.seconds
            prefs[Keys.SHOW_TOUCHES] = next.showTouches
            prefs[Keys.HIDE_APP] = next.hideAppFromRecording
            prefs[Keys.FLOATING_BUBBLE] = next.floatingBubbleEnabled
            prefs[Keys.AUTO_STOP] = next.autoStop.minutes
            prefs[Keys.STOP_ON_SCREEN_OFF] = next.stopOnScreenOff
            prefs[Keys.SHAKE_TO_STOP] = next.shakeToStop
            prefs[Keys.VOLUME_KEY_SHORTCUT] = next.volumeKeyShortcut
            prefs[Keys.HAPTICS] = next.hapticFeedback
            prefs[Keys.TICK_SOUNDS] = next.tickSounds
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.SAVE_FOLDER] = next.saveFolderName.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "NothingRecorder" }
            prefs[Keys.AUTO_START_PACKAGES] = next.autoStartPackages
            prefs[Keys.ONBOARDING_COMPLETED] = next.onboardingCompleted
            prefs[Keys.LAST_REC_TITLE] = next.lastRecordingTitle
            prefs[Keys.LAST_REC_DURATION] = next.lastRecordingDurationMs
            prefs[Keys.LAST_REC_URI] = next.lastRecordingUri

            val fc = next.faceCam
            prefs[Keys.FC_ENABLED] = fc.enabled
            prefs[Keys.FC_SHAPE] = fc.shape.name
            prefs[Keys.FC_BORDER] = fc.border.name
            prefs[Keys.FC_BORDER_THICKNESS] = fc.borderThicknessDp.coerceIn(1f, 6f)
            prefs[Keys.FC_SIZE] = fc.sizeDp.coerceIn(80f, 240f)
            prefs[Keys.FC_OPACITY] = fc.opacity.coerceIn(0.3f, 1f)
            prefs[Keys.FC_LENS] = fc.lens.name
            prefs[Keys.FC_MIRROR] = fc.mirrorFront
            prefs[Keys.FC_FLIP_H] = fc.flipHorizontal
            prefs[Keys.FC_ROTATION] = fc.rotationDegrees % 360
            prefs[Keys.FC_BRIGHTNESS] = fc.brightnessBoost.coerceIn(-0.3f, 0.4f)
            prefs[Keys.FC_FILTER] = fc.colorFilter.name
            prefs[Keys.FC_QUALITY] = fc.quality.name
            prefs[Keys.FC_EDGE_SNAP] = fc.edgeSnap
            prefs[Keys.FC_MAGNET_CORNER] = fc.magnetToCorner
            prefs[Keys.FC_SEPARATE_TRACK] = fc.recordSeparateTrack
            prefs[Keys.FC_PORTRAIT_X] = fc.portraitXFraction.coerceIn(0f, 1f)
            prefs[Keys.FC_PORTRAIT_Y] = fc.portraitYFraction.coerceIn(0f, 1f)
            prefs[Keys.FC_LANDSCAPE_X] = fc.landscapeXFraction.coerceIn(0f, 1f)
            prefs[Keys.FC_LANDSCAPE_Y] = fc.landscapeYFraction.coerceIn(0f, 1f)
        }
    }

    suspend fun applyPreset(preset: RecorderPreset) {
        update {
            it.copy(
                resolution = preset.resolution,
                fps = preset.fps,
                bitratePreset = preset.bitratePreset,
                audioSource = preset.audioSource,
                countdown = preset.countdown,
                faceCam = if (preset.enableFaceCam) {
                    it.faceCam.copy(
                        enabled = true,
                        shape = FaceCamShape.CIRCLE,
                        portraitXFraction = 0.94f,
                        portraitYFraction = 0.80f,
                        landscapeXFraction = 0.94f,
                        landscapeYFraction = 0.82f
                    )
                } else {
                    it.faceCam
                }
            )
        }
    }

    suspend fun toggleFaceCam() {
        update { current ->
            current.copy(faceCam = current.faceCam.copy(enabled = !current.faceCam.enabled))
        }
    }

    suspend fun toggleInternalAudio() {
        update { current ->
            val next = when (current.audioSource) {
                AudioSourceOption.NONE -> AudioSourceOption.INTERNAL
                AudioSourceOption.INTERNAL -> AudioSourceOption.NONE
                AudioSourceOption.MICROPHONE -> AudioSourceOption.INTERNAL_AND_MIC
                AudioSourceOption.INTERNAL_AND_MIC -> AudioSourceOption.MICROPHONE
            }
            current.copy(audioSource = next)
        }
    }

    suspend fun toggleMicAudio() {
        update { current ->
            val next = when (current.audioSource) {
                AudioSourceOption.NONE -> AudioSourceOption.MICROPHONE
                AudioSourceOption.MICROPHONE -> AudioSourceOption.NONE
                AudioSourceOption.INTERNAL -> AudioSourceOption.INTERNAL_AND_MIC
                AudioSourceOption.INTERNAL_AND_MIC -> AudioSourceOption.INTERNAL
            }
            current.copy(audioSource = next)
        }
    }

    suspend fun cycleCountdown() {
        update { current ->
            val all = CountdownOption.entries
            val next = all[(all.indexOf(current.countdown) + 1) % all.size]
            current.copy(countdown = next)
        }
    }

    suspend fun saveLastRecording(title: String, durationMs: Long, uri: String) {
        update {
            it.copy(
                lastRecordingTitle = title,
                lastRecordingDurationMs = durationMs,
                lastRecordingUri = uri
            )
        }
    }
}
