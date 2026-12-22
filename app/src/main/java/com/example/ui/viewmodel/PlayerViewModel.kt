package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.example.data.media.RecordingsRepository
import com.example.data.preferences.SettingsRepository
import com.example.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface TrimStatus {
    data object Idle : TrimStatus
    data object Exporting : TrimStatus
    data class Success(val fileName: String, val uri: Uri) : TrimStatus
    data class Error(val message: String) : TrimStatus
}

class PlayerViewModel(
    private val recordingsRepository: RecordingsRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _trimStatus = MutableStateFlow<TrimStatus>(TrimStatus.Idle)
    val trimStatus: StateFlow<TrimStatus> = _trimStatus.asStateFlow()

    @OptIn(UnstableApi::class)
    fun trimAndSaveVideo(
        context: Context,
        sourceUri: Uri,
        sourceName: String,
        startMs: Long,
        endMs: Long
    ) {
        if (endMs <= startMs + 300L) {
            _trimStatus.value = TrimStatus.Error("select a clip longer than 0.3s")
            return
        }

        _trimStatus.value = TrimStatus.Exporting
        val tempOut = File(context.cacheDir, "trim_temp_${System.currentTimeMillis()}.mp4")
        val clippedItem = MediaItem.Builder()
            .setUri(sourceUri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs)
                    .setEndPositionMs(endMs)
                    .build()
            )
            .build()

        val transformer = Transformer.Builder(context)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    viewModelScope.launch {
                        val saved = moveTempToMediaStore(tempOut, sourceName, endMs - startMs)
                        if (saved != null) {
                            _trimStatus.value = TrimStatus.Success(saved.first, saved.second)
                        } else {
                            _trimStatus.value = TrimStatus.Error("failed saving trimmed file")
                        }
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    tempOut.delete()
                    _trimStatus.value = TrimStatus.Error(
                        exportException.message ?: "trim export failed"
                    )
                }
            })
            .build()

        transformer.start(clippedItem, tempOut.absolutePath)
    }

    private suspend fun moveTempToMediaStore(
        tempFile: File,
        originalName: String,
        durationMs: Long
    ): Pair<String, Uri>? = withContext(Dispatchers.IO) {
        try {
            val folder = settingsRepository.getCurrent().saveFolderName
            val outName = FormatUtils.generateTrimmedFileName(originalName)
            val entry = recordingsRepository.createVideoOutputEntry(outName, folder) ?: return@withContext null
            entry.second.use { pfd ->
                java.io.FileOutputStream(pfd.fileDescriptor).use { out ->
                    tempFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                }
            }
            recordingsRepository.finalizeVideoEntry(entry.first, durationMs)
            tempFile.delete()
            Pair(outName, entry.first)
        } catch (_: Exception) {
            tempFile.delete()
            null
        }
    }

    fun resetTrimStatus() {
        _trimStatus.value = TrimStatus.Idle
    }

    class Factory(
        private val recordingsRepository: RecordingsRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            PlayerViewModel(recordingsRepository, settingsRepository) as T
    }
}
