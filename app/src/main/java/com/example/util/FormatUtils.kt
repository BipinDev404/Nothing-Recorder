package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object FormatUtils {
    private val fileNameFormat = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US)
    private val displayDateFormat = SimpleDateFormat("dd MMM · HH:mm", Locale.US)

    fun generateVideoFileName(): String = "NR_${fileNameFormat.format(Date())}.mp4"

    fun generateTrimmedFileName(originalName: String): String {
        val base = originalName.removeSuffix(".mp4")
        return "${base}_trim_${SimpleDateFormat("HHmmss", Locale.US).format(Date())}.mp4"
    }

    fun generateScreenshotFileName(): String = "NS_${fileNameFormat.format(Date())}.png"

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = TimeUnit.SECONDS.toHours(totalSeconds)
        val minutes = TimeUnit.SECONDS.toMinutes(totalSeconds) % 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatDate(epochSeconds: Long): String {
        if (epochSeconds <= 0L) return "--"
        return displayDateFormat.format(Date(epochSeconds * 1000L))
    }

    /** Ensures width/height are even integers required by H.264 / HEVC hardware encoders. */
    fun makeEven(value: Int): Int = if (value % 2 == 0) value else value - 1
}
