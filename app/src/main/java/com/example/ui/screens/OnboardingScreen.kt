package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.DotGridBackground
import com.example.ui.theme.NothingRed
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    hasNotificationPermission: Boolean,
    hasMicPermission: Boolean,
    hasOverlayPermission: Boolean,
    onRequestNotifications: () -> Unit,
    onRequestMic: () -> Unit,
    onRequestOverlay: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()

    DotGridBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("0${pagerState.currentPage + 1} / 03", style = MaterialTheme.typography.labelLarge, color = NothingRed)
                TextButton(onClick = onFinish, modifier = Modifier.testTag("onboarding_skip_btn")) {
                    Text("skip", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                when (page) {
                    0 -> OnboardingPage(
                        icon = Icons.Rounded.GraphicEq,
                        title = "FULL NATIVE CAPTURE",
                        body = "record up to native resolution at 60fps with crisp internal system audio and optional microphone mixing.",
                        actionLabel = if (hasMicPermission) "microphone granted" else "allow microphone",
                        granted = hasMicPermission,
                        onAction = onRequestMic
                    )
                    1 -> OnboardingPage(
                        icon = Icons.Rounded.Notifications,
                        title = "LIVE CONTROLS",
                        body = "notifications keep pause, resume, stop, and screenshot one tap away while your recording runs in the background.",
                        actionLabel = if (hasNotificationPermission) "notifications granted" else "allow notifications",
                        granted = hasNotificationPermission,
                        onAction = onRequestNotifications
                    )
                    else -> OnboardingPage(
                        icon = Icons.Rounded.PictureInPictureAlt,
                        title = "ALWAYS READY",
                        body = "enable the optional floating bubble for quick pause, draw, and stop controls. android asks screen capture consent per session.",
                        actionLabel = if (hasOverlayPermission) "overlay granted" else "allow overlay (optional)",
                        granted = hasOverlayPermission,
                        onAction = onRequestOverlay
                    )
                }
            }

            // Dot indicator
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) { idx ->
                    Box(
                        modifier = Modifier
                            .size(if (idx == pagerState.currentPage) 10.dp else 7.dp)
                            .background(
                                if (idx == pagerState.currentPage) NothingRed else MaterialTheme.colorScheme.outline,
                                CircleShape
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Surface(
                shape = CircleShape,
                color = if (pagerState.currentPage == 2) NothingRed else MaterialTheme.colorScheme.onBackground,
                onClick = {
                    if (pagerState.currentPage < 2) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    } else {
                        onFinish()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("onboarding_next_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (pagerState.currentPage == 2) "start recording" else "next",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (pagerState.currentPage == 2) Color.White else MaterialTheme.colorScheme.background
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingPage(
    icon: ImageVector,
    title: String,
    body: String,
    actionLabel: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(116.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                .border(1.dp, if (granted) NothingRed else MaterialTheme.colorScheme.outline, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.Check else icon,
                contentDescription = null,
                tint = if (granted) NothingRed else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(44.dp)
            )
        }
        Spacer(modifier = Modifier.height(28.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(28.dp))
        Surface(
            shape = CircleShape,
            color = if (granted) NothingRed.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, if (granted) NothingRed else MaterialTheme.colorScheme.outline),
            onClick = { if (!granted) onAction() }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (granted) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = NothingRed, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (granted) NothingRed else MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}
