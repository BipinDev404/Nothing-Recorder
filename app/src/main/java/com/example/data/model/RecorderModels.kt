package com.example.data.model

import android.net.Uri

enum class ResolutionOption(val label: String, val shortEdge: Int) {
    P480("480p", 480),
    P720("720p", 720),
    P1080("1080p", 1080),
    NATIVE("native", -1)
}

enum class FpsOption(val value: Int, val label: String) {
    FPS_24(24, "24"),
    FPS_30(30, "30"),
    FPS_60(60, "60")
}

enum class BitratePreset(val label: String, val mbps: Int) {
    LOW("low", 6),
    MEDIUM("medium", 12),
    HIGH("high", 20),
    ULTRA("ultra", 32),
    CUSTOM("custom", 16)
}

enum class VideoCodecOption(val label: String, val mimeType: String) {
    H264("h.264", "video/avc"),
    HEVC("hevc", "video/hevc")
}

enum class OrientationOption(val label: String) {
    AUTO("auto"),
    PORTRAIT("portrait"),
    LANDSCAPE("landscape")
}

enum class AudioSourceOption(val label: String, val shortLabel: String) {
    NONE("none", "mute"),
    INTERNAL("internal", "sys"),
    MICROPHONE("mic", "mic"),
    INTERNAL_AND_MIC("internal + mic", "mix");

    val capturesInternal: Boolean
        get() = this == INTERNAL || this == INTERNAL_AND_MIC

    val capturesMic: Boolean
        get() = this == MICROPHONE || this == INTERNAL_AND_MIC
}

enum class CountdownOption(val seconds: Int, val label: String) {
    OFF(0, "off"),
    SEC_3(3, "3s"),
    SEC_5(5, "5s"),
    SEC_10(10, "10s")
}

enum class AutoStopOption(val minutes: Int, val label: String) {
    OFF(0, "off"),
    MIN_5(5, "5m"),
    MIN_15(15, "15m"),
    MIN_30(30, "30m"),
    MIN_60(60, "60m")
}

enum class ThemeMode(val label: String) {
    SYSTEM("system"),
    DARK("dark"),
    LIGHT("light")
}

enum class FaceCamShape(val label: String) {
    CIRCLE("circle"),
    ROUNDED_SQUARE("square"),
    LANDSCAPE_16_9("16:9"),
    PORTRAIT_3_4("3:4"),
    SQUIRCLE_PILL("pill"),
    DOT_MATRIX("dotted")
}

enum class FaceCamBorder(val label: String) {
    NONE("none"),
    WHITE("white"),
    RED("red"),
    DOTTED("dotted")
}

enum class FaceCamQuality(val label: String, val targetHeight: Int) {
    P480("480p", 480),
    P720("720p", 720),
    P1080("1080p", 1080)
}

enum class FaceCamFilter(val label: String) {
    NONE("normal"),
    MONO("mono"),
    WARM("warm"),
    COOL("cool"),
    CONTRAST("punch")
}

enum class FaceCamLens(val label: String) {
    FRONT("front"),
    BACK("back")
}

data class FaceCamSettings(
    val enabled: Boolean = false,
    val shape: FaceCamShape = FaceCamShape.CIRCLE,
    val border: FaceCamBorder = FaceCamBorder.DOTTED,
    val borderThicknessDp: Float = 2f,
    val sizeDp: Float = 132f,
    val opacity: Float = 1.0f,
    val lens: FaceCamLens = FaceCamLens.FRONT,
    val mirrorFront: Boolean = true,
    val flipHorizontal: Boolean = false,
    val rotationDegrees: Int = 0,
    val brightnessBoost: Float = 0f,
    val colorFilter: FaceCamFilter = FaceCamFilter.NONE,
    val quality: FaceCamQuality = FaceCamQuality.P720,
    val edgeSnap: Boolean = true,
    val magnetToCorner: Boolean = false,
    val recordSeparateTrack: Boolean = false,
    val portraitXFraction: Float = 0.94f,
    val portraitYFraction: Float = 0.80f,
    val landscapeXFraction: Float = 0.94f,
    val landscapeYFraction: Float = 0.82f
)

