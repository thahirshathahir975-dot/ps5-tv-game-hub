package com.ps5tv.gamehub.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.ps5tv.gamehub.data.installer.ApkInstallerBus
import com.ps5tv.gamehub.data.model.InstallProgressState
import java.io.File

class InstallResultReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_INSTALL_RESULT) return

        val status = intent.getIntExtra(
            PackageInstaller.EXTRA_STATUS,
            PackageInstaller.STATUS_FAILURE
        )
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        val appLabel = intent.getStringExtra(EXTRA_APP_LABEL) ?: "APK"
        val expectedPackage = intent.getStringExtra(EXTRA_EXPECTED_PACKAGE)
        val apkPath = intent.getStringExtra(EXTRA_APK_PATH)

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ApkInstallerBus.updateState(
                        InstallProgressState.PendingUserConfirmation(appLabel)
                    )
                    runCatching { context.startActivity(confirmIntent) }.onFailure { err ->
                        ApkInstallerBus.updateState(
                            InstallProgressState.Error(
                                "Could not open install prompt: ${err.localizedMessage ?: "unknown error"}"
                            )
                        )
                    }
                } else {
                    ApkInstallerBus.updateState(
                        InstallProgressState.Error("System confirmation intent missing.")
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                cleanupCachedApk(apkPath)
                val installedPkg = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME)
                    ?: expectedPackage
                ApkInstallerBus.updateState(
                    InstallProgressState.Success(
                        packageName = installedPkg,
                        message = "$appLabel installed and added to your shelf."
                    )
                )
                ApkInstallerBus.notifyPackagesChanged()
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                cleanupCachedApk(apkPath)
                ApkInstallerBus.updateState(
                    InstallProgressState.Error("Installation of $appLabel was canceled.")
                )
            }

            PackageInstaller.STATUS_FAILURE_BLOCKED -> {
                cleanupCachedApk(apkPath)
                ApkInstallerBus.updateState(
                    InstallProgressState.Error("Installation blocked by Android TV policy or Play Protect.")
                )
            }

            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                cleanupCachedApk(apkPath)
                ApkInstallerBus.updateState(
                    InstallProgressState.Error("Signature conflict with an existing copy of $appLabel.")
                )
            }

            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> {
                cleanupCachedApk(apkPath)
                ApkInstallerBus.updateState(
                    InstallProgressState.Error("$appLabel is incompatible with this TV's CPU architecture or Android version.")
                )
            }

            PackageInstaller.STATUS_FAILURE_INVALID -> {
                cleanupCachedApk(apkPath)
                ApkInstallerBus.updateState(
                    InstallProgressState.Error("The APK file for $appLabel is invalid or corrupted.")
                )
            }

            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                cleanupCachedApk(apkPath)
                ApkInstallerBus.updateState(
                    InstallProgressState.Error("Not enough free storage on Android TV to install $appLabel.")
                )
            }

            else -> {
                cleanupCachedApk(apkPath)
                ApkInstallerBus.updateState(
                    InstallProgressState.Error(
                        statusMessage?.takeIf { it.isNotBlank() }
                            ?: "Installation failed for $appLabel (code $status)."
                    )
                )
            }
        }
    }

    private fun cleanupCachedApk(path: String?) {
        if (!path.isNullOrBlank()) {
            runCatching { File(path).delete() }
        }
    }

    companion object {
        const val ACTION_INSTALL_RESULT = "com.ps5tv.gamehub.ACTION_INSTALL_RESULT"
        const val EXTRA_APP_LABEL = "extra_app_label"
        const val EXTRA_EXPECTED_PACKAGE = "extra_expected_package"
        const val EXTRA_APK_PATH = "extra_apk_path"
    }
}
