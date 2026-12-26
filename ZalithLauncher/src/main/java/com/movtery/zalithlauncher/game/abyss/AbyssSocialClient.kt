/*
 * Abyss Launcher — Built-In Cross-Platform Social & Cosmetics Client (OkHttp REST + WebSocket)
 * Shares exact API contracts with AbyssLauncher-PC & AbyssBackend.
 * Created by Abhay (@Abhayni) — License: GPL-3.0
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

data class SocialPrivacy(
    val showOnline: Boolean = true,
    val showServer: Boolean = true,
    val allowFriendRequests: Boolean = true,
    val allowDms: Boolean = true,
    val allowGifts: Boolean = true
)

data class SocialCosmetic(
    val id: String,
    val name: String,
    val category: String,
    val slot: String,
    val rarity: String,
    val priceCoins: Int,
    val inGameSupported: Boolean,
    val colors: List<String>,
    val description: String
)

data class SocialUser(
    val id: String,
    val abyssId: String,
    val username: String,
    val online: Boolean = false,
    val inGame: Boolean = false,
    val serverIp: String? = null,
    val coins: Int = 0,
    val ownedCosmetics: List<String> = emptyList(),
    val equipped: Map<String, String> = emptyMap(),
    val favorites: List<String> = emptyList(),
    val unreadCount: Int = 0,
    val isFriend: Boolean = false,
    val pendingOut: Boolean = false,
    val privacy: SocialPrivacy = SocialPrivacy()
)

data class SocialRequest(
    val id: String,
    val from: SocialUser? = null,
    val to: SocialUser? = null
)

data class SocialMessage(
    val id: String,
    val fromId: String,
    val toId: String,
    val body: String,
    val readAt: Long? = null
)

data class SocialNotification(
    val id: String,
    val title: String,
    val body: String,
    val read: Boolean
)

class AbyssSocialClient(
    @Volatile var baseUrl: String = AbyssLocalCosmeticsStore.DEFAULT_PORTAL_URL
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    @Volatile var token: String? = null
    private var socket: WebSocket? = null

    private fun cleanUrl(): String = baseUrl.trim().trimEnd('/')

    private suspend fun call(
        path: String,
        method: String = "GET",
        body: JSONObject? = null,
        auth: Boolean = true
    ): JSONObject = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url("${cleanUrl()}$path")
        if (auth && !token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        val reqBody = body?.toString()?.toRequestBody(jsonMedia)
        when (method) {
            "GET" -> builder.get()
            "DELETE" -> builder.delete(reqBody)
            "PUT" -> builder.put(reqBody ?: "{}".toRequestBody(jsonMedia))
            else -> builder.post(reqBody ?: "{}".toRequestBody(jsonMedia))
        }
        http.newCall(builder.build()).execute().use { resp ->
            val raw = resp.body.string()
            val obj = runCatching { JSONObject(raw) }.getOrNull() ?: JSONObject()
            if (!resp.isSuccessful) {
                throw IOException(obj.optString("error", "HTTP ${resp.code}"))
            }
            obj
        }
    }

    private fun parseUser(o: JSONObject): SocialUser {
        val eq = mutableMapOf<String, String>()
        o.optJSONObject("equipped")?.let { e ->
            e.keys().forEach { k -> if (!e.isNull(k)) eq[k] = e.optString(k) }
        }
        val owned = o.optJSONArray("ownedCosmetics")?.let { arr ->
            List(arr.length()) { arr.optString(it) }
        }.orEmpty()
        val favs = o.optJSONArray("favorites")?.let { arr ->
            List(arr.length()) { arr.optString(it) }
        }.orEmpty()
        val prObj = o.optJSONObject("privacy")
        val privacy = SocialPrivacy(
            showOnline = prObj?.optBoolean("showOnline", true) ?: true,
            showServer = prObj?.optBoolean("showServer", true) ?: true,
            allowFriendRequests = prObj?.optBoolean("allowFriendRequests", true) ?: true,
            allowDms = prObj?.optBoolean("allowDms", true) ?: true,
            allowGifts = prObj?.optBoolean("allowGifts", true) ?: true
        )
        return SocialUser(
            id = o.optString("id"),
            abyssId = o.optString("abyssId"),
            username = o.optString("username"),
            online = o.optBoolean("online", false),
            inGame = o.optBoolean("inGame", false),
            serverIp = if (o.isNull("serverIp")) null else o.optString("serverIp"),
            coins = o.optInt("coins", 0),
            ownedCosmetics = owned,
            equipped = eq,
            favorites = favs,
            unreadCount = o.optInt("unreadCount", 0),
            isFriend = o.optBoolean("isFriend", false),
            pendingOut = o.optBoolean("pendingOut", false),
            privacy = privacy
        )
    }

    suspend fun register(username: String, password: String): SocialUser {
        val res = call("/api/v1/auth/register", "POST", JSONObject().apply {
            put("username", username.trim())
            put("password", password)
        }, auth = false)
        token = res.optString("token")
        return parseUser(res.getJSONObject("user"))
    }

    suspend fun login(username: String, password: String): SocialUser {
        val res = call("/api/v1/auth/login", "POST", JSONObject().apply {
            put("username", username.trim())
            put("password", password)
        }, auth = false)
        token = res.optString("token")
        return parseUser(res.getJSONObject("user"))
    }

    suspend fun logout() {
        runCatching { call("/api/v1/auth/logout", "POST") }
        disconnectWs()
        token = null
    }

    suspend fun me(): SocialUser = parseUser(call("/api/v1/me").getJSONObject("user"))

    suspend fun catalog(): List<SocialCosmetic> {
        val arr = call("/api/v1/cosmetics/catalog", auth = false).optJSONArray("items") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val cols = o.optJSONArray("colors")?.let { c -> List(c.length()) { c.optString(it) } }.orEmpty()
            SocialCosmetic(
                id = o.optString("id"),
                name = o.optString("name"),
                category = o.optString("category"),
                slot = o.optString("slot"),
                rarity = o.optString("rarity", "common"),
                priceCoins = o.optInt("priceCoins", 0),
                inGameSupported = o.optBoolean("inGameSupported", false),
                colors = cols,
                description = o.optString("description")
            )
        }
    }

    suspend fun buy(cosmeticId: String) = call("/api/v1/cosmetics/buy", "POST", JSONObject().put("cosmeticId", cosmeticId))
    suspend fun equip(slot: String, cosmeticId: String?) = call("/api/v1/cosmetics/equip", "POST", JSONObject().apply {
        put("slot", slot)
        put("cosmeticId", cosmeticId ?: JSONObject.NULL)
    })
    suspend fun toggleFavorite(cosmeticId: String) = call("/api/v1/cosmetics/favorite", "POST", JSONObject().put("cosmeticId", cosmeticId))
    suspend fun gift(recipientId: String, cosmeticId: String) = call("/api/v1/cosmetics/gift", "POST", JSONObject().apply {
        put("recipientUserId", recipientId)
        put("cosmeticId", cosmeticId)
    })

    suspend fun updatePrivacy(showServer: Boolean): SocialPrivacy {
        val p = call("/api/v1/me/privacy", "PUT", JSONObject().put("showServer", showServer)).optJSONObject("privacy")
        return SocialPrivacy(
            showOnline = p?.optBoolean("showOnline", true) ?: true,
            showServer = p?.optBoolean("showServer", true) ?: true
        )
    }

    suspend fun friends(): List<SocialUser> {
        val arr = call("/api/v1/friends").optJSONArray("friends") ?: JSONArray()
        return List(arr.length()) { parseUser(arr.getJSONObject(it)) }
    }

    suspend fun requests(): Pair<List<SocialRequest>, List<SocialRequest>> {
        val res = call("/api/v1/friends/requests")
        val inc = res.optJSONArray("incoming") ?: JSONArray()
        val out = res.optJSONArray("outgoing") ?: JSONArray()
        return List(inc.length()) {
            val o = inc.getJSONObject(it)
            SocialRequest(o.optString("id"), from = o.optJSONObject("from")?.let { u -> parseUser(u) })
        } to List(out.length()) {
            val o = out.getJSONObject(it)
            SocialRequest(o.optString("id"), to = o.optJSONObject("to")?.let { u -> parseUser(u) })
        }
    }

    suspend fun search(q: String): List<SocialUser> {
        val enc = URLEncoder.encode(q.trim(), "UTF-8")
        val arr = call("/api/v1/friends/search?q=$enc").optJSONArray("results") ?: JSONArray()
        return List(arr.length()) { parseUser(arr.getJSONObject(it)) }
    }

    suspend fun sendRequest(ref: String) = call("/api/v1/friends/request", "POST", JSONObject().apply {
        put("username", ref.trim())
        put("abyssId", ref.trim())
    })
    suspend fun acceptRequest(id: String) = call("/api/v1/friends/accept", "POST", JSONObject().put("requestId", id))
    suspend fun rejectRequest(id: String) = call("/api/v1/friends/reject", "POST", JSONObject().put("requestId", id))
    suspend fun removeFriend(uid: String) = call("/api/v1/friends/remove", "POST", JSONObject().put("userId", uid))
    suspend fun blockUser(uid: String) = call("/api/v1/friends/block", "POST", JSONObject().put("userId", uid))

    suspend fun messages(peerId: String): List<SocialMessage> {
        val arr = call("/api/v1/messages/${URLEncoder.encode(peerId, "UTF-8")}").optJSONArray("messages") ?: JSONArray()
        return List(arr.length()) {
            val o = arr.getJSONObject(it)
            SocialMessage(
                id = o.optString("id"),
                fromId = o.optString("fromId"),
                toId = o.optString("toId"),
                body = o.optString("body"),
                readAt = if (o.isNull("readAt")) null else o.optLong("readAt")
            )
        }
    }

    suspend fun sendMessage(peerId: String, body: String) = call(
        "/api/v1/messages/${URLEncoder.encode(peerId, "UTF-8")}",
        "POST",
        JSONObject().put("body", body)
    )

    suspend fun markRead(peerId: String) = call("/api/v1/messages/${URLEncoder.encode(peerId, "UTF-8")}/read", "POST")

    suspend fun notifications(): List<SocialNotification> {
        val arr = call("/api/v1/notifications").optJSONArray("notifications") ?: JSONArray()
        return List(arr.length()) {
            val o = arr.getJSONObject(it)
            SocialNotification(o.optString("id"), o.optString("title"), o.optString("body"), o.optBoolean("read", false))
        }
    }

    fun connectWs(onEvent: (String) -> Unit, onState: (Boolean) -> Unit) {
        disconnectWs()
        val tok = token ?: return
        val wsUrl = cleanUrl().replace(Regex("^http", RegexOption.IGNORE_CASE), "ws") +
            "/ws?token=" + URLEncoder.encode(tok, "UTF-8")
        socket = http.newWebSocket(Request.Builder().url(wsUrl).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) { onState(true) }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { onState(false) }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { onState(false) }
            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching { onEvent(JSONObject(text).optString("event")) }
            }
        })
    }

    fun disconnectWs() {
        runCatching { socket?.close(1000, "close") }
        socket = null
    }
}
