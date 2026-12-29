package com.ps5tv.gamehub

import android.app.Application
import com.ps5tv.gamehub.data.installer.ApkInstallerManager
import com.ps5tv.gamehub.data.repository.PackageRepository
import com.ps5tv.gamehub.data.repository.PreferencesRepository
import com.ps5tv.gamehub.input.GamepadInputRouter
import com.ps5tv.gamehub.overlay.TouchOverlayEditorManager
import com.ps5tv.gamehub.util.OrientationHelper
import com.ps5tv.gamehub.util.UiSoundPlayer

class PS5GameHubApp : Application() {

    lateinit var preferencesRepository: PreferencesRepository
        private set
    lateinit var packageRepository: PackageRepository
        private set
    lateinit var apkInstallerManager: ApkInstallerManager
        private set
    lateinit var gamepadInputRouter: GamepadInputRouter
        private set
    lateinit var overlayEditorManager: TouchOverlayEditorManager
        private set
    lateinit var orientationHelper: OrientationHelper
        private set
    lateinit var soundPlayer: UiSoundPlayer
        private set

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = PreferencesRepository(this)
        packageRepository = PackageRepository(this)
        apkInstallerManager = ApkInstallerManager(this)
        gamepadInputRouter = GamepadInputRouter(this)
        overlayEditorManager = TouchOverlayEditorManager(this, preferencesRepository)
        orientationHelper = OrientationHelper(this)
        soundPlayer = UiSoundPlayer()
    }
}
