package com.example.util

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.util.Pair as AndroidPair
import com.example.data.model.FaceCamFilter
import com.example.data.model.FaceCamShape
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object FaceCamVisuals {

    private val fileNameFormat = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US)

    fun generateFaceCamFileName(): String = "NR_FACE_${fileNameFormat.format(Date())}.mp4"

    /** Returns (widthDp, heightDp) for the chosen face-cam shape based on base sizeDp. */
    fun computeSizeDp(shape: FaceCamShape, baseSizeDp: Float): Pair<Float, Float> {
        val base = baseSizeDp.coerceIn(80f, 240f)
        return when (shape) {
            FaceCamShape.CIRCLE -> base to base
            FaceCamShape.ROUNDED_SQUARE -> base to base
            FaceCamShape.DOT_MATRIX -> base to base
            FaceCamShape.LANDSCAPE_16_9 -> (base * 1.35f) to (base * 1.35f * 9f / 16f)
            FaceCamShape.PORTRAIT_3_4 -> (base * 0.85f) to (base * 0.85f * 4f / 3f)
            FaceCamShape.SQUIRCLE_PILL -> (base * 1.15f) to (base * 0.82f)
        }
    }

    /** Corner radius in pixels for ViewOutlineProvider clipping. */
    fun computeCornerRadiusPx(shape: FaceCamShape, w: Int, h: Int): Float {
        val minDim = minOf(w, h).toFloat()
        return when (shape) {
            FaceCamShape.CIRCLE -> minDim / 2f
            FaceCamShape.SQUIRCLE_PILL -> minDim * 0.42f
            FaceCamShape.ROUNDED_SQUARE, FaceCamShape.DOT_MATRIX -> minDim * 0.22f
            FaceCamShape.LANDSCAPE_16_9, FaceCamShape.PORTRAIT_3_4 -> minDim * 0.16f
        }
    }

    /** Builds a combined ColorMatrix for beauty brightness boost and stylized filters. */
    fun buildColorMatrix(filter: FaceCamFilter, brightnessBoost: Float): ColorMatrix {
        val matrix = ColorMatrix()

        when (filter) {
            FaceCamFilter.NONE -> Unit
            FaceCamFilter.MONO -> matrix.setSaturation(0f)
            FaceCamFilter.WARM -> {
                matrix.set(
                    floatArrayOf(
                        1.10f, 0f, 0f, 0f, 10f,
                        0f, 1.02f, 0f, 0f, 4f,
                        0f, 0f, 0.90f, 0f, -6f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
            FaceCamFilter.COOL -> {
                matrix.set(
                    floatArrayOf(
                        0.92f, 0f, 0f, 0f, -6f,
                        0f, 1.00f, 0f, 0f, 2f,
                        0f, 0f, 1.12f, 0f, 10f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
            FaceCamFilter.CONTRAST -> {
                val c = 1.22f
                val t = (-0.5f * c + 0.5f) * 255f
                matrix.set(
                    floatArrayOf(
                        c, 0f, 0f, 0f, t,
                        0f, c, 0f, 0f, t,
                        0f, 0f, c, 0f, t,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
        }

        val shift = (brightnessBoost * 160f).roundToInt().toFloat()
        if (shift != 0f) {
            val brightMatrix = ColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, shift,
                    0f, 1f, 0f, 0f, shift,
                    0f, 0f, 1f, 0f, shift,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            matrix.postConcat(brightMatrix)
        }
        return matrix
    }

    fun buildColorFilter(filter: FaceCamFilter, brightnessBoost: Float): ColorMatrixColorFilter =
        ColorMatrixColorFilter(buildColorMatrix(filter, brightnessBoost))

    fun cornerFraction(cornerIndex: Int): AndroidPair<Float, Float> = when (cornerIndex) {
        0 -> AndroidPair(0.06f, 0.14f)
        1 -> AndroidPair(0.94f, 0.14f)
        2 -> AndroidPair(0.06f, 0.80f)
        else -> AndroidPair(0.94f, 0.80f)
    }
}
