package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.RecordingState
import com.example.overlay.FloatingOverlayService
import com.example.recorder.RecordingStateHolder
import com.example.recorder.ScreenRecorderService
import com.example.ui.navigation.NothingRecorderNavHost
import com.example.ui.theme.NothingRecorderTheme
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.PlayerViewModel
import com.example.ui.viewmodel.RecordingsViewModel
import com.example.ui.viewmodel.SettingsViewModel

class MainActivity : ComponentActivity() {

    companion object {
        const val ACTION_SHORTCUT_RECORD = "com.example.action.SHORTCUT_RECORD"
        const val ACTION_SHORTCUT_RECORD_MIC = "com.example.action.SHORTCUT_RECORD_MIC"
        const val ACTION_SHORTCUT_RECORD_FACE_CAM = "com.example.action.SHORTCUT_RECORD_FACE_CAM"
        const val ACTION_OPEN_RECORDINGS = "com.example.action.SHORTCUT_RECORDINGS"
    }

    private lateinit var homeViewModel: HomeViewModel
    private lateinit var recordingsViewModel: RecordingsViewModel
    private lateinit var playerViewModel: PlayerViewModel
    private lateinit var settingsViewModel: SettingsViewModel

    private var hasNotificationPermission by mutableStateOf(false)
    private var hasMicPermission by mutableStateOf(false)
    private var hasCameraPermission by mutableStateOf(false)
    private var hasOverlayPermission by mutableStateOf(false)
    private var openRecordingsSignal by mutableIntStateOf(0)

    private var pendingForceMic = false
    private var pendingForceFaceCam = false
    private var pendingSkipCountdown = false

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    private val screenCaptureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val startIntent = ScreenRecorderService.startIntent(
                context = this,
                resultCode = result.resultCode,
                data = result.data!!,
                forceMic = pendingForceMic,
                forceFaceCam = pendingForceFaceCam,
                skipCountdown = pendingSkipCountdown
            )
            ContextCompat.startForegroundService(this, startIntent)
            if (homeViewModel.settings.value.hideAppFromRecording) {
                moveTaskToBack(true)
            }
        }
        pendingForceMic = false
        pendingForceFaceCam = false
        pendingSkipCountdown = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as NothingRecorderApp
        homeViewModel = ViewModelProvider(
            this,
            HomeViewModel.Factory(app.container.settingsRepository)
        )[HomeViewModel::class.java]
        recordingsViewModel = ViewModelProvider(
            this,
            RecordingsViewModel.Factory(app.container.recordingsRepository, app.container.settingsRepository)
        )[RecordingsViewModel::class.java]
        playerViewModel = ViewModelProvider(
            this,
            PlayerViewModel.Factory(app.container.recordingsRepository, app.container.settingsRepository)
        )[PlayerViewModel::class.java]
        settingsViewModel = ViewModelProvider(
            this,
            SettingsViewModel.Factory(app.container.settingsRepository, app.container.recordingsRepository, this)
        )[SettingsViewModel::class.java]

        refreshPermissionStates()
        handleIncomingIntent(intent)

        setContent {
            val settings by homeViewModel.settings.collectAsStateWithLifecycle()
            NothingRecorderTheme(themeMode = settings.themeMode) {
                NothingRecorderNavHost(
                    homeViewModel = homeViewModel,
                    recordingsViewModel = recordingsViewModel,
                    playerViewModel = playerViewModel,
                    settingsViewModel = settingsViewModel,
                    openRecordingsSignal = openRecordingsSignal,
                    hasNotificationPermission = hasNotificationPermission,
                    hasMicPermission = hasMicPermission,
                    hasCameraPermission = hasCameraPermission,
                    hasOverlayPermission = hasOverlayPermission,
                    onRequestNotifications = ::requestNotificationPermission,
                    onRequestMic = ::requestMicPermission,
                    onRequestCamera = ::requestCameraPermission,
                    onRequestOverlay = ::requestOverlayPermission,
                    onStartOrStopRecording = {
                        if (RecordingStateHolder.isActive) {
                            startService(ScreenRecorderService.actionIntent(this, ScreenRecorderService.ACTION_STOP))
                        } else {
                            requestStartRecording(forceMic = false, skipCountdown = false)
                        }
                    },
                    onPauseResumeRecording = {
                        val st = RecordingStateHolder.state.value
                        val action = if (st is RecordingState.Paused) {
                            ScreenRecorderService.ACTION_RESUME
                        } else {
                            ScreenRecorderService.ACTION_PAUSE
                        }
                        startService(ScreenRecorderService.actionIntent(this, action))
                    },
                    onCancelCountdown = {
                        startService(ScreenRecorderService.actionIntent(this, ScreenRecorderService.ACTION_STOP))
                    },
                    onScreenshot = {
                        startService(ScreenRecorderService.actionIntent(this, ScreenRecorderService.ACTION_SCREENSHOT))
                    },
                    onToggleOverlay = ::toggleFloatingOverlay,
                    onShareIntent = { share ->
                        startActivity(Intent.createChooser(share, "share recordings"))
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionStates()
        recordingsViewModel.refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN &&
            event?.isLongPress == true &&
            homeViewModel.settings.value.volumeKeyShortcut
        ) {
            if (RecordingStateHolder.isActive) {
                startService(ScreenRecorderService.actionIntent(this, ScreenRecorderService.ACTION_STOP))
            } else {
                requestStartRecording(forceMic = false, skipCountdown = true)
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        when (intent?.action) {
            ACTION_SHORTCUT_RECORD -> {
                if (!RecordingStateHolder.isActive) {
                    requestStartRecording(forceMic = false, forceFaceCam = false, skipCountdown = false)
                }
            }
            ACTION_SHORTCUT_RECORD_MIC -> {
                if (!RecordingStateHolder.isActive) {
                    requestStartRecording(forceMic = true, forceFaceCam = false, skipCountdown = false)
                }
            }
            ACTION_SHORTCUT_RECORD_FACE_CAM -> {
                if (!RecordingStateHolder.isActive) {
                    requestStartRecording(forceMic = false, forceFaceCam = true, skipCountdown = false)
                }
            }
            ACTION_OPEN_RECORDINGS -> {
                openRecordingsSignal++
            }
        }
    }

    private fun requestStartRecording(
        forceMic: Boolean,
        forceFaceCam: Boolean = false,
        skipCountdown: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            requestNotificationPermission()
        }
        if ((forceMic || homeViewModel.settings.value.audioSource.capturesMic) && !hasMicPermission) {
            requestMicPermission()
        }
        val needsFaceCam = forceFaceCam || homeViewModel.settings.value.faceCam.enabled
        if (needsFaceCam && !hasCameraPermission) {
            requestCameraPermission()
        }
        pendingForceMic = forceMic
        pendingForceFaceCam = forceFaceCam
        pendingSkipCountdown = skipCountdown
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
    }

    private fun toggleFloatingOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            requestOverlayPermission()
            return
        }
        if (RecordingStateHolder.isOverlayVisible.value) {
            FloatingOverlayService.stop(this)
        } else {
            FloatingOverlayService.start(this)
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotificationPermission = true
        }
    }

    private fun requestMicPermission() {
        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun requestCameraPermission() {
        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    private fun requestOverlayPermission() {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }
    }

    private fun refreshPermissionStates() {
        hasNotificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true

        hasMicPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        hasCameraPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        hasOverlayPermission = Settings.canDrawOverlays(this)
    }
}
