/*
 * Abyss Launcher — Abyss Essentials MC 1.21.4 Mod Installer (SHA-256 Verified)
 * Installs the bundled offline abyss-essentials-1.21.4-0.1.0.jar (23.51 MB, 227 free cosmetics,
 * 1024x1024 HD wings, 3-layer animated halos, full main Drive pack, Direct P2P) directly into
 * the instance mods/ folder, with public GitHub Release HTTPS fallback.
 *
 * SECURITY: Always verifies ZIP magic bytes + pinned SHA-256 before moving into mods/.
 * Created by Abhay (@Abhayni) — License: GPL-3.0
 */

package com.movtery.zalithlauncher.game.abyss

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class EssentialsInstallResult(
    val ok: Boolean,
    val message: String,
    val targetFile: File? = null
)

object AbyssEssentialsModInstaller {
    const val MOD_FILENAME = "abyss-essentials-1.21.4-0.1.0.jar"
    const val ASSET_PATH = "abyss_mods/$MOD_FILENAME"
    const val MOD_VERSION_LABEL = "v0.9.1 Supabase (MC 1.21.4 Fabric)"
    const val MOD_SIZE_BYTES = 23_530_915L
    const val MOD_SHA256 = "4a831fa5e3050237d43affadd1d14bf5800dcee3277caa5420094b93ac802648"
    const val RELEASE_TAG = "v4.0.0-abyss"
    const val PUBLIC_DOWNLOAD_URL =
        "https://github.com/Abhayni/AbyssLauncher/releases/download/$RELEASE_TAG/$MOD_FILENAME"

    fun isInstalled(modsDir: File?): Boolean {
        if (modsDir == null || !modsDir.isDirectory) return false
        val target = File(modsDir, MOD_FILENAME)
        if (!target.isFile || target.length() != MOD_SIZE_BYTES) return false
        return runCatching { sha256File(target) == MOD_SHA256 }.getOrDefault(false)
    }

    fun openDownloadInBrowser(context: Context) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PUBLIC_DOWNLOAD_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    suspend fun install(
        context: Context,
        modsDir: File,
        onProgress: (String, Float) -> Unit = { _, _ -> }
    ): EssentialsInstallResult = withContext(Dispatchers.IO) {
        runCatching {
            modsDir.mkdirs()
            val target = File(modsDir, MOD_FILENAME)
            if (target.isFile && target.length() == MOD_SIZE_BYTES && sha256File(target) == MOD_SHA256) {
                return@withContext EssentialsInstallResult(
                    ok = true,
                    message = "Already installed & verified ($MOD_FILENAME).",
                    targetFile = target
                )
            }

            val tmp = File(modsDir, "$MOD_FILENAME.tmp")
            if (tmp.exists()) tmp.delete()

            var copied = false
            // 1. Offline bundled asset first (instant, 0 network errors, 0 login required)
            try {
                onProgress("Extracting Abyss Essentials 1.21.4 (23.5 MB)...", 0.15f)
                context.assets.open(ASSET_PATH).use { input ->
                    copyWithProgress(input, tmp, MOD_SIZE_BYTES) { pct ->
                        onProgress("Installing Abyss Essentials (${(pct * 100).toInt()}%)...", 0.15f + pct * 0.70f)
                    }
                }
                copied = true
            } catch (_: Throwable) {
                if (tmp.exists()) tmp.delete()
            }

            // 2. Public GitHub Release HTTPS fallback (if bundled asset was stripped)
            if (!copied) {
                onProgress("Downloading Abyss Essentials from GitHub...", 0.10f)
                val conn = (URL(PUBLIC_DOWNLOAD_URL).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 45_000
                    setRequestProperty("User-Agent", "AbyssLauncher/3.9.0")
                }
                if (conn.responseCode !in 200..299) {
                    throw IOException("Download failed (HTTP ${conn.responseCode}).")
                }
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: MOD_SIZE_BYTES
                conn.inputStream.use { input ->
                    copyWithProgress(input, tmp, total) { pct ->
                        onProgress("Downloading (${(pct * 100).toInt()}%)...", 0.10f + pct * 0.75f)
                    }
                }
            }

            // 3. Verify ZIP magic + exact SHA-256 BEFORE replacing anything in mods/
            onProgress("Verifying SHA-256 integrity...", 0.90f)
            if (!hasZipMagic(tmp)) {
                tmp.delete()
                throw IOException("Downloaded file is not a valid JAR archive.")
            }
            val gotHash = sha256File(tmp)
            if (gotHash != MOD_SHA256) {
                tmp.delete()
                throw IOException("SHA-256 verification failed ($gotHash).")
            }

            // 4. Clean older Abyss Essentials JARs & duplicate 1.21.4 Wardrobe mod (prevents Pause Menu overlap!)
            modsDir.listFiles()?.forEach { f ->
                if (!f.isFile || !f.name.endsWith(".jar")) return@forEach
                val lower = f.name.lowercase()
                val isOldEssentials = lower.startsWith("abyss-essentials-") && f.name != MOD_FILENAME
                val isDuplicateWardrobe = lower.startsWith("abyss-wardrobe-1.21.4-")
                if (isOldEssentials || isDuplicateWardrobe) {
                    runCatching { f.delete() }
                }
            }

            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            onProgress("Installed & verified!", 1.0f)
            EssentialsInstallResult(
                ok = true,
                message = "Installed $MOD_FILENAME (23.51 MB, SHA-256 OK)!",
                targetFile = target
            )
        }.getOrElse { err ->
            EssentialsInstallResult(
                ok = false,
                message = err.message ?: "Failed to install Abyss Essentials."
            )
        }
    }

    private fun copyWithProgress(
        input: InputStream,
        dest: File,
        expectedBytes: Long,
        onPct: (Float) -> Unit
    ) {
        val buf = ByteArray(64 * 1024)
        var written = 0L
        var lastReported = -1
        dest.outputStream().use { out ->
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                out.write(buf, 0, n)
                written += n
                val pct = (written.toFloat() / expectedBytes.coerceAtLeast(1L)).coerceIn(0f, 1f)
                val step = (pct * 20).toInt()
                if (step != lastReported) {
                    lastReported = step
                    onPct(pct)
                }
            }
        }
    }

    private fun hasZipMagic(file: File): Boolean = runCatching {
        if (file.length() < 4) return false
        file.inputStream().use { input ->
            val h = ByteArray(4)
            input.read(h) == 4 && h[0] == 'P'.code.toByte() && h[1] == 'K'.code.toByte()
        }
    }.getOrDefault(false)

    private fun sha256File(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
