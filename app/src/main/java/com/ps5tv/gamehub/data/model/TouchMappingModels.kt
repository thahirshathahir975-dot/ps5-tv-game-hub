package com.ps5tv.gamehub.data.model

import android.view.KeyEvent
import kotlinx.serialization.Serializable

@Serializable
enum class ControlKind {
    BUTTON,
    DPAD_CLUSTER,
    JOYSTICK
}

/**
 * Physical gamepad controls supported by the mapper and overlay editor.
 */
@Serializable
enum class ControllerControl(
    val shortLabel: String,
    val displayName: String,
    val kind: ControlKind,
    val androidKeyCode: Int,
    val defaultX: Float,
    val defaultY: Float,
    val defaultRadiusDp: Float
) {
    LEFT_STICK(
        shortLabel = "LS",
        displayName = "Left Stick",
        kind = ControlKind.JOYSTICK,
        androidKeyCode = KeyEvent.KEYCODE_UNKNOWN,
        defaultX = 0.16f,
        defaultY = 0.72f,
        defaultRadiusDp = 58f
    ),
    RIGHT_STICK(
        shortLabel = "RS",
        displayName = "Right Stick",
        kind = ControlKind.JOYSTICK,
        androidKeyCode = KeyEvent.KEYCODE_UNKNOWN,
        defaultX = 0.72f,
        defaultY = 0.72f,
        defaultRadiusDp = 52f
    ),
    DPAD(
        shortLabel = "D-PAD",
        displayName = "D-Pad",
        kind = ControlKind.DPAD_CLUSTER,
        androidKeyCode = KeyEvent.KEYCODE_UNKNOWN,
        defaultX = 0.16f,
        defaultY = 0.44f,
        defaultRadiusDp = 52f
    ),
    BUTTON_A(
        shortLabel = "A",
        displayName = "Button A (Cross)",
        kind = ControlKind.BUTTON,
        androidKeyCode = KeyEvent.KEYCODE_BUTTON_A,
        defaultX = 0.85f,
        defaultY = 0.76f,
        defaultRadiusDp = 30f
    ),
    BUTTON_B(
        shortLabel = "B",
        displayName = "Button B (Circle)",
        kind = ControlKind.BUTTON,
        androidKeyCode = KeyEvent.KEYCODE_BUTTON_B,
        defaultX = 0.91f,
        defaultY = 0.62f,
        defaultRadiusDp = 28f
    ),
    BUTTON_X(
        shortLabel = "X",
        displayName = "Button X (Square)",
        kind = ControlKind.BUTTON,
        androidKeyCode = KeyEvent.KEYCODE_BUTTON_X,
        defaultX = 0.78f,
        defaultY = 0.62f,
        defaultRadiusDp = 28f
    ),
    BUTTON_Y(
        shortLabel = "Y",
        displayName = "Button Y (Triangle)",
        kind = ControlKind.BUTTON,
        androidKeyCode = KeyEvent.KEYCODE_BUTTON_Y,
        defaultX = 0.85f,
        defaultY = 0.48f,
        defaultRadiusDp = 28f
    ),
    BUTTON_L1(
        shortLabel = "L1",
        displayName = "Left Bumper (L1)",
        kind = ControlKind.BUTTON,
        androidKeyCode = KeyEvent.KEYCODE_BUTTON_L1,
        defaultX = 0.14f,
        defaultY = 0.18f,
        defaultRadiusDp = 26f
    ),
    BUTTON_R1(
        shortLabel = "R1",
        displayName = "Right Bumper (R1)",
        kind = ControlKind.BUTTON,
        androidKeyCode = KeyEvent.KEYCODE_BUTTON_R1,
        defaultX = 0.86f,
        defaultY = 0.18f,
        defaultRadiusDp = 26f
    ),
    BUTTON_L2(
        shortLabel = "L2",
        displayName = "Left Trigger (L2)",
        kind = ControlKind.BUTTON,
        androidKeyCode = KeyEvent.KEYCODE_BUTTON_L2,
        defaultX = 0.25f,
        defaultY = 0.24f,
        defaultRadiusDp = 26f
    ),
    BUTTON_R2(
        shortLabel = "R2",
        displayName = "Right Trigger (R2)",
        kind = ControlKind.BUTTON,
        androidKeyCode = KeyEvent.KEYCODE_BUTTON_R2,
        defaultX = 0.75f,
        defaultY = 0.24f,
        defaultRadiusDp = 26f
    ),
    BUTTON_START(
        shortLabel = "≡",
        displayName = "Start / Options",
        kind = ControlKind.BUTTON,
        androidKeyCode = KeyEvent.KEYCODE_BUTTON_START,
        defaultX = 0.93f,
        defaultY = 0.11f,
        defaultRadiusDp = 22f
    ),
    BUTTON_SELECT(
        shortLabel = "⧉",
        displayName = "Select / Share",
        kind = ControlKind.BUTTON,
        androidKeyCode = KeyEvent.KEYCODE_BUTTON_SELECT,
        defaultX = 0.07f,
        defaultY = 0.11f,
        defaultRadiusDp = 22f
    );

    companion object {
        fun fromKeyCode(keyCode: Int): ControllerControl? {
            return entries.firstOrNull { it.androidKeyCode == keyCode && keyCode != KeyEvent.KEYCODE_UNKNOWN }
        }
    }
}

