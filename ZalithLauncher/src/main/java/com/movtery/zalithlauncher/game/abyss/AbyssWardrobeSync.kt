package com.movtery.zalithlauncher.game.abyss

import android.content.Context
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.wardrobe.cape.AccountCapeStore
import com.movtery.zalithlauncher.game.account.wardrobe.skin.AccountSkinStore
import com.movtery.zalithlauncher.game.addons.modloader.ModLoader
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.utils.logging.Logger
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Syncs Abyss Launcher's active Skin & Cape directly into <gameDir>/abyss_wardrobe/
 * and automatically ensures the Abyss Wardrobe Fabric mod JAR is installed for supported
 * Fabric versions (1.21.4 & 1.21.1), so skins and capes render LIVE inside Minecraft
 * and can be swapped in-game (keybind [K] or Pause Menu -> Wardrobe).
 */
object AbyssWardrobeSync {
    private const val TAG = "AbyssWardrobeSync"
    private const val MOD_RELEASE_BASE = "https://github.com/Abhayni/AbyssWardrobeMod/releases/download/v1.1.0"

    private val SUPPORTED_MC_VERSIONS = setOf(
        "1.21.8", "1.21.5", "1.21.4",
        "1.21.3", "1.21.1", "1.21", "1.20.6", "1.20.4"
    )

    fun syncAndInstall(
        context: Context,
        gameDir: File,
        account: Account?,
        version: Version
    ) {
        runCatching {
            val wardrobeDir = File(gameDir, "abyss_wardrobe").apply { mkdirs() }
            File(wardrobeDir, "skins").mkdirs()
            File(wardrobeDir, "capes").mkdirs()

            // 1. Export active account skin PNG
            val skin = account?.let { runCatching { AccountSkinStore.currentSkin(it) }.getOrNull() }
            val skinFile = File(wardrobeDir, "active_skin.png")
            val hasSkin = if (skin?.bytes != null && skin.bytes.isNotEmpty()) {
                skinFile.writeBytes(skin.bytes)
                true
            } else {
                skinFile.exists()
            }

            // 2. Export active cape PNG (Account cape takes priority, else Abyss Capes Studio preset)
            val showCape = LauncherSettings.abyssShowCapeOnHome.getValue()
            val capeBytes = if (showCape) {
                val accCape = account?.let { runCatching { AccountCapeStore.currentCape(it)?.bytes }.getOrNull() }
                accCape ?: AbyssCapeManager.activeCapeBytes(context)
            } else null

            val capeFile = File(wardrobeDir, "active_cape.png")
            val hasCape = if (capeBytes != null && capeBytes.isNotEmpty()) {
                capeFile.writeBytes(capeBytes)
                true
            } else {
                false
            }

            // 3. Write / update config.json respecting autoSyncLauncher
            val configFile = File(wardrobeDir, "config.json")
            val existing = if (configFile.exists()) {
                runCatching { JSONObject(configFile.readText()) }.getOrNull()
            } else null

            val autoSync = existing?.optBoolean("autoSyncLauncher", true) ?: true
            val cfg = existing ?: JSONObject()
            cfg.put("autoSyncLauncher", autoSync)
            if (autoSync || existing == null) {
                cfg.put("skinEnabled", hasSkin)
                cfg.put("capeEnabled", showCape && hasCape)
                cfg.put("selectedSkin", if (hasSkin) "launcher" else "default")
                cfg.put("selectedCape", if (showCape && hasCape) "launcher" else "none")
                val modelName = skin?.model?.name?.lowercase()
                cfg.put("skinModel", when (modelName) {
                    "slim", "alex" -> "slim"
                    "classic", "steve", "wide" -> "wide"
                    else -> "auto"
                })
            }
            configFile.writeText(cfg.toString(2))

            // 4. Auto-install Abyss Wardrobe Fabric mod JAR if Fabric + supported MC version
            val vInfo = version.getVersionInfo() ?: return
            if (!vInfo.hasLoader(ModLoader.FABRIC)) return
            val mcVer = vInfo.minecraftVersion
            if (mcVer !in SUPPORTED_MC_VERSIONS) return

            ensureModJarInstalled(context, File(gameDir, "mods"), mcVer)
        }.onFailure {
            Logger.error(TAG, "Failed to sync Abyss Wardrobe", it)
        }
    }

    fun ensureModJarInstalled(context: Context?, modsDir: File, mcVersion: String): Boolean {
        if (mcVersion !in SUPPORTED_MC_VERSIONS) return false
        modsDir.mkdirs()
        val existing = modsDir.listFiles()?.any {
            it.isFile && it.name.startsWith("abyss-wardrobe-$mcVersion") && it.name.endsWith(".jar")
        } == true
        if (existing) return true

        val jarName = "abyss-wardrobe-$mcVersion-1.1.0.jar"
        val bundledJarName = "abyss-wardrobe-$mcVersion-1.0.0.jar"
        val destFile = File(modsDir, jarName)

        // First try offline bundled asset (assets/abyss_mods/<bundledJarName>)
        val copiedFromAsset = if (context != null) {
            runCatching {
                context.assets.open("abyss_mods/$bundledJarName").use { input ->
                    destFile.outputStream().use { output -> input.copyTo(output) }
                }
                destFile.length() > 1024
            }.getOrDefault(false)
        } else false
        if (copiedFromAsset) {
            Logger.info(TAG, "Installed bundled $jarName into ${modsDir.absolutePath}")
            return true
        }

        // Fallback: download verified release JAR from Abhayni/AbyssWardrobeMod
        return runCatching {
            val url = URL("$MOD_RELEASE_BASE/$jarName")
            var conn = url.openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = true
            conn.connectTimeout = 10000
            conn.readTimeout = 20000
            conn.setRequestProperty("User-Agent", "AbyssLauncher/3.1.0")
            if (conn.responseCode in 300..399) {
                val loc = conn.getHeaderField("Location")
                if (loc != null) {
                    conn.disconnect()
                    conn = URL(loc).openConnection() as HttpURLConnection
                    conn.connectTimeout = 10000
                    conn.readTimeout = 20000
                }
            }
            if (conn.responseCode == 200) {
                conn.inputStream.use { input ->
                    destFile.outputStream().use { output -> input.copyTo(output) }
                }
                conn.disconnect()
                Logger.info(TAG, "Downloaded $jarName into ${modsDir.absolutePath}")
                destFile.length() > 1024
            } else {
                conn.disconnect()
                false
            }
        }.getOrDefault(false)
    }
}
