package com.example.tile

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.MainActivity
import com.example.data.model.RecordingState
import com.example.recorder.RecordingStateHolder
import com.example.recorder.ScreenRecorderService
import com.example.util.FormatUtils

class RecordFaceCamTileService : TileService() {

    companion object {
        fun requestUpdate(context: Context) {
            try {
                requestListeningState(
                    context,
                    ComponentName(context, RecordFaceCamTileService::class.java)
                )
            } catch (_: Exception) {}
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        if (RecordingStateHolder.isActive) {
            startService(ScreenRecorderService.actionIntent(this, ScreenRecorderService.ACTION_TOGGLE_FACE_CAM))
        } else {
            val intent = Intent(this, MainActivity::class.java).apply {
                action = MainActivity.ACTION_SHORTCUT_RECORD_FACE_CAM
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pending = PendingIntent.getActivity(
                    this,
                    103,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pending)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
        syncTile()
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        val camOn = RecordingStateHolder.isFaceCamVisible.value
        when (val st = RecordingStateHolder.state.value) {
            is RecordingState.Recording -> {
                tile.state = if (camOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                tile.label = if (camOn) "Cam live" else "Show cam"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = FormatUtils.formatDuration(st.elapsedMs)
                }
            }
            is RecordingState.Paused -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = "Paused"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = FormatUtils.formatDuration(st.elapsedMs)
                }
            }
            else -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = "Record + cam"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "face overlay"
                }
            }
        }
        tile.updateTile()
    }
}
