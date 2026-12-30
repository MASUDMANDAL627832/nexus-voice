package nexus

import android.accessibilityservice.AccessibilityService
import android.app.*
import android.content.*
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat

class ReaderService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var candidate: String? = null
    private var latest = ""
    private var seeded = false
    private val seen = LinkedHashSet<String>()
    private var bubble: Bubble? = null
    private val settle = Runnable { speakCandidate() }

    private val controls = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                "nexus.PAUSE" -> Player.pause()
                "nexus.RESUME" -> Player.resume()
                "nexus.STOP" -> Player.stop()
                "nexus.READ" -> { Player.stop(); if (latest.isNotEmpty()) Player.add(latest) }
            }
        }
    }

    override fun onServiceConnected() {
        Player.init(this)
        bubble = Bubble(this) { readScreen() }
        val filter = IntentFilter().apply { listOf("PAUSE", "RESUME", "STOP", "READ").forEach { addAction("nexus.$it") } }
        ContextCompat.registerReceiver(this, controls, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("nexus", "Playback", NotificationManager.IMPORTANCE_LOW))
        val note = Notification.Builder(this, "nexus").setContentTitle("NEXUS is on")
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off).setOngoing(true)
        listOf("PAUSE" to "Pause", "RESUME" to "Resume", "STOP" to "Stop").forEach { (a, label) ->
            val pi = PendingIntent.getBroadcast(this, 0, Intent("nexus.$a").setPackage(packageName), PendingIntent.FLAG_IMMUTABLE)
            note.addAction(Notification.Action.Builder(null as Icon?, label, pi).build())
        }
        nm.notify(1, note.build())
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString() ?: return
        if (pkg == packageName) return
        if (pkg in allowedApps()) bubble?.show() else bubble?.hide()
        if (pkg != "com.openai.chatgpt" || pkg !in allowedApps()) return
        val text = reply(root)
        if (text == candidate) return
        candidate = text
        handler.removeCallbacks(settle)
        handler.postDelayed(settle, 1800)
    }

    // Reads what is visible now. Only runs in apps the user allowed.
    private fun readScreen() {
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() !in allowedApps()) return
        val parts = mutableListOf<String>()
        fun walk(n: AccessibilityNodeInfo) {
            if (n.isPassword || n.isEditable) return
            val t = (n.text ?: if (n.childCount == 0) n.contentDescription else null)?.toString()?.trim().orEmpty()
            if (t.isNotEmpty() && n.isVisibleToUser && (!n.isClickable || t.length > 25)) parts += t
            for (i in 0 until n.childCount) n.getChild(i)?.let(::walk)
        }
        walk(root)
        Player.stop()
        Player.add(if (parts.isEmpty()) "No readable text found." else parts.joinToString("\n"))
    }

    // Heuristic: left-aligned text after the last indented (user) bubble is the reply.
    private fun reply(root: AccessibilityNodeInfo): String {
        val width = resources.displayMetrics.widthPixels
        val parts = mutableListOf<String>()
        fun walk(n: AccessibilityNodeInfo) {
            if (n.isPassword || n.isEditable) return
            val t = n.text?.toString()?.trim().orEmpty()
            if (t.isNotEmpty() && n.isVisibleToUser && !n.isClickable) {
                val r = Rect().also { n.getBoundsInScreen(it) }
                if (r.left > width * 0.18) parts.clear()
                else if (!t.matches(Regex("\\d{1,2}:\\d{2}.*|ChatGPT.*"))) parts += t
            }
            for (i in 0 until n.childCount) n.getChild(i)?.let(::walk)
        }
        walk(root)
        return parts.joinToString("\n")
    }

    private fun speakCandidate() {
        val text = candidate ?: return
        if (text.isEmpty()) { seeded = true; return }  // empty chat: the next reply is new
        latest = text
        if (!Player.prefs.getBoolean("auto", true)) { seen += text; if (seen.size > 20) seen.remove(seen.first()); return }
        if (!seeded) { seeded = true; seen += text; return }  // skip what was already on screen
        if (text in seen || (text.length > 40 && seen.any { it.contains(text) })) return
        val previous = seen.lastOrNull().orEmpty()
        // A scrolled long reply starts with the end of the previous snapshot: skip that overlap.
        val overlap = (minOf(previous.length, text.length) downTo 30).firstOrNull { previous.endsWith(text.take(it)) } ?: 0
        val fresh = if (previous.isNotEmpty() && text.startsWith(previous)) text.removePrefix(previous) else text.drop(overlap)
        seen += text
        if (seen.size > 20) seen.remove(seen.first())
        Player.add(fresh)
    }

    override fun onInterrupt() { Player.stop() }

    override fun onUnbind(intent: Intent?): Boolean {
        handler.removeCallbacks(settle); bubble?.hide(); bubble = null; seen.clear(); latest = ""; Player.stop()
        unregisterReceiver(controls)
        getSystemService(NotificationManager::class.java).cancel(1)
        return false
    }
}
