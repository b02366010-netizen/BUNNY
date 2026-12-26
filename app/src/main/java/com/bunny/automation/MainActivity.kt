package com.bunny.automation

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private val bg = Color.rgb(12, 16, 25)
    private val panel = Color.rgb(25, 32, 46)
    private val green = Color.rgb(34, 197, 94)
    private val uiHandler = Handler(Looper.getMainLooper())
    private var selectedMode = "HAPI MODE"
    private var deadline = 0L
    private lateinit var status: TextView
    private lateinit var secondsInput: EditText
    private lateinit var xInput: EditText
    private lateinit var yInput: EditText

    private val ticker = object : Runnable {
        override fun run() {
            if (deadline == 0L) return
            val left = ((deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L) + 999L) / 1000L
            status.text = "$selectedMode • Tap in ${left}s. You can leave BUNNY; keep Accessibility enabled."
            if (left > 0L) uiHandler.postDelayed(this, 250L)
            else {
                deadline = 0L
                status.text = TapAccessibilityService.lastResult
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized && deadline == 0L && TapAccessibilityService.isReady()) {
            status.text = "Accessibility service is ready."
        }
    }

    override fun onDestroy() {
        uiHandler.removeCallbacks(ticker)
        super.onDestroy()
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 28, 22, 24)
            setBackgroundColor(bg)
        }
        root.addView(TextView(this).apply {
            text = "ʙᴜɴɴʏ"
            textSize = 30f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "TIMED ROCKET TAP • CONTROL PANEL"
            textSize = 11f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 20)
        })

        root.addView(section("APP MODE"))
        val modes = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        modes.addView(modeButton("HAPI MODE"))
        modes.addView(modeButton("MASTI MODE"))
        root.addView(modes)

        root.addView(section("TIMER (SECONDS)"))
        secondsInput = numberInput("10")
        root.addView(secondsInput)
        root.addView(TextView(this).apply {
            text = "Set 1–3600 seconds. BUNNY will send one tap when the countdown ends."
            textSize = 11f
            setTextColor(Color.LTGRAY)
            setPadding(2, 6, 2, 0)
        })

        val dm = resources.displayMetrics
        root.addView(section("ROCKET TARGET • SCREEN PIXELS"))
        val coordinates = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        xInput = numberInput((dm.widthPixels / 2).toString())
        yInput = numberInput((dm.heightPixels / 2).toString())
        coordinates.addView(xInput, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = 8 })
        coordinates.addView(yInput, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(coordinates)
        root.addView(TextView(this).apply {
            text = "Screen size: ${dm.widthPixels} × ${dm.heightPixels}px. Enter the target's X (left→right) and Y (top→bottom) position."
            textSize = 11f
            setTextColor(Color.LTGRAY)
            setPadding(2, 6, 2, 0)
        })

        root.addView(section("STATUS"))
        status = TextView(this).apply {
            text = if (TapAccessibilityService.isReady()) "Accessibility service is ready." else "Enable Accessibility Service to use timed taps."
            textSize = 13f
            setTextColor(Color.WHITE)
            setPadding(14, 14, 14, 14)
            setBackgroundColor(panel)
        }
        root.addView(status)

        root.addView(section("CONTROLS"))
        root.addView(actionButton("ENABLE ACCESSIBILITY SERVICE") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(actionButton("START COUNTDOWN & TAP ONCE") { startSchedule() })
        root.addView(actionButton("STOP / CANCEL") {
            TapAccessibilityService.cancelTap()
            deadline = 0L
            uiHandler.removeCallbacks(ticker)
            status.text = "Stopped. No pending tap."
        })
        root.addView(actionButton("SEND ONE TEST TAP AT SCREEN CENTER") {
            if (TapAccessibilityService.performOneTap()) status.text = "Test tap request sent at screen center."
            else status.text = "Accessibility service is not enabled. Enable it first."
        })
        root.addView(TextView(this).apply {
            text = "Important: This performs one timed tap at the coordinates you enter. It does not detect Rocket/countdown events or guarantee execution after Android force-stops the service/device. Keep Accessibility enabled and use only where automation is permitted."
            textSize = 11f
            setTextColor(Color.GRAY)
            setPadding(2, 18, 2, 0)
        })
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun startSchedule() {
        val seconds = secondsInput.text.toString().toLongOrNull()
        val x = xInput.text.toString().toFloatOrNull()
        val y = yInput.text.toString().toFloatOrNull()
        if (seconds == null || seconds !in 1L..3600L) {
            status.text = "Enter a timer from 1 to 3600 seconds."
            return
        }
        if (x == null || y == null || x < 0f || y < 0f || x >= resources.displayMetrics.widthPixels || y >= resources.displayMetrics.heightPixels) {
            status.text = "Enter valid X/Y coordinates within this screen."
            return
        }
        if (!TapAccessibilityService.isReady()) {
            status.text = "Accessibility service is not enabled. Enable it above, then return here."
            return
        }
        if (TapAccessibilityService.scheduleTapAfter(seconds, x, y)) {
            deadline = SystemClock.elapsedRealtime() + seconds * 1000L
            uiHandler.removeCallbacks(ticker)
            uiHandler.post(ticker)
        } else status.text = "Could not schedule. Check Accessibility service and coordinates."
    }

    private fun numberInput(value: String) = EditText(this).apply {
        setText(value)
        setTextColor(Color.WHITE)
        setHintTextColor(Color.GRAY)
        inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        setPadding(14, 12, 14, 12)
        setBackgroundColor(panel)
        isSingleLine = true
    }

    private fun section(label: String) = TextView(this).apply {
        text = label
        textSize = 12f
        setTextColor(green)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(0, 20, 0, 9)
    }

    private fun modeButton(label: String): Button = Button(this).apply {
        text = label
        setTextColor(if (selectedMode == label) green else Color.WHITE)
        setBackgroundColor(panel)
        layoutParams = LinearLayout.LayoutParams(0, 54, 1f).apply {
            marginEnd = 8
        }

        setOnClickListener {
            val packageName = when (label) {
                "HAPI MODE" -> "com.mejoy.hapi"
                "MASTI MODE" -> "com.mejoyitservice.masti"
                else -> return@setOnClickListener
            }

            selectedMode = label
            status.text = "$label selected. Opening app..."
            (parent as? LinearLayout)?.let { row ->
                for (i in 0 until row.childCount) {
                    (row.getChildAt(i) as? Button)?.setTextColor(
                        if ((row.getChildAt(i) as? Button)?.text == selectedMode) green else Color.WHITE
                    )
                }
            }

            val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                startActivity(launchIntent)
            } else {
                Toast.makeText(
                    this@MainActivity,
                    "$label app is not installed or unavailable",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        setTextColor(Color.WHITE)
        setBackgroundColor(Color.rgb(42, 55, 76))
        setOnClickListener { action() }
    }
}
