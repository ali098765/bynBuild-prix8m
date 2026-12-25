package com.nabdai.app.overlay

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

class SubtitleOverlayService : Service() {
    private lateinit var wm: WindowManager
    private var view: TextView? = null
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (view == null) {
            wm = getSystemService(WINDOW_SERVICE) as WindowManager
            view = TextView(this).apply {
                setTextColor(Color.WHITE); textSize = 22f; typeface = Typeface.create("sans-serif", Typeface.BOLD)
                setShadowLayer(5f, 2f, 2f, Color.BLACK); gravity = Gravity.CENTER
                setPadding(20, 8, 20, 8); text = ""
            }
            val params = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT).apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; y = 90 }
            wm.addView(view, params)
        }
        intent?.getStringExtra("subtitle")?.let { update(it) }
        return START_STICKY
    }
    private fun update(value: String) { view?.post { view?.text = value.lines().takeLast(2).joinToString("\n") } }
    override fun onDestroy() { view?.let { wm.removeView(it) }; view = null; super.onDestroy() }
}
