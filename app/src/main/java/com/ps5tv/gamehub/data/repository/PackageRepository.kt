package com.ps5tv.gamehub.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.ps5tv.gamehub.data.model.AppFilterMode
import com.ps5tv.gamehub.data.model.GameApp
import com.ps5tv.gamehub.data.model.OrientationMode
import com.ps5tv.gamehub.data.model.TouchMappingProfile
import com.ps5tv.gamehub.util.DrawableUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class PackageRepository(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager

    private val excludedPackages = setOf(
        context.packageName,
        "com.android.tv.settings",
        "com.android.settings"
    )

    private val gameKeywordHints = listOf(
        "game", "arcade", "racing", "chess", "shooter", "rpg",
        "puzzle", "craft", "roblox", "genshin", "pubg", "cod",
        "asphalt", "retroarch", "ppsspp", "dolphin", "citra",
        "duckstation", "aethersx2", "emul", "minecraft", "fortnite",
        "hollow", "stardew", "terraria", "deadcells", "brawl", "clash",
        "steam", "moonlight", "geforcenow", "xbox", "playstation", "chiaki"
    )

    suspend fun loadInstalledApps(
        filterMode: AppFilterMode,
        pinnedPackages: Set<String>,
        orientationModes: Map<String, OrientationMode>,
        mappingProfiles: Map<String, TouchMappingProfile>
    ): List<GameApp> = withContext(Dispatchers.IO) {
        val installedPackages = queryInstalledPackages()

        val apps = installedPackages.mapNotNull { pkgInfo ->
            val appInfo = pkgInfo.applicationInfo ?: return@mapNotNull null
            val packageName = pkgInfo.packageName
            if (packageName in excludedPackages) return@mapNotNull null

            val launchIntent = findLaunchIntent(packageName) ?: return@mapNotNull null
            if (launchIntent.component == null) return@mapNotNull null

            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            val isDetectedGame = isLikelyGame(appInfo, packageName)
            val isPinned = packageName in pinnedPackages
            val hasMapping = mappingProfiles.containsKey(packageName)

            val shouldInclude = when (filterMode) {
                AppFilterMode.ALL_LAUNCHABLE -> true
                AppFilterMode.GAMES_AND_PINNED -> isDetectedGame || isPinned || hasMapping || !isSystem
            }
            if (!shouldInclude) return@mapNotNull null

            val label = runCatching {
                packageManager.getApplicationLabel(appInfo).toString()
            }.getOrDefault(packageName).ifBlank { packageName }

            val iconDrawable = runCatching {
                packageManager.getApplicationIcon(appInfo)
            }.getOrNull()

            val bannerDrawable = runCatching {
                packageManager.getApplicationBanner(appInfo)
                    ?: packageManager.getActivityBanner(launchIntent.component!!)
            }.getOrNull()

            val iconBitmap = iconDrawable?.let { DrawableUtils.toBitmap(it, 256, 256) }
            val bannerBitmap = bannerDrawable?.let { DrawableUtils.toBitmap(it, 640, 360) }
            val (accent, secondary) = DrawableUtils.extractAmbientPalette(
                source = bannerBitmap ?: iconBitmap,
                seed = packageName.hashCode()
            )

            val profile = mappingProfiles[packageName]
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.versionCode.toLong()
            }

            GameApp(
                packageName = packageName,
                label = label,
                versionName = pkgInfo.versionName ?: "1.0",
                versionCode = versionCode,
                isSystemApp = isSystem,
                isDetectedGame = isDetectedGame,
                isPinned = isPinned,
                hasTvBanner = bannerBitmap != null,
                lastUpdateTime = pkgInfo.lastUpdateTime,
                iconBitmap = iconBitmap,
                bannerBitmap = bannerBitmap,
                accentColor = accent,
                secondaryColor = secondary,
                orientationMode = orientationModes[packageName] ?: OrientationMode.AUTO,
                hasMappingProfile = profile != null,
                mappedControlCount = profile?.nodes?.count { it.enabled } ?: 0
            )
        }

        // Prioritize detected/pinned games & mapped apps, then sort by most recently updated and title
        apps.sortedWith(
            compareByDescending<GameApp> { it.isDetectedGame || it.isPinned || it.hasMappingProfile }
                .thenByDescending { !it.isSystemApp }
                .thenByDescending { it.hasTvBanner }
                .thenByDescending { it.lastUpdateTime }
                .thenBy { it.label.lowercase() }
        )
    }

    fun getLaunchIntent(packageName: String): Intent? = findLaunchIntent(packageName)

    private fun findLaunchIntent(packageName: String): Intent? {
        return packageManager.getLeanbackLaunchIntentForPackage(packageName)
            ?: packageManager.getLaunchIntentForPackage(packageName)
    }

    private fun queryInstalledPackages(): List<PackageInfo> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getInstalledPackages(
                PackageManager.PackageInfoFlags.of(PackageManager.GET_META_DATA.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getInstalledPackages(PackageManager.GET_META_DATA)
        }
    }

    @Suppress("DEPRECATION")
    private fun isLikelyGame(appInfo: ApplicationInfo, packageName: String): Boolean {
        if (appInfo.category == ApplicationInfo.CATEGORY_GAME) return true
        if ((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0) return true

        val lowerPkg = packageName.lowercase()
        if (gameKeywordHints.any { lowerPkg.contains(it) }) return true

        val metaData = appInfo.metaData
        if (metaData != null) {
            if (metaData.containsKey("com.google.android.gms.games.APP_ID")) return true
            if (metaData.containsKey("unity.splash-mode")) return true
            if (metaData.containsKey("com.epicgames.ue4.GameActivity.EngineVersion")) return true
        }

        // Inspect native library directory for common game engine runtimes
        val nativeDir = appInfo.nativeLibraryDir
        if (!nativeDir.isNullOrBlank()) {
            val dir = File(nativeDir)
            if (dir.exists() && dir.isDirectory) {
                val libs = dir.list()?.map { it.lowercase() }.orEmpty()
                if (libs.any {
                        it.contains("libunity") ||
                            it.contains("libue4") ||
                            it.contains("libunreal") ||
                            it.contains("libcocos") ||
                            it.contains("libgodot") ||
                            it.contains("libil2cpp")
                    }
                ) {
                    return true
                }
            }
        }
        return false
    }
}
