/*
 * Abyss Launcher — Capes Studio, Merged FPS Core Modpack & Auto Fabric FPS Installer
 * Created by Abhay (@Abhayni) — Engine powered by ZalithLauncher 2 (GPL-3.0)
 */

package com.movtery.zalithlauncher.game.abyss

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.compositionLocalOf
import com.movtery.zalithlauncher.game.account.wardrobe.cape.validateCapePng
import com.movtery.zalithlauncher.setting.AbyssCapePreset
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.utils.network.downloadFile
import com.movtery.zalithlauncher.viewmodel.ModpackImportViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Provides access to the launcher's native ModpackImportViewModel from Home/Settings cards.
 */
val LocalAbyssModpackImporter = compositionLocalOf<ModpackImportViewModel?> { null }

object AbyssCapeManager {
    private fun capesDir(context: Context): File =
        File(context.filesDir, "abyss_capes").apply { mkdirs() }

    fun activeCapeFile(context: Context): File =
        File(capesDir(context), "active_cape.png")

    fun customCapeFile(context: Context): File =
        File(capesDir(context), "custom_cape.png")

    fun hasCustomCape(context: Context): Boolean = customCapeFile(context).isFile

    /**
     * Returns PNG bytes for the active Abyss Cape (auto-seeding the selected built-in preset
     * on first read so the 3D character shows the cape immediately on fresh install).
     */
    fun activeCapeBytes(context: Context): ByteArray? {
        val preset = LauncherSettings.abyssCapePreset.getValue()
        if (preset == AbyssCapePreset.NONE) return null
        val active = activeCapeFile(context)
        if (active.isFile) {
            return runCatching { active.readBytes() }.getOrNull()
        }
        return if (applyPreset(context, preset, syncInstances = false) && active.isFile) {
            runCatching { active.readBytes() }.getOrNull()
        } else null
    }

