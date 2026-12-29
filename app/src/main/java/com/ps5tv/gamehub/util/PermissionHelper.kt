package com.ps5tv.gamehub.util

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import com.ps5tv.gamehub.data.model.PermissionStatus
import com.ps5tv.gamehub.service.TouchMapperAccessibilityService
import com.ps5tv.gamehub.service.TouchMapperBridge

object PermissionHelper {

    fun checkStatus(context: Context): PermissionStatus {
        return PermissionStatus(
            accessibilityEnabled = isAccessibilityServiceEnabled(context) ||
                TouchMapperBridge.isServiceConnected.value,
            overlayGranted = Settings.canDrawOverlays(context),
            installUnknownAppsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.packageManager.canRequestPackageInstalls()
            } else {
                true
            },
            writeSettingsGranted = Settings.System.canWrite(context)
        )
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val expectedComponent = ComponentName(
            context,
            TouchMapperAccessibilityService::class.java
        )
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        )
        if (!enabledServices.isNullOrBlank()) {
            val entries = enabledServices.split(":")
            if (entries.any { entry ->
                    val parsed = ComponentName.unflattenFromString(entry)
                    parsed == expectedComponent ||
                        entry.equals(expectedComponent.flattenToString(), ignoreCase = true) ||
                        entry.equals(expectedComponent.flattenToShortString(), ignoreCase = true)
                }
            ) {
                return true
            }
        }

        // Secondary verification through AccessibilityManager
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val active = am?.getEnabledAccessibilityServiceList(
            AccessibilityServiceInfo.FEEDBACK_ALL_MASK
        ).orEmpty()
        return active.any {
            it.resolveInfo?.serviceInfo?.packageName == context.packageName &&
                it.resolveInfo?.serviceInfo?.name == TouchMapperAccessibilityService::class.java.name
        }
    }

    fun openAccessibilitySettings(context: Context): Boolean {
        return startSafe(
            context,
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
    }

    fun openOverlayPermissionSettings(context: Context): Boolean {
        val pkgUri = Uri.parse("package:${context.packageName}")
        return startSafe(
            context,
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkgUri),
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri),
            Intent(Settings.ACTION_SETTINGS)
        )
    }

    fun openInstallUnknownAppsSettings(context: Context): Boolean {
        val pkgUri = Uri.parse("package:${context.packageName}")
        return startSafe(
            context,
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, pkgUri),
            Intent(Settings.ACTION_SECURITY_SETTINGS),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri),
            Intent(Settings.ACTION_SETTINGS)
        )
    }

    fun openAppDetailsSettings(context: Context, targetPackage: String): Boolean {
        val pkgUri = Uri.parse("package:$targetPackage")
        return startSafe(
            context,
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri),
            Intent(Settings.ACTION_SETTINGS)
        )
    }

    fun openUninstallPrompt(context: Context, targetPackage: String): Boolean {
        val pkgUri = Uri.parse("package:$targetPackage")
        return startSafe(
            context,
            Intent(Intent.ACTION_DELETE, pkgUri),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)
        )
    }

    private fun startSafe(context: Context, vararg intents: Intent): Boolean {
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = intent.resolveActivity(context.packageManager)
            if (resolved != null) {
                val started = runCatching { context.startActivity(intent) }.isSuccess
                if (started) return true
            }
        }
        return false
    }
}
