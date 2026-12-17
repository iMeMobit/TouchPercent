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
import android.view.WindowManager
import android.widget.TextView
import kotlin.math.roundToInt

class CoordinateOverlayService : Service() {
    private lateinit var wm: WindowManager
    private var bar: TextView? = null
    private var dot: TextView? = null
    private lateinit var dotParams: WindowManager.LayoutParams
    private var screenW = 1
    private var screenH = 1
    private var dotSize = 16
    private var density = 1f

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
        dotSize = dp(16)

        val top = TextView(this).apply {
            text = "X 50.0%     Y 50.0%"
            textSize = 14f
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

        val bubble = TextView(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(105, 50, 220, 205))
                setStroke(dp(1), Color.argb(220, 80, 245, 225))
            }
            alpha = 0.82f
            elevation = dp(5).toFloat()
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        view.tag = floatArrayOf(event.rawX - dotParams.x, event.rawY - dotParams.y)
                        updatePercentages()
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val offset = view.tag as? FloatArray
                        if (offset != null) {
                            dotParams.x = (event.rawX - offset[0]).roundToInt().coerceIn(0, (screenW - dotSize).coerceAtLeast(0))
                            dotParams.y = (event.rawY - offset[1]).roundToInt().coerceIn(0, (screenH - dotSize).coerceAtLeast(0))
                            wm.updateViewLayout(view, dotParams)
                            updatePercentages()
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
            dotSize, dotSize, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = ((screenW - dotSize) / 2).coerceAtLeast(0)
            y = (screenH / 2 - dotSize / 2).coerceAtLeast(0)
        }
        bar = top
        dot = bubble
        wm.addView(top, barParams)
        wm.addView(bubble, dotParams)
        updatePercentages()
    }

    private fun updatePercentages() {
        val centerX = dotParams.x + dotSize / 2
        val centerY = dotParams.y + dotSize / 2
        val xPercent = centerX * 100.0 / screenW
        val yPercent = centerY * 100.0 / screenH
        bar?.text = String.format(java.util.Locale.US, "X  %.1f%%       Y  %.1f%%", xPercent, yPercent)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshSize()
        dotParams.x = dotParams.x.coerceIn(0, (screenW - dotSize).coerceAtLeast(0))
        dotParams.y = dotParams.y.coerceIn(0, (screenH - dotSize).coerceAtLeast(0))
        dot?.let { wm.updateViewLayout(it, dotParams) }
        updatePercentages()
    }

    override fun onDestroy() {
        dot?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        bar?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        dot = null
        bar = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}