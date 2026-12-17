package com.touchpercent.app

import android.app.Service
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.roundToInt

class CoordinateOverlayService : Service() {
    private lateinit var wm: WindowManager
    private var bar: TextView? = null
    private var dragHandle: FrameLayout? = null
    private lateinit var dotParams: WindowManager.LayoutParams
    private var screenW = 1
    private var screenH = 1
    private var touchSize = 48
    private var dotSize = 10
    private var density = 1f
    private var downRawX = 0f
    private var downRawY = 0f
    private var downWindowX = 0
    private var downWindowY = 0

    private fun dp(value: Int): Int = (value * density).roundToInt()

    private fun refreshSize() {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        screenW = metrics.widthPixels.coerceAtLeast(1)
        screenH = metrics.heightPixels.coerceAtLeast(1)
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        density = resources.displayMetrics.density
        refreshSize()
        touchSize = dp(48)
        dotSize = dp(10)

        val top = TextView(this).apply {
            text = "X  50.0%     Y  50.0%\nX  400 px     Y  900 px"
            textSize = 13f
            setLineSpacing(dp(2).toFloat(), 1.0f)
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(7), dp(18), dp(7))
            background = GradientDrawable().apply {
                setColor(Color.argb(238, 12, 24, 42))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.argb(180, 65, 218, 205))
            }
            elevation = dp(8).toFloat()
        }

        // A generous invisible touch target makes the tiny visible point easy to drag.
        val handle = FrameLayout(this).apply {
            isClickable = true
            val visibleDot = View(this@CoordinateOverlayService).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(110, 50, 220, 205))
                    setStroke(dp(1), Color.argb(235, 80, 245, 225))
                }
                elevation = dp(3).toFloat()
            }
            addView(visibleDot, FrameLayout.LayoutParams(dotSize, dotSize, Gravity.CENTER))
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downRawX = event.rawX
                        downRawY = event.rawY
                        downWindowX = dotParams.x
                        downWindowY = dotParams.y
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - downRawX).roundToInt()
                        val dy = (event.rawY - downRawY).roundToInt()
                        dotParams.x = (downWindowX + dx).coerceIn(0, (screenW - touchSize).coerceAtLeast(0))
                        dotParams.y = (downWindowY + dy).coerceIn(0, (screenH - touchSize).coerceAtLeast(0))
                        try {
                            wm.updateViewLayout(view, dotParams)
                            updatePercentages()
                        } catch (_: IllegalArgumentException) {
                            // The overlay may have been removed while the gesture was active.
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        updatePercentages()
                        true
                    }
                    else -> true
                }
            }
        }

        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val barParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(8)
        }
        dotParams = WindowManager.LayoutParams(
            touchSize, touchSize, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = ((screenW - touchSize) / 2).coerceAtLeast(0)
            y = (screenH / 2 - touchSize / 2).coerceAtLeast(0)
        }
        bar = top
        dragHandle = handle
        wm.addView(top, barParams)
        wm.addView(handle, dotParams)
        updatePercentages()
    }

    private fun updatePercentages() {
        val centerX = dotParams.x + touchSize / 2
        val centerY = dotParams.y + touchSize / 2
        val xPercent = centerX * 100.0 / screenW
        val yPercent = centerY * 100.0 / screenH
        bar?.text = String.format(\n            java.util.Locale.US,\n            "X  %.1f%%     Y  %.1f%%\\nX  %d px     Y  %d px",\n            xPercent, yPercent, centerX, centerY\n        )
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshSize()
        dotParams.x = dotParams.x.coerceIn(0, (screenW - touchSize).coerceAtLeast(0))
        dotParams.y = dotParams.y.coerceIn(0, (screenH - touchSize).coerceAtLeast(0))
        dragHandle?.let { wm.updateViewLayout(it, dotParams) }
        updatePercentages()
    }

    override fun onDestroy() {
        dragHandle?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        bar?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        dragHandle = null
        bar = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}