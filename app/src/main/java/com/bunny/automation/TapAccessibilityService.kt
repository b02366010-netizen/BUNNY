package com.bunny.automation

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

/** Executes one explicitly scheduled tap while the user-enabled accessibility service is active. */
class TapAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var pendingTap: Runnable? = null

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = cancelScheduledTap()

    override fun onServiceConnected() {
        super.onServiceConnected()
        active = this
    }

    override fun onDestroy() {
        cancelScheduledTap()
        if (active === this) active = null
        super.onDestroy()
    }

    private fun sendTap(x: Float, y: Float): Boolean {
        val width = resources.displayMetrics.widthPixels.toFloat()
        val height = resources.displayMetrics.heightPixels.toFloat()
        if (x < 0f || y < 0f || x >= width || y >= height) return false

        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 70L))
            .build()
        return dispatchGesture(gesture, object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                lastResult = "Tap completed at (${x.toInt()}, ${y.toInt()})"
            }
            override fun onCancelled(gestureDescription: GestureDescription?) {
                lastResult = "Tap was cancelled by Android"
            }
        }, handler)
    }

    @Synchronized
    private fun scheduleTap(delaySeconds: Long, x: Float, y: Float): Boolean {
        if (delaySeconds !in 1L..3600L) return false
        val width = resources.displayMetrics.widthPixels.toFloat()
        val height = resources.displayMetrics.heightPixels.toFloat()
        if (x < 0f || y < 0f || x >= width || y >= height) return false

        cancelScheduledTap()
        val task = Runnable {
            pendingTap = null
            val accepted = sendTap(x, y)
            lastResult = if (accepted) "Tap sent to Android" else "Android rejected the tap request"
        }
        pendingTap = task
        handler.postDelayed(task, delaySeconds * 1000L)
        scheduledAtElapsed = android.os.SystemClock.elapsedRealtime() + delaySeconds * 1000L
        lastResult = "Scheduled: tap in $delaySeconds seconds"
        return true
    }

    @Synchronized
    private fun cancelScheduledTap() {
        pendingTap?.let(handler::removeCallbacks)
        pendingTap = null
        scheduledAtElapsed = 0L
        lastResult = "Schedule cancelled"
    }

    companion object {
        @Volatile private var active: TapAccessibilityService? = null
        @Volatile var scheduledAtElapsed: Long = 0L
            private set
        @Volatile var lastResult: String = "Accessibility service is not connected"
            private set

        fun isReady(): Boolean = active != null
        fun scheduleTapAfter(delaySeconds: Long, x: Float, y: Float): Boolean =
            active?.scheduleTap(delaySeconds, x, y) ?: false
        fun cancelTap() { active?.cancelScheduledTap() }
        fun performOneTap(): Boolean {
            val service = active ?: return false
            val dm = service.resources.displayMetrics
            return service.sendTap(dm.widthPixels / 2f, dm.heightPixels / 2f)
        }
    }
}
