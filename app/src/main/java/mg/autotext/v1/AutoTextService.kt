package mg.autotext.v1

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button

class AutoTextService : AccessibilityService() {

    private var running = false
    private var lastTapMs = 0L
    private var toggleBtn: Button? = null
    private val handler = Handler(Looper.getMainLooper())
    private val targets = setOf("follow", "suivre", "s'abonner")

    private val tick = object : Runnable {
        override fun run() {
            if (running) {
                tryTapFollow()
                handler.postDelayed(this, 1000L)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        showFloatingButton()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    private fun tryTapFollow() {
        val now = System.currentTimeMillis()
        if (now - lastTapMs < 2500L) return

        val root = rootInActiveWindow ?: return
        val screenH = resources.displayMetrics.heightPixels
        val match = findFollowNode(root, screenH) ?: return

        val rect = Rect()
        match.getBoundsInScreen(rect)
        if (rect.isEmpty) return

        lastTapMs = now
        tap(rect.centerX().toFloat(), rect.centerY().toFloat())
    }

    private fun findFollowNode(node: AccessibilityNodeInfo, screenH: Int): AccessibilityNodeInfo? {
        if (node.isVisibleToUser) {
            val txt = (node.text ?: node.contentDescription ?: "").toString().trim().lowercase()
            if (txt in targets) {
                val r = Rect()
                node.getBoundsInScreen(r)
                if (!r.isEmpty && r.width() > 40 && r.height() in 20..220 &&
                    r.top >= screenH * 0.12 && r.bottom <= screenH * 0.75
                ) {
                    return node
                }
            }
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findFollowNode(child, screenH)
            if (found != null) return found
        }
        return null
    }

    private fun tap(x: Float, y: Float) {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 80L)
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun showFloatingButton() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val btn = Button(this).apply {
            text = "START"
            setBackgroundColor(Color.parseColor("#2E7D32"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                running = !running
                text = if (running) "STOP" else "START"
                setBackgroundColor(Color.parseColor(if (running) "#C62828" else "#2E7D32"))
                handler.removeCallbacks(tick)
                if (running) handler.post(tick)
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 24
            y = 180
        }

        handler.post {
            wm.addView(btn, params)
            toggleBtn = btn
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        running = false
        handler.removeCallbacks(tick)
        toggleBtn?.let {
            val wm = getSystemService(WINDOW_SERVICE) as WindowManager
            runCatching { wm.removeView(it) }
        }
        toggleBtn = null
    }

    override fun onInterrupt() {}
}
