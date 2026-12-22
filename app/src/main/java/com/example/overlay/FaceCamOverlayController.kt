package com.example.overlay

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.example.data.model.FaceCamBorder
import com.example.data.model.FaceCamLens
import com.example.data.model.FaceCamQuality
import com.example.data.model.FaceCamSettings
import com.example.data.model.FaceCamShape
import com.example.util.FaceCamVisuals
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Service-hosted CameraX Face-Cam floating overlay controller.
 * Shares the foreground service lifecycle (foregroundServiceType="camera|mediaProjection").
 *
 * Features:
 * - Live CameraX preview inside a draggable, pinch-resizable, edge-snapping WindowManager overlay
 * - 6 shapes clipped with ViewOutlineProvider + custom Nothing-style dotted/red/white border frame
 * - Auto-hiding mini control menu (appears on tap, hides after 3s so it stays clean in recordings)
 * - Double-tap quick enlarge/shrink, hide-to-red-dot toggle, front/back switch, mirror/flip, rotation
 * - ColorMatrix brightness boost + monochrome/warm/cool/contrast filters
 * - Optional separate face-only MP4 recording via CameraX VideoCapture -> MediaStore
 * - Graceful recovery if camera is busy or unsupported alongside audio capture
 */
class FaceCamOverlayController(
    private val context: Context,
    private val onSettingsMutated: ((FaceCamSettings) -> FaceCamSettings) -> Unit,
    private val onCloseRequested: () -> Unit,
    private val onError: (String) -> Unit
) : LifecycleOwner {

    companion object {
        private const val TAG = "FaceCamOverlay"
        private const val AUTO_HIDE_MENU_MS = 3000L
    }

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var cameraProvider: ProcessCameraProvider? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeCameraRecording: Recording? = null

    private var rootContainer: LinearLayout? = null
    private var bubbleFrame: FrameLayout? = null
    private var previewView: PreviewView? = null
    private var borderView: FaceCamFrameView? = null
    private var dotPlaceholder: View? = null
    private var miniMenu: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var currentSettings: FaceCamSettings = FaceCamSettings()
    private var isLiveRecording = false
    private var isHiddenToDot = false
    private var isEnlarged = false
    private var isPaused = false
    private var isVisible = false
    private var saveFolderName = "NothingRecorder"

    private val hideMenuRunnable = Runnable {
        miniMenu?.visibility = View.GONE
    }

    init {
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
    }

    fun isShowing(): Boolean = isVisible

    fun show(settings: FaceCamSettings, folderName: String, recordingLive: Boolean) {
        currentSettings = settings
        saveFolderName = folderName
        isLiveRecording = recordingLive
        isPaused = false

        if (!Settings.canDrawOverlays(context)) {
            onError("overlay permission needed for face cam")
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            onError("camera permission needed for face cam")
            return
        }

        mainHandler.post {
            if (rootContainer == null) {
                createOverlayView()
            }
            applyVisualSettings()
            positionFromSettings()
            lifecycleRegistry.currentState = Lifecycle.State.RESUMED
            startCamera()
            isVisible = true
        }
    }

    fun updateSettings(settings: FaceCamSettings, recordingLive: Boolean) {
        val needsCameraRebind = settings.lens != currentSettings.lens ||
            settings.quality != currentSettings.quality ||
            settings.recordSeparateTrack != currentSettings.recordSeparateTrack
        currentSettings = settings
        isLiveRecording = recordingLive

        if (!isVisible) return
        mainHandler.post {
            applyVisualSettings()
            borderView?.setLive(recordingLive)
            if (needsCameraRebind && !isHiddenToDot && !isPaused) {
                bindCameraUseCases()
            }
        }
    }

    fun setRecordingLive(recordingLive: Boolean) {
        isLiveRecording = recordingLive
        mainHandler.post {
            borderView?.setLive(recordingLive)
            if (recordingLive) {
                miniMenu?.visibility = View.GONE
                if (currentSettings.recordSeparateTrack && activeCameraRecording == null) {
                    startSeparateFaceRecording()
                }
            }
        }
    }

    fun pause() {
        isPaused = true
        mainHandler.post {
            try { activeCameraRecording?.pause() } catch (_: Exception) {}
            try { cameraProvider?.unbindAll() } catch (_: Exception) {}
            borderView?.setLive(false)
        }
    }

    fun resume() {
        isPaused = false
        if (!isVisible || isHiddenToDot) return
        mainHandler.post {
            bindCameraUseCases()
            borderView?.setLive(isLiveRecording)
            try { activeCameraRecording?.resume() } catch (_: Exception) {}
        }
    }

    fun stopAndRelease() {
        mainHandler.removeCallbacks(hideMenuRunnable)
        mainHandler.post {
            try { activeCameraRecording?.stop() } catch (_: Exception) {}
            activeCameraRecording = null
            videoCapture = null
            try { cameraProvider?.unbindAll() } catch (_: Exception) {}
            cameraProvider = null
            rootContainer?.let { view ->
                try { windowManager.removeView(view) } catch (_: Exception) {}
            }
            rootContainer = null
            bubbleFrame = null
            previewView = null
            borderView = null
            dotPlaceholder = null
            miniMenu = null
            layoutParams = null
            isVisible = false
            isHiddenToDot = false
            lifecycleRegistry.currentState = Lifecycle.State.CREATED
        }
    }

    fun destroy() {
        stopAndRelease()
        mainHandler.post {
            lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createOverlayView() {
        val density = context.resources.displayMetrics.density

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val frame = FrameLayout(context).apply {
            clipToOutline = true
        }

        val preview = PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val frameOverlay = FaceCamFrameView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val collapsedDot = View(context).apply {
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                (28 * density).toInt(),
                (28 * density).toInt(),
                Gravity.CENTER
            )
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#D71921"))
                setStroke((2 * density).toInt().coerceAtLeast(2), Color.WHITE)
            }
        }

        frame.addView(preview)
        frame.addView(frameOverlay)
        frame.addView(collapsedDot)

        // Minimal flat auto-hiding mini control menu
        val menu = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 20 * density
                setColor(Color.parseColor("#EB000000"))
                setStroke((1 * density).toInt().coerceAtLeast(1), Color.parseColor("#3A3A3A"))
            }
            setPadding((6 * density).toInt(), (2 * density).toInt(), (6 * density).toInt(), (2 * density).toInt())
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (6 * density).toInt()
            }
            layoutParams = lp
        }

        menu.addView(makeMenuChip("flip") {
            val nextLens = if (currentSettings.lens == FaceCamLens.FRONT) FaceCamLens.BACK else FaceCamLens.FRONT
            currentSettings = currentSettings.copy(lens = nextLens)
            onSettingsMutated { it.copy(lens = nextLens) }
            bindCameraUseCases()
            scheduleAutoHideMenu()
        })
        menu.addView(makeMenuChip("shape") {
            val all = FaceCamShape.entries
            val next = all[(all.indexOf(currentSettings.shape) + 1) % all.size]
            currentSettings = currentSettings.copy(shape = next)
            onSettingsMutated { it.copy(shape = next) }
            applyVisualSettings()
            scheduleAutoHideMenu()
        })
        menu.addView(makeMenuChip("mir") {
            val next = !currentSettings.mirrorFront
            currentSettings = currentSettings.copy(mirrorFront = next)
            onSettingsMutated { it.copy(mirrorFront = next) }
            applyVisualSettings()
            scheduleAutoHideMenu()
        })
        menu.addView(makeMenuChip("hide") {
            isHiddenToDot = !isHiddenToDot
            applyVisualSettings()
            if (isHiddenToDot) {
                try { cameraProvider?.unbindAll() } catch (_: Exception) {}
            } else if (!isPaused) {
                bindCameraUseCases()
            }
            scheduleAutoHideMenu()
        })
        menu.addView(makeMenuChip("×", "#D71921") {
            onCloseRequested()
        })

        root.addView(frame)
        root.addView(menu)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        // Gestures: drag, edge-snap/magnet-corner, pinch-to-resize, tap (menu), double-tap (size)
        var initialX = 0
        var initialY = 0
        var startRawX = 0f
        var startRawY = 0f
        var moved = false

        val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val nextSize = (currentSettings.sizeDp * detector.scaleFactor).coerceIn(80f, 240f)
                currentSettings = currentSettings.copy(sizeDp = nextSize)
                applyVisualSettings()
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                val savedSize = currentSettings.sizeDp
                onSettingsMutated { it.copy(sizeDp = savedSize) }
            }
        })

        val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (isHiddenToDot) {
                    isHiddenToDot = false
                    applyVisualSettings()
                    if (!isPaused) bindCameraUseCases()
                } else {
                    val willShow = menu.visibility != View.VISIBLE
                    menu.visibility = if (willShow) View.VISIBLE else View.GONE
                    if (willShow) scheduleAutoHideMenu()
                }
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (isHiddenToDot) return false
                isEnlarged = !isEnlarged
                val nextSize = if (isEnlarged) 200f else 124f
                currentSettings = currentSettings.copy(sizeDp = nextSize)
                onSettingsMutated { it.copy(sizeDp = nextSize) }
                applyVisualSettings()
                return true
            }
        })

        frame.setOnTouchListener { _, event ->
            scaleDetector.onTouchEvent(event)
            gestureDetector.onTouchEvent(event)

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    startRawX = event.rawX
                    startRawY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!scaleDetector.isInProgress) {
                        val dx = (event.rawX - startRawX).toInt()
                        val dy = (event.rawY - startRawY).toInt()
                        if (abs(dx) > 10 || abs(dy) > 10) moved = true
                        if (moved) {
                            params.x = initialX + dx
                            params.y = initialY + dy
                            try { windowManager.updateViewLayout(root, params) } catch (_: Exception) {}
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        snapAndPersistPosition(params, root)
                    }
                    true
                }
                else -> false
            }
        }

        rootContainer = root
        bubbleFrame = frame
        previewView = preview
        borderView = frameOverlay
        dotPlaceholder = collapsedDot
        miniMenu = menu
        layoutParams = params

        try {
            windowManager.addView(root, params)
        } catch (e: Exception) {
            Log.e(TAG, "Failed adding face-cam overlay: ${e.message}")
            rootContainer = null
            onError("unable to display face cam overlay")
        }
    }

    private fun makeMenuChip(
        label: String,
        colorHex: String = "#FFFFFF",
        onClick: () -> Unit
    ): TextView {
        val density = context.resources.displayMetrics.density
        return TextView(context).apply {
            text = label
            textSize = 10f
            setTextColor(Color.parseColor(colorHex))
            typeface = Typeface.MONOSPACE
            setPadding((9 * density).toInt(), (7 * density).toInt(), (9 * density).toInt(), (7 * density).toInt())
            setOnClickListener { onClick() }
        }
    }

    private fun scheduleAutoHideMenu() {
        mainHandler.removeCallbacks(hideMenuRunnable)
        mainHandler.postDelayed(hideMenuRunnable, AUTO_HIDE_MENU_MS)
    }

    private fun applyVisualSettings() {
        val frame = bubbleFrame ?: return
        val preview = previewView ?: return
        val border = borderView ?: return
        val dot = dotPlaceholder ?: return
        val density = context.resources.displayMetrics.density

        if (isHiddenToDot) {
            val dotBox = (44 * density).toInt()
            frame.layoutParams = LinearLayout.LayoutParams(dotBox, dotBox)
            frame.alpha = 1f
            preview.visibility = View.GONE
            border.visibility = View.GONE
            dot.visibility = View.VISIBLE
            frame.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            frame.clipToOutline = true
        } else {
            val (wDp, hDp) = FaceCamVisuals.computeSizeDp(currentSettings.shape, currentSettings.sizeDp)
            val wPx = (wDp * density).toInt().coerceAtLeast(100)
            val hPx = (hDp * density).toInt().coerceAtLeast(100)
            frame.layoutParams = LinearLayout.LayoutParams(wPx, hPx)
            frame.alpha = currentSettings.opacity.coerceIn(0.3f, 1f)
            preview.visibility = View.VISIBLE
            border.visibility = View.VISIBLE
            dot.visibility = View.GONE

            val shape = currentSettings.shape
            frame.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    val radius = FaceCamVisuals.computeCornerRadiusPx(shape, view.width, view.height)
                    outline.setRoundRect(0, 0, view.width, view.height, radius)
                }
            }
            frame.clipToOutline = true

            // Mirror / Flip / Rotation on PreviewView
            val shouldMirrorFront = currentSettings.lens == FaceCamLens.FRONT && currentSettings.mirrorFront
            val finalFlipX = shouldMirrorFront xor currentSettings.flipHorizontal
            preview.scaleX = if (finalFlipX) -1f else 1f
            preview.rotation = currentSettings.rotationDegrees.toFloat()

            // Real ColorMatrix filter applied via hardware layer paint on TextureView child
            val colorPaint = Paint().apply {
                colorFilter = FaceCamVisuals.buildColorFilter(
                    currentSettings.colorFilter,
                    currentSettings.brightnessBoost
                )
            }
            val innerTexture = findTextureView(preview)
            innerTexture?.setLayerType(View.LAYER_TYPE_HARDWARE, colorPaint)

            border.configure(
                shape = currentSettings.shape,
                border = currentSettings.border,
                thicknessDp = currentSettings.borderThicknessDp,
                isLive = isLiveRecording
            )
        }

        rootContainer?.let { root ->
            layoutParams?.let { lp ->
                try { windowManager.updateViewLayout(root, lp) } catch (_: Exception) {}
            }
        }
    }

    private fun findTextureView(view: View): TextureView? {
        if (view is TextureView) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                findTextureView(view.getChildAt(i))?.let { return it }
            }
        }
        return null
    }

    private fun positionFromSettings() {
        val lp = layoutParams ?: return
        val dm = context.resources.displayMetrics
        val density = dm.density
        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val (wDp, hDp) = FaceCamVisuals.computeSizeDp(currentSettings.shape, currentSettings.sizeDp)
        val wPx = (wDp * density).toInt()
        val hPx = (hDp * density).toInt()

        val xFrac = if (isLandscape) currentSettings.landscapeXFraction else currentSettings.portraitXFraction
        val yFrac = if (isLandscape) currentSettings.landscapeYFraction else currentSettings.portraitYFraction

        lp.x = ((dm.widthPixels - wPx).coerceAtLeast(0) * xFrac).toInt()
        lp.y = ((dm.heightPixels - hPx).coerceAtLeast(0) * yFrac).toInt()
        rootContainer?.let { try { windowManager.updateViewLayout(it, lp) } catch (_: Exception) {} }
    }

    private fun snapAndPersistPosition(lp: WindowManager.LayoutParams, root: View) {
        val dm = context.resources.displayMetrics
        val margin = (10 * dm.density).toInt()
        val maxX = (dm.widthPixels - root.width - margin).coerceAtLeast(margin)
        val maxY = (dm.heightPixels - root.height - (28 * dm.density).toInt()).coerceAtLeast(margin)

        if (currentSettings.magnetToCorner) {
            lp.x = if (lp.x + root.width / 2 < dm.widthPixels / 2) margin else maxX
            lp.y = if (lp.y + root.height / 2 < dm.heightPixels / 2) (48 * dm.density).toInt() else maxY
        } else if (currentSettings.edgeSnap) {
            lp.x = if (lp.x + root.width / 2 < dm.widthPixels / 2) margin else maxX
            lp.y = lp.y.coerceIn((24 * dm.density).toInt(), maxY)
        } else {
            lp.x = lp.x.coerceIn(margin, maxX)
            lp.y = lp.y.coerceIn((24 * dm.density).toInt(), maxY)
        }
        try { windowManager.updateViewLayout(root, lp) } catch (_: Exception) {}

        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val xFrac = (lp.x.toFloat() / maxX.coerceAtLeast(1)).coerceIn(0f, 1f)
        val yFrac = (lp.y.toFloat() / maxY.coerceAtLeast(1)).coerceIn(0f, 1f)
        currentSettings = if (isLandscape) {
            currentSettings.copy(landscapeXFraction = xFrac, landscapeYFraction = yFrac)
        } else {
            currentSettings.copy(portraitXFraction = xFrac, portraitYFraction = yFrac)
        }
        onSettingsMutated { prev ->
            if (isLandscape) prev.copy(landscapeXFraction = xFrac, landscapeYFraction = yFrac)
            else prev.copy(portraitXFraction = xFrac, portraitYFraction = yFrac)
        }
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                cameraProvider = future.get()
                if (!isHiddenToDot && !isPaused) {
                    bindCameraUseCases()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Camera provider unavailable: ${e.message}")
                onError("camera unavailable — close other camera apps and retry")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun bindCameraUseCases() {
        val provider = cameraProvider ?: return
        val previewTarget = previewView ?: return

        val selector = if (currentSettings.lens == FaceCamLens.FRONT) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }

        val targetRes = when (currentSettings.quality) {
            FaceCamQuality.P480 -> android.util.Size(640, 480)
            FaceCamQuality.P720 -> android.util.Size(1280, 720)
            FaceCamQuality.P1080 -> android.util.Size(1920, 1080)
        }

        val previewUseCase = Preview.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            targetRes,
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()
            )
            .build()
            .also { it.setSurfaceProvider(previewTarget.surfaceProvider) }

        try {
            provider.unbindAll()
            if (currentSettings.recordSeparateTrack) {
                val quality = when (currentSettings.quality) {
                    FaceCamQuality.P480 -> Quality.SD
                    FaceCamQuality.P720 -> Quality.HD
                    FaceCamQuality.P1080 -> Quality.FHD
                }
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(quality))
                    .build()
                val vc = VideoCapture.withOutput(recorder)
                videoCapture = vc
                provider.bindToLifecycle(this, selector, previewUseCase, vc)
                if (isLiveRecording && activeCameraRecording == null) {
                    startSeparateFaceRecording()
                }
            } else {
                videoCapture = null
                provider.bindToLifecycle(this, selector, previewUseCase)
            }
            applyVisualSettings()
        } catch (e: Exception) {
            Log.e(TAG, "Camera bind failed: ${e.message}")
            // Fallback: try preview only without videoCapture
            if (currentSettings.recordSeparateTrack) {
                try {
                    provider.unbindAll()
                    provider.bindToLifecycle(this, selector, previewUseCase)
                    onError("face-only track unsupported on this device; overlay preview still active")
                    return
                } catch (_: Exception) {}
            }
            onError("camera is in use by another app or blocked during capture")
        }
    }

    private fun startSeparateFaceRecording() {
        val vc = videoCapture ?: return
        try {
            val fileName = FaceCamVisuals.generateFaceCamFileName()
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/$saveFolderName")
            }
            val outputOptions = MediaStoreOutputOptions.Builder(
                context.contentResolver,
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            ).setContentValues(values).build()

            activeCameraRecording = vc.output
                .prepareRecording(context, outputOptions)
                .start(ContextCompat.getMainExecutor(context)) { event ->
                    if (event is VideoRecordEvent.Finalize && event.hasError()) {
                        Log.w(TAG, "Separate face-cam recording error: ${event.error}")
                        activeCameraRecording = null
                    }
                }
        } catch (e: Exception) {
            Log.w(TAG, "Could not start separate face-cam track: ${e.message}")
        }
    }
}

