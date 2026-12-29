package com.ps5tv.gamehub.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ps5tv.gamehub.data.installer.ApkInstallerBus

class PackageChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_PACKAGE_ADDED,
            Intent.ACTION_PACKAGE_REMOVED,
            Intent.ACTION_PACKAGE_REPLACED -> {
                ApkInstallerBus.notifyPackagesChanged()
            }
        }
    }
}
