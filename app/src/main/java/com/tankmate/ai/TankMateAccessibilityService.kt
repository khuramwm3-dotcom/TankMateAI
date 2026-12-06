package com.tankmate.ai

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class TankMateAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile var instance: TankMateAccessibilityService? = null
    }

    private val handler = Handler(Looper.getMainLooper())
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    @Volatile private var running = false
    @Volatile private var ignoredNameVisibleUntil = 0L
    private var lastMoveAt = 0L
    private var screenW = 1080f
    private var screenH = 2400f

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        updateScreenSize()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // The screen is analyzed from screenshots; events are kept for service liveness only.
    }

    override fun onInterrupt() {
        stopAutomation()
    }

    override fun onDestroy() {
        stopAutomation()
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun startAutomation() {
        if (Build.VERSION.SDK_INT < 30) return
        updateScreenSize()
        running = true
        handler.removeCallbacks(loop)
        handler.post(loop)
    }

    fun stopAutomation() {
        running = false
        handler.removeCallbacks(loop)
    }

    private fun updateScreenSize() {
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        val wm = getSystemService(WINDOW_SERVICE) as android.view.WindowManager
        wm.defaultDisplay.getRealMetrics(dm)
        screenW = dm.widthPixels.toFloat()
        screenH = dm.heightPixels.toFloat()
    }

    private val loop = object : Runnable {
        override fun run() {
            if (!running) return
            if (Build.VERSION.SDK_INT >= 30) captureFrame()
            handler.postDelayed(this, 1300L)
        }
    }

    private fun captureFrame() {
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(result: ScreenshotResult) {
                        try {
                            val hardware = result.hardwareBuffer
                            val hwBitmap = Bitmap.wrapHardwareBuffer(hardware, result.colorSpace)
                            val bitmap = hwBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                            hardware.close()
                            if (bitmap != null) {
                                analyzeMinimap(bitmap)
                                readScreenText(bitmap)
                            }
                        } catch (_: Exception) { }
                    }

                    override fun onFailure(errorCode: Int) { }
                })
        } catch (_: Exception) { }
    }

    private fun analyzeMinimap(bitmap: Bitmap) {
        val w = bitmap.width
        val h = bitmap.height
        // In the supplied gameplay video the minimap is fixed in the upper-left corner.
        val left = 0
        val right = (w * 0.105f).toInt().coerceAtLeast(1)
        val top = (h * 0.025f).toInt()
        val bottom = (h * 0.24f).toInt().coerceAtMost(h)
        var sx = 0.0
        var sy = 0.0
        var count = 0
        var y = top
        while (y < bottom) {
            var x = left
            while (x < right) {
                val c = bitmap.getPixel(x, y)
                val red = (c shr 16) and 0xff
                val green = (c shr 8) and 0xff
                val blue = c and 0xff
                if (red > 175 && green < 105 && blue < 115 && red > green * 1.55) {
                    sx += x
                    sy += y
                    count++
                }
                x += 2
            }
            y += 2
        }
        if (count >= 3 && System.currentTimeMillis() >= ignoredNameVisibleUntil) {
            val targetX = (sx / count).toFloat()
            val targetY = (sy / count).toFloat()
            val mapCenterX = w * 0.05f
            val mapCenterY = h * 0.13f
            val dx = targetX - mapCenterX
            val dy = targetY - mapCenterY
            val aimX = (screenW * 0.50f + (dx / (w * 0.05f)) * screenW * 0.075f)
                .coerceIn(screenW * 0.34f, screenW * 0.66f)
            val aimY = (screenH * 0.52f + (dy / (h * 0.11f)) * screenH * 0.055f)
                .coerceIn(screenH * 0.42f, screenH * 0.62f)
            swipe(screenW * 0.50f, screenH * 0.52f, aimX, aimY, 180L)
            handler.postDelayed({
                if (running && System.currentTimeMillis() >= ignoredNameVisibleUntil) {
                    tap(screenW * 0.955f, screenH * 0.82f)
                }
            }, 230L)
        }

        val now = System.currentTimeMillis()
        if (now - lastMoveAt > 6500L) {
            lastMoveAt = now
            // Short forward nudge on the lower-left virtual joystick from the supplied HUD.
            swipe(screenW * 0.055f, screenH * 0.82f, screenW * 0.055f, screenH * 0.775f, 650L)
        }
    }

    private fun readScreenText(bitmap: Bitmap) {
        try {
            val input = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(input)
                .addOnSuccessListener { result ->
                    val text = result.text.uppercase(Locale.ROOT)
                    val ignored = getSharedPreferences("tankmate", MODE_PRIVATE)
                        .getString("ignored_names", "").orEmpty()
                        .split(",", "\n", ";")
                        .map { it.trim().uppercase(Locale.ROOT) }
                        .filter { it.length >= 3 }
                    if (ignored.any { text.contains(it) }) {
                        ignoredNameVisibleUntil = System.currentTimeMillis() + 2500L
                    }
                    // The supplied recording shows CONTINUE on the battle-results screen.
                    if (running && (text.contains("CONTINUE") || text.contains("NEXT BATTLE"))) {
                        handler.postDelayed({
                            if (running) tap(screenW * 0.945f, screenH * 0.955f)
                        }, 450L)
                    }
                }
        } catch (_: Exception) { }
    }

    private fun tap(x: Float, y: Float) {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 90)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }

    private fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Long) {
        val path = Path().apply {
            moveTo(x1.coerceIn(1f, screenW - 1), y1.coerceIn(1f, screenH - 1))
            lineTo(x2.coerceIn(1f, screenW - 1), y2.coerceIn(1f, screenH - 1))
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, max(100L, min(900L, duration)))
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }
}
