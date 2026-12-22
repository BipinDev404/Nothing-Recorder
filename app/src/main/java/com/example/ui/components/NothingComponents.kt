package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DotMatrixFontFamily
import com.example.ui.theme.NothingRed
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Subtle flat Nothing-style dot-grid canvas background. */
@Composable
fun DotGridBackground(
    modifier: Modifier = Modifier,
    dotSpacing: Dp = 20.dp,
    dotRadius: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val bgColor = MaterialTheme.colorScheme.background
    val dotColor = MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val spacingPx = dotSpacing.toPx()
            val radiusPx = dotRadius.toPx()
            var y = spacingPx / 2f
            while (y < size.height) {
                var x = spacingPx / 2f
                while (x < size.width) {
                    drawCircle(
                        color = dotColor,
                        radius = radiusPx,
                        center = Offset(x, y)
                    )
                    x += spacingPx
                }
                y += spacingPx
            }
        }
        content()
    }
}

/** Flat horizontal dotted divider line. */
@Composable
fun NothingDottedDivider(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.outline,
    dotRadius: Dp = 1.dp,
    gap: Dp = 6.dp
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
    ) {
        val r = dotRadius.toPx()
        val step = (gap.toPx() + r * 2f).coerceAtLeast(4f)
        val cy = size.height / 2f
        var x = r
        while (x < size.width) {
            drawCircle(color = color, radius = r, center = Offset(x, cy))
            x += step
        }
    }
}

/** Dot-indicator switch matching Nothing OS hardware toggles. */
@Composable
fun NothingDotSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "nothing_switch",
    enabled: Boolean = true
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) NothingRed else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = spring(stiffness = 600f),
        label = "switchTrack"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) NothingRed else MaterialTheme.colorScheme.outline,
        animationSpec = spring(stiffness = 600f),
        label = "switchBorder"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 4.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 700f),
        label = "switchThumb"
    )

    Box(
        modifier = modifier
            .testTag(testTag)
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(enabled = enabled) { onCheckedChange(!checked) },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(50.dp)
                .height(28.dp)
                .background(trackColor, CircleShape)
                .border(1.dp, borderColor, CircleShape),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(20.dp)
                    .background(
                        color = if (checked) Color.White else MaterialTheme.colorScheme.onBackground,
                        shape = CircleShape
                    )
            )
        }
    }
}

/** Flat pill-shaped segmented selector for Resolution, FPS, Codec, Orientation, Theme, etc. */
@Composable
fun <T> NothingSegmentedSelector(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    accentActive: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val bg by animateColorAsState(
                targetValue = when {
                    isSelected && accentActive -> NothingRed
                    isSelected -> MaterialTheme.colorScheme.onBackground
                    else -> Color.Transparent
                },
                animationSpec = spring(stiffness = 700f),
                label = "segBg"
            )
            val fg = when {
                isSelected && accentActive -> Color.White
                isSelected -> MaterialTheme.colorScheme.background
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(38.dp)
                    .clip(CircleShape)
                    .background(bg, CircleShape)
                    .clickable { onSelect(option) }
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = labelOf(option),
                    style = MaterialTheme.typography.labelMedium,
                    color = fg,
                    maxLines = 1
                )
            }
        }
    }
}

/** Technical dot-matrix slider for custom bitrate and internal/mic volume levels. */
@Composable
fun NothingDotSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    dotCount: Int = 20,
    activeColor: Color = NothingRed,
    testTag: String = "dot_slider"
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val inactiveColor = MaterialTheme.colorScheme.outline
    val thumbColor = MaterialTheme.colorScheme.onBackground

    Box(
        modifier = modifier
            .testTag(testTag)
            .fillMaxWidth()
            .height(48.dp)
            .pointerInput(valueRange) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + f * span)
                }
            }
            .pointerInput(valueRange) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val f = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + f * span)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
        ) {
            val activeDots = (fraction * dotCount).roundToInt()
            val spacing = size.width / (dotCount - 1).coerceAtLeast(1)
            val cy = size.height / 2f
            for (i in 0 until dotCount) {
                val x = i * spacing
                val isLit = i <= activeDots
                val radius = if (i == activeDots) 6.dp.toPx() else if (isLit) 3.dp.toPx() else 2.2.dp.toPx()
                drawCircle(
                    color = when {
                        i == activeDots -> thumbColor
                        isLit -> activeColor
                        else -> inactiveColor
                    },
                    radius = radius,
                    center = Offset(x, cy)
                )
            }
        }
    }
}

