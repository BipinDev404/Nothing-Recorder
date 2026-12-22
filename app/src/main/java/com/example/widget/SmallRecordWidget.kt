package com.example.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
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
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.size
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.data.model.RecordingState
import com.example.recorder.RecordingStateHolder
import com.example.recorder.ScreenRecorderService

class SmallRecordWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = RecordingStateHolder.state.value
        val isActive = state is RecordingState.Recording || state is RecordingState.Paused || state is RecordingState.Countdown

        provideContent {
            val clickAction = if (isActive) {
                actionStartService(RecorderWidgetUpdater.serviceIntent(context, ScreenRecorderService.ACTION_STOP))
            } else {
                actionStartActivity(RecorderWidgetUpdater.startRecordIntent(context))
            }

            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ColorProvider(Color(0xFF000000)))
                    .cornerRadius(48.dp)
                    .clickable(clickAction),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(if (isActive) 22.dp else 26.dp)
                        .background(ColorProvider(Color(0xFFD71921)))
                        .cornerRadius(if (isActive) 5.dp else 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isActive) "" else "•",
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}

class SmallRecordWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SmallRecordWidget()
}
