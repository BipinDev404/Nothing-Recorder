package com.example.ui.navigation

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.RecordingState
import com.example.ui.components.CountdownOverlay
import com.example.ui.screens.DeviceCapabilitiesScreen
import com.example.ui.screens.FaceCamBottomSheet
import com.example.ui.screens.FaceCamPreviewScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.RecordingsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.NothingRed
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.PlayerViewModel
import com.example.ui.viewmodel.RecordingsViewModel
import com.example.ui.viewmodel.SettingsViewModel
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val RECORDINGS = "recordings"
    const val SETTINGS = "settings"
    const val CAPABILITIES = "capabilities"
    const val FACE_CAM_PREVIEW = "face_cam_preview"
    const val PLAYER = "player/{uri}/{title}"

    fun player(uri: Uri, title: String): String {
        val encUri = URLEncoder.encode(uri.toString(), StandardCharsets.UTF_8.name())
        val encTitle = URLEncoder.encode(title, StandardCharsets.UTF_8.name())
        return "player/$encUri/$encTitle"
    }
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private val bottomTabs = listOf(
    BottomNavTab(Routes.HOME, "record", Icons.Rounded.RadioButtonChecked, "nav_home"),
    BottomNavTab(Routes.RECORDINGS, "vault", Icons.Rounded.VideoLibrary, "nav_recordings"),
    BottomNavTab(Routes.SETTINGS, "config", Icons.Rounded.Tune, "nav_settings")
)