/** Custom Nothing-style frame drawn over the clipped CameraX PreviewView with pulsing live dot. */
private class FaceCamFrameView(context: Context) : View(context) {
    private var shape: FaceCamShape = FaceCamShape.CIRCLE
    private var border: FaceCamBorder = FaceCamBorder.DOTTED
    private var thicknessDp: Float = 2f
    private var isLive: Boolean = false
    private var pulsePhase = 0f

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val pulseRunnable = object : Runnable {
        override fun run() {
            pulsePhase = (pulsePhase + 0.08f) % (2f * PI.toFloat())
            invalidate()
            if (isLive) postDelayed(this, 60L)
        }
    }

    fun configure(shape: FaceCamShape, border: FaceCamBorder, thicknessDp: Float, isLive: Boolean) {
        this.shape = shape
        this.border = border
        this.thicknessDp = thicknessDp
        setLive(isLive)
        invalidate()
    }

    fun setLive(live: Boolean) {
        if (this.isLive == live) return
        this.isLive = live
        removeCallbacks(pulseRunnable)
        if (live) post(pulseRunnable)
        invalidate()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(pulseRunnable)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        val strokePx = thicknessDp * density
        val inset = strokePx / 2f + 1.5f * density
        val rect = RectF(inset, inset, width - inset, height - inset)
        val radius = FaceCamVisuals.computeCornerRadiusPx(shape, width, height)

        val effectiveBorder = if (shape == FaceCamShape.DOT_MATRIX && border == FaceCamBorder.NONE) {
            FaceCamBorder.DOTTED
        } else border

        when (effectiveBorder) {
            FaceCamBorder.NONE -> Unit
            FaceCamBorder.WHITE -> {
                strokePaint.color = Color.WHITE
                strokePaint.strokeWidth = strokePx
                canvas.drawRoundRect(rect, radius, radius, strokePaint)
            }
            FaceCamBorder.RED -> {
                strokePaint.color = Color.parseColor("#D71921")
                strokePaint.strokeWidth = strokePx
                canvas.drawRoundRect(rect, radius, radius, strokePaint)
            }
            FaceCamBorder.DOTTED -> {
                val pulseAlpha = if (isLive) (160 + (95 * sin(pulsePhase)).toInt()).coerceIn(90, 255) else 220
                dotPaint.color = if (isLive) {
                    Color.argb(pulseAlpha, 215, 25, 33)
                } else {
                    Color.argb(220, 255, 255, 255)
                }
                val dotR = (strokePx * 0.7f).coerceIn(1.8f * density, 3.8f * density)
                val path = android.graphics.Path().apply {
                    addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW)
                }
                val pm = android.graphics.PathMeasure(path, true)
                val step = (dotR * 4.2f).coerceAtLeast(8f * density)
                val pos = FloatArray(2)
                var d = 0f
                while (d < pm.length) {
                    pm.getPosTan(d, pos, null)
                    canvas.drawCircle(pos[0], pos[1], dotR, dotPaint)
                    d += step
                }
            }
        }

        // Red "live" dot indicator in top-right corner while recording
        if (isLive) {
            val dotScale = 1f + 0.16f * sin(pulsePhase)
            val liveR = 5.5f * density * dotScale
            val cx = width - 16f * density
            val cy = 16f * density
            dotPaint.color = Color.parseColor("#D71921")
            canvas.drawCircle(cx, cy, liveR, dotPaint)
            strokePaint.color = Color.WHITE
            strokePaint.strokeWidth = 1.4f * density
            canvas.drawCircle(cx, cy, liveR, strokePaint)
        }
    }
}
