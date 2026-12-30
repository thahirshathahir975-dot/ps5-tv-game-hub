package com.ps5tv.gamehub.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.ps5tv.gamehub.data.model.ControlMappingNode
import com.ps5tv.gamehub.data.model.ControllerControl
import com.ps5tv.gamehub.data.model.MappingPreset
import com.ps5tv.gamehub.data.model.TouchMappingPresets
import com.ps5tv.gamehub.data.model.TouchMappingProfile
import com.ps5tv.gamehub.data.repository.PreferencesRepository
import com.ps5tv.gamehub.service.TouchMapperBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Displays a real full-screen SYSTEM_ALERT_WINDOW visual Touch Mapping Editor overlay.
 * Supports touch/mouse dragging AND full Android TV D-pad / gamepad positioning so users
 * can map controls directly on top of any TV game without needing a touchscreen.
 */
class TouchOverlayEditorManager(
    private val context: Context,
    private val preferencesRepository: PreferencesRepository
) {
    private val windowManager: WindowManager? by lazy {
        runCatching { context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager }.getOrNull()
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var rootOverlay: FrameLayout? = null
    private var canvasView: TouchOverlayCanvasView? = null
    private var statusText: TextView? = null

    private var editingProfile: TouchMappingProfile? = null
    private var selectedControl: ControllerControl? = null
    private var presetIndex = 0
    private var onSavedCallback: ((TouchMappingProfile) -> Unit)? = null

    private val _isShowing = MutableStateFlow(false)
    val isShowing: StateFlow<Boolean> = _isShowing.asStateFlow()

    fun show(
        targetPackage: String,
        gameLabel: String,
        initialProfile: TouchMappingProfile?,
        onSaved: (TouchMappingProfile) -> Unit = {}
    ): Boolean {
        if (!Settings.canDrawOverlays(context)) {
            return false
        }
        dismiss()

        val profile = initialProfile ?: TouchMappingPresets.defaultFor(targetPackage)
        editingProfile = profile
        selectedControl = profile.nodes.firstOrNull { it.enabled }?.control
        onSavedCallback = onSaved
        presetIndex = MappingPreset.entries.indexOfFirst {
            it.label.equals(profile.profileName, ignoreCase = true)
        }.coerceAtLeast(0)

        val root = object : FrameLayout(context) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (handleEditorKeyEvent(event)) return true
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            setBackgroundColor(Color.argb(145, 5, 9, 18))
            isFocusable = true
            isFocusableInTouchMode = true
        }

        val canvas = TouchOverlayCanvasView(
            context = context,
            onNodeSelected = { ctrl ->
                selectedControl = ctrl
                updateStatusBanner(gameLabel)
            },
            onNodeMoved = { ctrl, nx, ny ->
                moveNode(ctrl, nx, ny)
                updateStatusBanner(gameLabel)
            }
        ).apply {
            nodes = profile.nodes
            selectedControl = this@TouchOverlayEditorManager.selectedControl
        }
        canvasView = canvas
        root.addView(
            canvas,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val toolbar = buildToolbar(gameLabel)
        root.addView(
            toolbar,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL
            ).apply {
                topMargin = dp(18)
            }
        )

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        )

        val wm = windowManager ?: return false
        val added = runCatching {
            wm.addView(root, params)
            root.requestFocus()
            rootOverlay = root
            _isShowing.value = true
            updateStatusBanner(gameLabel)
            true
        }.getOrDefault(false)

        return added
    }

    fun dismiss() {
        val view = rootOverlay ?: return
        rootOverlay = null
        canvasView = null
        statusText = null
        _isShowing.value = false
        runCatching { windowManager?.removeView(view) }
    }

    private fun buildToolbar(gameLabel: String): LinearLayout {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(10), dp(18), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.argb(235, 10, 18, 36))
                setStroke(dp(1), Color.argb(120, 59, 163, 255))
            }
        }

        val title = TextView(context).apply {
            text = "Touch Overlay Editor  •  $gameLabel"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            paint.isFakeBoldText = true
            gravity = Gravity.CENTER
        }
        container.addView(title)

        val status = TextView(context).apply {
            setTextColor(Color.rgb(176, 214, 255))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            gravity = Gravity.CENTER
            setPadding(0, dp(3), 0, dp(8))
        }
        statusText = status
        container.addView(status)

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        row.addView(makeChipButton("◀ Next") { cycleSelectedControl(1); updateStatusBanner(gameLabel) })
        row.addView(makeSpacer())
        row.addView(makeChipButton("Size −") { adjustRadius(-4f); updateStatusBanner(gameLabel) })
        row.addView(makeSpacer())
        row.addView(makeChipButton("Size +") { adjustRadius(4f); updateStatusBanner(gameLabel) })
        row.addView(makeSpacer())
        row.addView(makeChipButton("Preset") { cyclePreset(gameLabel) })
        row.addView(makeSpacer())
        row.addView(makeChipButton("+ Add All") { addMissingControls(); updateStatusBanner(gameLabel) })
        row.addView(makeSpacer())
        row.addView(makeChipButton("Test Tap") { testSelectedControl() })
        row.addView(makeSpacer())
        row.addView(makePrimaryButton("Save") { saveAndClose() })
        row.addView(makeSpacer())
        row.addView(makeChipButton("Close") { dismiss() })

        container.addView(row)
        return container
    }

    private fun makeSpacer(): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(dp(6), 1)
    }

    private fun makeChipButton(label: String, onClick: () -> Unit): Button {
        return Button(context).apply {
            text = label
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTextColor(Color.WHITE)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            minHeight = dp(32)
            minimumHeight = dp(32)
            minWidth = 0
            minimumWidth = 0
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.argb(200, 26, 40, 68))
                setStroke(dp(1), Color.argb(120, 140, 185, 255))
            }
            isFocusable = false
            setOnClickListener { onClick() }
        }
    }

    private fun makePrimaryButton(label: String, onClick: () -> Unit): Button {
        return Button(context).apply {
            text = label
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(Color.WHITE)
            paint.isFakeBoldText = true
            setPadding(dp(14), dp(4), dp(14), dp(4))
            minHeight = dp(32)
            minimumHeight = dp(32)
            minWidth = 0
            minimumWidth = 0
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.rgb(0, 112, 209))
            }
            isFocusable = false
            setOnClickListener { onClick() }
        }
    }

    private fun handleEditorKeyEvent(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        val step = if (event.isShiftPressed || event.repeatCount > 3) 0.028f else 0.012f
        val active = selectedControl

        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> if (active != null) {
                nudgeNode(active, -step, 0f)
                return true
            }

            KeyEvent.KEYCODE_DPAD_RIGHT -> if (active != null) {
                nudgeNode(active, step, 0f)
                return true
            }

            KeyEvent.KEYCODE_DPAD_UP -> if (active != null) {
                nudgeNode(active, 0f, -step)
                return true
            }

            KeyEvent.KEYCODE_DPAD_DOWN -> if (active != null) {
                nudgeNode(active, 0f, step)
                return true
            }

            KeyEvent.KEYCODE_BUTTON_L1 -> {
                cycleSelectedControl(-1)
                return true
            }

            KeyEvent.KEYCODE_BUTTON_R1 -> {
                cycleSelectedControl(1)
                return true
            }

            KeyEvent.KEYCODE_BUTTON_L2 -> {
                adjustRadius(-4f)
                return true
            }

            KeyEvent.KEYCODE_BUTTON_R2 -> {
                adjustRadius(4f)
                return true
            }

            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER -> {
                testSelectedControl()
                return true
            }

            KeyEvent.KEYCODE_BUTTON_Y -> {
                cyclePreset(editingProfile?.profileName ?: "Preset")
                return true
            }

            KeyEvent.KEYCODE_BUTTON_START -> {
                saveAndClose()
                return true
            }

            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> {
                dismiss()
                return true
            }
        }
        return false
    }

    private fun cycleSelectedControl(delta: Int) {
        val nodes = editingProfile?.nodes?.filter { it.enabled }.orEmpty()
        if (nodes.isEmpty()) return
        val currentIdx = nodes.indexOfFirst { it.control == selectedControl }.takeIf { it >= 0 } ?: 0
        val nextIdx = (currentIdx + delta + nodes.size) % nodes.size
        selectedControl = nodes[nextIdx].control
        canvasView?.selectedControl = selectedControl
    }

    private fun nudgeNode(control: ControllerControl, dx: Float, dy: Float) {
        val profile = editingProfile ?: return
        val node = profile.nodes.firstOrNull { it.control == control } ?: return
        moveNode(
            control,
            (node.xPercent + dx).coerceIn(0.03f, 0.97f),
            (node.yPercent + dy).coerceIn(0.05f, 0.95f)
        )
    }

    private fun moveNode(control: ControllerControl, newX: Float, newY: Float) {
        val profile = editingProfile ?: return
        val updatedNodes = profile.nodes.map { node ->
            if (node.control == control) node.copy(xPercent = newX, yPercent = newY) else node
        }
        editingProfile = profile.copy(nodes = updatedNodes)
        canvasView?.nodes = updatedNodes
    }

    private fun adjustRadius(deltaDp: Float) {
        val profile = editingProfile ?: return
        val target = selectedControl ?: return
        val updatedNodes = profile.nodes.map { node ->
            if (node.control == target) {
                node.copy(radiusDp = (node.radiusDp + deltaDp).coerceIn(18f, 92f))
            } else {
                node
            }
        }
        editingProfile = profile.copy(nodes = updatedNodes)
        canvasView?.nodes = updatedNodes
    }

    private fun cyclePreset(gameLabel: String) {
        val pkg = editingProfile?.packageName ?: return
        presetIndex = (presetIndex + 1) % MappingPreset.entries.size
        val nextPreset = MappingPreset.entries[presetIndex]
        val nextProfile = TouchMappingPresets.build(pkg, nextPreset)
        editingProfile = nextProfile
        selectedControl = nextProfile.nodes.firstOrNull()?.control
        canvasView?.nodes = nextProfile.nodes
        canvasView?.selectedControl = selectedControl
        updateStatusBanner(gameLabel)
    }

    private fun addMissingControls() {
        val profile = editingProfile ?: return
        val existing = profile.nodes.map { it.control }.toSet()
        val extras = ControllerControl.entries
            .filter { it !in existing }
            .map { ctrl ->
                ControlMappingNode(
                    control = ctrl,
                    xPercent = ctrl.defaultX,
                    yPercent = ctrl.defaultY,
                    radiusDp = ctrl.defaultRadiusDp,
                    enabled = true
                )
            }
        val merged = profile.nodes + extras
        editingProfile = profile.copy(nodes = merged)
        canvasView?.nodes = merged
    }

    private fun testSelectedControl() {
        val target = selectedControl ?: return
        val node = editingProfile?.nodes?.firstOrNull { it.control == target } ?: return
        val dispatched = TouchMapperBridge.dispatchTestTap(node.xPercent, node.yPercent, target.shortLabel)
        statusText?.text = if (dispatched) {
            "Dispatched test tap at ${(node.xPercent * 100).toInt()}%, ${(node.yPercent * 100).toInt()}%"
        } else {
            "Enable Accessibility Service to run live test taps."
        }
    }

    private fun saveAndClose() {
        val profile = editingProfile ?: return
        scope.launch {
            preferencesRepository.saveTouchMappingProfile(profile)
            TouchMapperBridge.notifyProfileUpdated(profile)
            onSavedCallback?.invoke(profile)
            dismiss()
        }
    }

    private fun updateStatusBanner(gameLabel: String) {
        val node = editingProfile?.nodes?.firstOrNull { it.control == selectedControl }
        val posLabel = if (node != null) {
            "Selected: ${node.control.displayName} (${(node.xPercent * 100).toInt()}%, ${(node.yPercent * 100).toInt()}%) • r=${node.radiusDp.toInt()}dp"
        } else {
            "Drag controls or use D-Pad"
        }
        statusText?.text = "$posLabel   |   Gamepad: D-Pad Move • L1/R1 Next • L2/R2 Size • START Save • B Exit"
    }

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).toInt()
}
