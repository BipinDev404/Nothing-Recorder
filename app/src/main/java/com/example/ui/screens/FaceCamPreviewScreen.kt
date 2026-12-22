package com.example.ui.screens

import android.content.res.Configuration
import android.graphics.Paint
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.FaceCamBorder
import com.example.data.model.FaceCamLens
import com.example.data.model.FaceCamSettings
import com.example.data.model.FaceCamShape
import com.example.ui.components.DotGridBackground
import com.example.ui.theme.NothingRed
import com.example.util.FaceCamVisuals
import kotlin.math.roundToInt

/**
 * Interactive live preview screen where users can drag, double-tap, flip, and test
 * the exact Face-Cam overlay shape, border, filter, and corner position before recording.
 */
@Composable
fun FaceCamPreviewScreen(
    faceCam: FaceCamSettings,
    hasCameraPermission: Boolean,
    onRequestCameraPermission: () -> Unit,
    onUpdateFaceCam: ((FaceCamSettings) -> FaceCamSettings) -> Unit,
    onOpenCustomizeSheet: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val density = LocalDensity.current

    var cameraError by remember { mutableStateOf<String?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    LaunchedEffect(hasCameraPermission, faceCam.lens, previewViewRef) {
        if (!hasCameraPermission || previewViewRef == null) return@LaunchedEffect
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                val selector = if (faceCam.lens == FaceCamLens.FRONT) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else CameraSelector.DEFAULT_BACK_CAMERA
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewViewRef?.surfaceProvider)
                }
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview)
                cameraError = null
            } catch (e: Exception) {
                cameraError = "camera busy or unavailable: ${e.localizedMessage ?: "retry"}"
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            } catch (_: Exception) {}
        }
    }

    DotGridBackground(modifier = modifier) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val containerW = constraints.maxWidth.toFloat()
            val containerH = constraints.maxHeight.toFloat()

            val (wDpRaw, hDpRaw) = FaceCamVisuals.computeSizeDp(faceCam.shape, faceCam.sizeDp)
            val bubbleW by animateDpAsState(wDpRaw.dp, spring(stiffness = 500f), label = "fcW")
            val bubbleH by animateDpAsState(hDpRaw.dp, spring(stiffness = 500f), label = "fcH")

            val bubbleWPx = with(density) { bubbleW.toPx() }
            val bubbleHPx = with(density) { bubbleH.toPx() }
            val maxX = (containerW - bubbleWPx).coerceAtLeast(1f)
            val maxY = (containerH - bubbleHPx).coerceAtLeast(1f)

            val savedXFrac = if (isLandscape) faceCam.landscapeXFraction else faceCam.portraitXFraction
            val savedYFrac = if (isLandscape) faceCam.landscapeYFraction else faceCam.portraitYFraction

            var offsetX by remember(maxX, savedXFrac) { mutableFloatStateOf(savedXFrac * maxX) }
            var offsetY by remember(maxY, savedYFrac) { mutableFloatStateOf(savedYFrac * maxY) }

            // Header overlay
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("fc_preview_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("FACE CAM PREVIEW", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "drag to place · double-tap to resize",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            onUpdateFaceCam {
                                val next = if (it.lens == FaceCamLens.FRONT) FaceCamLens.BACK else FaceCamLens.FRONT
                                it.copy(lens = next)
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Cameraswitch, contentDescription = "Switch camera")
                    }
                    IconButton(onClick = onOpenCustomizeSheet) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Customize face cam")
                    }
                }

                if (!hasCameraPermission) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = NothingRed.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, NothingRed),
                        onClick = onRequestCameraPermission,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = "camera permission required — tap to allow live preview.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NothingRed,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                cameraError?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = NothingRed.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, NothingRed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(err, style = MaterialTheme.typography.bodyMedium, color = NothingRed, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            // Bottom quick action bar
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    onClick = {
                        val all = FaceCamShape.entries
                        onUpdateFaceCam {
                            it.copy(shape = all[(all.indexOf(it.shape) + 1) % all.size])
                        }
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("shape: ${faceCam.shape.label}", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = NothingRed,
                    onClick = {
                        onUpdateFaceCam { it.copy(enabled = true) }
                        onBack()
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("use position", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }

            // Draggable live preview bubble
            val clipShape = when (faceCam.shape) {
                FaceCamShape.CIRCLE -> CircleShape
                FaceCamShape.SQUIRCLE_PILL -> RoundedCornerShape(percent = 42)
                FaceCamShape.ROUNDED_SQUARE, FaceCamShape.DOT_MATRIX -> RoundedCornerShape(percent = 22)
                FaceCamShape.LANDSCAPE_16_9, FaceCamShape.PORTRAIT_3_4 -> RoundedCornerShape(percent = 16)
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                    .size(bubbleW, bubbleH)
                    .alpha(faceCam.opacity.coerceIn(0.3f, 1f))
                    .clip(clipShape)
                    .background(Color(0xFF1A1A1A))
                    .pointerInput(faceCam.sizeDp, faceCam.edgeSnap, faceCam.magnetToCorner) {
                        detectDragGestures(
                            onDragEnd = {
                                val snappedX = when {
                                    faceCam.magnetToCorner -> if (offsetX + bubbleWPx / 2f < containerW / 2f) 16f else (containerW - bubbleWPx - 16f).coerceAtLeast(16f)
                                    faceCam.edgeSnap -> if (offsetX + bubbleWPx / 2f < containerW / 2f) 16f else (containerW - bubbleWPx - 16f).coerceAtLeast(16f)
                                    else -> offsetX.coerceIn(0f, maxX)
                                }
                                val snappedY = when {
                                    faceCam.magnetToCorner -> if (offsetY + bubbleHPx / 2f < containerH / 2f) 160f else (containerH - bubbleHPx - 160f).coerceAtLeast(160f)
                                    else -> offsetY.coerceIn(0f, maxY)
                                }
                                offsetX = snappedX
                                offsetY = snappedY
                                val xf = (snappedX / maxX).coerceIn(0f, 1f)
                                val yf = (snappedY / maxY).coerceIn(0f, 1f)
                                onUpdateFaceCam { prev ->
                                    if (isLandscape) prev.copy(landscapeXFraction = xf, landscapeYFraction = yf)
                                    else prev.copy(portraitXFraction = xf, portraitYFraction = yf)
                                }
                            }
                        ) { change, dragAmount ->
                            change.consume()
                            offsetX = (offsetX + dragAmount.x).coerceIn(0f, maxX)
                            offsetY = (offsetY + dragAmount.y).coerceIn(0f, maxY)
                        }
                    }
                    .pointerInput(faceCam.sizeDp) {
                        detectTapGestures(
                            onDoubleTap = {
                                val nextSize = if (faceCam.sizeDp < 165f) 196f else 124f
                                onUpdateFaceCam { it.copy(sizeDp = nextSize) }
                            }
                        )
                    }
            ) {
                if (hasCameraPermission) {
                    val shouldMirror = (faceCam.lens == FaceCamLens.FRONT && faceCam.mirrorFront) xor faceCam.flipHorizontal
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).apply {
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                previewViewRef = this
                            }
                        },
                        update = { view ->
                            val paint = Paint().apply {
                                colorFilter = FaceCamVisuals.buildColorFilter(faceCam.colorFilter, faceCam.brightnessBoost)
                            }
                            findInnerTexture(view)?.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = if (shouldMirror) -1f else 1f
                                rotationZ = faceCam.rotationDegrees.toFloat()
                            }
                    )
                }

                // Border overlay drawn cleanly
                val borderMode = if (faceCam.shape == FaceCamShape.DOT_MATRIX && faceCam.border == FaceCamBorder.NONE) {
                    FaceCamBorder.DOTTED
                } else faceCam.border

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = faceCam.borderThicknessDp.dp.toPx()
                    val inset = strokePx / 2f + 1.dp.toPx()
                    val cr = FaceCamVisuals.computeCornerRadiusPx(faceCam.shape, size.width.toInt(), size.height.toInt())
                    when (borderMode) {
                        FaceCamBorder.NONE -> Unit
                        FaceCamBorder.WHITE -> drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            cornerRadius = CornerRadius(cr, cr),
                            style = Stroke(width = strokePx)
                        )
                        FaceCamBorder.RED -> drawRoundRect(
                            color = NothingRed,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            cornerRadius = CornerRadius(cr, cr),
                            style = Stroke(width = strokePx)
                        )
                        FaceCamBorder.DOTTED -> drawRoundRect(
                            color = NothingRed,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            cornerRadius = CornerRadius(cr, cr),
                            style = Stroke(
                                width = strokePx,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 12f), 0f)
                            )
                        )
                    }
                    // Red corner live dot preview
                    drawCircle(
                        color = NothingRed,
                        radius = 5.dp.toPx(),
                        center = Offset(size.width - 14.dp.toPx(), 14.dp.toPx())
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 5.dp.toPx(),
                        center = Offset(size.width - 14.dp.toPx(), 14.dp.toPx()),
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                }
            }
        }
    }
}

private fun findInnerTexture(view: View): TextureView? {
    if (view is TextureView) return view
    if (view is ViewGroup) {
        for (i in 0 until view.childCount) {
            findInnerTexture(view.getChildAt(i))?.let { return it }
        }
    }
    return null
}
