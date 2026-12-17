package com.touchpercent.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color

class MainActivity : Activity() {
    private lateinit var status: TextView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 32, 28, 32)
            setBackgroundColor(Color.rgb(12, 20, 35))
        }
        val title = TextView(this).apply {
            text = "TouchPercent"
            textSize = 30f
            setTextColor(Color.rgb(75, 224, 207))
            gravity = Gravity.CENTER
        }
        val desc = TextView(this).apply {
            text = "حرّك النقطة الصغيرة إلى المكان المطلوب، وستتغير النسب المئوية في الشريط الثابت أعلى الشاشة مباشرةً."
            textSize = 17f
            setTextColor(Color.rgb(220, 228, 240))
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 24)
        }
        status = TextView(this).apply {
            text = "يحتاج التطبيق إذن الظهور فوق التطبيقات فقط."
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(165, 180, 200))
            setPadding(0, 14, 0, 20)
        }
        val start = Button(this).apply {
            text = "تشغيل محدد المواقع"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                } else {
                    startService(Intent(this@MainActivity, CoordinateOverlayService::class.java))
                    status.text = "المؤشر يعمل — اسحب النقطة لتحديد الموقع."
                }
            }
        }
        val stop = Button(this).apply {
            text = "إيقاف المؤشر"
            setOnClickListener {
                stopService(Intent(this@MainActivity, CoordinateOverlayService::class.java))
                status.text = "تم إيقاف المؤشر."
            }
        }
        root.addView(title)
        root.addView(desc)
        root.addView(start)
        root.addView(stop)
        root.addView(status)
        setContentView(root)
    }
    override fun onResume() {
        super.onResume()
        if (::status.isInitialized && Settings.canDrawOverlays(this)) {
            status.text = "الإذن متاح — شغّل محدد المواقع."
        }
    }
}