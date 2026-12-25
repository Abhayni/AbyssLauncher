/*
 * Abyss Launcher — Mod Toolkit: MurmurHash2 Fingerprint, SHA-1 Updates & Dependency Resolver
 * Created by Abhay (@Abhayni) — Inspired by millida/launcher fingerprint.rs & deps.rs (GPL-3.0)
 */

package com.movtery.zalithlauncher.game.abyss

import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.utils.network.downloadFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

data class ModFingerprintInfo(
    val file: File,
    val sha1: String,
    val murmur2: Long
)

data class ModUpdateCandidate(
    val file: File,
    val currentSha1: String,
    val newFilename: String,
    val newVersionNumber: String,
    val downloadUrl: String,
    val size: Long,
    val projectId: String
)

object AbyssModToolkit {
    private const val TAG = "AbyssModToolkit"
    private const val USER_AGENT = "AbyssLauncher/3.3.0 (https://github.com/Abhayni/AbyssLauncher)"
    private const val MURMUR_M = 0x5bd1e995
    private const val MURMUR_R = 24
    private const val BUF_SIZE = 256 * 1024

    private fun isCurseSkippedByte(b: Byte): Boolean {
        val v = b.toInt() and 0xFF
        return v == 9 || v == 10 || v == 13 || v == 32
    }

    /**
     * Exact CurseForge 32-bit MurmurHash2 (seed = 1) over file bytes with tab/LF/CR/space removed.
     * Uses two streaming passes with a 256 KB buffer to stay light on Android memory.
     */
    fun computeCurseFingerprint(file: File): Long {
        val buf = ByteArray(BUF_SIZE)
        var keptLen = 0L
        FileInputStream(file).use { fis ->
            while (true) {
                val n = fis.read(buf)
                if (n <= 0) break
                for (i in 0 until n) {
                    if (!isCurseSkippedByte(buf[i])) keptLen++
                }
            }
        }

        var h = 1 xor (keptLen.toInt())
        val chunk = ByteArray(4)
        var filled = 0
        FileInputStream(file).use { fis ->
            while (true) {
                val n = fis.read(buf)
                if (n <= 0) break
                for (i in 0 until n) {
                    val b = buf[i]
                    if (isCurseSkippedByte(b)) continue
                    chunk[filled++] = b
                    if (filled == 4) {
                        var k = (chunk[0].toInt() and 0xFF) or
                            ((chunk[1].toInt() and 0xFF) shl 8) or
                            ((chunk[2].toInt() and 0xFF) shl 16) or
                            ((chunk[3].toInt() and 0xFF) shl 24)
                        k *= MURMUR_M
                        k = k xor (k ushr MURMUR_R)
                        k *= MURMUR_M
                        h *= MURMUR_M
                        h = h xor k
                        filled = 0
                    }
                }
            }
        }
        if (filled > 0) {
            if (filled >= 3) h = h xor ((chunk[2].toInt() and 0xFF) shl 16)
            if (filled >= 2) h = h xor ((chunk[1].toInt() and 0xFF) shl 8)
            h = h xor (chunk[0].toInt() and 0xFF)
            h *= MURMUR_M
        }
        h = h xor (h ushr 13)
        h *= MURMUR_M
        h = h xor (h ushr 15)
        return h.toLong() and 0xFFFFFFFFL
    }

