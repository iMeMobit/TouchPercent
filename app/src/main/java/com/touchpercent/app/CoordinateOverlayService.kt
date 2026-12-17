package com.touchpercent.app

import android.app.Service
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import kotlin.math.roundToInt

class CoordinateOverlayService : Service() {
    private lateinit var windowManager: WindowManager
    private var bubble: TextView? = null
    private lateinit var params: WindowManager.LayoutParams
    private var startX = 0
    private var startY = 0
    private var touchX = 0f
    private var touchY = 0f
    private var screenW = 1
    private var screenH = 1

    private fun refreshScreenSize() {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(metrics)
        screenW = metrics.widthPixels.coerceAtLeast(1)
        screenH = metrics.heightPixels.coerceAtLeast(1)
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        refreshScreenSize()

        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                   else WindowManager.LayoutParams.TYPE_PHONE
        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenW / 2
            y = screenH / 3
        }
        val label = TextView(this).apply {
            textSize = 13f
            setTextColor(0xffffffff.toInt())
            setBackgroundColor(0xdd172b4d.toInt())
            setPadding(18, 14, 18, 14)
            text = "اسحب المؤشر لتحديد الموقع"
            elevation = 12f
        }
        label.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (event.rawX - touchX).roundToInt()
                    params.y = startY + (event.rawY - touchY).roundToInt()
                    params.x = params.x.coerceIn(0, (screenW - view.width).coerceAtLeast(0))
                    params.y = params.y.coerceIn(0, (screenH - view.height).coerceAtLeast(0))
                    val px = (params.x + view.width / 2).coerceIn(0, screenW)
                    val py = (params.y + view.height / 2).coerceIn(0, screenH)
                    val xp = px * 100.0 / screenW
                    val yp = py * 100.0 / screenH
                    label.text = "X: " + px + " (" + String.format("%.1f", xp) + "%)\nY: " + py + " (" + String.format("%.1f", yp) + "%)"
                    windowManager.updateViewLayout(view, params)
                    true
                }
                MotionEvent.ACTION_UP -> true
                else -> false
            }
        }
        bubble = label
        windowManager.addView(label, params)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshScreenSize()
        bubble?.let { view ->
            params.x = params.x.coerceIn(0, (screenW - view.width).coerceAtLeast(0))
            params.y = params.y.coerceIn(0, (screenH - view.height).coerceAtLeast(0))
            windowManager.updateViewLayout(view, params)
        }
    }

    override fun onDestroy() {
        bubble?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        bubble = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
