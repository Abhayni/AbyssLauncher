/*
 * Abyss Launcher — Auto GC & RAM Tuning Engine
 * Created by Abhay (@Abhayni) — Inspired by millida/launcher tuning.rs (GPL-3.0)
 */

package com.movtery.zalithlauncher.game.abyss

import android.app.ActivityManager
import android.content.Context
import com.movtery.zalithlauncher.game.version.installed.SettingState
import com.movtery.zalithlauncher.game.version.installed.Version
import java.io.File

data class HeavyModRule(
    val title: String,
    val keys: List<String>,
    val extraMb: Int
)

data class AbyssTuningResult(
    val recommendedRamMb: Int,
    val totalRamMb: Int,
    val modCount: Int,
    val hasShaders: Boolean,
    val heavyMods: List<String>,
    val jvmFlags: List<String>,
    val reasons: List<String>
)

object AbyssTuning {
    private const val MIN_HEAP_MB = 1536
    private const val MAX_ANDROID_HEAP_MB = 6144
    private const val HEAVY_MAX_MB = 2048

    private val LOADER_WORDS = setOf("fabric", "forge", "neoforge", "quilt", "mc")

    /**
     * Balanced G1GC flags tuned for low frame-time spikes on Android & desktop JVM.
     */
    val BASE_GC_FLAGS: List<String> = listOf(
        "-XX:+UseG1GC",
        "-XX:+UnlockExperimentalVMOptions",
        "-XX:+DisableExplicitGC",
        "-XX:+ParallelRefProcEnabled",
        "-XX:MaxGCPauseMillis=35",
        "-XX:G1NewSizePercent=20",
        "-XX:G1MaxNewSizePercent=40",
        "-XX:G1HeapRegionSize=32M",
        "-XX:G1ReservePercent=20",
        "-XX:G1HeapWastePercent=5",
        "-XX:G1MixedGCCountTarget=4",
        "-XX:InitiatingHeapOccupancyPercent=15",
        "-XX:G1MixedGCLiveThresholdPercent=90",
        "-XX:G1RSetUpdatingPauseTimePercent=5",
        "-XX:SurvivorRatio=32",
        "-XX:+PerfDisableSharedMem",
        "-XX:MaxTenuringThreshold=1"
    )

    private val HEAVY_MODS = listOf(
        HeavyModRule("Distant Horizons", listOf("distanthorizons"), 1536),
        HeavyModRule("GregTech", listOf("gtceu", "gregtech"), 768),
        HeavyModRule("Create", listOf("create"), 512),
        HeavyModRule("Mekanism", listOf("mekanism"), 384),
        HeavyModRule("Applied Energistics 2", listOf("ae2", "appliedenergistics2"), 384),
        HeavyModRule("Twilight Forest", listOf("twilightforest"), 384),
        HeavyModRule("Terralith", listOf("terralith"), 384),
        HeavyModRule("Tectonic", listOf("tectonic"), 384),
        HeavyModRule("Biomes O' Plenty", listOf("biomesoplenty"), 384),
        HeavyModRule("Iris", listOf("iris"), 384),
        HeavyModRule("Oculus", listOf("oculus"), 384)
    )

    fun deviceTotalRamMb(context: Context): Int {
        return runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val info = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(info)
            (info.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(2048)
        }.getOrDefault(4096)
    }

    private fun jarStem(fileName: String): String {
        val base = fileName.lowercase().removeSuffix(".jar")
        val sb = StringBuilder()
        for (tok in base.split('-', '_', '+', ' ')) {
            val isVersion = tok.firstOrNull()?.isDigit() == true ||
                (tok.startsWith("v") && tok.getOrNull(1)?.isDigit() == true) ||
                (tok.startsWith("mc") && tok.getOrNull(2)?.isDigit() == true)
            if (isVersion || tok in LOADER_WORDS) break
            tok.filter { it.isLetterOrDigit() }.forEach { sb.append(it) }
        }
        return sb.toString()
    }

    fun compute(gameDir: File, totalRamMb: Int): AbyssTuningResult {
        val modsDir = File(gameDir, "mods")
        val shadersDir = File(gameDir, "shaderpacks")

        val enabledJars = modsDir.listFiles()
            ?.filter { it.isFile && it.name.lowercase().endsWith(".jar") }
            ?.map { it.name }
            .orEmpty()
        val hasShaders = shadersDir.listFiles()
            ?.any {
                val n = it.name.lowercase()
                it.isFile && !n.endsWith(".disabled") && (n.endsWith(".zip") || n.endsWith(".jar"))
            } == true

        val stems = enabledJars.map { jarStem(it) }
        val matched = HEAVY_MODS.filter { rule ->
            rule.keys.any { key -> stems.any { stem -> stem == key || stem.contains(key) } }
        }
        val heavyExtra = matched.sumOf { it.extraMb }.coerceAtMost(HEAVY_MAX_MB)

        val modCount = enabledJars.size
        val baseHeap = when {
            modCount == 0 -> 2048
            modCount <= 20 -> 3072
            modCount <= 80 -> 3584
            else -> 4096
        }
        val shaderExtra = if (hasShaders) 512 else 0
        val wanted = baseHeap + shaderExtra + heavyExtra

        // Keep Android OS + ZRAM headroom safe (roughly 3/8 to 1/2 of total RAM, capped at 6 GB)
        val safeCeiling = when {
            totalRamMb <= 4096 -> (totalRamMb * 0.45f).toInt()
            totalRamMb <= 6144 -> 3072
            totalRamMb <= 8192 -> 3584
            totalRamMb <= 12288 -> 4096
            else -> MAX_ANDROID_HEAP_MB
        }.coerceIn(MIN_HEAP_MB, MAX_ANDROID_HEAP_MB)

        val recommended = wanted.coerceIn(MIN_HEAP_MB, safeCeiling)
        val rounded = ((recommended + 128) / 256) * 256

        val flags = BASE_GC_FLAGS.toMutableList()
        if (rounded >= 4096) {
            flags.add("-XX:ReservedCodeCacheSize=400M")
        }

        val reasons = buildList {
            add("Device RAM: ${totalRamMb} MB (safe Android ceiling: ${safeCeiling} MB)")
            add("Enabled Fabric/Forge mods: $modCount → base ${baseHeap} MB")
            if (hasShaders) add("Shader packs detected → +512 MB")
            if (matched.isNotEmpty()) {
                add("Heavy mods (${matched.joinToString { it.title }}) → +${heavyExtra} MB")
            }
            add("Applied low-pause G1GC (MaxGCPauseMillis=35)" + if (rounded >= 4096) " + 400M CodeCache" else "")
        }

        return AbyssTuningResult(
            recommendedRamMb = rounded.coerceIn(MIN_HEAP_MB, MAX_ANDROID_HEAP_MB),
            totalRamMb = totalRamMb,
            modCount = modCount,
            hasShaders = hasShaders,
            heavyMods = matched.map { it.title },
            jvmFlags = flags,
            reasons = reasons
        )
    }

    fun applyToVersion(version: Version, result: AbyssTuningResult) {
        val cfg = version.getVersionConfig()
        cfg.ramAllocation = result.recommendedRamMb
        cfg.jvmArgs = result.jvmFlags.joinToString(" ")
        cfg.zinkPreferSystemDriver = SettingState.ENABLE
        cfg.save()
    }
}
