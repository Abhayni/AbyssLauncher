/*
 * Abyss Launcher — Smart Crash Doctor & 1-Tap Fix Engine
 * Created by Abhay (@Abhayni) — Inspired by millida/launcher crashfix.rs (GPL-3.0)
 */

package com.movtery.zalithlauncher.game.abyss

import android.content.Context
import com.movtery.zalithlauncher.game.version.installed.SettingState
import com.movtery.zalithlauncher.game.version.installed.Version
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class CrashActionKind {
    UPGRADE_WARDROBE,
    INSTALL_DEP,
    AUTO_TUNE_RAM,
    SAFE_GPU_DRIVER,
    DISABLE_MOD,
    INFO
}

data class AbyssCrashAction(
    val kind: CrashActionKind,
    val label: String,
    val arg: String = "",
    val hint: String = ""
)

data class AbyssCrashReport(
    val kind: String,
    val title: String,
    val cause: String,
    val logSource: String?,
    val recommendedJava: Int,
    val actions: List<AbyssCrashAction>
)

object AbyssCrashFixer {
    private val MOD_ALIAS_TO_SLUG = mapOf(
        "fabric-api" to "fabric-api",
        "fabric" to "fabric-api",
        "fabricapi" to "fabric-api",
        "cloth-config" to "cloth-config",
        "cloth-config2" to "cloth-config",
        "clothconfig" to "cloth-config",
        "yet_another_config_lib_v3" to "yacl",
        "yacl" to "yacl",
        "modmenu" to "modmenu",
        "architectury" to "architectury-api",
        "indigo" to "fabric-api",
        "sodium" to "sodium",
        "lithium" to "lithium",
        "iris" to "iris",
        "entity_texture_features" to "entitytexturefeatures",
        "entity_model_features" to "entity-model-features"
    )

    /**
     * Exact Minecraft → Java major version mapping (matches millida/crashfix.rs).
     */
    fun javaMajorFor(mcVersion: String): Int {
        val parts = mcVersion.split('.', '-', ' ')
        val lead = parts.firstOrNull()?.takeWhile { it.isDigit() }?.toIntOrNull() ?: 0
        val major = parts.getOrNull(0)?.toIntOrNull()
        val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
        if (major == null) return if (lead >= 26) 25 else 21
        if (major != 1) return if (major >= 26) 25 else 21
        return when {
            minor >= 21 -> 21
            minor == 20 && patch >= 5 -> 21
            minor >= 17 -> 17
            else -> 8
        }
    }

