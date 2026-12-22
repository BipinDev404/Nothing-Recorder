package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraFront
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.FaceCamBorder
import com.example.data.model.FaceCamFilter
import com.example.data.model.FaceCamLens
import com.example.data.model.FaceCamQuality
import com.example.data.model.FaceCamSettings
import com.example.data.model.FaceCamShape
import com.example.ui.components.NothingDotSlider
import com.example.ui.components.NothingDotSwitch
import com.example.ui.components.NothingDottedDivider
import com.example.ui.components.NothingSectionHeader
import com.example.ui.components.NothingSegmentedSelector
import com.example.ui.theme.NothingRed
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FaceCamBottomSheet(
    faceCam: FaceCamSettings,
    hasCameraPermission: Boolean,
    hasOverlayPermission: Boolean,
    onUpdate: ((FaceCamSettings) -> FaceCamSettings) -> Unit,
    onRequestCameraPermission: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onOpenPreviewMode: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .background(MaterialTheme.colorScheme.outline, CircleShape)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(if (faceCam.enabled) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("FACE CAM", style = MaterialTheme.typography.headlineMedium)
                }
                NothingDotSwitch(
                    checked = faceCam.enabled,
                    onCheckedChange = { enabled ->
                        if (enabled && !hasCameraPermission) onRequestCameraPermission()
                        else if (enabled && !hasOverlayPermission) onRequestOverlayPermission()
                        onUpdate { it.copy(enabled = enabled) }
                    },
                    testTag = "face_cam_master_switch"
                )
            }

            // Lazy permission status pills if missing
            if (!hasCameraPermission || !hasOverlayPermission) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!hasCameraPermission) {
                        PermissionPill(
                            label = "allow camera",
                            onClick = onRequestCameraPermission,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!hasOverlayPermission) {
                        PermissionPill(
                            label = "allow overlay",
                            onClick = onRequestOverlayPermission,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Preview mode CTA
            Surface(
                shape = CircleShape,
                color = NothingRed,
                onClick = {
                    if (!hasCameraPermission) {
                        onRequestCameraPermission()
                    } else {
                        onDismiss()
                        onOpenPreviewMode()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("face_cam_preview_btn")
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("live preview & position", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }

            NothingSectionHeader("shape", accentDot = true)
            FaceCamShapePicker(
                selected = faceCam.shape,
                onSelect = { shape -> onUpdate { it.copy(shape = shape) } }
            )

            NothingDottedDivider()
            NothingSectionHeader("border")
            NothingSegmentedSelector(
                options = FaceCamBorder.entries,
                selected = faceCam.border,
                labelOf = { it.label },
                onSelect = { b -> onUpdate { it.copy(border = b) } },
                accentActive = true
            )
            if (faceCam.border != FaceCamBorder.NONE) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("thickness", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${"%.1f".format(faceCam.borderThicknessDp)} dp", style = MaterialTheme.typography.labelMedium)
                }
                NothingDotSlider(
                    value = faceCam.borderThicknessDp,
                    valueRange = 1f..6f,
                    onValueChange = { v -> onUpdate { it.copy(borderThicknessDp = v) } },
                    dotCount = 12,
                    testTag = "face_cam_thickness_slider"
                )
            }

            NothingDottedDivider()
            NothingSectionHeader("size & opacity")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("size", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${faceCam.sizeDp.roundToInt()} dp", style = MaterialTheme.typography.labelMedium, color = NothingRed)
            }
            NothingDotSlider(
                value = faceCam.sizeDp,
                valueRange = 80f..240f,
                onValueChange = { v -> onUpdate { it.copy(sizeDp = v) } },
                dotCount = 16,
                testTag = "face_cam_size_slider"
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("opacity", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${(faceCam.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
            }
            NothingDotSlider(
                value = faceCam.opacity,
                valueRange = 0.3f..1f,
                onValueChange = { v -> onUpdate { it.copy(opacity = v) } },
                dotCount = 14,
                testTag = "face_cam_opacity_slider"
            )

            NothingDottedDivider()
            NothingSectionHeader("camera & optics")
            NothingSegmentedSelector(
                options = FaceCamLens.entries,
                selected = faceCam.lens,
                labelOf = { it.label },
                onSelect = { lens -> onUpdate { it.copy(lens = lens) } }
            )
            NothingSegmentedSelector(
                options = FaceCamQuality.entries,
                selected = faceCam.quality,
                labelOf = { it.label },
                onSelect = { q -> onUpdate { it.copy(quality = q) } }
            )
            val rotations = listOf(0, 90, 180, 270)
            NothingSegmentedSelector(
                options = rotations,
                selected = faceCam.rotationDegrees,
                labelOf = { "${it}°" },
                onSelect = { deg -> onUpdate { it.copy(rotationDegrees = deg) } }
            )

            MiniSwitchRow(
                label = "mirror front camera",
                checked = faceCam.mirrorFront,
                onCheckedChange = { v -> onUpdate { it.copy(mirrorFront = v) } }
            )
            MiniSwitchRow(
                label = "flip horizontally",
                checked = faceCam.flipHorizontal,
                onCheckedChange = { v -> onUpdate { it.copy(flipHorizontal = v) } }
            )

            NothingDottedDivider()
            NothingSectionHeader("brightness & filters")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("light boost", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${(faceCam.brightnessBoost * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
            }
            NothingDotSlider(
                value = faceCam.brightnessBoost,
                valueRange = -0.3f..0.4f,
                onValueChange = { v -> onUpdate { it.copy(brightnessBoost = v) } },
                dotCount = 14,
                testTag = "face_cam_brightness_slider"
            )
            NothingSegmentedSelector(
                options = FaceCamFilter.entries,
                selected = faceCam.colorFilter,
                labelOf = { it.label },
                onSelect = { f -> onUpdate { it.copy(colorFilter = f) } },
                accentActive = true
            )

            NothingDottedDivider()
            NothingSectionHeader("placement & tracks")
            MiniSwitchRow(
                label = "snap to screen edges",
                checked = faceCam.edgeSnap,
                onCheckedChange = { v -> onUpdate { it.copy(edgeSnap = v) } }
            )
            MiniSwitchRow(
                label = "magnet to corners",
                checked = faceCam.magnetToCorner,
                onCheckedChange = { v -> onUpdate { it.copy(magnetToCorner = v) } }
            )
            MiniSwitchRow(
                label = "save separate face-only track",
                checked = faceCam.recordSeparateTrack,
                onCheckedChange = { v -> onUpdate { it.copy(recordSeparateTrack = v) } }
            )
            Text(
                text = "tip: controls auto-hide after 3s during recording. double-tap the bubble to quickly enlarge or shrink.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun FaceCamShapePicker(
    selected: FaceCamShape,
    onSelect: (FaceCamShape) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FaceCamShape.entries.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { shape ->
                    val isSelected = shape == selected
                    val strokeColor = if (isSelected) Color.White else MaterialTheme.colorScheme.onBackground
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(68.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("fc_shape_${shape.name.lowercase()}"),
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) NothingRed else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) NothingRed else MaterialTheme.colorScheme.outline
                        ),
                        onClick = { onSelect(shape) }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Canvas(modifier = Modifier.size(28.dp)) {
                                val dash = if (shape == FaceCamShape.DOT_MATRIX) {
                                    PathEffect.dashPathEffect(floatArrayOf(4f, 5f), 0f)
                                } else null
                                val stroke = Stroke(width = 2.dp.toPx(), pathEffect = dash)
                                when (shape) {
                                    FaceCamShape.CIRCLE -> drawCircle(
                                        color = strokeColor,
                                        radius = size.minDimension * 0.42f,
                                        style = stroke
                                    )
                                    FaceCamShape.ROUNDED_SQUARE, FaceCamShape.DOT_MATRIX -> drawRoundRect(
                                        color = strokeColor,
                                        topLeft = Offset(size.width * 0.12f, size.height * 0.12f),
                                        size = Size(size.width * 0.76f, size.height * 0.76f),
                                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                                        style = stroke
                                    )
                                    FaceCamShape.LANDSCAPE_16_9 -> drawRoundRect(
                                        color = strokeColor,
                                        topLeft = Offset(size.width * 0.06f, size.height * 0.25f),
                                        size = Size(size.width * 0.88f, size.height * 0.50f),
                                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                        style = stroke
                                    )
                                    FaceCamShape.PORTRAIT_3_4 -> drawRoundRect(
                                        color = strokeColor,
                                        topLeft = Offset(size.width * 0.22f, size.height * 0.08f),
                                        size = Size(size.width * 0.56f, size.height * 0.84f),
                                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                        style = stroke
                                    )
                                    FaceCamShape.SQUIRCLE_PILL -> drawRoundRect(
                                        color = strokeColor,
                                        topLeft = Offset(size.width * 0.08f, size.height * 0.20f),
                                        size = Size(size.width * 0.84f, size.height * 0.60f),
                                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                                        style = stroke
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = shape.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionPill(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.height(42.dp),
        shape = CircleShape,
        color = NothingRed.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, NothingRed),
        onClick = onClick
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.CameraFront, contentDescription = null, tint = NothingRed, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = NothingRed)
        }
    }
}

@Composable
private fun MiniSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        NothingDotSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
