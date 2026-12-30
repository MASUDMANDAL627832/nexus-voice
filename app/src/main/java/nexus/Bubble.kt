package nexus

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.*
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

class Bubble(private val service: AccessibilityService, private val read: () -> Unit) {
    private val wm = service.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val collapse = Runnable { expand(false) }
    private var view: LinearLayout? = null
    private var expanded = false
    private var right = true
    private val params = WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; y = 400 }

    private fun dp(v: Int) = (v * service.resources.displayMetrics.density).toInt()
    private fun edge() = if (right) service.resources.displayMetrics.widthPixels else 0

    private fun item(label: String, action: () -> Unit) = TextView(service).apply {
        text = label; textSize = 16f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        minWidth = dp(48); minHeight = dp(48); setPadding(dp(14), 0, dp(14), 0)
        setOnClickListener { action(); handler.removeCallbacks(collapse); handler.postDelayed(collapse, 6000) }
    }

    fun show() {
        if (view != null) return
        view = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { setColor(Color.parseColor("#4F46E5")); cornerRadius = dp(24).toFloat() }
        }
        params.x = edge()
        fill()
        wm.addView(view, params)
    }

    fun hide() {
        handler.removeCallbacks(collapse)
        view?.let { wm.removeView(it) }
        view = null; expanded = false
    }

    private fun expand(open: Boolean) {
        val v = view ?: return
        expanded = open; fill(); params.x = edge(); wm.updateViewLayout(v, params)
        handler.removeCallbacks(collapse)
        if (open) handler.postDelayed(collapse, 6000)
    }

    private fun fill() {
        val v = view ?: return
        v.removeAllViews()
        v.alpha = if (expanded) 1f else 0.6f
        if (expanded) {
            v.addView(item("▶ পড়ো") { read() })
            v.addView(item("⏯ পজ / চালু") { Player.toggle() })
            v.addView(item("⏹ বন্ধ") { Player.stop() })
            v.addView(item("— ছোট করো") { expand(false) })
            return
        }
        val dot = item("🔊") {}
        var downX = 0f; var downY = 0f; var startY = 0; var moved = false
        dot.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; startY = params.y; moved = false }
                MotionEvent.ACTION_MOVE -> if (moved || abs(e.rawX - downX) + abs(e.rawY - downY) > dp(10)) {
                    moved = true; right = e.rawX > service.resources.displayMetrics.widthPixels / 2
                    params.x = edge(); params.y = startY + (e.rawY - downY).toInt(); wm.updateViewLayout(v, params)
                }
                MotionEvent.ACTION_UP -> if (!moved) expand(true)
            }
            true
        }
        v.addView(dot)
    }
}