enum class RecorderPreset(
    val id: String,
    val label: String,
    val subtitle: String,
    val resolution: ResolutionOption,
    val fps: FpsOption,
    val bitratePreset: BitratePreset,
    val audioSource: AudioSourceOption,
    val countdown: CountdownOption,
    val enableFaceCam: Boolean = false
) {
    GAMING(
        id = "gaming",
        label = "gaming",
        subtitle = "1080p · 60fps · sys",
        resolution = ResolutionOption.P1080,
        fps = FpsOption.FPS_60,
        bitratePreset = BitratePreset.HIGH,
        audioSource = AudioSourceOption.INTERNAL,
        countdown = CountdownOption.OFF,
        enableFaceCam = false
    ),
    CREATOR(
        id = "creator",
        label = "creator",
        subtitle = "1080p · 30fps · mix · cam",
        resolution = ResolutionOption.P1080,
        fps = FpsOption.FPS_30,
        bitratePreset = BitratePreset.HIGH,
        audioSource = AudioSourceOption.INTERNAL_AND_MIC,
        countdown = CountdownOption.SEC_3,
        enableFaceCam = true
    ),
    BATTERY(
        id = "compact",
        label = "compact",
        subtitle = "720p · 30fps · low",
        resolution = ResolutionOption.P720,
        fps = FpsOption.FPS_30,
        bitratePreset = BitratePreset.LOW,
        audioSource = AudioSourceOption.INTERNAL,
        countdown = CountdownOption.SEC_3,
        enableFaceCam = false
    )
}

data class RecorderSettings(
    val resolution: ResolutionOption = ResolutionOption.P1080,
    val fps: FpsOption = FpsOption.FPS_60,
    val bitratePreset: BitratePreset = BitratePreset.HIGH,
    val customBitrateMbps: Int = 20,
    val codec: VideoCodecOption = VideoCodecOption.H264,
    val orientation: OrientationOption = OrientationOption.AUTO,
    val audioSource: AudioSourceOption = AudioSourceOption.INTERNAL,
    val internalVolume: Float = 1.0f,
    val micVolume: Float = 1.0f,
    val countdown: CountdownOption = CountdownOption.SEC_3,
    val showTouches: Boolean = false,
    val hideAppFromRecording: Boolean = false,
    val floatingBubbleEnabled: Boolean = false,
    val autoStop: AutoStopOption = AutoStopOption.OFF,
    val stopOnScreenOff: Boolean = false,
    val shakeToStop: Boolean = false,
    val volumeKeyShortcut: Boolean = false,
    val hapticFeedback: Boolean = true,
    val tickSounds: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val saveFolderName: String = "NothingRecorder",
    val autoStartPackages: Set<String> = emptySet(),
    val onboardingCompleted: Boolean = false,
    val lastRecordingTitle: String = "",
    val lastRecordingDurationMs: Long = 0L,
    val lastRecordingUri: String = "",
    val faceCam: FaceCamSettings = FaceCamSettings()
) {
    val effectiveBitrateMbps: Int
        get() = if (bitratePreset == BitratePreset.CUSTOM) customBitrateMbps else bitratePreset.mbps

    val summaryLine: String
        get() = "${resolution.label} · ${fps.label}fps · ${if (bitratePreset == BitratePreset.CUSTOM) "${customBitrateMbps}mbps" else bitratePreset.label}"
}

sealed interface RecordingState {
    data object Idle : RecordingState
    data class Countdown(val secondsRemaining: Int) : RecordingState
    data class Recording(
        val elapsedMs: Long = 0L,
        val startTimeElapsedRealtime: Long = 0L,
        val fileName: String = "",
        val audioBlockedWarning: Boolean = false,
        val micMuted: Boolean = false,
        val internalMuted: Boolean = false
    ) : RecordingState
    data class Paused(
        val elapsedMs: Long = 0L,
        val fileName: String = "",
        val micMuted: Boolean = false,
        val internalMuted: Boolean = false
    ) : RecordingState
    data object Saving : RecordingState
    data class Saved(
        val uri: Uri?,
        val fileName: String,
        val durationMs: Long,
        val sizeBytes: Long
    ) : RecordingState
    data class Error(val message: String) : RecordingState
}

data class RecordingItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val width: Int,
    val height: Int,
    val relativePath: String
)

enum class SortOrder(val label: String) {
    NEWEST("newest"),
    OLDEST("oldest"),
    LARGEST("largest"),
    LONGEST("longest"),
    NAME("name")
}

data class DeviceCapabilities(
    val nativeWidth: Int,
    val nativeHeight: Int,
    val maxRefreshRate: Float,
    val supportsH264: Boolean,
    val supportsHevc: Boolean,
    val supports60Fps: Boolean,
    val h264MaxResolution: String,
    val hevcMaxResolution: String,
    val h264Encoders: List<String>,
    val hevcEncoders: List<String>,
    val supportsAudioPlaybackCapture: Boolean,
    val freeStorageBytes: Long,
    val totalStorageBytes: Long
)

data class InstalledAppItem(
    val packageName: String,
    val label: String
)
