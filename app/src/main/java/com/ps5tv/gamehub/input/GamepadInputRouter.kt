package com.ps5tv.gamehub.input

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.ps5tv.gamehub.data.model.ConnectedController
import com.ps5tv.gamehub.data.model.ControllerControl
import com.ps5tv.gamehub.data.model.GamepadLiveState
import com.ps5tv.gamehub.service.TouchMapperBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs

/**
 * Monitors Bluetooth/USB gamepads via InputManager, normalizes KeyEvents and analog
 * MotionEvents with deadzone filtering, exposes live controller telemetry for the UI,
 * and forwards analog stick/trigger events to TouchMapperBridge when active.
 */
class GamepadInputRouter(context: Context) {

    private val inputManager = context.getSystemService(Context.INPUT_SERVICE) as InputManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _liveState = MutableStateFlow(GamepadLiveState())
    val liveState: StateFlow<GamepadLiveState> = _liveState.asStateFlow()

    private var leftTriggerPressed = false
    private var rightTriggerPressed = false

    private val deadzone = 0.14f

    private val deviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refreshConnectedControllers()
        override fun onInputDeviceRemoved(deviceId: Int) = refreshConnectedControllers()
        override fun onInputDeviceChanged(deviceId: Int) = refreshConnectedControllers()
    }

    fun start() {
        inputManager.registerInputDeviceListener(deviceListener, mainHandler)
        refreshConnectedControllers()
    }

    fun stop() {
        runCatching { inputManager.unregisterInputDeviceListener(deviceListener) }
    }

    fun refreshConnectedControllers() {
        val controllers = inputManager.inputDeviceIds.toList().mapNotNull { id ->
            val device = inputManager.getInputDevice(id) ?: return@mapNotNull null
            if (!isGamepadDevice(device)) return@mapNotNull null

            val lowerName = device.name.lowercase()
            val isBluetooth = lowerName.contains("wireless") ||
                lowerName.contains("bluetooth") ||
                lowerName.contains("dualsense") ||
                lowerName.contains("dualshock") ||
                lowerName.contains("xbox") ||
                lowerName.contains("8bitdo")

            ConnectedController(
                deviceId = device.id,
                name = device.name.ifBlank { "Game Controller" },
                isBluetoothLike = isBluetooth,
                supportsRumble = device.vibrator.hasVibrator()
            )
        }

        _liveState.update { it.copy(controllers = controllers) }
    }

    fun handleKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!isFromGamepadOrJoystick(event)) return false
        val label = friendlyControlName(keyCode) ?: return false
        _liveState.update { state ->
            state.copy(
                pressedControls = state.pressedControls + label,
                lastEventLabel = "$label ↓",
                lastEventTimestampMs = System.currentTimeMillis()
            )
        }
        return false // Let Compose TV focus handle navigation when inside hub UI
    }

    fun handleKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (!isFromGamepadOrJoystick(event)) return false
        val label = friendlyControlName(keyCode) ?: return false
        _liveState.update { state ->
            state.copy(
                pressedControls = state.pressedControls - label,
                lastEventLabel = "$label ↑",
                lastEventTimestampMs = System.currentTimeMillis()
            )
        }
        return false
    }

    fun handleGenericMotionEvent(event: MotionEvent, forwardToTouchMapper: Boolean): Boolean {
        val isJoystick = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        val isGamepad = (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (!isJoystick && !isGamepad) return false
        if (event.action != MotionEvent.ACTION_MOVE) return false

        val device = event.device
        val lx = applyFlatDeadzone(event.getAxisValue(MotionEvent.AXIS_X), device, MotionEvent.AXIS_X)
        val ly = applyFlatDeadzone(event.getAxisValue(MotionEvent.AXIS_Y), device, MotionEvent.AXIS_Y)
        val rx = applyFlatDeadzone(event.getAxisValue(MotionEvent.AXIS_Z), device, MotionEvent.AXIS_Z)
        val ry = applyFlatDeadzone(event.getAxisValue(MotionEvent.AXIS_RZ), device, MotionEvent.AXIS_RZ)
        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)

        val ltValue = maxOf(
            event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_BRAKE)
        )
        val rtValue = maxOf(
            event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_GAS)
        )

        val ltNow = ltValue > 0.45f
        val rtNow = rtValue > 0.45f

        val pressed = _liveState.value.pressedControls.toMutableSet()
        if (ltNow) pressed.add("L2") else pressed.remove("L2")
        if (rtNow) pressed.add("R2") else pressed.remove("R2")

        val summary = when {
            abs(lx) > 0.25f || abs(ly) > 0.25f -> "LS (${"%.1f".format(lx)}, ${"%.1f".format(ly)})"
            abs(rx) > 0.25f || abs(ry) > 0.25f -> "RS (${"%.1f".format(rx)}, ${"%.1f".format(ry)})"
            abs(hatX) > 0.5f || abs(hatY) > 0.5f -> "HAT (${hatX.toInt()}, ${hatY.toInt()})"
            ltNow -> "L2 (${"%.0f".format(ltValue * 100)}%)"
            rtNow -> "R2 (${"%.0f".format(rtValue * 100)}%)"
            else -> _liveState.value.lastEventLabel
        }

        _liveState.update { state ->
            state.copy(
                pressedControls = pressed,
                leftStickX = lx,
                leftStickY = ly,
                rightStickX = rx,
                rightStickY = ry,
                lastEventLabel = summary,
                lastEventTimestampMs = System.currentTimeMillis()
            )
        }

        if (forwardToTouchMapper) {
            TouchMapperBridge.dispatchAnalogStick(ControllerControl.LEFT_STICK, lx, ly)
            TouchMapperBridge.dispatchAnalogStick(ControllerControl.RIGHT_STICK, rx, ry)
            TouchMapperBridge.dispatchDpadVector(hatX, hatY)

            if (ltNow != leftTriggerPressed) {
                leftTriggerPressed = ltNow
                TouchMapperBridge.dispatchTriggerState(ControllerControl.BUTTON_L2, ltNow)
            }
            if (rtNow != rightTriggerPressed) {
                rightTriggerPressed = rtNow
                TouchMapperBridge.dispatchTriggerState(ControllerControl.BUTTON_R2, rtNow)
            }
        }
        return false
    }

    private fun applyFlatDeadzone(raw: Float, device: InputDevice?, axis: Int): Float {
        val motionRange = device?.getMotionRange(axis, InputDevice.SOURCE_JOYSTICK)
        val flat = maxOf(motionRange?.flat ?: 0f, deadzone)
        return if (abs(raw) <= flat) 0f else raw.coerceIn(-1f, 1f)
    }

    private fun isGamepadDevice(device: InputDevice): Boolean {
        val sources = device.sources
        val hasGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        val hasJoystick = (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        return (hasGamepad || hasJoystick) && !device.isVirtual
    }

    private fun isFromGamepadOrJoystick(event: KeyEvent): Boolean {
        val src = event.source
        return (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            ControllerControl.fromKeyCode(event.keyCode) != null
    }

    private fun friendlyControlName(keyCode: Int): String? {
        return when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> "A"
            KeyEvent.KEYCODE_BUTTON_B -> "B"
            KeyEvent.KEYCODE_BUTTON_X -> "X"
            KeyEvent.KEYCODE_BUTTON_Y -> "Y"
            KeyEvent.KEYCODE_BUTTON_L1 -> "L1"
            KeyEvent.KEYCODE_BUTTON_R1 -> "R1"
            KeyEvent.KEYCODE_BUTTON_L2 -> "L2"
            KeyEvent.KEYCODE_BUTTON_R2 -> "R2"
            KeyEvent.KEYCODE_BUTTON_THUMBL -> "L3"
            KeyEvent.KEYCODE_BUTTON_THUMBR -> "R3"
            KeyEvent.KEYCODE_BUTTON_START -> "START"
            KeyEvent.KEYCODE_BUTTON_SELECT -> "SELECT"
            KeyEvent.KEYCODE_DPAD_UP -> "UP"
            KeyEvent.KEYCODE_DPAD_DOWN -> "DOWN"
            KeyEvent.KEYCODE_DPAD_LEFT -> "LEFT"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "RIGHT"
            else -> null
        }
    }
}