    fun computeSha1(file: File): String {
        val md = MessageDigest.getInstance("SHA-1")
        val buf = ByteArray(BUF_SIZE)
        FileInputStream(file).use { fis ->
            while (true) {
                val n = fis.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    suspend fun scanFingerprints(modsDir: File): List<ModFingerprintInfo> = withContext(Dispatchers.IO) {
        val jars = modsDir.listFiles()
            ?.filter { it.isFile && it.name.lowercase().endsWith(".jar") }
            .orEmpty()
        jars.mapNotNull { jar ->
            runCatching {
                ModFingerprintInfo(
                    file = jar,
                    sha1 = computeSha1(jar),
                    murmur2 = computeCurseFingerprint(jar)
                )
            }.getOrNull()
        }
    }

    /**
     * Batch-checks all installed JARs against Modrinth v2 `/version_files/update` using SHA-1.
     */
    suspend fun checkModrinthUpdates(
        modsDir: File,
        mcVersion: String,
        loader: String = "fabric"
    ): List<ModUpdateCandidate> = withContext(Dispatchers.IO) {
        val jars = modsDir.listFiles()
            ?.filter {
                it.isFile && it.name.lowercase().endsWith(".jar") &&
                    !it.name.lowercase().startsWith("abyss-wardrobe-")
            }
            .orEmpty()
        if (jars.isEmpty()) return@withContext emptyList()

        val hashToFile = mutableMapOf<String, File>()
        jars.forEach { f ->
            runCatching { hashToFile[computeSha1(f)] = f }
        }
        if (hashToFile.isEmpty()) return@withContext emptyList()

        val payload = JSONObject().apply {
            put("hashes", JSONArray(hashToFile.keys.toList()))
            put("algorithm", "sha1")
            put("loaders", JSONArray().put(loader.lowercase()))
            put("game_versions", JSONArray().put(mcVersion))
        }.toString()

        val conn = (URL("https://api.modrinth.com/v2/version_files/update").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 8000
            readTimeout = 15000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            conn.outputStream.use { it.write(payload.toByteArray()) }
            if (conn.responseCode != 200) return@withContext emptyList()
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val obj = JSONObject(body)
            val updates = mutableListOf<ModUpdateCandidate>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val oldHash = keys.next()
                val localFile = hashToFile[oldHash] ?: continue
                val latest = obj.optJSONObject(oldHash) ?: continue
                val files = latest.optJSONArray("files") ?: continue
                if (files.length() == 0) continue
                var fileObj = files.getJSONObject(0)
                for (i in 0 until files.length()) {
                    val c = files.getJSONObject(i)
                    if (c.optBoolean("primary", false)) {
                        fileObj = c
                        break
                    }
                }
                val newHash = fileObj.optJSONObject("hashes")?.optString("sha1").orEmpty()
                if (newHash.isBlank() || newHash.equals(oldHash, ignoreCase = true)) continue
                val url = fileObj.optString("url")
                val filename = fileObj.optString("filename")
                if (url.isBlank() || filename.isBlank()) continue
                updates.add(
                    ModUpdateCandidate(
                        file = localFile,
                        currentSha1 = oldHash,
                        newFilename = filename,
                        newVersionNumber = latest.optString("version_number", "latest"),
                        downloadUrl = url,
                        size = fileObj.optLong("size", 0L),
                        projectId = latest.optString("project_id")
                    )
                )
            }
            updates
        } catch (e: Exception) {
            Logger.warning(TAG, "Modrinth update check failed: ${e.message}")
            emptyList()
        } finally {
            conn.disconnect()
        }
    }

    suspend fun applyModUpdate(candidate: ModUpdateCandidate): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val dest = File(candidate.file.parentFile, candidate.newFilename)
            downloadFile(url = candidate.downloadUrl, outputFile = dest, sizeCallback = {})
            if (dest.isFile && dest.length() > 0L) {
                if (candidate.file.canonicalPath != dest.canonicalPath && candidate.file.exists()) {
                    candidate.file.delete()
                }
                true
            } else false
        }.getOrDefault(false)
    }

    /**
     * Installs a Modrinth project AND recursively resolves its `required` dependencies (dep_plan).
     */
    suspend fun installWithDependencies(
        projectIdOrSlug: String,
        mcVersion: String,
        modsDir: File,
        loader: String = "fabric",
        visited: MutableSet<String> = mutableSetOf(),
        depth: Int = 0
    ): Int = withContext(Dispatchers.IO) {
        if (depth > 3) return@withContext 0
        val key = projectIdOrSlug.lowercase()
        if (!visited.add(key)) return@withContext 0
        modsDir.mkdirs()

        val loadersParam = URLEncoder.encode("[\"${loader.lowercase()}\"]", "UTF-8")
        val versionsParam = URLEncoder.encode("[\"$mcVersion\"]", "UTF-8")
        val url = "https://api.modrinth.com/v2/project/$projectIdOrSlug/version?loaders=$loadersParam&game_versions=$versionsParam"

        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 10000
            setRequestProperty("User-Agent", USER_AGENT)
        }
        var installedCount = 0
        val requiredDeps = mutableListOf<String>()
        try {
            if (conn.responseCode != 200) return@withContext 0
            val arr = JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
            if (arr.length() == 0) return@withContext 0
            var chosen = arr.getJSONObject(0)
            for (i in 0 until arr.length()) {
                val c = arr.getJSONObject(i)
                if (c.optString("version_type") == "release") {
                    chosen = c
                    break
                }
            }
            val deps = chosen.optJSONArray("dependencies")
            if (deps != null) {
                for (i in 0 until deps.length()) {
                    val d = deps.getJSONObject(i)
                    if (d.optString("dependency_type") == "required") {
                        val pid = d.optString("project_id")
                        if (pid.isNotBlank()) requiredDeps.add(pid)
                    }
                }
            }
            val files = chosen.optJSONArray("files") ?: return@withContext 0
            if (files.length() > 0) {
                var fileObj = files.getJSONObject(0)
                for (i in 0 until files.length()) {
                    val c = files.getJSONObject(i)
                    if (c.optBoolean("primary", false)) {
                        fileObj = c
                        break
                    }
                }
                val fileUrl = fileObj.optString("url")
                val filename = fileObj.optString("filename")
                val size = fileObj.optLong("size", 0L)
                if (fileUrl.isNotBlank() && filename.isNotBlank()) {
                    val out = File(modsDir, filename)
                    if (!out.isFile || out.length() != size) {
                        downloadFile(url = fileUrl, outputFile = out, sizeCallback = {})
                        installedCount++
                    }
                }
            }
        } catch (e: Exception) {
            Logger.warning(TAG, "Dep install failed for $projectIdOrSlug: ${e.message}")
        } finally {
            conn.disconnect()
        }

        for (depId in requiredDeps) {
            installedCount += installWithDependencies(depId, mcVersion, modsDir, loader, visited, depth + 1)
        }
        installedCount
    }
}
