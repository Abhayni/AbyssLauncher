package com.movtery.zalithlauncher.game.abyss

import android.content.Context
import com.movtery.zalithlauncher.context.GlobalContext
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.wardrobe.cape.AccountCapeStore
import com.movtery.zalithlauncher.game.account.wardrobe.skin.AccountSkinStore
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.utils.logging.Logger
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Syncs Abyss Launcher's active Skin & Cape directly into <gameDir>/abyss_wardrobe/
 * (on launch AND immediately whenever the player changes skin/cape in the launcher),
 * so Abyss Essentials renders the updated skin and cape live on Title Screen, Pause Screen,
 * Cosmetics Studio, and in-game without relaunching Minecraft.
 */
object AbyssWardrobeSync {
    private const val TAG = "AbyssWardrobeSync"
    const val MOD_VERSION = "1.7.0"
    private const val MOD_RELEASE_BASE = "https://github.com/Abhayni/AbyssWardrobeMod/releases/download/v1.7.0"
    private val syncExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "AbyssWardrobeSync").apply { isDaemon = true }
    }

    /**
     * Asynchronously pushes the active account's skin, cape, and config.json into every
     * installed game instance so a running Abyss Essentials mod hot-reloads within ~1.2s.
     */
    fun syncAllInstancesAsync(
        context: Context? = null,
        account: Account? = null
    ) {
        syncExecutor.execute {
            runCatching {
                val ctx = context ?: GlobalContext.applicationContext
                val acc = account ?: AccountsManager.currentAccountFlow.value
                val gameDirs = linkedSetOf<File>()
                runCatching {
                    VersionsManager.versions.value.forEach { ver ->
                        gameDirs.add(ver.getGameDir())
                    }
                }
                val gameHome = runCatching { PathManager.DIR_GAME_HOME }.getOrNull()
                if (gameHome != null && gameHome.isDirectory) {
                    if (File(gameHome, "abyss_wardrobe").isDirectory) {
                        gameDirs.add(gameHome)
                    }
                    gameHome.listFiles()?.forEach { child ->
                        if (child.isDirectory && File(child, "abyss_wardrobe").isDirectory) {
                            gameDirs.add(child)
                        }
                    }
                    val instancesDir = File(gameHome, "instances")
                    if (instancesDir.isDirectory) {
                        instancesDir.listFiles()?.forEach { child ->
                            if (child.isDirectory && File(child, "abyss_wardrobe").isDirectory) {
                                gameDirs.add(child)
                            }
                        }
                    }
                    val versionsDir = File(gameHome, "versions")
                    if (versionsDir.isDirectory) {
                        versionsDir.listFiles()?.forEach { child ->
                            if (child.isDirectory && File(child, "abyss_wardrobe").isDirectory) {
                                gameDirs.add(child)
                            }
                        }
                    }
                }
                gameDirs.forEach { dir ->
                    syncTexturesOnly(ctx, dir, acc)
                }
            }.onFailure {
                Logger.error(TAG, "Failed to sync Abyss Wardrobe across instances", it)
            }
        }
    }

    /**
     * Atomically writes bytes via a sibling .tmp file so a running game never reads a partial PNG.
     */
    private fun writeFileAtomically(target: File, bytes: ByteArray) {
        val parent = target.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        val tmp = File(parent, "${target.name}.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }
    }

    /**
     * Syncs active Skin & Abyss Cape PNGs + config.json + equipped 3D cosmetics manifest
     * into <gameDir>/abyss_wardrobe/ and <gameDir>/abyss_cosmetics/.
     */
    fun syncTexturesOnly(
        context: Context,
        gameDir: File,
        account: Account?
    ) {
        runCatching {
            val wardrobeDir = File(gameDir, "abyss_wardrobe").apply { mkdirs() }
            File(wardrobeDir, "skins").mkdirs()
            File(wardrobeDir, "capes").mkdirs()

            // 1. Export active account skin PNG (delete stale file if account has no custom skin)
            val skin = account?.let { runCatching { AccountSkinStore.currentSkin(it) }.getOrNull() }
            val skinFile = File(wardrobeDir, "active_skin.png")
            val hasSkin = if (skin?.bytes != null && skin.bytes.isNotEmpty()) {
                writeFileAtomically(skinFile, skin.bytes)
                true
            } else {
                if (skinFile.exists()) runCatching { skinFile.delete() }
                false
            }

            // 2. Load local equipped 3D cosmetics from phone launcher
            val equipped = AbyssLocalCosmeticsStore.loadEquipped(context)
            val eqCapeId = equipped["cape"]?.removePrefix("cape_").orEmpty()

            // 3. Export active cape PNG (Account cape takes priority, else Abyss Capes Studio preset)
            val showCape = LauncherSettings.abyssShowCapeOnHome.getValue()
            val capeBytes = if (showCape) {
                val accCape = account?.let { runCatching { AccountCapeStore.currentCape(it)?.bytes }.getOrNull() }
                accCape ?: AbyssCapeManager.activeCapeBytes(context)
            } else null

            val capeFile = File(wardrobeDir, "active_cape.png")
            val hasCape = if (capeBytes != null && capeBytes.isNotEmpty()) {
                writeFileAtomically(capeFile, capeBytes)
                true
            } else {
                if (capeFile.exists()) runCatching { capeFile.delete() }
                false
            }

            // 4. Write / update abyss_wardrobe/config.json respecting autoSyncLauncher
            val configFile = File(wardrobeDir, "config.json")
            val existing = if (configFile.exists()) {
                runCatching { JSONObject(configFile.readText()) }.getOrNull()
            } else null

            val autoSync = existing?.optBoolean("autoSyncLauncher", true) ?: true
            val cfg = existing ?: JSONObject()
            cfg.put("autoSyncLauncher", autoSync)
            if (autoSync || existing == null) {
                cfg.put("skinEnabled", hasSkin)
                cfg.put("capeEnabled", showCape && (hasCape || eqCapeId.isNotEmpty()))
                cfg.put("selectedSkin", if (hasSkin) "launcher" else "default")
                cfg.put("selectedCape", when {
                    eqCapeId.isNotEmpty() -> eqCapeId
                    showCape && hasCape -> "launcher"
                    else -> "none"
                })
                cfg.put("wingsEnabled", true)
                cfg.put("headCosmeticsEnabled", true)
                cfg.put("petEnabled", true)
                cfg.put("backEnabled", true)
                cfg.put("particlesEnabled", true)
                val modelName = skin?.model?.name?.lowercase()
                cfg.put("skinModel", when (modelName) {
                    "slim", "alex" -> "slim"
                    "classic", "steve", "wide" -> "wide"
                    else -> "auto"
                })
            }
            writeFileAtomically(configFile, cfg.toString(2).toByteArray(Charsets.UTF_8))

            // 5. Export equipped 3D cosmetics into <gameDir>/abyss_cosmetics/ so Abyss Essentials renders them live!
            val cosDir = File(gameDir, "abyss_cosmetics").apply { mkdirs() }
            val eqJson = JSONObject()
            equipped.forEach { (k, v) -> if (v.isNotBlank()) eqJson.put(k, v) }
            val manifest = JSONObject().apply {
                put("username", account?.username ?: "AbyssPlayer")
                put("version", MOD_VERSION)
                put("portalUrl", AbyssLocalCosmeticsStore.getPortalUrl(context))
                put("equipped", eqJson)
            }
            writeFileAtomically(File(cosDir, "cosmetics.json"), eqJson.toString(2).toByteArray(Charsets.UTF_8))
            writeFileAtomically(File(cosDir, "cosmetics_manifest.json"), manifest.toString(2).toByteArray(Charsets.UTF_8))
        }.onFailure {
            Logger.error(TAG, "Failed to sync Abyss Wardrobe textures & cosmetics", it)
        }
    }

    /**
     * Installs Abyss Wardrobe v1.7.0 JAR into <modsDir> (called explicitly by the Abyss Core button).
     * Prefers offline bundled JARs (1.21.11, 1.21.4, 1.21.1) before downloading from GitHub Releases (14 MC versions).
     */
    fun ensureModJarInstalled(context: Context?, modsDir: File, mcVersion: String): Boolean {
        modsDir.mkdirs()
        val jarName = "abyss-wardrobe-$mcVersion-$MOD_VERSION.jar"
        val destFile = File(modsDir, jarName)
        if (destFile.isFile && destFile.length() > 1024) return true

        // Clean older Abyss Wardrobe JARs for this same MC version so Fabric doesn't see duplicate mod IDs
        modsDir.listFiles()?.forEach { f ->
            if (f.isFile && f.name.startsWith("abyss-wardrobe-$mcVersion-") && f.name.endsWith(".jar") && f.name != jarName) {
                runCatching { f.delete() }
            }
        }

        // 1. Offline bundled v1.7.0 JAR first (instant for 1.21.11, 1.21.4, 1.21.1)
        val copied = if (context != null) {
            runCatching {
                context.assets.open("abyss_mods/$jarName").use { input ->
                    destFile.outputStream().use { output -> input.copyTo(output) }
                }
                destFile.length() > 1024
            }.getOrDefault(false)
        } else false
        if (copied) {
            Logger.info(TAG, "Installed bundled $jarName into ${modsDir.absolutePath}")
            return true
        }

        // 2. Fallback: download verified v1.7.0 JAR from Abhayni/AbyssWardrobeMod (1.20.4 - 1.21.11)
        return runCatching {
            val url = URL("$MOD_RELEASE_BASE/$jarName")
            var conn = url.openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = true
            conn.connectTimeout = 8000
            conn.readTimeout = 15000
            conn.setRequestProperty("User-Agent", "AbyssLauncher/3.9.0")
            if (conn.responseCode in 300..399) {
                val loc = conn.getHeaderField("Location")
                if (loc != null) {
                    conn.disconnect()
                    conn = URL(loc).openConnection() as HttpURLConnection
                    conn.connectTimeout = 8000
                    conn.readTimeout = 15000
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
