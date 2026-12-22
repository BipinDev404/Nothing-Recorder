package com.example.recorder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.util.FormatUtils

object RecorderNotificationHelper {
    const val CHANNEL_RECORDING = "nothing_recorder_active"
    const val CHANNEL_ALERTS = "nothing_recorder_alerts"

    const val NOTIFICATION_ID_RECORDING = 1001
    const val NOTIFICATION_ID_SAVED = 1002
    const val NOTIFICATION_ID_ALERT = 1003

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return

        val recordingChannel = NotificationChannel(
            CHANNEL_RECORDING,
            context.getString(R.string.notif_channel_recording),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notif_channel_recording_desc)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }

        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS,
            context.getString(R.string.notif_channel_alerts),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_alerts_desc)
        }

        nm.createNotificationChannel(recordingChannel)
        nm.createNotificationChannel(alertsChannel)
    }

    private fun openAppIntent(context: Context, destination: String? = null): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (destination != null) {
                action = destination
            }
        }
        return PendingIntent.getActivity(
            context,
            destination?.hashCode() ?: 0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun serviceActionIntent(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, ScreenRecorderService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun buildRecordingNotification(
        context: Context,
        isPaused: Boolean,
        elapsedMs: Long,
        statusSubtitle: String? = null
    ): Notification {
        val contentText = statusSubtitle ?: if (isPaused) {
            "paused · ${FormatUtils.formatDuration(elapsedMs)}"
        } else {
            "recording screen · tap to open"
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_RECORDING)
            .setSmallIcon(R.drawable.ic_notif_record)
            .setContentTitle(if (isPaused) "nothing recorder · paused" else "nothing recorder · live")
            .setContentText(contentText)
            .setColor(0xFFD71921.toInt())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent(context))

        if (!isPaused) {
            builder.setUsesChronometer(true)
                .setWhen(System.currentTimeMillis() - elapsedMs)
                .setShowWhen(true)
        } else {
            builder.setUsesChronometer(false)
                .setShowWhen(false)
        }

        if (isPaused) {
            builder.addAction(
                0,
                context.getString(R.string.action_resume),
                serviceActionIntent(context, ScreenRecorderService.ACTION_RESUME, 11)
            )
        } else {
            builder.addAction(
                0,
                context.getString(R.string.action_pause),
                serviceActionIntent(context, ScreenRecorderService.ACTION_PAUSE, 12)
            )
        }

        builder.addAction(
            0,
            context.getString(R.string.action_stop),
            serviceActionIntent(context, ScreenRecorderService.ACTION_STOP, 13)
        )

        builder.addAction(
            0,
            context.getString(R.string.action_screenshot),
            serviceActionIntent(context, ScreenRecorderService.ACTION_SCREENSHOT, 14)
        )

        builder.addAction(
            0,
            context.getString(R.string.action_face_cam),
            serviceActionIntent(context, ScreenRecorderService.ACTION_TOGGLE_FACE_CAM, 16)
        )

        return builder.build()
    }

    fun buildCountdownNotification(context: Context, secondsLeft: Int): Notification {
        return NotificationCompat.Builder(context, CHANNEL_RECORDING)
            .setSmallIcon(R.drawable.ic_notif_record)
            .setContentTitle("nothing recorder")
            .setContentText("starting in ${secondsLeft}s")
            .setColor(0xFFD71921.toInt())
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openAppIntent(context))
            .addAction(
                0,
                context.getString(R.string.action_stop),
                serviceActionIntent(context, ScreenRecorderService.ACTION_STOP, 15)
            )
            .build()
    }

    fun showSavedNotification(
        context: Context,
        uri: Uri?,
        fileName: String,
        durationMs: Long,
        sizeBytes: Long
    ) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val builder = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notif_record)
            .setContentTitle("recording saved")
            .setContentText("${FormatUtils.formatDuration(durationMs)} · ${FormatUtils.formatFileSize(sizeBytes)} · $fileName")
            .setColor(0xFFD71921.toInt())
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, MainActivity.ACTION_OPEN_RECORDINGS))

        if (uri != null) {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val sharePending = PendingIntent.getActivity(
                context,
                21,
                Intent.createChooser(shareIntent, "share recording"),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, context.getString(R.string.action_share), sharePending)
        }

        nm.notify(NOTIFICATION_ID_SAVED, builder.build())
    }

    fun showAlertNotification(context: Context, title: String, message: String) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val notif = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notif_record)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setColor(0xFFD71921.toInt())
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
            .build()
        nm.notify(NOTIFICATION_ID_ALERT + (SystemClock.uptimeMillis() % 100).toInt(), notif)
    }
}