    fun applyPreset(
        context: Context,
        preset: AbyssCapePreset,
        syncInstances: Boolean = true
    ): Boolean {
        return try {
            val active = activeCapeFile(context)
            when (preset) {
                AbyssCapePreset.NONE -> {
                    active.delete()
                }
                AbyssCapePreset.CUSTOM -> {
                    val custom = customCapeFile(context)
                    if (!custom.isFile) return false
                    custom.copyTo(active, overwrite = true)
                }
                else -> {
                    val assetName = preset.assetName ?: return false
                    context.assets.open("abyss_capes/$assetName").use { input ->
                        active.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }
            LauncherSettings.abyssCapePreset.save(preset)
            if (syncInstances) {
                AbyssWardrobeSync.syncAllInstancesAsync(context)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun importCustomCape(context: Context, uri: Uri): Result<Unit> = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Could not read cape PNG")
        validateCapePng(bytes)
        customCapeFile(context).writeBytes(bytes)
        activeCapeFile(context).writeBytes(bytes)
        LauncherSettings.abyssCapePreset.save(AbyssCapePreset.CUSTOM)
        AbyssWardrobeSync.syncAllInstancesAsync(context)
    }

    /**
     * Loads the crisp 10x16 Minecraft cape front UV face for pixel-art preview.
     */
    fun loadCapeFaceBitmap(context: Context, preset: AbyssCapePreset): Bitmap? {
        return try {
            val full: Bitmap? = when (preset) {
                AbyssCapePreset.NONE -> return null
                AbyssCapePreset.CUSTOM -> {
                    val f = customCapeFile(context)
                    if (f.isFile) BitmapFactory.decodeFile(f.absolutePath) else null
                }
                else -> {
                    val assetName = preset.assetName ?: return null
                    context.assets.open("abyss_capes/$assetName").use {
                        BitmapFactory.decodeStream(it)
                    }
                }
            }
            full ?: return null
            val scaleX = full.width / 64f
            val scaleY = full.height / 32f
            val x = (1 * scaleX).toInt().coerceAtLeast(0)
            val y = (1 * scaleY).toInt().coerceAtLeast(0)
            val w = (10 * scaleX).toInt().coerceIn(1, full.width - x)
            val h = (16 * scaleY).toInt().coerceIn(1, full.height - y)
            Bitmap.createBitmap(full, x, y, w, h)
        } catch (_: Exception) {
            null
        }
    }
}

data class AbyssModpackSpec(
    val id: String,
    val title: String,
    val mcVersion: String,
    val assetFile: String,
    val modCount: Int
)

object AbyssModpackHelper {
    val packs = listOf(
        AbyssModpackSpec(
            id = "abyss_fps_1214",
            title = "Abyss FPS Core 1.21.4",
            mcVersion = "1.21.4",
            assetFile = "Abyss-FPS-Core-1.21.4.mrpack",
            modCount = 15
        ),
        AbyssModpackSpec(
            id = "abyss_fps_1211",
            title = "Abyss FPS Core 1.21.1",
            mcVersion = "1.21.1",
            assetFile = "Abyss-FPS-Core-1.21.1.mrpack",
            modCount = 15
        )
    )

    val mergedModList = listOf(
        "Fabric API", "Sodium", "Lithium", "FerriteCore",
        "ImmediatelyFast", "EntityCulling", "ModernFix", "Krypton",
        "BadOptimizations", "Dynamic FPS", "Mod Menu", "Cloth Config",
        "YACL", "Zoomify", "WaveyCapes"
    )

    fun extractPackUri(context: Context, spec: AbyssModpackSpec): Uri? {
        return try {
            val outDir = File(context.cacheDir, "abyss_modpacks").apply { mkdirs() }
            val outFile = File(outDir, spec.assetFile)
            context.assets.open("abyss_modpacks/${spec.assetFile}").use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
            Uri.fromFile(outFile)
        } catch (_: Exception) {
            null
        }
    }

    fun launchPackImport(context: Context, importer: ModpackImportViewModel?, spec: AbyssModpackSpec): Boolean {
        val vm = importer ?: return false
        val uri = extractPackUri(context, spec) ?: return false
        vm.import(context = context, uri = uri)
        return true
    }
}

/**
 * Dynamically fetches & downloads compatible Abyss FPS + QoL Fabric mods from Modrinth v2
 * for ANY Minecraft version selected by the user during Fabric installation.
 */
object AbyssFpsModsAutoInstaller {
    private const val TAG = "AbyssFpsAutoInstaller"
    private const val USER_AGENT = "AbyssLauncher/3.0.0 (https://github.com/Abhayni/AbyssLauncher)"

    val coreModSlugs: List<Pair<String, String>> = listOf(
        "fabric-api" to "Fabric API",
        "sodium" to "Sodium",
        "lithium" to "Lithium",
        "ferrite-core" to "FerriteCore",
        "immediatelyfast" to "ImmediatelyFast",
        "entityculling" to "EntityCulling",
        "modernfix" to "ModernFix",
        "krypton" to "Krypton",
        "badoptimizations" to "BadOptimizations",
        "dynamic-fps" to "Dynamic FPS",
        "modmenu" to "Mod Menu",
        "cloth-config" to "Cloth Config",
        "yacl" to "YetAnotherConfigLib",
        "zoomify" to "Zoomify",
        "wavey-capes" to "WaveyCapes"
    )

    val tunedOptionsTxt: String = """
        enableVsync:false
        maxFps:260
        entityShadows:false
        particles:2
        mipmapLevels:0
        biomeBlendRadius:1
        renderClouds:"false"
        useVbo:true
        prioritizeChunkUpdates:1
        pauseOnLostFocus:false
    """.trimIndent() + "\n"

    suspend fun installForVersion(
        gameVersion: String,
        tempModsDir: File,
        skipFabricApi: Boolean,
        onStatus: (String, Float) -> Unit
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        tempModsDir.mkdirs()
        val targets = if (skipFabricApi) {
            coreModSlugs.filterNot { it.first == "fabric-api" }
        } else {
            coreModSlugs
        }

        var installed = 0
        var skipped = 0
        val total = targets.size.coerceAtLeast(1)

        val visitedDeps = mutableSetOf<String>()
        if (skipFabricApi) visitedDeps.add("fabric-api")

        targets.forEachIndexed { idx, (slug, displayName) ->
            val progress = idx.toFloat() / total.toFloat()
            onStatus("Abyss Core ($gameVersion): $displayName (${idx + 1}/$total)", progress)
            try {
                val count = AbyssModToolkit.installWithDependencies(
                    projectIdOrSlug = slug,
                    mcVersion = gameVersion,
                    modsDir = tempModsDir,
                    loader = "fabric",
                    visited = visitedDeps
                )
                if (count > 0) {
                    installed += count
                    Logger.info(TAG, "Installed $displayName (+deps=$count) for MC $gameVersion")
                } else {
                    // Check if already installed or unsupported
                    val modFile = resolveLatestFabricJar(slug, gameVersion)
                    if (modFile != null && File(tempModsDir, modFile.filename).isFile) {
                        installed++
                    } else {
                        skipped++
                    }
                }
            } catch (e: Exception) {
                skipped++
                Logger.warning(TAG, "Failed to install $displayName for MC $gameVersion: ${e.message}")
            }
        }
        onStatus("Modrinth FPS mods + deps done: $installed ready, $skipped skipped", 0.94f)
        installed to skipped
    }

    fun writeFpsOptionsIfMissing(targetClientDir: File) {
        try {
            val optionsFile = File(targetClientDir, "options.txt")
            if (!optionsFile.exists()) {
                targetClientDir.mkdirs()
                optionsFile.writeText(tunedOptionsTxt)
            }
        } catch (e: Exception) {
            Logger.warning(TAG, "Could not write Abyss FPS options.txt: ${e.message}")
        }
    }

    private data class ResolvedModFile(
        val filename: String,
        val url: String,
        val sha1: String,
        val size: Long
    )

    private fun resolveLatestFabricJar(slug: String, gameVersion: String): ResolvedModFile? {
        val loadersParam = URLEncoder.encode("[\"fabric\"]", "UTF-8")
        val versionsParam = URLEncoder.encode("[\"$gameVersion\"]", "UTF-8")
        val url = "https://api.modrinth.com/v2/project/$slug/version?loaders=$loadersParam&game_versions=$versionsParam"

        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 10000
            setRequestProperty("User-Agent", USER_AGENT)
        }
        return try {
            if (conn.responseCode != 200) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            if (arr.length() == 0) return null

            // Prefer latest stable release build, fallback to first compatible build
            var chosen = arr.getJSONObject(0)
            for (i in 0 until arr.length()) {
                val candidate = arr.getJSONObject(i)
                if (candidate.optString("version_type") == "release") {
                    chosen = candidate
                    break
                }
            }
            val files = chosen.optJSONArray("files") ?: return null
            if (files.length() == 0) return null

            var fileObj = files.getJSONObject(0)
            for (i in 0 until files.length()) {
                val candidate = files.getJSONObject(i)
                if (candidate.optBoolean("primary", false)) {
                    fileObj = candidate
                    break
                }
            }
            val fileUrl = fileObj.optString("url")
            val filename = fileObj.optString("filename")
            val sha1 = fileObj.optJSONObject("hashes")?.optString("sha1").orEmpty()
            val size = fileObj.optLong("size", 0L)
            if (fileUrl.isBlank() || filename.isBlank()) null
            else ResolvedModFile(filename, fileUrl, sha1, size)
        } finally {
            conn.disconnect()
        }
    }
}
