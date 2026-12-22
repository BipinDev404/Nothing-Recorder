package com.example.data.media

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Size
import com.example.data.model.InstalledAppItem
import com.example.data.model.RecordingItem
import com.example.data.model.SortOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * MediaStore-backed repository (scoped storage, Movies/<folderName>).
 * MediaStore is the single source of truth for saved recordings.
 */
class RecordingsRepository(private val context: Context) {

    fun createVideoOutputEntry(fileName: String, folderName: String): Pair<Uri, android.os.ParcelFileDescriptor>? {
        val resolver = context.contentResolver
        val relativePath = "${Environment.DIRECTORY_MOVIES}/${folderName.ifBlank { "NothingRecorder" }}"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, relativePath)
            put(MediaStore.Video.Media.IS_PENDING, 1)
            put(MediaStore.Video.Media.DATE_ADDED, System.currentTimeMillis() / 1000L)
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        val pfd = resolver.openFileDescriptor(uri, "rw")
        if (pfd == null) {
            resolver.delete(uri, null, null)
            return null
        }
        return Pair(uri, pfd)
    }

    fun finalizeVideoEntry(uri: Uri, durationMs: Long): Long {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.IS_PENDING, 0)
            put(MediaStore.Video.Media.DURATION, durationMs)
        }
        resolver.update(uri, values, null, null)
        return try {
            resolver.query(uri, arrayOf(MediaStore.Video.Media.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getLong(0) else 0L
            } ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    fun discardVideoEntry(uri: Uri) {
        try {
            context.contentResolver.delete(uri, null, null)
        } catch (_: Exception) {}
    }

    fun saveScreenshot(bitmap: Bitmap, fileName: String, folderName: String): Uri? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$folderName")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            uri
        } catch (_: Exception) {
            resolver.delete(uri, null, null)
            null
        }
    }

    suspend fun loadRecordings(
        folderName: String,
        query: String = "",
        sortOrder: SortOrder = SortOrder.NEWEST
    ): List<RecordingItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<RecordingItem>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.RELATIVE_PATH
        )

        val selection = "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?"
        val selectionArgs = arrayOf("%${folderName.ifBlank { "NothingRecorder" }}%")

        try {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.RELATIVE_PATH)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: "NR_video.mp4"
                    if (query.isNotBlank() && !name.contains(query, ignoreCase = true)) continue
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    items.add(
                        RecordingItem(
                            id = id,
                            uri = uri,
                            displayName = name,
                            durationMs = cursor.getLong(durCol),
                            sizeBytes = cursor.getLong(sizeCol),
                            dateAddedSec = cursor.getLong(dateCol),
                            width = cursor.getInt(wCol),
                            height = cursor.getInt(hCol),
                            relativePath = cursor.getString(pathCol) ?: ""
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Gracefully return empty list if storage query is restricted
        }

        when (sortOrder) {
            SortOrder.NEWEST -> items.sortedByDescending { it.dateAddedSec }
            SortOrder.OLDEST -> items.sortedBy { it.dateAddedSec }
            SortOrder.LARGEST -> items.sortedByDescending { it.sizeBytes }
            SortOrder.LONGEST -> items.sortedByDescending { it.durationMs }
            SortOrder.NAME -> items.sortedBy { it.displayName.lowercase() }
        }
    }

    suspend fun loadThumbnail(uri: Uri, width: Int = 360, height: Int = 240): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                context.contentResolver.loadThumbnail(uri, Size(width, height), null)
            } catch (_: Exception) {
                null
            }
        }

    suspend fun renameRecording(uri: Uri, newName: String): Boolean = withContext(Dispatchers.IO) {
        val cleanName = newName.trim().let {
            if (it.endsWith(".mp4", ignoreCase = true)) it else "$it.mp4"
        }
        return@withContext try {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, cleanName)
            }
            context.contentResolver.update(uri, values, null, null) > 0
        } catch (_: Exception) {
            false
        }
    }

    suspend fun deleteRecordings(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        var count = 0
        for (uri in uris) {
            try {
                count += context.contentResolver.delete(uri, null, null)
            } catch (_: Exception) {}
        }
        count
    }

    fun buildShareIntent(uris: List<Uri>): Intent? {
        if (uris.isEmpty()) return null
        return if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "video/mp4"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    suspend fun queryLaunchableApps(): List<InstalledAppItem> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        resolved.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName) return@mapNotNull null
            InstalledAppItem(
                packageName = pkg,
                label = info.loadLabel(pm).toString()
            )
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }
}
