package com.example.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.action.actionStartService
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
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

class LargeRecordWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = RecordingStateHolder.state.value
        val app = context.applicationContext as? NothingRecorderApp
        val settings = app?.container?.settingsRepository?.getCurrent()

        val isRecording = state is RecordingState.Recording
        val isPaused = state is RecordingState.Paused
        val isActive = isRecording || isPaused || state is RecordingState.Countdown

        val timerText = when (state) {
            is RecordingState.Recording -> FormatUtils.formatDuration(state.elapsedMs)
            is RecordingState.Paused -> FormatUtils.formatDuration(state.elapsedMs)
            is RecordingState.Countdown -> "00:0${state.secondsRemaining}"
            else -> "00:00"
        }

        val internalOn = settings?.audioSource?.capturesInternal ?: true
        val micOn = settings?.audioSource?.capturesMic ?: false
        val camOn = settings?.faceCam?.enabled ?: false

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ColorProvider(Color(0xFF000000)))
                    .cornerRadius(24.dp)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = if (isRecording) "● REC" else if (isPaused) "❚❚ PAUSED" else "NOTHING REC",
                            style = TextStyle(
                                color = ColorProvider(if (isRecording) Color(0xFFD71921) else Color(0xFF8A8A8A)),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        )
                        Text(
                            text = timerText,
                            style = TextStyle(
                                color = ColorProvider(Color.White),
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        )
                    }
                    Text(
                        text = settings?.summaryLine ?: "1080p · 60fps",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF8A8A8A)),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    )
                }

                Spacer(modifier = GlanceModifier.height(10.dp))

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val recAction = if (isActive) {
                        actionStartService(RecorderWidgetUpdater.serviceIntent(context, ScreenRecorderService.ACTION_STOP))
                    } else {
                        actionStartActivity(RecorderWidgetUpdater.startRecordIntent(context))
                    }

                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(40.dp)
                            .background(ColorProvider(if (isActive) Color(0xFFD71921) else Color(0xFF1A1A1A)))
                            .cornerRadius(20.dp)
                            .clickable(recAction),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isActive) "stop" else "record",
                            style = TextStyle(
                                color = ColorProvider(Color.White),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(8.dp))

                    val pauseAction = if (isPaused) {
                        actionStartService(RecorderWidgetUpdater.serviceIntent(context, ScreenRecorderService.ACTION_RESUME))
                    } else {
                        actionStartService(RecorderWidgetUpdater.serviceIntent(context, ScreenRecorderService.ACTION_PAUSE))
                    }

                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(40.dp)
                            .background(ColorProvider(Color(0xFF1A1A1A)))
                            .cornerRadius(20.dp)
                            .clickable(if (isActive) pauseAction else actionStartActivity(RecorderWidgetUpdater.openRecordingsIntent(context))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isPaused) "resume" else if (isRecording) "pause" else "vault",
                            style = TextStyle(
                                color = ColorProvider(Color.White),
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(8.dp))

                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(34.dp)
                            .background(ColorProvider(if (internalOn) Color(0xFF2B2B2B) else Color(0xFF111111)))
                            .cornerRadius(17.dp)
                            .clickable(actionRunCallback<ToggleInternalAudioAction>()),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (internalOn) "sys ●" else "sys ○",
                            style = TextStyle(
                                color = ColorProvider(if (internalOn) Color.White else Color(0xFF8A8A8A)),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(34.dp)
                            .background(ColorProvider(if (micOn) Color(0xFFD71921) else Color(0xFF111111)))
                            .cornerRadius(17.dp)
                            .clickable(actionRunCallback<ToggleMicAudioAction>()),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (micOn) "mic ●" else "mic ○",
                            style = TextStyle(
                                color = ColorProvider(if (micOn) Color.White else Color(0xFF8A8A8A)),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(34.dp)
                            .background(ColorProvider(if (camOn) Color(0xFFD71921) else Color(0xFF111111)))
                            .cornerRadius(17.dp)
                            .clickable(actionRunCallback<ToggleFaceCamAction>()),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (camOn) "cam ●" else "cam ○",
                            style = TextStyle(
                                color = ColorProvider(if (camOn) Color.White else Color(0xFF8A8A8A)),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        )
                    }
                }
            }
        }
    }
}

class ToggleInternalAudioAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as? NothingRecorderApp ?: return
        app.container.settingsRepository.toggleInternalAudio()
        RecorderWidgetUpdater.updateAll(context)
    }
}

class ToggleMicAudioAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as? NothingRecorderApp ?: return
        app.container.settingsRepository.toggleMicAudio()
        RecorderWidgetUpdater.updateAll(context)
    }
}

class ToggleFaceCamAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as? NothingRecorderApp ?: return
        app.container.settingsRepository.toggleFaceCam()
        if (RecordingStateHolder.isActive) {
            context.startService(
                RecorderWidgetUpdater.serviceIntent(context, ScreenRecorderService.ACTION_TOGGLE_FACE_CAM)
            )
        }
        RecorderWidgetUpdater.updateAll(context)
    }
}

class LargeRecordWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LargeRecordWidget()
}
