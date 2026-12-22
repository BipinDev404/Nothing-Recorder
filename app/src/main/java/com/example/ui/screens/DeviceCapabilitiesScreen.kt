package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.DeviceCapabilities
import com.example.ui.components.DotGridBackground
import com.example.ui.components.NothingCard
import com.example.ui.components.NothingDottedDivider
import com.example.ui.components.NothingSectionHeader
import com.example.ui.theme.NothingRed
import com.example.util.FormatUtils

@Composable
fun DeviceCapabilitiesScreen(
    capabilities: DeviceCapabilities,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    DotGridBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("CAPABILITIES", style = MaterialTheme.typography.headlineMedium)
            }

            NothingSectionHeader("display & system", accentDot = true)
            NothingCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CapRow("native resolution", "${capabilities.nativeWidth} × ${capabilities.nativeHeight}")
                    NothingDottedDivider()
                    CapRow("refresh rate", "${"%.0f".format(capabilities.maxRefreshRate)} Hz")
                    NothingDottedDivider()
                    CapRow("60 fps capture", if (capabilities.supports60Fps) "supported" else "limited", accent = capabilities.supports60Fps)
                    NothingDottedDivider()
                    CapRow("android version", "API ${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE})")
                }
            }

            NothingSectionHeader("hardware encoders")
            NothingCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CapRow("h.264 (avc)", if (capabilities.supportsH264) capabilities.h264MaxResolution else "unavailable", accent = capabilities.supportsH264)
                    NothingDottedDivider()
                    CapRow("hevc (h.265)", if (capabilities.supportsHevc) capabilities.hevcMaxResolution else "unavailable", accent = capabilities.supportsHevc)
                    if (capabilities.h264Encoders.isNotEmpty()) {
                        NothingDottedDivider()
                        Text(
                            text = "avc: ${capabilities.h264Encoders.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (capabilities.hevcEncoders.isNotEmpty()) {
                        Text(
                            text = "hevc: ${capabilities.hevcEncoders.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            NothingSectionHeader("audio & storage")
            NothingCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CapRow(
                        "internal audio api",
                        if (capabilities.supportsAudioPlaybackCapture) "ready" else "android 10+ required",
                        accent = capabilities.supportsAudioPlaybackCapture
                    )
                    NothingDottedDivider()
                    CapRow("free storage", FormatUtils.formatFileSize(capabilities.freeStorageBytes))
                    NothingDottedDivider()
                    CapRow("total storage", FormatUtils.formatFileSize(capabilities.totalStorageBytes))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CapRow(label: String, value: String, accent: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = if (accent) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
