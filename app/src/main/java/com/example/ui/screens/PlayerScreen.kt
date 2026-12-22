package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Forward5
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.ui.theme.NothingRed
import com.example.ui.viewmodel.TrimStatus
import com.example.util.FormatUtils
import kotlinx.coroutines.delay

@Composable
fun PlayerScreen(
    uri: Uri,
    title: String,
    trimStatus: TrimStatus,
    onBack: () -> Unit,
    onTrimSave: (startMs: Long, endMs: Long) -> Unit,
    onResetTrimStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val speeds = remember { listOf(0.5f, 1.0f, 1.5f, 2.0f) }

    var isPlaying by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var totalDurMs by remember { mutableLongStateOf(1L) }
    var selectedSpeed by remember { mutableFloatStateOf(1.0f) }
    var trimMode by remember { mutableStateOf(false) }
    var trimStartFraction by remember { mutableFloatStateOf(0f) }
    var trimEndFraction by remember { mutableFloatStateOf(1f) }

    val exoPlayer = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            playWhenReady = true
            repeatMode = Player.REPEAT_MODE_ONE
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    totalDurMs = exoPlayer.duration.coerceAtLeast(1L)
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer, isPlaying) {
        while (true) {
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (exoPlayer.duration > 0) totalDurMs = exoPlayer.duration
            delay(200L)
        }
    }

    LaunchedEffect(trimStatus) {
        if (trimStatus is TrimStatus.Success) {
            delay(2800L)
            onResetTrimStatus()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("player_back_btn")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { trimMode = !trimMode },
                modifier = Modifier.testTag("player_trim_toggle")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCut,
                    contentDescription = "Trim clip",
                    tint = if (trimMode) NothingRed else Color.White
                )
            }
            IconButton(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "video/mp4"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "share recording"))
                },
                modifier = Modifier.testTag("player_share_btn")
            ) {
                Icon(Icons.Rounded.Share, contentDescription = "Share recording", tint = Color.White)
            }
        }

        // Video Viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Controls Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A0A0A))
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Trim tool
            AnimatedVisibility(visible = trimMode) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1A1A1A), RoundedCornerShape(18.dp))
                        .padding(12.dp)
                ) {
                    val startMs = (trimStartFraction * totalDurMs).toLong()
                    val endMs = (trimEndFraction * totalDurMs).toLong()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "trim · ${FormatUtils.formatDuration(startMs)} → ${FormatUtils.formatDuration(endMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                        Text(
                            text = FormatUtils.formatDuration((endMs - startMs).coerceAtLeast(0L)),
                            style = MaterialTheme.typography.labelMedium,
                            color = NothingRed
                        )
                    }
                    RangeSlider(
                        value = trimStartFraction..trimEndFraction,
                        onValueChange = { range ->
                            trimStartFraction = range.start
                            trimEndFraction = range.endInclusive.coerceAtLeast(range.start + 0.02f)
                            exoPlayer.seekTo((range.start * totalDurMs).toLong())
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = NothingRed,
                            inactiveTrackColor = Color(0xFF2B2B2B)
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (trimStatus) {
                                is TrimStatus.Idle -> "saves a new copy via media3"
                                is TrimStatus.Exporting -> "exporting clip..."
                                is TrimStatus.Success -> "saved ${trimStatus.fileName}"
                                is TrimStatus.Error -> trimStatus.message
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (trimStatus is TrimStatus.Error) NothingRed else Color(0xFF8A8A8A),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = NothingRed,
                            onClick = {
                                if (trimStatus !is TrimStatus.Exporting) {
                                    onTrimSave(startMs, endMs)
                                }
                            },
                            modifier = Modifier.testTag("save_trim_button")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (trimStatus is TrimStatus.Exporting) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Text(
                                        text = "save copy",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            // Timeline scrubber
            val posFraction = (currentPosMs.toFloat() / totalDurMs.toFloat()).coerceIn(0f, 1f)
            Slider(
                value = posFraction,
                onValueChange = { f ->
                    val target = (f * totalDurMs).toLong()
                    currentPosMs = target
                    exoPlayer.seekTo(target)
                },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = NothingRed,
                    inactiveTrackColor = Color(0xFF2B2B2B)
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(FormatUtils.formatDuration(currentPosMs), style = MaterialTheme.typography.labelSmall, color = Color(0xFF8A8A8A))
                Text(FormatUtils.formatDuration(totalDurMs), style = MaterialTheme.typography.labelSmall, color = Color(0xFF8A8A8A))
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Transport + Speed row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { exoPlayer.seekTo((currentPosMs - 5000L).coerceAtLeast(0L)) }) {
                        Icon(Icons.Rounded.Replay5, contentDescription = "Back 5s", tint = Color.White)
                    }
                    Surface(
                        shape = CircleShape,
                        color = NothingRed,
                        onClick = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("player_play_pause_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play or pause",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    IconButton(onClick = { exoPlayer.seekTo((currentPosMs + 5000L).coerceAtMost(totalDurMs)) }) {
                        Icon(Icons.Rounded.Forward5, contentDescription = "Forward 5s", tint = Color.White)
                    }
                }

                // Speed pills
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    speeds.forEach { sp ->
                        val active = selectedSpeed == sp
                        Surface(
                            shape = CircleShape,
                            color = if (active) Color.White else Color(0xFF1A1A1A),
                            border = BorderStroke(1.dp, if (active) Color.White else Color(0xFF2B2B2B)),
                            onClick = {
                                selectedSpeed = sp
                                exoPlayer.setPlaybackSpeed(sp)
                            }
                        ) {
                            Text(
                                text = "${sp}x",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) Color.Black else Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
