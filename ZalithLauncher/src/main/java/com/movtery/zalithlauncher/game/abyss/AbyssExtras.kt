/*
 * Abyss Launcher — Capes Studio & Merged FPS Core Modpack Helper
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
import com.movtery.zalithlauncher.viewmodel.ModpackImportViewModel
import java.io.File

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

    fun applyPreset(context: Context, preset: AbyssCapePreset): Boolean {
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
