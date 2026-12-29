package com.movtery.zalithlauncher.game.abyss

import android.content.Context
import java.io.File
import java.net.URI
import org.json.JSONObject

/**
 * Writes/clears <gameDir>/abyss_essentials/session.json for Abyss Essentials Fabric mod.
 * Matches AbyssEssentials PortalSession.java contract: { "portalUrl": "https://...", "token": "..." }.
 * SECURITY: Never writes user passwords or logs tokens.
 */
object AbyssSessionHandoff {
    private const val MAX_TOKEN_LEN = 8192

    fun sessionFile(gameDir: File): File = File(File(gameDir, "abyss_essentials"), "session.json")

    fun clearSession(gameDir: File): Boolean = runCatching {
        val f = sessionFile(gameDir)
        if (f.exists()) f.delete() else false
    }.getOrDefault(false)

    /**
     * Call immediately before launching Minecraft from AbyssLauncher.
     * Clears any stale session.json if token is missing/blank.
     */
    fun writeSession(context: Context, gameDir: File, token: String?): Boolean {
        clearSession(gameDir)
        val cleanToken = token?.trim().orEmpty()
        if (cleanToken.isEmpty() || cleanToken.length > MAX_TOKEN_LEN || cleanToken.contains('\n') || cleanToken.contains('\r')) {
            return false
        }
        val rawUrl = AbyssLocalCosmeticsStore.getPortalUrl(context).trim().trimEnd('/')
        val safeUrl = validateHttpsPortalUrl(rawUrl) ?: return false

        val dir = File(gameDir, "abyss_essentials").apply { mkdirs() }
        val target = File(dir, "session.json")
        val tmp = File(dir, "session.json.tmp")
        return runCatching {
            val payload = JSONObject().apply {
                put("portalUrl", safeUrl)
                put("token", cleanToken)
            }.toString()
            tmp.writeText(payload, Charsets.UTF_8)
            tmp.setReadable(false, false)
            tmp.setWritable(false, false)
            tmp.setReadable(true, true)
            tmp.setWritable(true, true)
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            target.setReadable(false, false)
            target.setWritable(false, false)
            target.setReadable(true, true)
            target.setWritable(true, true)
            true
        }.onFailure {
            runCatching { tmp.delete() }
        }.getOrDefault(false)
    }

    private fun validateHttpsPortalUrl(raw: String): String? {
        if (raw.isBlank() || raw.contains('\\') || raw.contains("..")) return null
        return runCatching {
            val uri = URI(raw)
            if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) return null
            if (uri.userInfo != null || uri.query != null || uri.fragment != null) return null
            raw
        }.getOrNull()
    }
}
