package com.example.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.action.actionStartService
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.NothingRecorderApp
import com.example.data.model.RecordingState
import com.example.recorder.RecordingStateHolder
import com.example.recorder.ScreenRecorderService
import com.example.util.FormatUtils

class MediumRecordWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = RecordingStateHolder.state.value
        val app = context.applicationContext as? NothingRecorderApp
        val settings = app?.container?.settingsRepository?.getCurrent()
        val thumb = settings?.lastRecordingUri?.let { RecorderWidgetUpdater.loadLastThumbnail(context, it) }

        val isActive = state is RecordingState.Recording || state is RecordingState.Paused || state is RecordingState.Countdown
        val statusText = when (state) {
            is RecordingState.Recording -> FormatUtils.formatDuration(state.elapsedMs)
            is RecordingState.Paused -> "PAUSED ${FormatUtils.formatDuration(state.elapsedMs)}"
            is RecordingState.Countdown -> "IN ${state.secondsRemaining}s"
            else -> settings?.let { FormatUtils.formatDuration(it.lastRecordingDurationMs) } ?: "00:00"
        }
        val subtitleText = when (state) {
            is RecordingState.Recording -> "recording"
            is RecordingState.Paused -> "paused"
            else -> "tap to rec"
        }

        provideContent {
            val recAction = if (isActive) {
                actionStartService(RecorderWidgetUpdater.serviceIntent(context, ScreenRecorderService.ACTION_STOP))
            } else {
                actionStartActivity(RecorderWidgetUpdater.startRecordIntent(context))
            }

            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ColorProvider(Color(0xFF000000)))
                    .cornerRadius(24.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(40.dp)
                        .background(ColorProvider(Color(0xFF1A1A1A)))
                        .cornerRadius(20.dp)
                        .clickable(recAction),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = GlanceModifier
                            .size(if (isActive) 14.dp else 18.dp)
                            .background(ColorProvider(Color(0xFFD71921)))
                            .cornerRadius(if (isActive) 3.dp else 9.dp)
                    ) {}
                }

                Spacer(modifier = GlanceModifier.width(10.dp))

                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionStartActivity(RecorderWidgetUpdater.openRecordingsIntent(context)))
                ) {
                    Text(
                        text = statusText,
                        style = TextStyle(
                            color = ColorProvider(if (isActive) Color(0xFFD71921) else Color.White),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    )
                    Text(
                        text = subtitleText,
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF8A8A8A)),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    )
                }

                if (thumb != null) {
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Image(
                        provider = ImageProvider(thumb),
                        contentDescription = "Last recording",
                        contentScale = ContentScale.Crop,
                        modifier = GlanceModifier
                            .size(width = 48.dp, height = 36.dp)
                            .cornerRadius(8.dp)
                            .clickable(actionStartActivity(RecorderWidgetUpdater.openRecordingsIntent(context)))
                    )
                }
            }
        }
    }
}

class MediumRecordWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MediumRecordWidget()
}
