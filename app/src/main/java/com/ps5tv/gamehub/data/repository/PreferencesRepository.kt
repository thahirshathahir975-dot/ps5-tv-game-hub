package com.ps5tv.gamehub.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ps5tv.gamehub.data.model.AppFilterMode
import com.ps5tv.gamehub.data.model.OrientationMode
import com.ps5tv.gamehub.data.model.TouchMappingProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.ps5GameHubDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ps5_game_hub_prefs"
)

class PreferencesRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val soundEffectsKey = booleanPreferencesKey("sound_effects_enabled")
    private val filterModeKey = stringPreferencesKey("app_filter_mode")
    private val pinnedPackagesKey = stringSetPreferencesKey("pinned_packages")
    private val orientationMapKey = stringPreferencesKey("orientation_modes_json")
    private val touchProfilesKey = stringPreferencesKey("touch_mapping_profiles_json")
    private val lastFocusedPackageKey = stringPreferencesKey("last_focused_package")

    val soundEffectsEnabled: Flow<Boolean> = context.ps5GameHubDataStore.data.map { prefs ->
        prefs[soundEffectsKey] ?: true
    }

    val filterMode: Flow<AppFilterMode> = context.ps5GameHubDataStore.data.map { prefs ->
        val raw = prefs[filterModeKey]
        AppFilterMode.entries.firstOrNull { it.name == raw } ?: AppFilterMode.GAMES_AND_PINNED
    }

    val pinnedPackages: Flow<Set<String>> = context.ps5GameHubDataStore.data.map { prefs ->
        prefs[pinnedPackagesKey] ?: emptySet()
    }

    val orientationModes: Flow<Map<String, OrientationMode>> =
        context.ps5GameHubDataStore.data.map { prefs ->
            decodeOrientationMap(prefs[orientationMapKey])
        }

    val touchMappingProfiles: Flow<Map<String, TouchMappingProfile>> =
        context.ps5GameHubDataStore.data.map { prefs ->
            decodeProfilesMap(prefs[touchProfilesKey])
        }

    val lastFocusedPackage: Flow<String?> = context.ps5GameHubDataStore.data.map { prefs ->
        prefs[lastFocusedPackageKey]
    }

    suspend fun setSoundEffectsEnabled(enabled: Boolean) {
        context.ps5GameHubDataStore.edit { prefs ->
            prefs[soundEffectsKey] = enabled
        }
    }

    suspend fun setFilterMode(mode: AppFilterMode) {
        context.ps5GameHubDataStore.edit { prefs ->
            prefs[filterModeKey] = mode.name
        }
    }

    suspend fun setLastFocusedPackage(packageName: String) {
        context.ps5GameHubDataStore.edit { prefs ->
            prefs[lastFocusedPackageKey] = packageName
        }
    }

    suspend fun togglePinnedPackage(packageName: String) {
        context.ps5GameHubDataStore.edit { prefs ->
            val current = (prefs[pinnedPackagesKey] ?: emptySet()).toMutableSet()
            if (!current.add(packageName)) {
                current.remove(packageName)
            }
            prefs[pinnedPackagesKey] = current
        }
    }

    suspend fun pinPackage(packageName: String) {
        context.ps5GameHubDataStore.edit { prefs ->
            val current = (prefs[pinnedPackagesKey] ?: emptySet()).toMutableSet()
            current.add(packageName)
            prefs[pinnedPackagesKey] = current
        }
    }

    suspend fun setOrientationMode(packageName: String, mode: OrientationMode) {
        context.ps5GameHubDataStore.edit { prefs ->
            val map = decodeOrientationMap(prefs[orientationMapKey]).toMutableMap()
            map[packageName] = mode
            prefs[orientationMapKey] = json.encodeToString(map)
        }
    }

    suspend fun getOrientationMode(packageName: String): OrientationMode {
        val prefs = context.ps5GameHubDataStore.data.first()
        return decodeOrientationMap(prefs[orientationMapKey])[packageName] ?: OrientationMode.AUTO
    }

    suspend fun saveTouchMappingProfile(profile: TouchMappingProfile) {
        context.ps5GameHubDataStore.edit { prefs ->
            val map = decodeProfilesMap(prefs[touchProfilesKey]).toMutableMap()
            map[profile.packageName] = profile.copy(updatedAtMs = System.currentTimeMillis())
            prefs[touchProfilesKey] = json.encodeToString(map)
        }
    }

    suspend fun deleteTouchMappingProfile(packageName: String) {
        context.ps5GameHubDataStore.edit { prefs ->
            val map = decodeProfilesMap(prefs[touchProfilesKey]).toMutableMap()
            map.remove(packageName)
            prefs[touchProfilesKey] = json.encodeToString(map)
        }
    }

    suspend fun getTouchMappingProfile(packageName: String): TouchMappingProfile? {
        val prefs = context.ps5GameHubDataStore.data.first()
        return decodeProfilesMap(prefs[touchProfilesKey])[packageName]
    }

    private fun decodeOrientationMap(raw: String?): Map<String, OrientationMode> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, OrientationMode>>(raw)
        }.getOrDefault(emptyMap())
    }

    private fun decodeProfilesMap(raw: String?): Map<String, TouchMappingProfile> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, TouchMappingProfile>>(raw)
        }.getOrDefault(emptyMap())
    }
}
