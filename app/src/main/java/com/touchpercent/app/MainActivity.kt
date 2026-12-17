package com.touchpercent.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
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
            setBackgroundColor(Color.rgb(247, 248, 250))
        }
        val title = TextView(this).apply {
            text = "TouchPercent"
            textSize = 28f
            setTextColor(Color.rgb(25, 45, 75))
            gravity = Gravity.CENTER
        }
        val desc = TextView(this).apply {
            text = "يعرض إحداثيات لمساتك مباشرة في شريط ثابت أعلى الشاشة، دون تغطية الأزرار أو اعتراض النقرات."
            textSize = 17f
            setTextColor(Color.DKGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 22, 0, 22)
        }
        status = TextView(this).apply {
            text = "يتطلب إذن الظهور فوق التطبيقات، وسيطلب إذن الروت لقراءة إحداثيات اللمس دون تعطيل النقر."
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.DKGRAY)
            setPadding(0, 12, 0, 20)
        }
        val start = Button(this).apply {
            text = "تشغيل الشريط العلوي"
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                } else {
                    startService(Intent(this@MainActivity, CoordinateOverlayService::class.java))
                    status.text = "إذا ظهرت نافذة KernelSU Next، امنح TouchPercent صلاحية الروت."
                }
            }
        }
        val stop = Button(this).apply {
            text = "إيقاف الشريط"
            setOnClickListener {
                stopService(Intent(this@MainActivity, CoordinateOverlayService::class.java))
                status.text = "تم إيقاف الشريط."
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
        if (::status.isInitialized && Settings.canDrawOverlays(this)) status.text = "إذن الظهور فوق التطبيقات متاح."
    }
}