    suspend fun analyze(context: Context, version: Version, mcVersion: String): AbyssCrashReport =
        withContext(Dispatchers.IO) {
            val gameDir = version.getGameDir()
            val recommendedJava = javaMajorFor(mcVersion)
            val candidateFiles = buildList {
                File(gameDir, "crash-reports").listFiles()
                    ?.filter { it.isFile && it.name.endsWith(".txt") }
                    ?.maxByOrNull { it.lastModified() }
                    ?.let { add(it) }
                File(gameDir, "logs/latest.log").takeIf { it.isFile }?.let { add(it) }
                gameDir.listFiles()
                    ?.filter { it.isFile && it.name.startsWith("hs_err_pid") && it.name.endsWith(".log") }
                    ?.maxByOrNull { it.lastModified() }
                    ?.let { add(it) }
            }

            if (candidateFiles.isEmpty()) {
                return@withContext AbyssCrashReport(
                    kind = "no_log",
                    title = "No crash logs found",
                    cause = "This instance looks clean! No crash-reports or latest.log errors found yet.",
                    logSource = null,
                    recommendedJava = recommendedJava,
                    actions = listOf(
                        AbyssCrashAction(
                            CrashActionKind.AUTO_TUNE_RAM,
                            "Auto-Tune RAM & G1GC",
                            hint = "Optimize memory & low-pause GC before playing"
                        )
                    )
                )
            }

            val primary = candidateFiles.first()
            val text = runCatching {
                candidateFiles.joinToString("\n") { it.readText().takeLast(60_000) }
            }.getOrDefault("")

            val actions = mutableListOf<AbyssCrashAction>()
            var kind = "unknown"
            var title = "No critical issue detected"
            var cause = "Scanned ${primary.name}. If the game crashed, check Java $recommendedJava or GPU driver."

            // 1. Abyss Wardrobe blur crash (MC 1.21.11)
            if (text.contains("Can only blur once per frame", ignoreCase = true)) {
                kind = "blur_twice"
                title = "Wardrobe Blur Crash (Fixed in v1.2.1)"
                cause = "IllegalStateException: Can only blur once per frame in older Abyss Wardrobe."
                actions.add(
                    AbyssCrashAction(
                        CrashActionKind.UPGRADE_WARDROBE,
                        "Upgrade Wardrobe → v1.2.1",
                        arg = mcVersion,
                        hint = "Installs the fixed v1.2.1 JAR without deleting other mods"
                    )
                )
            }

            // 2. Missing Fabric dependencies
            val depRegex = Regex("""Install\s+([a-z0-9_\-]+)|requires\s+([a-z0-9_\-\s]+?)\s+(?:\(|any|version|\d)""", RegexOption.IGNORE_CASE)
            val missingSlugs = linkedSetOf<String>()
            if (text.contains("Mod resolution failed", ignoreCase = true) ||
                text.contains("Incompatible mods found", ignoreCase = true) ||
                text.contains("Missing required dependencies", ignoreCase = true)
            ) {
                depRegex.findAll(text).forEach { m ->
                    val raw = (m.groupValues[1].ifBlank { m.groupValues[2] }).trim().lowercase()
                    val clean = raw.replace(" ", "-")
                    val slug = MOD_ALIAS_TO_SLUG[raw] ?: MOD_ALIAS_TO_SLUG[clean]
                    if (slug != null) missingSlugs.add(slug)
                }
                if (missingSlugs.isNotEmpty() || text.contains("fabric-api", ignoreCase = true)) {
                    if (missingSlugs.isEmpty()) missingSlugs.add("fabric-api")
                    if (kind == "unknown") {
                        kind = "missing_deps"
                        title = "Missing Mod Dependencies"
                        cause = "Required Fabric mod(s) missing: ${missingSlugs.joinToString()}"
                    }
                    missingSlugs.take(4).forEach { slug ->
                        actions.add(
                            AbyssCrashAction(
                                CrashActionKind.INSTALL_DEP,
                                "Install $slug",
                                arg = slug,
                                hint = "Downloads $slug + required deps from Modrinth"
                            )
                        )
                    }
                }
            }

            // 3. OutOfMemoryError / GC overhead
            if (text.contains("OutOfMemoryError", ignoreCase = true) ||
                text.contains("GC overhead limit exceeded", ignoreCase = true)
            ) {
                if (kind == "unknown") {
                    kind = "oom"
                    title = "Out of Memory (RAM)"
                    cause = "JVM ran out of heap or hit heavy GC pauses."
                }
                actions.add(
                    AbyssCrashAction(
                        CrashActionKind.AUTO_TUNE_RAM,
                        "Auto-Tune RAM & G1GC",
                        hint = "Applies safe Android heap & low-pause G1GC flags"
                    )
                )
            }

            // 4. UnsupportedClassVersionError (Java version mismatch)
            val classVerRegex = Regex("""class file version (\d+)""")
            val classMatch = classVerRegex.find(text)
            if (classMatch != null) {
                val needed = (classMatch.groupValues[1].toIntOrNull() ?: 65) - 44
                if (kind == "unknown") {
                    kind = "java_version"
                    title = "Wrong Java Version (Need Java $needed)"
                    cause = "A mod or Minecraft $mcVersion needs Java $needed (class version ${classMatch.groupValues[1]})."
                }
                actions.add(
                    AbyssCrashAction(
                        CrashActionKind.INFO,
                        "Switch Instance to Java $needed",
                        hint = "Open Instance Settings → Java Runtime → Java $needed"
                    )
                )
            }

            // 5. GPU / Driver crash (Freedreno/Turnip on Mali or EGL error)
            if (text.contains("freedreno", ignoreCase = true) ||
                text.contains("turnip", ignoreCase = true) ||
                text.contains("EGL_BAD", ignoreCase = true) ||
                text.contains("GLFW error 65542", ignoreCase = true)
            ) {
                if (kind == "unknown") {
                    kind = "gpu_driver"
                    title = "GPU / Renderer Driver Error"
                    cause = "Incompatible Vulkan/EGL driver detected (common with Turnip on ARM Mali)."
                }
                actions.add(
                    AbyssCrashAction(
                        CrashActionKind.SAFE_GPU_DRIVER,
                        "Use Safe System Driver",
                        hint = "Resets custom Turnip driver to system Vulkan driver"
                    )
                )
            }

            // 6. Mixin culprit jar detection
            val mixinRegex = Regex("""from mod ([a-z0-9_\-]+)|([a-zA-Z0-9_\-+]+\.jar)""")
            if (text.contains("MixinApplyError", ignoreCase = true) ||
                text.contains("Critical injection failure", ignoreCase = true)
            ) {
                val modsDir = File(gameDir, "mods")
                val jars = modsDir.listFiles()?.filter { it.name.endsWith(".jar") }?.map { it.name }.orEmpty()
                val culprit = mixinRegex.findAll(text)
                    .map { (it.groupValues[1].ifBlank { it.groupValues[2] }).lowercase() }
                    .firstNotNullOfOrNull { token ->
                        jars.firstOrNull { j -> j.lowercase() == token || (token.length > 3 && j.lowercase().contains(token)) }
                    }
                if (culprit != null) {
                    if (kind == "unknown") {
                        kind = "mixin"
                        title = "Mixin Conflict Detected"
                        cause = "Crash involved mod JAR: $culprit"
                    }
                    actions.add(
                        AbyssCrashAction(
                            CrashActionKind.DISABLE_MOD,
                            "Disable $culprit",
                            arg = culprit,
                            hint = "Renames to .disabled (reversible anytime)"
                        )
                    )
                }
            }

            AbyssCrashReport(
                kind = kind,
                title = title,
                cause = cause,
                logSource = primary.name,
                recommendedJava = recommendedJava,
                actions = actions
            )
        }