/** Iconic Nothing OS circular record button with pulsing red dot & rotating dotted ring. */
@Composable
fun NothingRecordButton(
    isRecording: Boolean,
    isPaused: Boolean,
    isSaving: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "recordPulse")
    val ringRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isRecording) 8000 else 28000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringRotation"
    )
    val dotPulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotPulse"
    )

    val ringColor = if (isRecording) NothingRed else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
    val subtleRing = MaterialTheme.colorScheme.outline
    val innerSize by animateDpAsState(
        targetValue = when {
            isSaving -> 28.dp
            isRecording -> 44.dp
            isPaused -> 44.dp
            else -> 68.dp
        },
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "innerCore"
    )
    val innerCorner by animateDpAsState(
        targetValue = if (isRecording || isPaused) 10.dp else 34.dp,
        animationSpec = spring(stiffness = 500f),
        label = "innerCorner"
    )

    Box(
        modifier = modifier
            .testTag("record_button")
            .size(216.dp)
            .semantics { contentDescription = "Start or stop screen recording" }
            .clip(CircleShape)
            .clickable(
                enabled = !isSaving,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = NothingRed)
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        // Outer & inner dotted glyph rings
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension / 2f - 6.dp.toPx()
            val innerR = size.minDimension / 2f - 22.dp.toPx()
            val outerCount = 36
            val innerCount = 24

            rotate(degrees = if (isRecording) ringRotation else ringRotation * 0.2f, pivot = center) {
                for (i in 0 until outerCount) {
                    val angle = (2.0 * PI * i / outerCount)
                    val x = center.x + (outerR * cos(angle)).toFloat()
                    val y = center.y + (outerR * sin(angle)).toFloat()
                    val activeAccent = isRecording && (i % 6 == 0)
                    drawCircle(
                        color = if (activeAccent) NothingRed else if (isRecording) ringColor.copy(alpha = 0.45f) else subtleRing,
                        radius = if (activeAccent) 3.dp.toPx() else 1.8.dp.toPx(),
                        center = Offset(x, y)
                    )
                }
            }

            rotate(degrees = if (isRecording) -ringRotation * 0.6f else 0f, pivot = center) {
                for (i in 0 until innerCount) {
                    val angle = (2.0 * PI * i / innerCount)
                    val x = center.x + (innerR * cos(angle)).toFloat()
                    val y = center.y + (innerR * sin(angle)).toFloat()
                    drawCircle(
                        color = if (isRecording) NothingRed.copy(alpha = 0.8f) else ringColor.copy(alpha = 0.35f),
                        radius = if (isRecording) 2.2.dp.toPx() else 1.5.dp.toPx(),
                        center = Offset(x, y)
                    )
                }
            }
        }

        // Core flat circle border
        Box(
            modifier = Modifier
                .size(144.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                .border(
                    width = 1.dp,
                    color = if (isRecording) NothingRed else MaterialTheme.colorScheme.outline,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .scale(if (isRecording) dotPulse else 1f)
                    .size(innerSize)
                    .background(
                        color = if (isPaused) MaterialTheme.colorScheme.onBackground else NothingRed,
                        shape = RoundedCornerShape(innerCorner)
                    )
            )
        }
    }
}

/** Compact pill toggle used in the Home screen quick-toggle row. */
@Composable
fun QuickTogglePill(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentWhenActive: Boolean = false,
    testTag: String = "quick_toggle"
) {
    val bg = when {
        active && accentWhenActive -> NothingRed
        active -> MaterialTheme.colorScheme.onBackground
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        active && accentWhenActive -> Color.White
        active -> MaterialTheme.colorScheme.background
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val border = when {
        active && accentWhenActive -> NothingRed
        active -> MaterialTheme.colorScheme.onBackground
        else -> MaterialTheme.colorScheme.outline
    }

    Surface(
        modifier = modifier
            .testTag(testTag)
            .height(64.dp),
        shape = RoundedCornerShape(20.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1
            )
        }
    }
}

/** Flat grouped card container matching Nothing OS layout language. */
@Composable
fun NothingCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        content()
    }
}

/** Monospace section heading with leading Nothing dot indicator. */
@Composable
fun NothingSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    accentDot: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(
                    if (accentDot) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant,
                    CircleShape
                )
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title.lowercase(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Full-screen dot-matrix countdown overlay shown before recording begins. */
@Composable
fun CountdownOverlay(
    secondsRemaining: Int,
    onCancel: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
            .clickable { onCancel() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "starting in",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = secondsRemaining.toString(),
                fontFamily = DotMatrixFontFamily,
                fontSize = 148.sp,
                color = NothingRed,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "tap anywhere to cancel",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
