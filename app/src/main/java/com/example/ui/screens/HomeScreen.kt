package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RecorderPreset
import com.example.data.model.RecorderSettings
import com.example.data.model.RecordingState
import com.example.ui.components.DotGridBackground
import com.example.ui.components.NothingDottedDivider
import com.example.ui.components.NothingRecordButton
import com.example.ui.components.QuickTogglePill
import com.example.ui.theme.DotMatrixFontFamily
import com.example.ui.theme.NothingRed
import com.example.util.FormatUtils

@Composable
fun HomeScreen(
    settings: RecorderSettings,
    recordingState: RecordingState,
    isOverlayVisible: Boolean,
    onRecordClick: () -> Unit,
    onPauseResumeClick: () -> Unit,
    onScreenshotClick: () -> Unit,
    onToggleInternalAudio: () -> Unit,
    onToggleMicAudio: () -> Unit,
    onToggleShowTouches: () -> Unit,
    onToggleFaceCam: () -> Unit,
    onOpenFaceCamSheet: () -> Unit,
    onCycleCountdown: () -> Unit,
    onApplyPreset: (RecorderPreset) -> Unit,
    onToggleOverlay: () -> Unit,
    onOpenRecordings: () -> Unit,
    faceCamError: String? = null,
    onDismissFaceCamError: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isRecording = recordingState is RecordingState.Recording
    val isPaused = recordingState is RecordingState.Paused
    val isSaving = recordingState is RecordingState.Saving
    val isActive = isRecording || isPaused

    val elapsedMs = when (recordingState) {
        is RecordingState.Recording -> recordingState.elapsedMs
        is RecordingState.Paused -> recordingState.elapsedMs
        else -> 0L
    }

    val statusText = when (recordingState) {
        is RecordingState.Idle -> "tap to start"
        is RecordingState.Countdown -> "starting in ${recordingState.secondsRemaining}s"
        is RecordingState.Recording -> "recording"
        is RecordingState.Paused -> "paused"
        is RecordingState.Saving -> "saving file..."
        is RecordingState.Saved -> "saved · ${FormatUtils.formatFileSize(recordingState.sizeBytes)}"
        is RecordingState.Error -> recordingState.message
    }

    DotGridBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    if (isRecording) NothingRed else MaterialTheme.colorScheme.onBackground,
                                    CircleShape
                                )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "RECORDER",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = if (isActive) statusText else "nothing os · capture",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isRecording) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp)
                    )
                }

                // Floating bubble quick toggle pill
                Surface(
                    shape = CircleShape,
                    color = if (isOverlayVisible) NothingRed else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (isOverlayVisible) NothingRed else MaterialTheme.colorScheme.outline
                    ),
                    onClick = onToggleOverlay,
                    modifier = Modifier.testTag("overlay_toggle_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = "Toggle floating bubble",
                            tint = if (isOverlayVisible) Color.White else MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isOverlayVisible) "bubble on" else "bubble",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOverlayVisible) Color.White else MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Quick Toggles Row: Internal, Mic, Touches, Countdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickTogglePill(
                    label = "sys",
                    icon = if (settings.audioSource.capturesInternal) Icons.Rounded.GraphicEq else Icons.Rounded.VolumeOff,
                    active = settings.audioSource.capturesInternal,
                    onClick = onToggleInternalAudio,
                    accentWhenActive = false,
                    testTag = "toggle_internal_audio",
                    modifier = Modifier.weight(1f)
                )
                QuickTogglePill(
                    label = "mic",
                    icon = if (settings.audioSource.capturesMic) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                    active = settings.audioSource.capturesMic,
                    onClick = onToggleMicAudio,
                    accentWhenActive = true,
                    testTag = "toggle_mic_audio",
                    modifier = Modifier.weight(1f)
                )
                QuickTogglePill(
                    label = "touch",
                    icon = Icons.Rounded.TouchApp,
                    active = settings.showTouches,
                    onClick = onToggleShowTouches,
                    testTag = "toggle_show_touches",
                    modifier = Modifier.weight(1f)
                )
                QuickTogglePill(
                    label = settings.countdown.label,
                    icon = Icons.Rounded.Timer,
                    active = settings.countdown.seconds > 0,
                    onClick = onCycleCountdown,
                    testTag = "toggle_countdown",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Face-Cam quick toggle + studio sheet trigger row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (settings.faceCam.enabled) NothingRed else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (settings.faceCam.enabled) NothingRed else MaterialTheme.colorScheme.outline
                    ),
                    onClick = onToggleFaceCam,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("toggle_face_cam")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (settings.faceCam.enabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                            contentDescription = "Toggle face cam overlay",
                            tint = if (settings.faceCam.enabled) Color.White else MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (settings.faceCam.enabled) {
                                "face cam on · ${settings.faceCam.shape.label}"
                            } else {
                                "face cam off"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (settings.faceCam.enabled) Color.White else MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    onClick = onOpenFaceCamSheet,
                    modifier = Modifier.testTag("customize_face_cam_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Customize face cam overlay",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "style",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            // Friendly warning if an app blocks internal audio capture
            AnimatedVisibility(
                visible = (recordingState as? RecordingState.Recording)?.audioBlockedWarning == true,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = NothingRed.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, NothingRed)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = NothingRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "active app blocks internal audio capture — switch to mic or another app.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            // Friendly warning if camera is unavailable / in use by another app
            AnimatedVisibility(
                visible = faceCamError != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    onClick = onDismissFaceCamError,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .testTag("face_cam_error_banner"),
                    shape = RoundedCornerShape(16.dp),
                    color = NothingRed.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, NothingRed)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = "Dismiss camera notice",
                            tint = NothingRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = faceCamError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Dot-Matrix Live Timer / Hero Title
            Text(
                text = if (isActive) FormatUtils.formatDuration(elapsedMs) else "00:00",
                fontFamily = DotMatrixFontFamily,
                fontSize = 54.sp,
                color = when {
                    isRecording -> NothingRed
                    isPaused -> MaterialTheme.colorScheme.onBackground
                    else -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.28f)
                },
                textAlign = TextAlign.Center,
                letterSpacing = 3.sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = statusText.lowercase(),
                style = MaterialTheme.typography.labelLarge,
                color = when (recordingState) {
                    is RecordingState.Recording, is RecordingState.Error -> NothingRed
                    is RecordingState.Saved -> MaterialTheme.colorScheme.onBackground
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier
                    .clickable(enabled = recordingState is RecordingState.Saved) { onOpenRecordings() }
                    .padding(vertical = 4.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Centerpiece Pulsing Dot-Matrix Record Button
            NothingRecordButton(
                isRecording = isRecording,
                isPaused = isPaused,
                isSaving = isSaving,
                onClick = onRecordClick
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Live Secondary Controls while recording/paused
            AnimatedVisibility(visible = isActive) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        onClick = onPauseResumeClick,
                        modifier = Modifier.testTag("pause_resume_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = "Pause or resume recording",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPaused) "resume" else "pause",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        onClick = onScreenshotClick,
                        modifier = Modifier.testTag("screenshot_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = "Capture screenshot",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "shot",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Settings Summary Pill
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(NothingRed, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "${settings.summaryLine} · ${settings.audioSource.shortLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            NothingDottedDivider()
            Spacer(modifier = Modifier.height(16.dp))

            // Presets row: Gaming / Creator / Compact
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RecorderPreset.entries.forEach { preset ->
                    val isMatched = settings.resolution == preset.resolution &&
                        settings.fps == preset.fps &&
                        settings.audioSource == preset.audioSource &&
                        settings.bitratePreset == preset.bitratePreset

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("preset_${preset.id}")
                            .clip(RoundedCornerShape(18.dp)),
                        shape = RoundedCornerShape(18.dp),
                        color = if (isMatched) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (isMatched) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outline
                        ),
                        onClick = { onApplyPreset(preset) }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isMatched) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${preset.fps.label}fps · ${preset.audioSource.shortLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isMatched) MaterialTheme.colorScheme.background.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
