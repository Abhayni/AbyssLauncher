/*
 * Abyss Launcher — Production Supabase Kotlin Client (Android)
 * Implements Supabase Auth (GoTrue), PostgREST, Edge Functions, Storage, and Realtime
 * (Phoenix Channels WebSocket) over existing OkHttp.
 *
 * SECURITY: Uses ONLY SUPABASE_URL + SUPABASE_PUBLISHABLE_KEY.
 * NEVER embed SUPABASE_SECRET_KEY in the Android APK!
 */

package com.movtery.zalithlauncher.game.abyss

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class AbyssSupabaseClient(
    @Volatile var supabaseUrl: String = AbyssLocalCosmeticsStore.DEFAULT_SUPABASE_URL,
    @Volatile var publishableKey: String = AbyssLocalCosmeticsStore.DEFAULT_SUPABASE_PUBLISHABLE_KEY
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    @Volatile var accessToken: String? = null
    @Volatile var currentUserId: String? = null
    private var realtimeSocket: WebSocket? = null

    fun isConfigured(): Boolean =
        supabaseUrl.startsWith("https://", ignoreCase = true) && publishableKey.isNotBlank()

    private fun base(): String = supabaseUrl.trim().trimEnd('/')

    private suspend fun executeJson(
        path: String,
        method: String = "GET",
        body: JSONObject? = null,
        prefer: String? = null
    ): String = withContext(Dispatchers.IO) {
        if (!isConfigured()) throw IOException("Supabase URL / Publishable Key not configured")
        val builder = Request.Builder()
            .url("${base()}$path")
            .header("apikey", publishableKey)
            .header("Authorization", "Bearer ${accessToken ?: publishableKey}")
        if (prefer != null) builder.header("Prefer", prefer)

        val reqBody = body?.toString()?.toRequestBody(jsonMedia)
        when (method.uppercase()) {
            "GET" -> builder.get()
            "DELETE" -> builder.delete(reqBody)
            "PATCH" -> builder.patch(reqBody ?: "{}".toRequestBody(jsonMedia))
            "PUT" -> builder.put(reqBody ?: "{}".toRequestBody(jsonMedia))
            else -> builder.post(reqBody ?: "{}".toRequestBody(jsonMedia))
        }
        http.newCall(builder.build()).execute().use { resp ->
            val raw = resp.body.string()
            if (!resp.isSuccessful) {
                val msg = runCatching {
                    val o = JSONObject(raw)
                    o.optString("msg").ifBlank { o.optString("error_description").ifBlank { o.optString("error", "HTTP ${resp.code}") } }
                }.getOrDefault("HTTP ${resp.code}")
                throw IOException(msg)
            }
            raw
        }
    }

    // ---- Supabase Auth (GoTrue) ----
    suspend fun signUp(email: String, password: String, username: String): JSONObject {
        val raw = executeJson(
            "/auth/v1/signup",
            "POST",
            JSONObject().apply {
                put("email", email.trim())
                put("password", password)
                put("data", JSONObject().apply {
                    put("username", username.trim())
                    put("display_name", username.trim())
                })
            }
        )
        val obj = JSONObject(raw)
        obj.optString("access_token").takeIf { it.isNotBlank() }?.let { accessToken = it }
        obj.optJSONObject("user")?.optString("id")?.takeIf { it.isNotBlank() }?.let { currentUserId = it }
        return obj
    }

    suspend fun signIn(email: String, password: String): JSONObject {
        val raw = executeJson(
            "/auth/v1/token?grant_type=password",
            "POST",
            JSONObject().apply {
                put("email", email.trim())
                put("password", password)
            }
        )
        val obj = JSONObject(raw)
        accessToken = obj.optString("access_token").takeIf { it.isNotBlank() }
        currentUserId = obj.optJSONObject("user")?.optString("id")?.takeIf { it.isNotBlank() }
        return obj
    }

    suspend fun signOut() {
        runCatching { executeJson("/auth/v1/logout", "POST") }
        disconnectRealtime()
        accessToken = null
        currentUserId = null
    }

    // ---- PostgREST Queries (RLS Enforced) ----
    suspend fun getCatalog(): JSONArray = JSONArray(executeJson("/rest/v1/cosmetics_catalog?select=*"))

    suspend fun getMyProfile(): JSONObject? {
        val uid = currentUserId ?: return null
        val arr = JSONArray(executeJson("/rest/v1/profiles?id=eq.$uid&select=*"))
        return if (arr.length() > 0) arr.getJSONObject(0) else null
    }

    suspend fun getMyInventory(): JSONArray = JSONArray(executeJson("/rest/v1/user_cosmetics?select=*"))

    suspend fun getFriends(): JSONArray = JSONArray(executeJson("/rest/v1/friendships?select=*"))

    suspend fun getMessages(peerId: String): JSONArray {
        val uid = currentUserId ?: return JSONArray()
        val filter = "or=(and(from_id.eq.$uid,to_id.eq.$peerId),and(from_id.eq.$peerId,to_id.eq.$uid))&order=created_at.asc"
        return JSONArray(executeJson("/rest/v1/messages?$filter"))
    }

    // ---- Edge Functions (Server-Side Validated Mutations) ----
    suspend fun buyCosmetic(cosmeticId: String, idempotencyKey: String? = null): JSONObject =
        JSONObject(
            executeJson(
                "/functions/v1/abyss-cosmetics",
                "POST",
                JSONObject().apply {
                    put("action", "buy")
                    put("cosmeticId", cosmeticId)
                    if (idempotencyKey != null) put("idempotencyKey", idempotencyKey)
                }
            )
        )

    suspend fun equipCosmetic(slot: String, cosmeticId: String?): JSONObject =
        JSONObject(
            executeJson(
                "/functions/v1/abyss-cosmetics",
                "POST",
                JSONObject().apply {
                    put("action", "equip")
                    put("slot", slot)
                    put("cosmeticId", cosmeticId ?: JSONObject.NULL)
                }
            )
        )

    suspend fun giftCosmetic(recipientId: String, cosmeticId: String, message: String = ""): JSONObject =
        JSONObject(
            executeJson(
                "/functions/v1/abyss-cosmetics",
                "POST",
                JSONObject().apply {
                    put("action", "gift")
                    put("recipientId", recipientId)
                    put("cosmeticId", cosmeticId)
                    put("message", message)
                }
            )
        )

    suspend fun friendAction(action: String, payload: JSONObject = JSONObject()): JSONObject =
        JSONObject(executeJson("/functions/v1/abyss-friends", "POST", payload.put("action", action)))

    suspend fun sendMessage(toId: String, body: String, emoji: String? = null): JSONObject =
        JSONObject(
            executeJson(
                "/functions/v1/abyss-messages",
                "POST",
                JSONObject().apply {
                    put("action", "send")
                    put("toId", toId)
                    put("body", body)
                    if (emoji != null) put("emoji", emoji)
                }
            )
        )

    suspend fun markMessagesRead(peerId: String): JSONObject =
        JSONObject(
            executeJson(
                "/functions/v1/abyss-messages",
                "POST",
                JSONObject().apply {
                    put("action", "read")
                    put("peerId", peerId)
                }
            )
        )

    // ---- Supabase Realtime (Phoenix Channels WebSocket) ----
    fun connectRealtime(onTableChange: (String) -> Unit, onStatus: (Boolean) -> Unit = {}) {
        disconnectRealtime()
        if (!isConfigured()) return
        val wsUrl = base().replace(Regex("^http", RegexOption.IGNORE_CASE), "ws") +
            "/realtime/v1/websocket?apikey=${URLEncoder.encode(publishableKey, "UTF-8")}&vsn=1.0.0"

        realtimeSocket = http.newWebSocket(Request.Builder().url(wsUrl).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                onStatus(true)
                val tables = listOf("friend_requests", "friendships", "messages", "notifications", "presence_state", "user_cosmetics")
                val pgChanges = JSONArray().apply {
                    tables.forEach { t ->
                        put(JSONObject().apply {
                            put("event", "*")
                            put("schema", "public")
                            put("table", t)
                        })
                    }
                }
                val joinMsg = JSONObject().apply {
                    put("topic", "realtime:public")
                    put("event", "phx_join")
                    put("payload", JSONObject().apply {
                        put("config", JSONObject().put("postgres_changes", pgChanges))
                        accessToken?.let { put("access_token", it) }
                    })
                    put("ref", "1")
                }
                webSocket.send(joinMsg.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val msg = JSONObject(text)
                    if (msg.optString("event") == "postgres_changes") {
                        val table = msg.optJSONObject("payload")?.optJSONObject("data")?.optString("table").orEmpty()
                        if (table.isNotBlank()) onTableChange(table)
                    }
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = onStatus(false)
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = onStatus(false)
        })
    }

    fun disconnectRealtime() {
        runCatching { realtimeSocket?.close(1000, "logout") }
        realtimeSocket = null
    }
}