@Composable
fun NothingRecorderNavHost(
    homeViewModel: HomeViewModel,
    recordingsViewModel: RecordingsViewModel,
    playerViewModel: PlayerViewModel,
    settingsViewModel: SettingsViewModel,
    openRecordingsSignal: Int,
    hasNotificationPermission: Boolean,
    hasMicPermission: Boolean,
    hasCameraPermission: Boolean,
    hasOverlayPermission: Boolean,
    onRequestNotifications: () -> Unit,
    onRequestMic: () -> Unit,
    onRequestCamera: () -> Unit,
    onRequestOverlay: () -> Unit,
    onStartOrStopRecording: () -> Unit,
    onPauseResumeRecording: () -> Unit,
    onCancelCountdown: () -> Unit,
    onScreenshot: () -> Unit,
    onToggleOverlay: () -> Unit,
    onShareIntent: (android.content.Intent) -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val settings by homeViewModel.settings.collectAsStateWithLifecycle()
    val recordingState by homeViewModel.recordingState.collectAsStateWithLifecycle()
    val isOverlayVisible by homeViewModel.isOverlayVisible.collectAsStateWithLifecycle()
    val faceCamError by homeViewModel.faceCamError.collectAsStateWithLifecycle()
    val recordingsState by recordingsViewModel.uiState.collectAsStateWithLifecycle()
    val capabilities by settingsViewModel.capabilities.collectAsStateWithLifecycle()
    val audioTestMessage by settingsViewModel.audioTestMessage.collectAsStateWithLifecycle()
    val installedApps by settingsViewModel.installedApps.collectAsStateWithLifecycle()
    val trimStatus by playerViewModel.trimStatus.collectAsStateWithLifecycle()

    var showFaceCamSheet by remember { mutableStateOf(false) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val startDestination = remember(settings.onboardingCompleted) {
        if (settings.onboardingCompleted) Routes.HOME else Routes.ONBOARDING
    }

    // Track whether we already routed past onboarding once
    var onboardingDismissed by remember { mutableStateOf(settings.onboardingCompleted) }

    LaunchedEffect(openRecordingsSignal) {
        if (openRecordingsSignal > 0) {
            recordingsViewModel.refresh()
            navController.navigate(Routes.RECORDINGS) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
            }
        }
    }

    val showBottomBar = currentRoute in setOf(Routes.HOME, Routes.RECORDINGS, Routes.SETTINGS)

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showBottomBar) {
                    NothingBottomBar(
                        currentRoute = currentRoute,
                        isRecording = recordingState is RecordingState.Recording,
                        onNavigate = { route ->
                            if (route == Routes.RECORDINGS) recordingsViewModel.refresh()
                            navController.navigate(route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                composable(Routes.ONBOARDING) {
                    OnboardingScreen(
                        hasNotificationPermission = hasNotificationPermission,
                        hasMicPermission = hasMicPermission,
                        hasOverlayPermission = hasOverlayPermission,
                        onRequestNotifications = onRequestNotifications,
                        onRequestMic = onRequestMic,
                        onRequestOverlay = onRequestOverlay,
                        onFinish = {
                            onboardingDismissed = true
                            homeViewModel.completeOnboarding()
                            navController.navigate(Routes.HOME) {
                                popUpTo(Routes.ONBOARDING) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.HOME) {
                    HomeScreen(
                        settings = settings,
                        recordingState = recordingState,
                        isOverlayVisible = isOverlayVisible,
                        onRecordClick = onStartOrStopRecording,
                        onPauseResumeClick = onPauseResumeRecording,
                        onScreenshotClick = onScreenshot,
                        onToggleInternalAudio = { homeViewModel.toggleInternalAudio(context) },
                        onToggleMicAudio = {
                            if (!settings.audioSource.capturesMic && !hasMicPermission) {
                                onRequestMic()
                            }
                            homeViewModel.toggleMicAudio(context)
                        },
                        onToggleShowTouches = { homeViewModel.toggleShowTouches(context) },
                        onToggleFaceCam = {
                            if (!settings.faceCam.enabled) {
                                if (!hasCameraPermission) onRequestCamera()
                                if (!hasOverlayPermission) onRequestOverlay()
                            }
                            homeViewModel.toggleFaceCam(context)
                        },
                        onOpenFaceCamSheet = { showFaceCamSheet = true },
                        onCycleCountdown = { homeViewModel.cycleCountdown(context) },
                        onApplyPreset = { homeViewModel.applyPreset(context, it) },
                        onToggleOverlay = onToggleOverlay,
                        onOpenRecordings = {
                            recordingsViewModel.refresh()
                            navController.navigate(Routes.RECORDINGS)
                        },
                        faceCamError = faceCamError,
                        onDismissFaceCamError = homeViewModel::clearFaceCamError
                    )
                }

                composable(Routes.RECORDINGS) {
                    RecordingsScreen(
                        state = recordingsState,
                        loadThumbnail = { uri -> recordingsViewModel.loadThumbnail(uri) },
                        onOpenRecording = { item ->
                            navController.navigate(Routes.player(item.uri, item.displayName))
                        },
                        onSearchChange = recordingsViewModel::updateSearch,
                        onSortChange = recordingsViewModel::updateSort,
                        onToggleLayout = recordingsViewModel::toggleLayout,
                        onToggleSelection = recordingsViewModel::toggleSelection,
                        onClearSelection = recordingsViewModel::clearSelection,
                        onShareSelected = {
                            recordingsViewModel.buildShareIntent()?.let(onShareIntent)
                        },
                        onDeleteSelected = recordingsViewModel::deleteSelected,
                        onRenameSelected = recordingsViewModel::renameSelected,
                        onClearMessage = recordingsViewModel::clearMessage
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        settings = settings,
                        supportsHevc = capabilities.supportsHevc,
                        audioTestMessage = audioTestMessage,
                        installedApps = installedApps,
                        onUpdateSettings = { transform -> settingsViewModel.updateSettings(context, transform) },
                        onTestInternalAudio = { settingsViewModel.testInternalAudio(context) },
                        onClearAudioTest = settingsViewModel::clearAudioTestMessage,
                        onOpenCapabilities = {
                            settingsViewModel.refreshCapabilities(context)
                            navController.navigate(Routes.CAPABILITIES)
                        },
                        onRequestOverlayPermission = onRequestOverlay,
                        onRequestCameraPermission = onRequestCamera,
                        onOpenFaceCamSheet = { showFaceCamSheet = true },
                        onOpenFaceCamPreview = { navController.navigate(Routes.FACE_CAM_PREVIEW) },
                        onLoadInstalledApps = settingsViewModel::loadInstalledApps,
                        onToggleAutoStartApp = settingsViewModel::toggleAutoStartApp
                    )
                }

                composable(Routes.CAPABILITIES) {
                    DeviceCapabilitiesScreen(
                        capabilities = capabilities,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.FACE_CAM_PREVIEW) {
                    FaceCamPreviewScreen(
                        faceCam = settings.faceCam,
                        hasCameraPermission = hasCameraPermission,
                        onRequestCameraPermission = onRequestCamera,
                        onUpdateFaceCam = { transform -> homeViewModel.updateFaceCam(context, transform) },
                        onOpenCustomizeSheet = { showFaceCamSheet = true },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.PLAYER,
                    arguments = listOf(
                        navArgument("uri") { type = NavType.StringType },
                        navArgument("title") { type = NavType.StringType }
                    )
                ) { entry ->
                    val rawUri = entry.arguments?.getString("uri").orEmpty()
                    val rawTitle = entry.arguments?.getString("title").orEmpty()
                    val decodedUri = Uri.parse(URLDecoder.decode(rawUri, StandardCharsets.UTF_8.name()))
                    val decodedTitle = URLDecoder.decode(rawTitle, StandardCharsets.UTF_8.name())

                    PlayerScreen(
                        uri = decodedUri,
                        title = decodedTitle,
                        trimStatus = trimStatus,
                        onBack = {
                            playerViewModel.resetTrimStatus()
                            navController.popBackStack()
                        },
                        onTrimSave = { startMs, endMs ->
                            playerViewModel.trimAndSaveVideo(context, decodedUri, decodedTitle, startMs, endMs)
                        },
                        onResetTrimStatus = {
                            playerViewModel.resetTrimStatus()
                            recordingsViewModel.refresh()
                        }
                    )
                }
            }
        }

        // Full-screen dot-matrix countdown overlay
        val countdown = recordingState as? RecordingState.Countdown
        if (countdown != null) {
            CountdownOverlay(
                secondsRemaining = countdown.secondsRemaining,
                onCancel = onCancelCountdown
            )
        }

        if (showFaceCamSheet) {
            FaceCamBottomSheet(
                faceCam = settings.faceCam,
                hasCameraPermission = hasCameraPermission,
                hasOverlayPermission = hasOverlayPermission,
                onUpdate = { transform -> homeViewModel.updateFaceCam(context, transform) },
                onRequestCameraPermission = onRequestCamera,
                onRequestOverlayPermission = onRequestOverlay,
                onOpenPreviewMode = {
                    showFaceCamSheet = false
                    navController.navigate(Routes.FACE_CAM_PREVIEW)
                },
                onDismiss = { showFaceCamSheet = false }
            )
        }
    }
}

@Composable
private fun NothingBottomBar(
    currentRoute: String?,
    isRecording: Boolean,
    onNavigate: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                bottomTabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    val tint = when {
                        selected && tab.route == Routes.HOME && isRecording -> NothingRed
                        selected -> MaterialTheme.colorScheme.background
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val bg = when {
                        selected && tab.route == Routes.HOME && isRecording -> NothingRed.copy(alpha = 0.16f)
                        selected -> MaterialTheme.colorScheme.onBackground
                        else -> Color.Transparent
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(bg, CircleShape)
                            .clickable { onNavigate(tab.route) }
                            .testTag(tab.testTag),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = tint
                        )
                    }
                }
            }
        }
    }
}