    suspend fun executeFix(
        context: Context,
        version: Version,
        mcVersion: String,
        action: AbyssCrashAction
    ): String = withContext(Dispatchers.IO) {
        val gameDir = version.getGameDir()
        val modsDir = File(gameDir, "mods").apply { mkdirs() }
        when (action.kind) {
            CrashActionKind.UPGRADE_WARDROBE -> {
                // Only remove older crashing abyss-wardrobe-<mc>-1.2.0 / 1.1.0 / 1.0.0 jars when user clicks Upgrade
                modsDir.listFiles()
                    ?.filter {
                        it.name.startsWith("abyss-wardrobe-$mcVersion") &&
                            it.name.endsWith(".jar") &&
                            !it.name.contains("-1.2.1.jar")
                    }
                    ?.forEach { it.delete() }
                val ok = AbyssWardrobeSync.ensureModJarInstalled(context, modsDir, mcVersion)
                if (ok) "Upgraded Abyss Wardrobe to v1.2.1!" else "Could not install v1.2.1 (check internet)."
            }
            CrashActionKind.INSTALL_DEP -> {
                val n = AbyssModToolkit.installWithDependencies(action.arg, mcVersion, modsDir)
                if (n > 0) "Installed ${action.arg} (+$n files)!" else "Already installed or not found for MC $mcVersion."
            }
            CrashActionKind.AUTO_TUNE_RAM -> {
                val total = AbyssTuning.deviceTotalRamMb(context)
                val tuned = AbyssTuning.compute(gameDir, total)
                AbyssTuning.applyToVersion(version, tuned)
                "Auto-tuned: ${tuned.recommendedRamMb} MB RAM + G1GC applied!"
            }
            CrashActionKind.SAFE_GPU_DRIVER -> {
                val cfg = version.getVersionConfig()
                cfg.driver = ""
                cfg.zinkPreferSystemDriver = SettingState.ENABLE
                cfg.save()
                "Switched instance to safe system GPU driver!"
            }
            CrashActionKind.DISABLE_MOD -> {
                val target = File(modsDir, action.arg)
                if (target.isFile) {
                    val dest = File(modsDir, "${action.arg}.disabled")
                    target.renameTo(dest)
                    "Disabled ${action.arg} (reversible)."
                } else {
                    "Mod file not found: ${action.arg}"
                }
            }
            CrashActionKind.INFO -> action.hint
        }
    }
}
