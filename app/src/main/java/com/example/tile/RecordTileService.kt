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

class RecordTileService : TileService() {

    companion object {
        fun requestUpdate(context: Context) {
            try {
                requestListeningState(
                    context,
                    ComponentName(context, RecordTileService::class.java)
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
            startService(ScreenRecorderService.actionIntent(this, ScreenRecorderService.ACTION_STOP))
        } else {
            val intent = Intent(this, MainActivity::class.java).apply {
                action = MainActivity.ACTION_SHORTCUT_RECORD
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            launchActivityFromTile(intent)
        }
        syncTile()
    }

    private fun launchActivityFromTile(intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(
                this,
                101,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        when (val st = RecordingStateHolder.state.value) {
            is RecordingState.Recording -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = "Recording"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = FormatUtils.formatDuration(st.elapsedMs)
                }
            }
            is RecordingState.Paused -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = "Paused"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = FormatUtils.formatDuration(st.elapsedMs)
                }
            }
            is RecordingState.Countdown -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = "Starting"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "${st.secondsRemaining}s"
                }
            }
            is RecordingState.Saving -> {
                tile.state = Tile.STATE_UNAVAILABLE
                tile.label = "Saving"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "please wait"
                }
            }
            else -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = "Record"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "tap to start"
                }
            }
        }
        tile.updateTile()
    }
}
