package com.ps5tv.gamehub.data.installer

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.ps5tv.gamehub.data.model.InstallProgressState
import com.ps5tv.gamehub.receiver.InstallResultReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object ApkInstallerBus {
    private val _installState = MutableStateFlow<InstallProgressState>(InstallProgressState.Idle)
    val installState: StateFlow<InstallProgressState> = _installState.asStateFlow()

    private val _packageRefreshSignal = MutableStateFlow(0L)
    val packageRefreshSignal: StateFlow<Long> = _packageRefreshSignal.asStateFlow()

    fun updateState(state: InstallProgressState) {
        _installState.value = state
    }

    fun clearState() {
        _installState.value = InstallProgressState.Idle
    }

    fun notifyPackagesChanged() {
        _packageRefreshSignal.value = System.currentTimeMillis()
    }
}

class ApkInstallerManager(private val context: Context) {

    /**
     * Copies the SAF-picked APK into cache, verifies its package metadata,
     * and launches the system PackageInstaller session flow.
     * Falls back cleanly to ACTION_VIEW + FileProvider on restrictive TV firmware.
     */
    suspend fun installFromUri(uri: Uri) = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(uri) ?: "selected.apk"
        ApkInstallerBus.updateState(InstallProgressState.Validating(displayName))

        val apkDir = File(context.cacheDir, "apks").apply { mkdirs() }
        // Clean stale cached APKs older than 30 minutes to keep TV storage tidy
        val cutoff = System.currentTimeMillis() - 30 * 60 * 1000L
        apkDir.listFiles()?.forEach { old ->
            if (old.lastModified() < cutoff) old.delete()
        }

        val targetFile = File(apkDir, "import_${System.currentTimeMillis()}.apk")
        val copyResult = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        total += read
                    }
                    output.flush()
                    if (total == 0L) {
                        throw IllegalStateException("Selected file is empty.")
                    }
                }
            } ?: throw IllegalStateException("Unable to open the selected file stream.")
        }

        if (copyResult.isFailure) {
            targetFile.delete()
            ApkInstallerBus.updateState(
                InstallProgressState.Error(
                    "Could not read APK file: ${copyResult.exceptionOrNull()?.localizedMessage ?: "unknown error"}"
                )
            )
            return@withContext
        }

        // Validate APK archive header & metadata
        val archiveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    targetFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(targetFile.absolutePath, 0)
            }
        }.getOrNull()

        if (archiveInfo == null) {
            targetFile.delete()
            ApkInstallerBus.updateState(
                InstallProgressState.Error(
                    "\"$displayName\" is not a valid Android APK package."
                )
            )
            return@withContext
        }

        val appInfo = archiveInfo.applicationInfo?.apply {
            sourceDir = targetFile.absolutePath
            publicSourceDir = targetFile.absolutePath
        }
        val appLabel = appInfo?.let {
            runCatching { context.packageManager.getApplicationLabel(it).toString() }.getOrNull()
        }?.ifBlank { null } ?: archiveInfo.packageName
        val versionName = archiveInfo.versionName ?: "1.0"

        ApkInstallerBus.updateState(
            InstallProgressState.Installing(
                appLabel = appLabel,
                packageName = archiveInfo.packageName,
                versionName = versionName
            )
        )

        val sessionResult = runCatching {
            commitPackageInstallerSession(targetFile, archiveInfo.packageName, appLabel)
        }

        if (sessionResult.isFailure) {
            // Fallback to FileProvider ACTION_VIEW installer intent for quirky TV ROMs
            val fallbackOk = launchFileProviderFallback(targetFile)
            if (!fallbackOk) {
                targetFile.delete()
                ApkInstallerBus.updateState(
                    InstallProgressState.Error(
                        "Failed to start Android installer: ${sessionResult.exceptionOrNull()?.localizedMessage ?: "unsupported device policy"}"
                    )
                )
            } else {
                ApkInstallerBus.updateState(InstallProgressState.PendingUserConfirmation(appLabel))
            }
        }
    }

    private fun commitPackageInstallerSession(
        apkFile: File,
        expectedPackage: String,
        appLabel: String
    ) {
        val packageInstaller = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(
            PackageInstaller.SessionParams.MODE_FULL_INSTALL
        ).apply {
            setAppPackageName(expectedPackage)
            setSize(apkFile.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }

        val sessionId = packageInstaller.createSession(params)
        packageInstaller.openSession(sessionId).use { session ->
            session.openWrite("base.apk", 0, apkFile.length()).use { out ->
                FileInputStream(apkFile).use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                    }
                    session.fsync(out)
                }
            }

            val callbackIntent = Intent(context, InstallResultReceiver::class.java).apply {
                action = InstallResultReceiver.ACTION_INSTALL_RESULT
                putExtra(InstallResultReceiver.EXTRA_APP_LABEL, appLabel)
                putExtra(InstallResultReceiver.EXTRA_EXPECTED_PACKAGE, expectedPackage)
                putExtra(InstallResultReceiver.EXTRA_APK_PATH, apkFile.absolutePath)
            }

            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                sessionId,
                callbackIntent,
                flags
            )

            session.commit(pendingIntent.intentSender)
        }
    }

    private fun launchFileProviderFallback(apkFile: File): Boolean {
        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }
}
