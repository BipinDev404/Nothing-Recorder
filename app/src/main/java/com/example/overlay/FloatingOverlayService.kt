package com.example.overlay

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import com.example.data.model.RecordingState
import com.example.recorder.RecordingStateHolder
import com.example.recorder.ScreenRecorderService
import com.example.util.FormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Floating draggable circular red-dot bubble (SYSTEM_ALERT_WINDOW).
 * Snaps to screen edges, expands into Pause/Resume, Stop, Mic toggle, and Draw mode.
 * Also provides an on-screen annotation Canvas (pen / highlighter / eraser / clear).
 */
class FloatingOverlayService : Service() {

    companion object {
        const val ACTION_SHOW = "com.example.overlay.ACTION_SHOW"
        const val ACTION_HIDE = "com.example.overlay.ACTION_HIDE"

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            context.startService(Intent(context, FloatingOverlayService::class.java).apply {
                action = ACTION_SHOW
            })
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingOverlayService::class.java))
        }
    }

    private lateinit var windowManager: WindowManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var bubbleView: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var drawingOverlay: ScreenDrawView? = null
    private var drawingToolbar: LinearLayout? = null

    private var isExpanded = false
    private var isDrawing = false

    private var timerText: TextView? = null
    private var pauseBtn: TextView? = null
    private var micBtn: TextView? = null
    private var expandedRow: LinearLayout? = null
    private var dotCore: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_HIDE || !Settings.canDrawOverlays(this)) {
            removeAllViews()
            RecordingStateHolder.setOverlayVisible(false)
            stopSelf()
            return START_NOT_STICKY
        }

        if (bubbleView == null) {
            createBubbleView()
            observeState()
            RecordingStateHolder.setOverlayVisible(true)
        }
        return START_NOT_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createBubbleView() {
        val density = resources.displayMetrics.density
        val sizePx = (52 * density).toInt()
        val pad = (8 * density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 28 * density
                setColor(Color.parseColor("#E6000000"))
                setStroke((1 * density).toInt().coerceAtLeast(1), Color.parseColor("#3A3A3A"))
            }
            setPadding((6 * density).toInt(), (4 * density).toInt(), (6 * density).toInt(), (4 * density).toInt())
        }

        val dotContainer = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                (40 * density).toInt(),
                (40 * density).toInt()
            )
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1A1A1A"))
                setStroke((1 * density).toInt().coerceAtLeast(1), Color.parseColor("#2B2B2B"))
            }
        }

        val dot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                (14 * density).toInt(),
                (14 * density).toInt()
            )
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#D71921"))
            }
        }
        dotCore = dot
        dotContainer.addView(dot)
        root.addView(dotContainer)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(pad, 0, pad / 2, 0)
        }
        expandedRow = controls

        timerText = makeChip("00:00", "#FFFFFF", false)
        pauseBtn = makeChip("pause", "#FFFFFF", true) {
            val st = RecordingStateHolder.state.value
            when (st) {
                is RecordingState.Recording -> startService(ScreenRecorderService.actionIntent(this, ScreenRecorderService.ACTION_PAUSE))
                is RecordingState.Paused -> startService(ScreenRecorderService.actionIntent(this, ScreenRecorderService.ACTION_RESUME))
                else -> launchAppForRecord()
            }
        }
        micBtn = makeChip("mic", "#8A8A8A", true) {
            startService(ScreenRecorderService.actionIntent(this, ScreenRecorderService.ACTION_TOGGLE_MIC_MUTE))
        }
        val drawBtn = makeChip("draw", "#FFFFFF", true) {
            toggleDrawingOverlay()
        }
        val stopBtn = makeChip("stop", "#D71921", true) {
            if (RecordingStateHolder.isActive) {
                startService(ScreenRecorderService.actionIntent(this, ScreenRecorderService.ACTION_STOP))
            } else {
                removeAllViews()
                RecordingStateHolder.setOverlayVisible(false)
                stopSelf()
            }
        }

        controls.addView(timerText)
        controls.addView(pauseBtn)
        controls.addView(micBtn)
        controls.addView(drawBtn)
        controls.addView(stopBtn)
        root.addView(controls)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = resources.displayMetrics.widthPixels - sizePx - (12 * density).toInt()
            y = (resources.displayMetrics.heightPixels * 0.35f).toInt()
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        dotContainer.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    try { windowManager.updateViewLayout(root, params) } catch (_: Exception) {}
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        isExpanded = !isExpanded
                        controls.visibility = if (isExpanded) View.VISIBLE else View.GONE
                    } else {
                        // Snap to nearest horizontal screen edge
                        val screenW = resources.displayMetrics.widthPixels
                        val mid = screenW / 2
                        params.x = if (params.x + root.width / 2 < mid) {
                            (8 * density).toInt()
                        } else {
                            (screenW - root.width - (8 * density).toInt()).coerceAtLeast(0)
                        }
                    }
                    try { windowManager.updateViewLayout(root, params) } catch (_: Exception) {}
                    true
                }
                else -> false
            }
        }

        bubbleView = root
        bubbleParams = params
        try {
            windowManager.addView(root, params)
        } catch (_: Exception) {
            bubbleView = null
            stopSelf()
        }
    }

    private fun makeChip(
        label: String,
        colorHex: String,
        clickable: Boolean,
        onClick: (() -> Unit)? = null
    ): TextView {
        val density = resources.displayMetrics.density
        return TextView(this).apply {
            text = label
            textSize = 11f
            setTextColor(Color.parseColor(colorHex))
            typeface = android.graphics.Typeface.MONOSPACE
            setPadding((10 * density).toInt(), (8 * density).toInt(), (10 * density).toInt(), (8 * density).toInt())
            if (clickable) {
                setOnClickListener { onClick?.invoke() }
            }
        }
    }

    private fun toggleDrawingOverlay() {
        if (isDrawing) {
            removeDrawingViews()
            isDrawing = false
            return
        }
        val drawView = ScreenDrawView(this)
        val drawParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        val density = resources.displayMetrics.density
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 24 * density
                setColor(Color.parseColor("#E6000000"))
                setStroke((1 * density).toInt().coerceAtLeast(1), Color.parseColor("#3A3A3A"))
            }
            setPadding((8 * density).toInt(), (4 * density).toInt(), (8 * density).toInt(), (4 * density).toInt())
        }
        toolbar.addView(makeChip("pen", "#D71921", true) { drawView.setMode(ScreenDrawView.Mode.PEN) })
        toolbar.addView(makeChip("mark", "#FFFFFF", true) { drawView.setMode(ScreenDrawView.Mode.HIGHLIGHTER) })
        toolbar.addView(makeChip("erase", "#8A8A8A", true) { drawView.setMode(ScreenDrawView.Mode.ERASER) })
        toolbar.addView(makeChip("clear", "#8A8A8A", true) { drawView.clearAll() })
        toolbar.addView(makeChip("done", "#FFFFFF", true) {
            removeDrawingViews()
            isDrawing = false
        })

        val toolParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = (40 * density).toInt()
        }

        try {
            windowManager.addView(drawView, drawParams)
            windowManager.addView(toolbar, toolParams)
            drawingOverlay = drawView
            drawingToolbar = toolbar
            isDrawing = true
        } catch (_: Exception) {
            removeDrawingViews()
        }
    }

    private fun removeDrawingViews() {
        drawingOverlay?.let { try { windowManager.removeView(it) } catch (_: Exception) {} }
        drawingToolbar?.let { try { windowManager.removeView(it) } catch (_: Exception) {} }
        drawingOverlay = null
        drawingToolbar = null
    }

    private fun observeState() {
        scope.launch {
            RecordingStateHolder.state.collect { state ->
                when (state) {
                    is RecordingState.Recording -> {
                        timerText?.text = FormatUtils.formatDuration(state.elapsedMs)
                        pauseBtn?.text = "pause"
                        micBtn?.setTextColor(Color.parseColor(if (state.micMuted) "#555555" else "#FFFFFF"))
                        (dotCore?.background as? GradientDrawable)?.setColor(Color.parseColor("#D71921"))
                    }
                    is RecordingState.Paused -> {
                        timerText?.text = FormatUtils.formatDuration(state.elapsedMs)
                        pauseBtn?.text = "resume"
                        micBtn?.setTextColor(Color.parseColor(if (state.micMuted) "#555555" else "#FFFFFF"))
                        (dotCore?.background as? GradientDrawable)?.setColor(Color.parseColor("#FFFFFF"))
                    }
                    is RecordingState.Countdown -> {
                        timerText?.text = "-${state.secondsRemaining}s"
                        pauseBtn?.text = "wait"
                    }
                    else -> {
                        timerText?.text = "idle"
                        pauseBtn?.text = "rec"
                        (dotCore?.background as? GradientDrawable)?.setColor(Color.parseColor("#D71921"))
                    }
                }
            }
        }
    }

    private fun launchAppForRecord() {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = MainActivity.ACTION_SHORTCUT_RECORD
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
    }

    private fun removeAllViews() {
        removeDrawingViews()
        bubbleView?.let { try { windowManager.removeView(it) } catch (_: Exception) {} }
        bubbleView = null
        bubbleParams = null
    }

    override fun onDestroy() {
        removeAllViews()
        RecordingStateHolder.setOverlayVisible(false)
        scope.cancel()
        super.onDestroy()
    }
}

