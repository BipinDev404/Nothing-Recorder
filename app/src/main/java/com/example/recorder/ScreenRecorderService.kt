package com.example.recorder

import android.Manifest
import android.app.Activity
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.NothingRecorderApp
import com.example.data.model.AudioSourceOption
import com.example.data.model.OrientationOption
import com.example.data.model.RecorderSettings
import com.example.data.model.RecordingState
import com.example.overlay.FaceCamOverlayController
import com.example.overlay.FloatingOverlayService
import com.example.tile.RecordFaceCamTileService
import com.example.tile.RecordMicTileService
import com.example.tile.RecordTileService
import com.example.util.DeviceCapabilitiesUtil
import com.example.util.FormatUtils
import com.example.util.HapticsUtil
import com.example.widget.RecorderWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class ScreenRecorderService : Service() {

    companion object {
        private const val TAG = "ScreenRecorderService"

        const val ACTION_START = "com.example.recorder.ACTION_START"
        const val ACTION_PAUSE = "com.example.recorder.ACTION_PAUSE"
        const val ACTION_RESUME = "com.example.recorder.ACTION_RESUME"
        const val ACTION_STOP = "com.example.recorder.ACTION_STOP"
        const val ACTION_SCREENSHOT = "com.example.recorder.ACTION_SCREENSHOT"
        const val ACTION_TOGGLE_MIC_MUTE = "com.example.recorder.ACTION_TOGGLE_MIC_MUTE"
        const val ACTION_TOGGLE_INTERNAL_MUTE = "com.example.recorder.ACTION_TOGGLE_INTERNAL_MUTE"
        const val ACTION_TOGGLE_FACE_CAM = "com.example.recorder.ACTION_TOGGLE_FACE_CAM"

        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_DATA = "extra_data"
        const val EXTRA_FORCE_MIC = "extra_force_mic"
        const val EXTRA_FORCE_FACE_CAM = "extra_force_face_cam"
        const val EXTRA_SKIP_COUNTDOWN = "extra_skip_countdown"

        private const val MIN_FREE_STORAGE_BYTES = 150L * 1024L * 1024L // 150 MB

        fun startIntent(
            context: Context,
            resultCode: Int,
            data: Intent,
            forceMic: Boolean = false,
            forceFaceCam: Boolean = false,
            skipCountdown: Boolean = false
        ): Intent = Intent(context, ScreenRecorderService::class.java).apply {
            action = ACTION_START
            putExtra(EXTRA_RESULT_CODE, resultCode)
            putExtra(EXTRA_DATA, data)
            putExtra(EXTRA_FORCE_MIC, forceMic)
            putExtra(EXTRA_FORCE_FACE_CAM, forceFaceCam)
            putExtra(EXTRA_SKIP_COUNTDOWN, skipCountdown)
        }

        fun actionIntent(context: Context, action: String): Intent =
            Intent(context, ScreenRecorderService::class.java).apply { this.action = action }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var timerJob: Job? = null
    private var countdownJob: Job? = null
    private var stopJob: Job? = null

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var encoder: AudioVideoEncoder? = null
    private var outputUri: Uri? = null
    private var outputPfd: ParcelFileDescriptor? = null
    private var currentFileName: String = ""
    private var activeSettings: RecorderSettings = RecorderSettings()

    private var recordingElapsedBeforePauseMs = 0L
    private var segmentStartRealtime = 0L
    private var isPaused = false
    private var micMuted = false
    private var internalMuted = false
    private var audioBlockedWarning = false

    private var shakeDetector: ShakeDetector? = null
    private var screenOffReceiverRegistered = false
    private var faceCamController: FaceCamOverlayController? = null
    private var settingsObserverJob: Job? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            Log.i(TAG, "MediaProjection stopped by system")
            stopRecording()
        }
    }

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                if (activeSettings.stopOnScreenOff) {
                    Log.i(TAG, "Screen turned off — stopping recording")
                    stopRecording()
                } else {
                    faceCamController?.pause()
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        RecorderNotificationHelper.createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                if (RecordingStateHolder.isActive) return START_NOT_STICKY
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                @Suppress("DEPRECATION")
                val data = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
                } else {
                    intent.getParcelableExtra(EXTRA_DATA)
                }
                val forceMic = intent.getBooleanExtra(EXTRA_FORCE_MIC, false)
                val forceFaceCam = intent.getBooleanExtra(EXTRA_FORCE_FACE_CAM, false)
                val skipCountdown = intent.getBooleanExtra(EXTRA_SKIP_COUNTDOWN, false)

                if (resultCode != Activity.RESULT_OK || data == null) {
                    RecordingStateHolder.update(RecordingState.Error("screen capture cancelled"))
                    stopSelf()
                    return START_NOT_STICKY
                }
                beginSession(resultCode, data, forceMic, forceFaceCam, skipCountdown)
            }
            ACTION_PAUSE -> pauseRecording()
            ACTION_RESUME -> resumeRecording()
            ACTION_STOP -> stopRecording()
            ACTION_SCREENSHOT -> captureScreenshot()
            ACTION_TOGGLE_FACE_CAM -> toggleFaceCamOverlay()
            ACTION_TOGGLE_MIC_MUTE -> {
                micMuted = !micMuted
                encoder?.micMuted = micMuted
                publishActiveState()
            }
            ACTION_TOGGLE_INTERNAL_MUTE -> {
                internalMuted = !internalMuted
                encoder?.internalMuted = internalMuted
                publishActiveState()
            }
        }
        return START_NOT_STICKY
    }

    private fun beginSession(
        resultCode: Int,
        data: Intent,
        forceMic: Boolean,
        forceFaceCam: Boolean,
        skipCountdown: Boolean
    ) {
        val app = application as NothingRecorderApp
        serviceScope.launch {
            val loaded = app.container.settingsRepository.getCurrent()
            activeSettings = loaded.copy(
                audioSource = if (forceMic) {
                    if (loaded.audioSource.capturesInternal) AudioSourceOption.INTERNAL_AND_MIC
                    else AudioSourceOption.MICROPHONE
                } else loaded.audioSource,
                faceCam = if (forceFaceCam) loaded.faceCam.copy(enabled = true) else loaded.faceCam
            )

            // Promote to foreground service BEFORE calling getMediaProjection() (Android 14+ requirement)
            val hasMicPermission = ContextCompat.checkSelfPermission(
                this@ScreenRecorderService,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            val hasCameraPermission = ContextCompat.checkSelfPermission(
                this@ScreenRecorderService,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            val willUseMic = activeSettings.audioSource.capturesMic && hasMicPermission
            val willUseCamera = activeSettings.faceCam.enabled && hasCameraPermission
            val notif = RecorderNotificationHelper.buildRecordingNotification(
                context = this@ScreenRecorderService,
                isPaused = false,
                elapsedMs = 0L,
                statusSubtitle = "preparing capture"
            )
            startForegroundWithTypes(notif, willUseMic, willUseCamera)

            if (!skipCountdown && activeSettings.countdown.seconds > 0) {
                runCountdown(activeSettings.countdown.seconds)
            }

            startMediaProjectionRecording(resultCode, data, willUseMic, willUseCamera)
        }
    }

    private fun startForegroundWithTypes(
        notification: android.app.Notification,
        includeMic: Boolean,
        includeCamera: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            if (includeMic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            if (includeCamera && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            }
            try {
                startForeground(RecorderNotificationHelper.NOTIFICATION_ID_RECORDING, notification, types)
            } catch (e: Exception) {
                Log.w(TAG, "FGS with extended types failed, retrying mediaProjection only: ${e.message}")
                startForeground(
                    RecorderNotificationHelper.NOTIFICATION_ID_RECORDING,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            }
        } else {
            startForeground(RecorderNotificationHelper.NOTIFICATION_ID_RECORDING, notification)
        }
    }

    private suspend fun runCountdown(seconds: Int) {
        val nm = getSystemService(android.app.NotificationManager::class.java)
        for (sec in seconds downTo 1) {
            RecordingStateHolder.update(RecordingState.Countdown(sec))
            nm?.notify(
                RecorderNotificationHelper.NOTIFICATION_ID_RECORDING,
                RecorderNotificationHelper.buildCountdownNotification(this, sec)
            )
            HapticsUtil.tick(this, activeSettings.hapticFeedback, activeSettings.tickSounds)
            delay(1000L)
        }
    }

    private fun startMediaProjectionRecording(
        resultCode: Int,
        data: Intent,
        micAllowed: Boolean,
        cameraAllowed: Boolean
    ) {
        val app = application as NothingRecorderApp
        try {
            if (DeviceCapabilitiesUtil.getFreeStorageBytes() < MIN_FREE_STORAGE_BYTES) {
                failAndNotify("low storage — free up at least 150 MB to record")
                return
            }

            val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = mpm.getMediaProjection(resultCode, data)
                ?: throw IllegalStateException("unable to obtain media projection")
            mediaProjection = projection
            projection.registerCallback(projectionCallback, mainHandler)

            val isLandscape = when (activeSettings.orientation) {
                OrientationOption.LANDSCAPE -> true
                OrientationOption.PORTRAIT -> false
                OrientationOption.AUTO -> resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            }

            val (recWidth, recHeight) = DeviceCapabilitiesUtil.computeRecordingSize(
                context = this,
                option = activeSettings.resolution,
                isLandscape = isLandscape
            )
            val (_, _, densityDpi) = DeviceCapabilitiesUtil.getScreenMetrics(this)

            currentFileName = FormatUtils.generateVideoFileName()
            val entry = app.container.recordingsRepository.createVideoOutputEntry(
                fileName = currentFileName,
                folderName = activeSettings.saveFolderName
            ) ?: throw IllegalStateException("failed to create MediaStore output file")

            outputUri = entry.first
            outputPfd = entry.second

            val effectiveAudioSource = if (activeSettings.audioSource.capturesMic && !micAllowed) {
                if (activeSettings.audioSource.capturesInternal) AudioSourceOption.INTERNAL else AudioSourceOption.NONE
            } else {
                activeSettings.audioSource
            }

            val enc = AudioVideoEncoder(
                width = recWidth,
                height = recHeight,
                fps = activeSettings.fps.value,
                videoBitrateBps = activeSettings.effectiveBitrateMbps * 1_000_000,
                codecOption = activeSettings.codec,
                audioSource = effectiveAudioSource,
                internalVolume = activeSettings.internalVolume,
                micVolume = activeSettings.micVolume,
                outputFd = entry.second.fileDescriptor,
                mediaProjection = projection,
                onAudioBlockedWarning = {
                    audioBlockedWarning = true
                    RecorderNotificationHelper.showAlertNotification(
                        this,
                        "internal audio muted by app",
                        "the current app blocks audio capture. try enabling microphone or recording a different app."
                    )
                    publishActiveState()
                }
            )
            val surface = enc.prepare()
            encoder = enc

            virtualDisplay = projection.createVirtualDisplay(
                "NothingRecorder",
                recWidth,
                recHeight,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                surface,
                null,
                mainHandler
            )

            enc.start()
            recordingElapsedBeforePauseMs = 0L
            segmentStartRealtime = SystemClock.elapsedRealtime()
            isPaused = false
            micMuted = false
            internalMuted = false
            audioBlockedWarning = false

            registerScreenOffReceiver()
            if (activeSettings.shakeToStop) {
                shakeDetector = ShakeDetector(this) {
                    stopRecording()
                }.also { it.start() }
            }

            if (activeSettings.floatingBubbleEnabled && android.provider.Settings.canDrawOverlays(this)) {
                FloatingOverlayService.start(this)
            }

            if (activeSettings.faceCam.enabled && cameraAllowed) {
                showFaceCamOverlay(recordingLive = true)
            }
            observeFaceCamSettings()

            HapticsUtil.heavyClick(this, activeSettings.hapticFeedback, activeSettings.tickSounds)
            publishActiveState()
            updateNotification()
            notifyExternalSurfaces()
            startTimerLoop()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            outputUri?.let { app.container.recordingsRepository.discardVideoEntry(it) }
            outputUri = null
            releaseResources()
            failAndNotify(e.message ?: "recording failed to start")
        }
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (RecordingStateHolder.state.value is RecordingState.Recording ||
                RecordingStateHolder.state.value is RecordingState.Paused
            ) {
                if (!isPaused) {
                    val elapsed = currentElapsedMs()
                    publishActiveState()

                    // Low storage safeguard
                    if (DeviceCapabilitiesUtil.getFreeStorageBytes() < MIN_FREE_STORAGE_BYTES) {
                        RecorderNotificationHelper.showAlertNotification(
                            this@ScreenRecorderService,
                            "low storage reached",
                            "recording stopped safely and saved before running out of space."
                        )
                        stopRecording()
                        break
                    }

                    // Auto-stop timer check
                    val limitMin = activeSettings.autoStop.minutes
                    if (limitMin > 0 && elapsed >= limitMin * 60_000L) {
                        RecorderNotificationHelper.showAlertNotification(
                            this@ScreenRecorderService,
                            "auto-stop timer reached",
                            "recording stopped after ${limitMin}m and saved."
                        )
                        stopRecording()
                        break
                    }

                    // Periodically update tiles & widgets
                    if ((elapsed / 1000L) % 2L == 0L) {
                        notifyExternalSurfaces()
                    }
                }
                delay(500L)
            }
        }
    }

    private fun pauseRecording() {
        if (isPaused || RecordingStateHolder.state.value !is RecordingState.Recording) return
        recordingElapsedBeforePauseMs = currentElapsedMs()
        isPaused = true
        encoder?.pause()
        faceCamController?.pause()
        HapticsUtil.tick(this, activeSettings.hapticFeedback, activeSettings.tickSounds)
        publishActiveState()
        updateNotification()
        notifyExternalSurfaces()
    }

    private fun resumeRecording() {
        if (!isPaused || RecordingStateHolder.state.value !is RecordingState.Paused) return
        isPaused = false
        segmentStartRealtime = SystemClock.elapsedRealtime()
        encoder?.resume()
        faceCamController?.resume()
        HapticsUtil.tick(this, activeSettings.hapticFeedback, activeSettings.tickSounds)
        publishActiveState()
        updateNotification()
        notifyExternalSurfaces()
    }

    private fun getOrCreateFaceCamController(): FaceCamOverlayController {
        faceCamController?.let { return it }
        val app = application as NothingRecorderApp
        return FaceCamOverlayController(
            context = this,
            onSettingsMutated = { mutate ->
                serviceScope.launch {
                    app.container.settingsRepository.update { prev ->
                        prev.copy(faceCam = mutate(prev.faceCam))
                    }
                }
            },
            onCloseRequested = {
                hideFaceCamOverlay()
                serviceScope.launch {
                    app.container.settingsRepository.update { prev ->
                        prev.copy(faceCam = prev.faceCam.copy(enabled = false))
                    }
                }
            },
            onError = { msg ->
                RecordingStateHolder.setFaceCamError(msg)
                RecorderNotificationHelper.showAlertNotification(this, "face cam notice", msg)
            }
        ).also { faceCamController = it }
    }

    private fun showFaceCamOverlay(recordingLive: Boolean) {
        val controller = getOrCreateFaceCamController()
        controller.show(activeSettings.faceCam, activeSettings.saveFolderName, recordingLive)
        RecordingStateHolder.setFaceCamVisible(true)
        RecordingStateHolder.setFaceCamError(null)
    }

    private fun hideFaceCamOverlay() {
        faceCamController?.stopAndRelease()
        RecordingStateHolder.setFaceCamVisible(false)
    }

    private fun toggleFaceCamOverlay() {
        val app = application as NothingRecorderApp
        if (faceCamController?.isShowing() == true) {
            hideFaceCamOverlay()
            serviceScope.launch {
                app.container.settingsRepository.update { it.copy(faceCam = it.faceCam.copy(enabled = false)) }
            }
        } else {
            val hasCam = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            if (!hasCam || !android.provider.Settings.canDrawOverlays(this)) {
                val msg = if (!hasCam) "camera permission required for face cam" else "overlay permission required for face cam"
                RecordingStateHolder.setFaceCamError(msg)
                RecorderNotificationHelper.showAlertNotification(this, "face cam unavailable", msg)
                return
            }
            activeSettings = activeSettings.copy(faceCam = activeSettings.faceCam.copy(enabled = true))
            showFaceCamOverlay(recordingLive = RecordingStateHolder.state.value is RecordingState.Recording)
            serviceScope.launch {
                app.container.settingsRepository.update { it.copy(faceCam = it.faceCam.copy(enabled = true)) }
            }
        }
        notifyExternalSurfaces()
    }

    private fun observeFaceCamSettings() {
        settingsObserverJob?.cancel()
        val app = application as NothingRecorderApp
        settingsObserverJob = serviceScope.launch {
            app.container.settingsRepository.settings.collect { latest ->
                activeSettings = activeSettings.copy(faceCam = latest.faceCam)
                faceCamController?.updateSettings(
                    latest.faceCam,
                    recordingLive = RecordingStateHolder.state.value is RecordingState.Recording
                )
            }
        }
    }

    private fun stopRecording() {
        if (stopJob?.isActive == true) return
        countdownJob?.cancel()
        timerJob?.cancel()

        val stateBeforeStop = RecordingStateHolder.state.value
        if (stateBeforeStop is RecordingState.Countdown || encoder == null) {
            releaseResources()
            RecordingStateHolder.update(RecordingState.Idle)
            notifyExternalSurfaces()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        val finalDurationMs = currentElapsedMs()
        stopJob = serviceScope.launch {
            RecordingStateHolder.update(RecordingState.Saving)
            notifyExternalSurfaces()

            val app = application as NothingRecorderApp
            try {
                encoder?.stopAndRelease()
            } catch (_: Exception) {}
            encoder = null

            val savedUri = outputUri
            var savedSize = 0L
            if (savedUri != null) {
                savedSize = app.container.recordingsRepository.finalizeVideoEntry(savedUri, finalDurationMs)
                app.container.settingsRepository.saveLastRecording(
                    title = currentFileName,
                    durationMs = finalDurationMs,
                    uri = savedUri.toString()
                )
            }

            releaseResources()
            HapticsUtil.doubleClick(this@ScreenRecorderService, activeSettings.hapticFeedback)

            RecordingStateHolder.update(
                RecordingState.Saved(
                    uri = savedUri,
                    fileName = currentFileName,
                    durationMs = finalDurationMs,
                    sizeBytes = savedSize
                )
            )
            RecorderNotificationHelper.showSavedNotification(
                this@ScreenRecorderService,
                savedUri,
                currentFileName,
                finalDurationMs,
                savedSize
            )
            notifyExternalSurfaces()
            stopForeground(STOP_FOREGROUND_REMOVE)
            delay(2500L)
            if (RecordingStateHolder.state.value is RecordingState.Saved) {
                RecordingStateHolder.update(RecordingState.Idle)
                notifyExternalSurfaces()
            }
            stopSelf()
        }
    }

    private fun captureScreenshot() {
        val projection = mediaProjection ?: return
        val app = application as NothingRecorderApp
        serviceScope.launch {
            try {
                val (w, h, density) = DeviceCapabilitiesUtil.getScreenMetrics(this@ScreenRecorderService)
                val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
                val shotDisplay = projection.createVirtualDisplay(
                    "NothingScreenshot",
                    w, h, density,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    reader.surface,
                    null,
                    mainHandler
                )
                delay(150L)
                val image = reader.acquireLatestImage()
                if (image != null) {
                    val plane = image.planes[0]
                    val buffer = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * w
                    val bitmap = Bitmap.createBitmap(
                        w + rowPadding / pixelStride,
                        h,
                        Bitmap.Config.ARGB_8888
                    )
                    bitmap.copyPixelsFromBuffer(buffer)
                    val cropped = Bitmap.createBitmap(bitmap, 0, 0, w, h)
                    image.close()
                    val name = FormatUtils.generateScreenshotFileName()
                    app.container.recordingsRepository.saveScreenshot(
                        cropped,
                        name,
                        activeSettings.saveFolderName
                    )
                    bitmap.recycle()
                    cropped.recycle()
                    HapticsUtil.tick(this@ScreenRecorderService, activeSettings.hapticFeedback, activeSettings.tickSounds)
                    RecorderNotificationHelper.showAlertNotification(
                        this@ScreenRecorderService,
                        "screenshot saved",
                        "saved to Pictures/${activeSettings.saveFolderName}/$name"
                    )
                }
                shotDisplay?.release()
                reader.close()
            } catch (e: Exception) {
                Log.w(TAG, "Screenshot failed: ${e.message}")
            }
        }
    }

    private fun currentElapsedMs(): Long {
        return if (isPaused) {
            recordingElapsedBeforePauseMs
        } else {
            recordingElapsedBeforePauseMs + (SystemClock.elapsedRealtime() - segmentStartRealtime).coerceAtLeast(0L)
        }
    }

    private fun publishActiveState() {
        val elapsed = currentElapsedMs()
        if (isPaused) {
            RecordingStateHolder.update(
                RecordingState.Paused(
                    elapsedMs = elapsed,
                    fileName = currentFileName,
                    micMuted = micMuted,
                    internalMuted = internalMuted
                )
            )
        } else {
            RecordingStateHolder.update(
                RecordingState.Recording(
                    elapsedMs = elapsed,
                    startTimeElapsedRealtime = segmentStartRealtime,
                    fileName = currentFileName,
                    audioBlockedWarning = audioBlockedWarning,
                    micMuted = micMuted,
                    internalMuted = internalMuted
                )
            )
        }
    }

    private fun updateNotification() {
        val nm = getSystemService(android.app.NotificationManager::class.java) ?: return
        val subtitle = if (audioBlockedWarning) "internal audio blocked by active app" else null
        nm.notify(
            RecorderNotificationHelper.NOTIFICATION_ID_RECORDING,
            RecorderNotificationHelper.buildRecordingNotification(
                context = this,
                isPaused = isPaused,
                elapsedMs = currentElapsedMs(),
                statusSubtitle = subtitle
            )
        )
    }

    private fun notifyExternalSurfaces() {
        RecordTileService.requestUpdate(this)
        RecordMicTileService.requestUpdate(this)
        RecordFaceCamTileService.requestUpdate(this)
        serviceScope.launch {
            RecorderWidgetUpdater.updateAll(this@ScreenRecorderService)
        }
    }

    private fun failAndNotify(message: String) {
        RecordingStateHolder.update(RecordingState.Error(message))
        RecorderNotificationHelper.showAlertNotification(this, "recording error", message)
        notifyExternalSurfaces()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun registerScreenOffReceiver() {
        if (!screenOffReceiverRegistered) {
            val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
            registerReceiver(screenOffReceiver, filter)
            screenOffReceiverRegistered = true
        }
    }

    private fun releaseResources() {
        settingsObserverJob?.cancel()
        settingsObserverJob = null
        hideFaceCamOverlay()
        shakeDetector?.stop()
        shakeDetector = null
        if (screenOffReceiverRegistered) {
            try { unregisterReceiver(screenOffReceiver) } catch (_: Exception) {}
            screenOffReceiverRegistered = false
        }
        try { virtualDisplay?.release() } catch (_: Exception) {}
        virtualDisplay = null
        try {
            mediaProjection?.unregisterCallback(projectionCallback)
            mediaProjection?.stop()
        } catch (_: Exception) {}
        mediaProjection = null
        try { outputPfd?.close() } catch (_: Exception) {}
        outputPfd = null
        outputUri = null
    }

    override fun onDestroy() {
        timerJob?.cancel()
        countdownJob?.cancel()
        releaseResources()
        faceCamController?.destroy()
        faceCamController = null
        serviceScope.cancel()
        super.onDestroy()
    }
}
