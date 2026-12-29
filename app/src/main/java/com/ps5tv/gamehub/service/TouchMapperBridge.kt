package com.ps5tv.gamehub.service

import com.ps5tv.gamehub.data.model.ControllerControl
import com.ps5tv.gamehub.data.model.TouchMappingProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

/**
 * In-process bridge exposing TouchMapperAccessibilityService state and callbacks
 * to the Activity, GamepadInputRouter, ViewModel, and Overlay Editor.
 */
object TouchMapperBridge {

    private var serviceRef: WeakReference<TouchMapperAccessibilityService>? = null

    private val _isServiceConnected = MutableStateFlow(false)
    val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

    private val _activeForegroundPackage = MutableStateFlow<String?>(null)
    val activeForegroundPackage: StateFlow<String?> = _activeForegroundPackage.asStateFlow()

    private val _mapperEnabled = MutableStateFlow(true)
    val mapperEnabled: StateFlow<Boolean> = _mapperEnabled.asStateFlow()

    private val _activeProfilePackage = MutableStateFlow<String?>(null)
    val activeProfilePackage: StateFlow<String?> = _activeProfilePackage.asStateFlow()

    private val _lastDispatchedHint = MutableStateFlow<String?>(null)
    val lastDispatchedHint: StateFlow<String?> = _lastDispatchedHint.asStateFlow()

    fun attachService(service: TouchMapperAccessibilityService) {
        serviceRef = WeakReference(service)
        _isServiceConnected.value = true
    }

    fun detachService() {
        serviceRef = null
        _isServiceConnected.value = false
        _activeProfilePackage.value = null
    }

    fun updateForegroundPackage(pkg: String?) {
        _activeForegroundPackage.value = pkg
    }

    fun updateActiveProfilePackage(pkg: String?) {
        _activeProfilePackage.value = pkg
    }

    fun updateLastDispatch(label: String?) {
        _lastDispatchedHint.value = label
    }

    fun setMapperEnabled(enabled: Boolean) {
        _mapperEnabled.value = enabled
        serviceRef?.get()?.onMapperEnabledChanged(enabled)
    }

    fun toggleMapperEnabled(): Boolean {
        val next = !_mapperEnabled.value
        setMapperEnabled(next)
        return next
    }

    fun notifyProfileUpdated(profile: TouchMappingProfile) {
        serviceRef?.get()?.onProfileUpdated(profile)
    }

    fun notifyProfileDeleted(packageName: String) {
        serviceRef?.get()?.onProfileDeleted(packageName)
    }

    fun setExpectedTargetGame(packageName: String?) {
        serviceRef?.get()?.setManualTargetPackage(packageName)
    }

    fun dispatchAnalogStick(
        control: ControllerControl,
        axisX: Float,
        axisY: Float
    ): Boolean {
        return serviceRef?.get()?.handleAnalogStick(control, axisX, axisY) ?: false
    }

    fun dispatchDpadVector(hatX: Float, hatY: Float): Boolean {
        return serviceRef?.get()?.handleDpadVector(hatX, hatY) ?: false
    }

    fun dispatchTriggerState(control: ControllerControl, pressed: Boolean): Boolean {
        return serviceRef?.get()?.handleSyntheticControlButton(control, pressed) ?: false
    }

    fun dispatchTestTap(xPercent: Float, yPercent: Float, label: String): Boolean {
        return serviceRef?.get()?.performTestTap(xPercent, yPercent, label) ?: false
    }
}