private class ScreenDrawView(context: Context) : View(context) {
    enum class Mode { PEN, HIGHLIGHTER, ERASER }

    private data class Stroke(val path: Path, val paint: Paint)

    private val strokes = mutableListOf<Stroke>()
    private var currentPath: Path? = null
    private var currentPaint: Paint? = null
    private var mode = Mode.PEN

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    fun setMode(newMode: Mode) {
        mode = newMode
    }

    fun clearAll() {
        strokes.clear()
        invalidate()
    }

    private fun buildPaint(): Paint {
        val density = resources.displayMetrics.density
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            when (mode) {
                Mode.PEN -> {
                    color = Color.parseColor("#D71921")
                    strokeWidth = 4f * density
                }
                Mode.HIGHLIGHTER -> {
                    color = Color.argb(110, 255, 255, 255)
                    strokeWidth = 18f * density
                }
                Mode.ERASER -> {
                    xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
                    strokeWidth = 26f * density
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                val p = Path().apply { moveTo(event.x, event.y) }
                val paint = buildPaint()
                currentPath = p
                currentPaint = paint
                strokes.add(Stroke(p, paint))
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                currentPath?.lineTo(event.x, event.y)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                currentPath = null
                currentPaint = null
                return true
            }
        }
        return false
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        for (s in strokes) {
            canvas.drawPath(s.path, s.paint)
        }
    }
}
