package com.touchpercent.app

import android.app.Service
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.concurrent.thread
import kotlin.math.roundToInt

class CoordinateOverlayService : Service() {
    private lateinit var wm: WindowManager
    private var bar: TextView? = null
    private var readerThread: Thread? = null
    @Volatile private var running = false
    @Volatile private var inputProcess: Process? = null
    private var screenW = 1
    private var screenH = 1

    private fun refreshSize() {
        val m = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(m)
        screenW = m.widthPixels.coerceAtLeast(1)
        screenH = m.heightPixels.coerceAtLeast(1)
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        refreshSize()
        val density = resources.displayMetrics.density
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        val label = TextView(this).apply {
            text = "TouchPercent  •  جارٍ تهيئة قراءة اللمس..."
            textSize = 13f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(22, 35, 58))
            gravity = Gravity.CENTER_VERTICAL
            setPadding((16*density).roundToInt(), 0, (16*density).roundToInt(), 0)
            elevation = 8f
        }
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            (48*density).roundToInt(),
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        bar = label
        wm.addView(label, p)
        startRawTouchMonitor()
    }

    private data class Axis(val min: Long, val max: Long)
    private data class TouchDevice(val path: String, val x: Axis, val y: Axis)

    private fun discoverTouchDevice(): TouchDevice? {
        val proc = ProcessBuilder("su", "-c", "getevent -lp").redirectErrorStream(true).start()
        val output = proc.inputStream.bufferedReader().use { it.readText() }
        proc.waitFor()
        val blocks = output.split(Regex("(?=add device \\d+:)"))
        for (block in blocks) {
            val path = Regex("add device \\d+:\\s*(/dev/input/event\\d+)").find(block)?.groupValues?.get(1) ?: continue
            fun axis(names: String): Axis? {
                val line = block.lines().firstOrNull { names.split("|").any { n -> it.contains(n) } && it.contains("min") && it.contains("max") } ?: return null
                val min = Regex("min\\s+(-?\\d+)").find(line)?.groupValues?.get(1)?.toLongOrNull() ?: return null
                val max = Regex("max\\s+(-?\\d+)").find(line)?.groupValues?.get(1)?.toLongOrNull() ?: return null
                return if (max > min) Axis(min, max) else null
            }
            val x = axis("ABS_MT_POSITION_X|ABS_X")
            val y = axis("ABS_MT_POSITION_Y|ABS_Y")
            if (x != null && y != null) return TouchDevice(path, x, y)
        }
        return null
    }

    private fun startRawTouchMonitor() {
        running = true
        readerThread = thread(name = "TouchPercentInput", isDaemon = true) {
            try {
                val device = discoverTouchDevice()
                if (device == null) {
                    show("تعذّر تحديد شاشة اللمس — تحقق من صلاحية الروت")
                    return@thread
                }
                show("جاهز • المس أي مكان لعرض X و Y")
                val proc = ProcessBuilder("su", "-c", "getevent -lt ${device.path}").redirectErrorStream(true).start()
                inputProcess = proc
                var rawX: Long? = null
                var rawY: Long? = null
                BufferedReader(InputStreamReader(proc.inputStream)).useLines { lines ->
                    lines.forEach { line ->
                        if (!running) return@forEach
                        val match = Regex("(?:ABS_MT_POSITION_X|ABS_MT_POSITION_Y|ABS_X|ABS_Y)\\s+([0-9a-fA-F]+)").find(line)
                        val value = match?.groupValues?.get(1)?.toLongOrNull(16)
                        if (value != null && (line.contains("ABS_MT_POSITION_X") || line.contains("ABS_X"))) rawX = value
                        if (value != null && (line.contains("ABS_MT_POSITION_Y") || line.contains("ABS_Y"))) rawY = value
                        if (line.contains("SYN_REPORT") && rawX != null && rawY != null) {
                            val px = (((rawX!! - device.x.min).toDouble() / (device.x.max - device.x.min)) * (screenW - 1)).roundToInt().coerceIn(0, screenW - 1)
                            val py = (((rawY!! - device.y.min).toDouble() / (device.y.max - device.y.min)) * (screenH - 1)).roundToInt().coerceIn(0, screenH - 1)
                            val xp = px * 100.0 / screenW
                            val yp = py * 100.0 / screenH
                            show("X: $px  (${String.format("%.1f", xp)}%)     Y: $py  (${String.format("%.1f", yp)}%)")
                        }
                    }
                }
            } catch (e: Exception) {
                show("تعذّرت قراءة اللمس — امنح التطبيق صلاحية الروت")
            }
        }
    }

    private fun show(message: String) { bar?.post { bar?.text = message } }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshSize()
    }

    override fun onDestroy() {
        running = false
        readerThread?.interrupt()
        inputProcess?.destroy()
        inputProcess = null
        bar?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        bar = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
