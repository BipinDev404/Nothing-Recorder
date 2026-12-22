package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioSourceOption
import com.example.data.model.AutoStopOption
import com.example.data.model.BitratePreset
import com.example.data.model.CountdownOption
import com.example.data.model.FpsOption
import com.example.data.model.InstalledAppItem
import com.example.data.model.OrientationOption
import com.example.data.model.RecorderSettings
import com.example.data.model.ResolutionOption
import com.example.data.model.ThemeMode
import com.example.data.model.VideoCodecOption
import com.example.ui.components.DotGridBackground
import com.example.ui.components.NothingCard
import com.example.ui.components.NothingDotSlider
import com.example.ui.components.NothingDotSwitch
import com.example.ui.components.NothingDottedDivider
import com.example.ui.components.NothingSectionHeader
import com.example.ui.components.NothingSegmentedSelector
import com.example.ui.theme.NothingRed
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: RecorderSettings,
    supportsHevc: Boolean,
    audioTestMessage: String?,
    installedApps: List<InstalledAppItem>,
    onUpdateSettings: ((RecorderSettings) -> RecorderSettings) -> Unit,
    onTestInternalAudio: () -> Unit,
    onClearAudioTest: () -> Unit,
    onOpenCapabilities: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onOpenFaceCamSheet: () -> Unit,
    onOpenFaceCamPreview: () -> Unit,
    onLoadInstalledApps: () -> Unit,
    onToggleAutoStartApp: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showFolderDialog by remember { mutableStateOf(false) }
    var folderDraft by remember(settings.saveFolderName) { mutableStateOf(settings.saveFolderName) }
    var showAppPicker by remember { mutableStateOf(false) }

    DotGridBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "CONFIG",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            // VIDEO
            NothingSectionHeader("video", accentDot = true)
            NothingCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingLabel("resolution")
                    NothingSegmentedSelector(
                        options = ResolutionOption.entries,
                        selected = settings.resolution,
                        labelOf = { it.label },
                        onSelect = { opt -> onUpdateSettings { it.copy(resolution = opt) } }
                    )

                    NothingDottedDivider()
                    SettingLabel("frame rate (fps)")
                    NothingSegmentedSelector(
                        options = FpsOption.entries,
                        selected = settings.fps,
                        labelOf = { "${it.label} fps" },
                        onSelect = { opt -> onUpdateSettings { it.copy(fps = opt) } },
                        accentActive = true
                    )

                    NothingDottedDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingLabel("bitrate")
                        Text(
                            text = "${settings.effectiveBitrateMbps} Mbps",
                            style = MaterialTheme.typography.labelLarge,
                            color = NothingRed
                        )
                    }
                    NothingSegmentedSelector(
                        options = BitratePreset.entries,
                        selected = settings.bitratePreset,
                        labelOf = { it.label },
                        onSelect = { opt -> onUpdateSettings { it.copy(bitratePreset = opt) } }
                    )
                    NothingDotSlider(
                        value = settings.effectiveBitrateMbps.toFloat(),
                        valueRange = 2f..40f,
                        onValueChange = { v ->
                            onUpdateSettings {
                                it.copy(
                                    bitratePreset = BitratePreset.CUSTOM,
                                    customBitrateMbps = v.roundToInt().coerceIn(2, 40)
                                )
                            }
                        },
                        dotCount = 20,
                        testTag = "bitrate_slider"
                    )

                    NothingDottedDivider()
                    SettingLabel("video codec${if (!supportsHevc) " (hevc unavailable)" else ""}")
                    NothingSegmentedSelector(
                        options = if (supportsHevc) VideoCodecOption.entries else listOf(VideoCodecOption.H264),
                        selected = if (supportsHevc) settings.codec else VideoCodecOption.H264,
                        labelOf = { it.label },
                        onSelect = { opt -> onUpdateSettings { it.copy(codec = opt) } }
                    )

                    NothingDottedDivider()
                    SettingLabel("orientation")
                    NothingSegmentedSelector(
                        options = OrientationOption.entries,
                        selected = settings.orientation,
                        labelOf = { it.label },
                        onSelect = { opt -> onUpdateSettings { it.copy(orientation = opt) } }
                    )
                }
            }

            // AUDIO
            NothingSectionHeader("audio")
            NothingCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingLabel("source")
                    NothingSegmentedSelector(
                        options = AudioSourceOption.entries,
                        selected = settings.audioSource,
                        labelOf = { it.shortLabel },
                        onSelect = { opt -> onUpdateSettings { it.copy(audioSource = opt) } },
                        accentActive = true
                    )

                    NothingDottedDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SettingLabel("internal volume")
                        Text("${(settings.internalVolume * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                    }
                    NothingDotSlider(
                        value = settings.internalVolume,
                        valueRange = 0f..1.5f,
                        onValueChange = { v -> onUpdateSettings { it.copy(internalVolume = v) } },
                        dotCount = 16,
                        testTag = "internal_volume_slider"
                    )

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SettingLabel("mic volume")
                        Text("${(settings.micVolume * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                    }
                    NothingDotSlider(
                        value = settings.micVolume,
                        valueRange = 0f..1.5f,
                        onValueChange = { v -> onUpdateSettings { it.copy(micVolume = v) } },
                        dotCount = 16,
                        testTag = "mic_volume_slider"
                    )

                    NothingDottedDivider()
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        onClick = onTestInternalAudio,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_internal_audio_btn")
                    ) {
                        Text(
                            text = "test internal audio",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp)
                        )
                    }
                    if (audioTestMessage != null) {
                        Text(
                            text = audioTestMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = NothingRed,
                            modifier = Modifier
                                .clickable { onClearAudioTest() }
                                .padding(horizontal = 4.dp)
                        )
                    }
                }
            }

            // FACE CAM
            val fc = settings.faceCam
            NothingSectionHeader("face cam", accentDot = fc.enabled)
            NothingCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SwitchRow(
                        title = "enable face cam",
                        subtitle = "live CameraX overlay included in recording",
                        checked = fc.enabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                onRequestCameraPermission()
                                onRequestOverlayPermission()
                            }
                            onUpdateSettings { it.copy(faceCam = it.faceCam.copy(enabled = enabled)) }
                        }
                    )
                    NothingDottedDivider()
                    NavRow(
                        title = "shape, border & filters",
                        subtitle = "${fc.shape.label} · ${fc.border.label} · ${fc.quality.label} · ${fc.colorFilter.label}",
                        onClick = onOpenFaceCamSheet
                    )
                    NothingDottedDivider()
                    NavRow(
                        title = "live preview & position",
                        subtitle = "drag, resize & test before recording",
                        onClick = onOpenFaceCamPreview
                    )
                }
            }

            // CONTROLS
            NothingSectionHeader("controls")
            NothingCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingLabel("countdown")
                    NothingSegmentedSelector(
                        options = CountdownOption.entries,
                        selected = settings.countdown,
                        labelOf = { it.label },
                        onSelect = { opt -> onUpdateSettings { it.copy(countdown = opt) } }
                    )

                    NothingDottedDivider()
                    SettingLabel("auto-stop timer")
                    NothingSegmentedSelector(
                        options = AutoStopOption.entries,
                        selected = settings.autoStop,
                        labelOf = { it.label },
                        onSelect = { opt -> onUpdateSettings { it.copy(autoStop = opt) } }
                    )

                    NothingDottedDivider()
                    SwitchRow(
                        title = "floating bubble",
                        subtitle = "draggable overlay with draw tool",
                        checked = settings.floatingBubbleEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) onRequestOverlayPermission()
                            onUpdateSettings { it.copy(floatingBubbleEnabled = enabled) }
                        }
                    )
                    SwitchRow(
                        title = "show touches",
                        subtitle = "highlight screen taps in recording",
                        checked = settings.showTouches,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showTouches = v) } }
                    )
                    SwitchRow(
                        title = "hide app in capture",
                        subtitle = "avoid recording this control window",
                        checked = settings.hideAppFromRecording,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(hideAppFromRecording = v) } }
                    )
                    SwitchRow(
                        title = "stop on screen off",
                        subtitle = "end recording when display locks",
                        checked = settings.stopOnScreenOff,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(stopOnScreenOff = v) } }
                    )
                    SwitchRow(
                        title = "shake to stop",
                        subtitle = "double shake device to finish",
                        checked = settings.shakeToStop,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(shakeToStop = v) } }
                    )
                    SwitchRow(
                        title = "volume key shortcut",
                        subtitle = "hold volume down in-app to toggle",
                        checked = settings.volumeKeyShortcut,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(volumeKeyShortcut = v) } }
                    )
                    SwitchRow(
                        title = "haptic ticks",
                        subtitle = "crisp vibration on start/stop",
                        checked = settings.hapticFeedback,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(hapticFeedback = v) } }
                    )
                    SwitchRow(
                        title = "soft tick sound",
                        subtitle = "subtle click on countdown & toggles",
                        checked = settings.tickSounds,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(tickSounds = v) } }
                    )

                    NothingDottedDivider()
                    NavRow(
                        title = "auto-start apps",
                        subtitle = if (settings.autoStartPackages.isEmpty()) "none selected" else "${settings.autoStartPackages.size} selected",
                        onClick = {
                            onLoadInstalledApps()
                            showAppPicker = true
                        }
                    )
                }
            }

            // STORAGE
            NothingSectionHeader("storage")
            NothingCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NavRow(
                        title = "save folder",
                        subtitle = "Movies/${settings.saveFolderName}",
                        onClick = { showFolderDialog = true }
                    )
                }
            }

            // APPEARANCE
            NothingSectionHeader("appearance")
            NothingCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingLabel("theme")
                    NothingSegmentedSelector(
                        options = ThemeMode.entries,
                        selected = settings.themeMode,
                        labelOf = { it.label },
                        onSelect = { opt -> onUpdateSettings { it.copy(themeMode = opt) } }
                    )
                }
            }

            // ABOUT / CAPABILITIES
            NothingSectionHeader("about")
            NothingCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NavRow(
                        title = "device capabilities",
                        subtitle = "max resolution, codecs, fps & storage",
                        onClick = onOpenCapabilities
                    )
                    NothingDottedDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("nothing recorder", style = MaterialTheme.typography.labelLarge)
                        Text("v1.0", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showFolderDialog) {
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("custom save folder", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = folderDraft,
                    onValueChange = { folderDraft = it },
                    singleLine = true,
                    label = { Text("subfolder inside Movies/") },
                    shape = RoundedCornerShape(14.dp)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = folderDraft.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "NothingRecorder" }
                    onUpdateSettings { it.copy(saveFolderName = clean) }
                    showFolderDialog = false
                }) { Text("save", color = NothingRed) }
            },
            dismissButton = {
                TextButton(onClick = { showFolderDialog = false }) { Text("cancel") }
            }
        )
    }

    if (showAppPicker) {
        AlertDialog(
            onDismissRequest = { showAppPicker = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("auto-start app picker", style = MaterialTheme.typography.titleLarge) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(installedApps, key = { it.packageName }) { app ->
                        val checked = app.packageName in settings.autoStartPackages
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleAutoStartApp(app.packageName) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onToggleAutoStartApp(app.packageName) },
                                colors = CheckboxDefaults.colors(checkedColor = NothingRed, checkmarkColor = Color.White)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(app.label, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppPicker = false }) { Text("done", color = NothingRed) }
            }
        )
    }
}

@Composable
private fun SettingLabel(text: String) {
    Text(
        text = text.lowercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        NothingDotSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun NavRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
