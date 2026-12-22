package com.example.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.glance.appwidget.updateAll
import com.example.MainActivity
import com.example.NothingRecorderApp
import com.example.recorder.ScreenRecorderService

object RecorderWidgetUpdater {
    suspend fun updateAll(context: Context) {
        try { SmallRecordWidget().updateAll(context) } catch (_: Exception) {}
        try { MediumRecordWidget().updateAll(context) } catch (_: Exception) {}
        try { LargeRecordWidget().updateAll(context) } catch (_: Exception) {}
    }

    fun startRecordIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_SHORTCUT_RECORD
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

    fun openRecordingsIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_RECORDINGS
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

    fun serviceIntent(context: Context, action: String): Intent =
        ScreenRecorderService.actionIntent(context, action)

    suspend fun loadLastThumbnail(context: Context, uriStr: String): android.graphics.Bitmap? {
        if (uriStr.isBlank()) return null
        val app = context.applicationContext as? NothingRecorderApp ?: return null
        return app.container.recordingsRepository.loadThumbnail(Uri.parse(uriStr), 180, 120)
    }
}