/**
 * Normalized screen position (0.0..1.0) so profiles remain portable across 720p, 1080p, and 4K TVs.
 */
@Serializable
data class ControlMappingNode(
    val control: ControllerControl,
    val xPercent: Float,
    val yPercent: Float,
    val radiusDp: Float = control.defaultRadiusDp,
    val enabled: Boolean = true,
    val dragScale: Float = 1.0f
)

@Serializable
data class TouchMappingProfile(
    val packageName: String,
    val profileName: String = "Default Action",
    val enabled: Boolean = true,
    val deadzone: Float = 0.16f,
    val updatedAtMs: Long = System.currentTimeMillis(),
    val nodes: List<ControlMappingNode> = emptyList()
)

enum class MappingPreset(val label: String, val subtitle: String) {
    ACTION("Action / RPG", "Left stick, D-pad, face buttons, L1/R1"),
    SHOOTER("Twin-Stick Shooter", "Dual sticks, triggers, reload & jump"),
    PLATFORMER("Platformer / Retro", "D-pad, jump/attack face buttons")
}

object TouchMappingPresets {
    fun build(packageName: String, preset: MappingPreset): TouchMappingProfile {
        val nodes = when (preset) {
            MappingPreset.ACTION -> listOf(
                ControlMappingNode(ControllerControl.LEFT_STICK, 0.16f, 0.72f, 58f),
                ControlMappingNode(ControllerControl.DPAD, 0.16f, 0.43f, 48f, enabled = true),
                ControlMappingNode(ControllerControl.BUTTON_A, 0.85f, 0.76f, 32f),
                ControlMappingNode(ControllerControl.BUTTON_B, 0.91f, 0.62f, 28f),
                ControlMappingNode(ControllerControl.BUTTON_X, 0.78f, 0.62f, 28f),
                ControlMappingNode(ControllerControl.BUTTON_Y, 0.85f, 0.48f, 28f),
                ControlMappingNode(ControllerControl.BUTTON_L1, 0.12f, 0.16f, 25f),
                ControlMappingNode(ControllerControl.BUTTON_R1, 0.88f, 0.16f, 25f)
            )

            MappingPreset.SHOOTER -> listOf(
                ControlMappingNode(ControllerControl.LEFT_STICK, 0.16f, 0.72f, 58f),
                ControlMappingNode(ControllerControl.RIGHT_STICK, 0.73f, 0.68f, 56f),
                ControlMappingNode(ControllerControl.BUTTON_R2, 0.86f, 0.68f, 34f),
                ControlMappingNode(ControllerControl.BUTTON_L2, 0.15f, 0.34f, 30f),
                ControlMappingNode(ControllerControl.BUTTON_A, 0.91f, 0.53f, 28f),
                ControlMappingNode(ControllerControl.BUTTON_X, 0.83f, 0.44f, 26f),
                ControlMappingNode(ControllerControl.BUTTON_B, 0.92f, 0.80f, 26f),
                ControlMappingNode(ControllerControl.BUTTON_R1, 0.86f, 0.24f, 25f)
            )

            MappingPreset.PLATFORMER -> listOf(
                ControlMappingNode(ControllerControl.DPAD, 0.17f, 0.73f, 56f),
                ControlMappingNode(ControllerControl.BUTTON_A, 0.84f, 0.74f, 34f),
                ControlMappingNode(ControllerControl.BUTTON_B, 0.92f, 0.63f, 30f),
                ControlMappingNode(ControllerControl.BUTTON_X, 0.76f, 0.63f, 30f),
                ControlMappingNode(ControllerControl.BUTTON_START, 0.93f, 0.11f, 22f)
            )
        }
        return TouchMappingProfile(
            packageName = packageName,
            profileName = preset.label,
            enabled = true,
            nodes = nodes,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    fun defaultFor(packageName: String): TouchMappingProfile = build(packageName, MappingPreset.ACTION)
}
