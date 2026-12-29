package com.ps5tv.gamehub.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.ps5tv.gamehub.PS5GameHubApp
import com.ps5tv.gamehub.data.model.ControllerControl
import com.ps5tv.gamehub.data.model.ControlMappingNode
import com.ps5tv.gamehub.data.model.TouchMappingProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.hypot

/**
 * AccessibilityService that observes the active foreground game package, loads its
 * per-package touch mapping profile from DataStore, and translates Bluetooth/USB
 * gamepad buttons and stick vectors into dispatchGesture() touch events.
 */
class TouchMapperAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var cachedProfiles: Map<String, TouchMappingProfile> = emptyMap()
    private var foregroundPackage: String? = null
    private var manualTargetPackage: String? = null
    private var activeProfile: TouchMappingProfile? = null

    private val pressedKeyCodes = mutableSetOf<Int>()
    private val activeControlTaps = mutableMapOf<ControllerControl, ActiveStroke>()
    private val lastAnalogDispatchMs = mutableMapOf<ControllerControl, Long>()
    private var lastDpadDir: Pair<Int, Int> = 0 to 0

    private data class ActiveStroke(
        val stroke: GestureDescription.StrokeDescription,
        val lastX: Float,
        val lastY: Float,
        val startTimeMs: Long
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        TouchMapperBridge.attachService(this)

        val app = application as? PS5GameHubApp ?: return
        scope.launch {
            app.preferencesRepository.touchMappingProfiles.collectLatest { profiles ->
                cachedProfiles = profiles
                refreshActiveProfile()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString() ?: return
            if (pkg == "com.android.systemui" || pkg == "android") return

            foregroundPackage = pkg
            TouchMapperBridge.updateForegroundPackage(pkg)

            // Automatically clear any forced-landscape overlay once the user leaves the target game
            val app = application as? PS5GameHubApp
            if (pkg == packageName) {
                app?.orientationHelper?.clearOverlay()
            }

            refreshActiveProfile()
        }
    }

    override fun onInterrupt() {
        cancelAllActiveStrokes()
    }

    override fun onDestroy() {
        cancelAllActiveStrokes()
        TouchMapperBridge.detachService()
        scope.cancel()
        super.onDestroy()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val action = event.action
        val keyCode = event.keyCode

        if (action == KeyEvent.ACTION_DOWN) {
            pressedKeyCodes.add(keyCode)
        } else if (action == KeyEvent.ACTION_UP) {
            pressedKeyCodes.remove(keyCode)
        }

        // Quick hotkey chord: L1 + R1 + START toggles pass-through mode anytime
        if (action == KeyEvent.ACTION_DOWN &&
            keyCode == KeyEvent.KEYCODE_BUTTON_START &&
            KeyEvent.KEYCODE_BUTTON_L1 in pressedKeyCodes &&
            KeyEvent.KEYCODE_BUTTON_R1 in pressedKeyCodes
        ) {
            val nowEnabled = TouchMapperBridge.toggleMapperEnabled()
            TouchMapperBridge.updateLastDispatch(
                if (nowEnabled) "Touch Mapper ON" else "Touch Mapper PAUSED (Pass-through)"
            )
            cancelAllActiveStrokes()
            return true
        }

        // Never hijack controls inside our own launcher UI
        if (foregroundPackage == packageName) return false

        val profile = activeProfile ?: return false
        if (!TouchMapperBridge.mapperEnabled.value || !profile.enabled) return false

        // Ignore key repeats to prevent gesture queue spam
        if (action == KeyEvent.ACTION_DOWN && event.repeatCount > 0) return true

        // Map D-Pad keys onto the DPAD cluster node if present
        if (isDpadKey(keyCode)) {
            val dpadNode = profile.nodes.firstOrNull {
                it.control == ControllerControl.DPAD && it.enabled
            } ?: return false
            val (dx, dy) = computeDpadVectorFromPressedKeys()
            dispatchDpadCluster(dpadNode, dx.toFloat(), dy.toFloat())
            return true
        }

        val control = ControllerControl.fromKeyCode(keyCode) ?: return false
        val node = profile.nodes.firstOrNull { it.control == control && it.enabled } ?: return false

        if (action == KeyEvent.ACTION_DOWN) {
            pressButtonNode(node)
            return true
        } else if (action == KeyEvent.ACTION_UP) {
            releaseButtonNode(node)
            return true
        }

        return false
    }

    fun onMapperEnabledChanged(enabled: Boolean) {
        if (!enabled) {
            cancelAllActiveStrokes()
        }
        refreshActiveProfile()
    }

    fun onProfileUpdated(profile: TouchMappingProfile) {
        cachedProfiles = cachedProfiles.toMutableMap().apply {
            put(profile.packageName, profile)
        }
        refreshActiveProfile()
    }

    fun onProfileDeleted(packageName: String) {
        cachedProfiles = cachedProfiles.toMutableMap().apply {
            remove(packageName)
        }
        if (activeProfile?.packageName == packageName) {
            cancelAllActiveStrokes()
            activeProfile = null
            TouchMapperBridge.updateActiveProfilePackage(null)
        }
    }

    fun setManualTargetPackage(packageName: String?) {
        manualTargetPackage = packageName
        refreshActiveProfile()
    }

    fun handleSyntheticControlButton(control: ControllerControl, pressed: Boolean): Boolean {
        val profile = activeProfile ?: return false
        if (!TouchMapperBridge.mapperEnabled.value || !profile.enabled) return false
        val node = profile.nodes.firstOrNull { it.control == control && it.enabled } ?: return false

        if (pressed) {
            pressButtonNode(node)
        } else {
            releaseButtonNode(node)
        }
        return true
    }

    fun handleDpadVector(hatX: Float, hatY: Float): Boolean {
        val profile = activeProfile ?: return false
        if (!TouchMapperBridge.mapperEnabled.value || !profile.enabled) return false
        val dpadNode = profile.nodes.firstOrNull {
            it.control == ControllerControl.DPAD && it.enabled
        } ?: return false
        dispatchDpadCluster(dpadNode, hatX, hatY)
        return true
    }

    fun handleAnalogStick(control: ControllerControl, rawX: Float, rawY: Float): Boolean {
        val profile = activeProfile ?: return false
        if (!TouchMapperBridge.mapperEnabled.value || !profile.enabled) return false
        val node = profile.nodes.firstOrNull { it.control == control && it.enabled } ?: return false

        val magnitude = hypot(rawX.toDouble(), rawY.toDouble()).toFloat()
        val deadzone = profile.deadzone.coerceIn(0.05f, 0.45f)

        val (centerX, centerY) = normalizedToScreenPx(node.xPercent, node.yPercent)
        val radiusPx = dpToPx(node.radiusDp * node.dragScale.coerceIn(0.5f, 2.0f))

        if (magnitude < deadzone) {
            val active = activeControlTaps.remove(control) ?: return false
            val releasePath = Path().apply { moveTo(active.lastX, active.lastY) }
            val endStroke = active.stroke.continueStroke(releasePath, 0L, 20L, false)
            dispatchGestureSafe(endStroke)
            return true
        }

        val now = System.currentTimeMillis()
        val lastTime = lastAnalogDispatchMs[control] ?: 0L
        if (now - lastTime < 34L && activeControlTaps.containsKey(control)) {
            return true
        }
        lastAnalogDispatchMs[control] = now

        val clampedMag = magnitude.coerceAtMost(1f)
        val targetX = (centerX + (rawX / magnitude) * clampedMag * radiusPx).coerceIn(1f, getScreenWidth() - 1f)
        val targetY = (centerY + (rawY / magnitude) * clampedMag * radiusPx).coerceIn(1f, getScreenHeight() - 1f)

        val existing = activeControlTaps[control]
        if (existing == null) {
            val path = Path().apply {
                moveTo(centerX, centerY)
                lineTo(targetX, targetY)
            }
            val stroke = GestureDescription.StrokeDescription(path, 0L, 50L, true)
            activeControlTaps[control] = ActiveStroke(stroke, targetX, targetY, now)
            dispatchGestureSafe(stroke)
        } else {
            val path = Path().apply {
                moveTo(existing.lastX, existing.lastY)
                lineTo(targetX, targetY)
            }
            val nextStroke = runCatching {
                existing.stroke.continueStroke(path, 0L, 48L, true)
            }.getOrNull() ?: GestureDescription.StrokeDescription(path, 0L, 48L, true)
            activeControlTaps[control] = ActiveStroke(nextStroke, targetX, targetY, now)
            dispatchGestureSafe(nextStroke)
        }
        TouchMapperBridge.updateLastDispatch("${control.shortLabel} (${"%.1f".format(rawX)}, ${"%.1f".format(rawY)})")
        return true
    }

    fun performTestTap(xPercent: Float, yPercent: Float, label: String): Boolean {
        val (x, y) = normalizedToScreenPx(xPercent, yPercent)
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 65L)
        val ok = dispatchGestureSafe(stroke)
        if (ok) {
            TouchMapperBridge.updateLastDispatch("Test tap → $label (${x.toInt()}, ${y.toInt()})")
        }
        return ok
    }

    private fun pressButtonNode(node: ControlMappingNode) {
        val (x, y) = normalizedToScreenPx(node.xPercent, node.yPercent)
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 80L, true)
        activeControlTaps[node.control] = ActiveStroke(stroke, x, y, System.currentTimeMillis())
        dispatchGestureSafe(stroke)
        TouchMapperBridge.updateLastDispatch("Tap ${node.control.shortLabel}")
    }

    private fun releaseButtonNode(node: ControlMappingNode) {
        val active = activeControlTaps.remove(node.control)
        val (x, y) = if (active != null) {
            active.lastX to active.lastY
        } else {
            normalizedToScreenPx(node.xPercent, node.yPercent)
        }

        if (active != null) {
            val path = Path().apply { moveTo(x, y) }
            val endStroke = runCatching {
                active.stroke.continueStroke(path, 0L, 18L, false)
            }.getOrNull()
            if (endStroke != null) {
                dispatchGestureSafe(endStroke)
                return
            }
        }
        val tapPath = Path().apply { moveTo(x, y) }
        dispatchGestureSafe(GestureDescription.StrokeDescription(tapPath, 0L, 24L))
    }

    private fun dispatchDpadCluster(node: ControlMappingNode, hatX: Float, hatY: Float) {
        val dx = when {
            hatX > 0.45f -> 1
            hatX < -0.45f -> -1
            else -> 0
        }
        val dy = when {
            hatY > 0.45f -> 1
            hatY < -0.45f -> -1
            else -> 0
        }
        val newDir = dx to dy
        if (newDir == lastDpadDir) return
        lastDpadDir = newDir

        if (dx == 0 && dy == 0) {
            releaseButtonNode(node)
            return
        }

        val (centerX, centerY) = normalizedToScreenPx(node.xPercent, node.yPercent)
        val offsetPx = dpToPx(node.radiusDp * 0.68f)
        val targetX = (centerX + dx * offsetPx).coerceIn(1f, getScreenWidth() - 1f)
        val targetY = (centerY + dy * offsetPx).coerceIn(1f, getScreenHeight() - 1f)

        val existing = activeControlTaps[ControllerControl.DPAD]
        val path = if (existing == null) {
            Path().apply {
                moveTo(centerX, centerY)
                lineTo(targetX, targetY)
            }
        } else {
            Path().apply {
                moveTo(existing.lastX, existing.lastY)
                lineTo(targetX, targetY)
            }
        }
        val stroke = if (existing != null) {
            runCatching { existing.stroke.continueStroke(path, 0L, 55L, true) }.getOrNull()
                ?: GestureDescription.StrokeDescription(path, 0L, 55L, true)
        } else {
            GestureDescription.StrokeDescription(path, 0L, 55L, true)
        }
        activeControlTaps[ControllerControl.DPAD] = ActiveStroke(
            stroke = stroke,
            lastX = targetX,
            lastY = targetY,
            startTimeMs = System.currentTimeMillis()
        )
        dispatchGestureSafe(stroke)
        TouchMapperBridge.updateLastDispatch("D-Pad ($dx, $dy)")
    }

    private fun refreshActiveProfile() {
        val candidatePkg = when {
            foregroundPackage != null && foregroundPackage != packageName -> foregroundPackage
            else -> manualTargetPackage
        }
        val profile = candidatePkg?.let { cachedProfiles[it] }?.takeIf { it.enabled }
        if (profile?.packageName != activeProfile?.packageName) {
            cancelAllActiveStrokes()
        }
        activeProfile = profile
        TouchMapperBridge.updateActiveProfilePackage(profile?.packageName)
    }

    private fun cancelAllActiveStrokes() {
        activeControlTaps.values.forEach { active ->
            runCatching {
                val p = Path().apply { moveTo(active.lastX, active.lastY) }
                val end = active.stroke.continueStroke(p, 0L, 12L, false)
                dispatchGestureSafe(end)
            }
        }
        activeControlTaps.clear()
        lastDpadDir = 0 to 0
    }

    private fun dispatchGestureSafe(stroke: GestureDescription.StrokeDescription): Boolean {
        return runCatching {
            val gesture = GestureDescription.Builder()
                .addStroke(stroke)
                .build()
            dispatchGesture(gesture, object : GestureResultCallback() {
                override fun onCancelled(gestureDescription: GestureDescription?) {
                    // Clean up stale stroke reference on main thread
                    mainHandler.post {
                        if (activeControlTaps.size > 6) {
                            activeControlTaps.clear()
                        }
                    }
                }
            }, mainHandler)
        }.getOrDefault(false)
    }

    private fun isDpadKey(keyCode: Int): Boolean {
        return keyCode == KeyEvent.KEYCODE_DPAD_UP ||
            keyCode == KeyEvent.KEYCODE_DPAD_DOWN ||
            keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
            keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
    }

    private fun computeDpadVectorFromPressedKeys(): Pair<Int, Int> {
        var dx = 0
        var dy = 0
        if (KeyEvent.KEYCODE_DPAD_LEFT in pressedKeyCodes) dx -= 1
        if (KeyEvent.KEYCODE_DPAD_RIGHT in pressedKeyCodes) dx += 1
        if (KeyEvent.KEYCODE_DPAD_UP in pressedKeyCodes) dy -= 1
        if (KeyEvent.KEYCODE_DPAD_DOWN in pressedKeyCodes) dy += 1
        return dx to dy
    }

    private fun normalizedToScreenPx(xPercent: Float, yPercent: Float): Pair<Float, Float> {
        val w = getScreenWidth()
        val h = getScreenHeight()
        return (xPercent.coerceIn(0f, 1f) * w) to (yPercent.coerceIn(0f, 1f) * h)
    }

    private fun getScreenWidth(): Float {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            wm.currentWindowMetrics.bounds.width().toFloat().coerceAtLeast(1f)
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            dm.widthPixels.toFloat().coerceAtLeast(1f)
        }
    }

    private fun getScreenHeight(): Float {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            wm.currentWindowMetrics.bounds.height().toFloat().coerceAtLeast(1f)
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            dm.heightPixels.toFloat().coerceAtLeast(1f)
        }
    }

    private fun dpToPx(dp: Float): Float = dp * resources.displayMetrics.density
}
