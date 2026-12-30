package com.ps5tv.gamehub.util

import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Surface
import android.view.View
import android.view.WindowManager
import com.ps5tv.gamehub.data.model.OrientationMode

data class OrientationApplyResult(
    val applied: Boolean,
    val message: String
)

/**
 * Handles per-game landscape forcing for portrait mobile APKs on Android TV.
 * Uses a zero-size non-touchable SYSTEM_ALERT_WINDOW orientation anchor (standard non-root
 * Android mechanism) with an optional Settings.System fallback if WRITE_SETTINGS is granted.
 */
class OrientationHelper(private val context: Context) {

    private val windowManager: WindowManager? by lazy {
        runCatching { context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager }.getOrNull()
    }
    private var anchorView: View? = null

    fun applyForLaunch(mode: OrientationMode, gameLabel: String): OrientationApplyResult {
        if (mode == OrientationMode.AUTO) {
            clearOverlay()
            return OrientationApplyResult(
                applied = true,
                message = "Launching $gameLabel in Auto orientation."
            )
        }

        // Preferred non-root method: attach a 0x0 transparent overlay view requesting SENSOR_LANDSCAPE
        if (Settings.canDrawOverlays(context)) {
            val ok = attachLandscapeAnchor()
            if (ok) {
                return OrientationApplyResult(
                    applied = true,
                    message = "Force Landscape active for $gameLabel."
                )
            }
        }

        // Secondary fallback: attempt Settings.System rotation lock only if explicitly allowed
        if (Settings.System.canWrite(context)) {
            val written = runCatching {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.ACCELEROMETER_ROTATION,
                    0
                )
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.USER_ROTATION,
                    Surface.ROTATION_90
                )
            }.isSuccess
            if (written) {
                return OrientationApplyResult(
                    applied = true,
                    message = "System rotation set to landscape for $gameLabel."
                )
            }
        }

        return OrientationApplyResult(
            applied = false,
            message = "Android TV blocked forced rotation for $gameLabel. Enable Display Over Other Apps permission or keep game in Auto mode."
        )
    }

    fun clearOverlay() {
        val view = anchorView ?: return
        anchorView = null
        runCatching { windowManager?.removeView(view) }
    }

    private fun attachLandscapeAnchor(): Boolean {
        clearOverlay()
        val wm = windowManager ?: return false
        return runCatching {
            val view = View(context)
            val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

            val params = WindowManager.LayoutParams(
                0,
                0,
                layoutType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                screenOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }

            wm.addView(view, params)
            anchorView = view
            true
        }.getOrDefault(false)
    }
}
