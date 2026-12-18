package com.example.reacthack.data.capture

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import com.example.reacthack.domain.metrics.Stats
import com.example.reacthack.domain.model.Config
import com.example.reacthack.domain.model.Mode

enum class CounterStatus {
    Off,
    Visible,
    NoPermission,
    NoSpace,
    Unavailable,
}

internal fun Stats.counterText(mode: Mode, waiting: Boolean = false): String {
    val label =
        if (waiting) "Esperando app"
        else
            when (mode) {
                Mode.Observe -> "Observación"
                Mode.Benchmark -> "Rendimiento"
                Mode.Auto -> "Automático"
            }
    val region = last?.region?.id?.plus(1) ?: "—"
    val mean =
        if (mode != Mode.Auto) ""
        else if (lastBlockMeanMs == null) " · $inBlock/5"
        else " · B$finishedBlocks %.2f ms".format(lastBlockMeanMs)
    return "$label · Región $region$mean\nDetecciones $detections · Envíos $requested · Clics $completed"
}

// Screen coordinates are checked after Android applies cutouts, insets and window policy.
internal fun clearOfGrid(
    config: Config,
    w: Int,
    h: Int,
    x: Int,
    y: Int,
    width: Int,
    height: Int,
): Boolean =
    x >= 0 &&
        y >= 0 &&
        x + width <= w &&
        y + height <= h &&
        (y + height <= h * config.top / 100 ||
            y >= h * (config.top + config.height) / 100 ||
            x + width <= w * config.left / 100 ||
            x >= w * (config.left + config.width) / 100)

internal class FloatingCounter(
    private val context: Context,
    private val config: Config,
    private val mode: Mode,
) {
    private val display = context.screenSize()
    private val type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    private val windowContext =
        if (Build.VERSION.SDK_INT >= 30)
            context
                .createDisplayContext(
                    context
                        .getSystemService(android.hardware.display.DisplayManager::class.java)
                        .getDisplay(android.view.Display.DEFAULT_DISPLAY)
                )
                .createWindowContext(type, null)
        else context
    private val manager = windowContext.getSystemService(WindowManager::class.java)
    private val density = context.resources.displayMetrics.density

    private fun dp(n: Int) = (density * n).toInt()

    private val view =
        TextView(windowContext).apply {
            setTextColor(Color.WHITE)
            textSize = 12f
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background =
                GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(0xff17142c.toInt())
                    setStroke(dp(1), 0xffb1a2ff.toInt())
                }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            visibility = View.INVISIBLE
        }
    private val params =
        WindowManager.LayoutParams(
                minOf(dp(310), display.x - dp(24)),
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT,
            )
            .apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = dp(8)
                alpha = .76f
                title = "ReactHack · Contador"
            }
    private var bottom = false
    private var moving = false
    private var closed = false
    private var attached = false
    var status = CounterStatus.Off
        private set

    fun show() {
        if (!Settings.canDrawOverlays(context)) {
            status = CounterStatus.NoPermission
            return
        }
        view.text = Stats().counterText(mode)
        // Transparent during placement, but laid out at the final text size.
        view.alpha = 0f
        view.visibility = View.VISIBLE
        view.viewTreeObserver.addOnPreDrawListener {
            checkPlacement()
            true
        }
        try {
            manager.addView(view, params)
            attached = true
            status = CounterStatus.Visible
        } catch (_: RuntimeException) {
            status = CounterStatus.Unavailable
        }
    }

    private fun checkPlacement() {
        if (closed || moving || !attached || view.height == 0) return
        val pos = IntArray(2)
        view.getLocationOnScreen(pos)
        if (clearOfGrid(config, display.x, display.y, pos[0], pos[1], view.width, view.height)) {
            view.alpha = 1f
            return
        }
        view.alpha = 0f
        if (bottom) {
            status = CounterStatus.NoSpace
            view.post { close() }
        } else {
            bottom = true
            moving = true
            params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            view.post {
                if (!closed)
                    runCatching {
                            manager.updateViewLayout(view, params)
                            moving = false
                        }
                        .onFailure {
                            status = CounterStatus.Unavailable
                            close()
                        }
            }
        }
    }

    fun update(text: String) {
        if (closed || !attached) return
        if (!Settings.canDrawOverlays(context)) {
            status = CounterStatus.NoPermission
            close()
        } else if (view.text != text) view.text = text
    }

    fun close() {
        if (closed) return
        closed = true
        if (attached) runCatching { manager.removeViewImmediate(view) }
        attached = false
    }
}
