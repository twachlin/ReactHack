package com.example.reacthack.data.interaction

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import com.example.reacthack.data.capture.Phase
import com.example.reacthack.data.capture.Session
import com.example.reacthack.data.capture.screenSize
import com.example.reacthack.domain.automation.Dispatch
import com.example.reacthack.domain.model.Config
import com.example.reacthack.domain.model.Mode
import kotlinx.coroutines.flow.MutableStateFlow

class TouchService : AccessibilityService() {
    companion object {
        val connected = MutableStateFlow(false)
        var instance: TouchService? = null
            private set

        // Only the full-screen test board may receive gestures in our own package.
        var labVisible = false
            set(value) {
                if (field && !value && Session.config.target.isEmpty())
                    Session.activeController?.cancelQueued()
                field = value
            }
    }

    private val main = Handler(Looper.getMainLooper())
    private var pending: ((Boolean) -> Unit)? = null

    override fun onServiceConnected() {
        instance = this
        connected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        refreshTarget()
    }

    // Only retain a match for this user-selected package, never the window contents.
    fun refreshTarget() {
        val target = Session.config.target
        if (target.isEmpty() || Session.phase.value != Phase.Active) return
        Session.targetVisible =
            runCatching { rootInActiveWindow?.packageName?.toString() == target }
                .getOrDefault(false)
    }

    override fun onInterrupt() {
        if (Session.mode == Mode.Auto && Session.phase.value == Phase.Active)
            Session.stop(this, "Servicio de accesibilidad interrumpido")
    }

    private fun disconnect() {
        if (instance !== this) return
        instance = null
        connected.value = false
        onInterrupt()
        val callback = pending
        pending = null
        callback?.invoke(false)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }

    private fun windowBlock(c: Config, x: Int, y: Int): Dispatch? {
        val target = c.target.ifEmpty { packageName }
        if (target == packageName && !labVisible) return Dispatch.LabHidden
        if (
            target == "android" ||
                target.startsWith("com.android.") ||
                target == "com.google.android.permissioncontroller"
        )
            return Dispatch.Obstructed
        val list = windows
        val app =
            list.singleOrNull {
                it.isActive && it.isFocused && it.type == AccessibilityWindowInfo.TYPE_APPLICATION
            } ?: return Dispatch.Obstructed
        if (app.root?.packageName?.toString() != target) return Dispatch.TargetMismatch
        val bounds = Rect()
        app.getBoundsInScreen(bounds)
        if (!bounds.contains(x, y)) return Dispatch.Outside
        if (
            android.os.Build.VERSION.SDK_INT >= 30 &&
                app.displayId != android.view.Display.DEFAULT_DISPLAY
        )
            return Dispatch.Obstructed
        val screen = screenSize()
        val region =
            Rect(
                screen.x * c.left / 100,
                screen.y * c.top / 100,
                screen.x * (c.left + c.width) / 100,
                screen.y * (c.top + c.height) / 100,
            )
        if (
            target == packageName &&
                y >= screen.y - (100 * resources.displayMetrics.density).toInt()
        )
            return Dispatch.Obstructed
        // Reject dialogs, split screens and touchable windows above the target.
        for (other in list) {
            if (other.id == app.id) continue
            if (other.type == AccessibilityWindowInfo.TYPE_APPLICATION) return Dispatch.Obstructed
            other.getBoundsInScreen(bounds)
            if (
                other.layer > app.layer &&
                    (Rect.intersects(bounds, region) || other.isFocused || other.isActive)
            )
                return Dispatch.Obstructed
        }
        return null
    }

    fun dispatch(
        id: Long,
        x: Float,
        y: Float,
        valid: () -> Boolean,
        complete: (Boolean) -> Unit,
    ): Dispatch {
        val c = Session.config
        val size = screenSize()
        if (
            id != Session.generation ||
                Session.phase.value != Phase.Active ||
                Session.mode != Mode.Auto ||
                !c.calibrated ||
                pending != null ||
                x < size.x * c.left / 100f ||
                x >= size.x * (c.left + c.width) / 100f ||
                y < size.y * c.top / 100f ||
                y >= size.y * (c.top + c.height) / 100f
        )
            return Dispatch.Blocked
        runCatching { windowBlock(c, x.toInt(), y.toInt()) }
            .getOrDefault(Dispatch.Obstructed)
            ?.let {
                return it
            }
        val path = Path().apply { moveTo(x, y) }
        val gesture =
            GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, c.duration.toLong()))
                .build()
        val callback =
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) = resolve(true)

                override fun onCancelled(gestureDescription: GestureDescription?) = resolve(false)

                private fun resolve(ok: Boolean) {
                    if (pending !== complete) return
                    pending = null
                    complete(ok)
                }
            }
        if (!valid()) return Dispatch.Stale
        pending = complete
        if (!runCatching { dispatchGesture(gesture, callback, main) }.getOrDefault(false)) {
            pending = null
            return Dispatch.Rejected
        }
        main.postDelayed(
            {
                if (pending === complete) {
                    pending = null
                    complete(false)
                    if (Session.generation == id) Session.stop(this, "Gesto sin confirmación")
                }
            },
            2000,
        )
        return Dispatch.Accepted
    }
}
