/*
 * Abyss Launcher — Live Supabase GoTrue + abyss-api Edge Function Social Client (OkHttp)
 * Shares exact API contracts with AbyssEssentials MC 1.21.4 mod, AbyssLauncher-PC & live Supabase.
 * Falls back cleanly to legacy /api/v1 routes ONLY when user configures a custom non-Supabase server.
 *
 * SECURITY: Uses ONLY the public Supabase publishable key (sb_publishable_...).
 * NEVER embed service_role / secret keys or store user passwords.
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
import java.net.URI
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
    val pendingIn: Boolean = false,
    val requestId: String? = null,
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
    val readAt: String? = null
)

data class SocialNotification(
    val id: String,
    val title: String,
    val body: String,
    val read: Boolean
)

data class BackendHealth(
    val ok: Boolean,
    val version: String = "",
    val mode: String = "",
    val p2pEnabled: Boolean = false,
    val message: String = ""
)

data class BootstrapData(
    val user: SocialUser,
    val friends: List<SocialUser>,
    val incoming: List<SocialRequest>,
    val outgoing: List<SocialRequest>,
    val notifications: List<SocialNotification>,
    val unreadNotifs: Int
)

class AbyssSocialClient(
    @Volatile var baseUrl: String = AbyssLocalCosmeticsStore.DEFAULT_PORTAL_URL
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(false)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    @Volatile var token: String? = null
    private var socket: WebSocket? = null

    private fun cleanUrl(): String = baseUrl.trim().trimEnd('/').ifEmpty {
        AbyssLocalCosmeticsStore.DEFAULT_PORTAL_URL
    }

    fun isSupabaseBackend(raw: String = cleanUrl()): Boolean = runCatching {
        val u = URI(raw.trim().trimEnd('/'))
        u.scheme.equals("https", ignoreCase = true) &&
            (u.host?.lowercase()?.endsWith(".supabase.co") == true) &&
            (u.rawPath?.contains("/functions/v1/") == true)
    }.getOrDefault(false)

    private fun supabaseOrigin(raw: String = cleanUrl()): String {
        val u = URI(raw.trim().trimEnd('/'))
        return "https://${u.rawAuthority}"
    }

    private fun publishableKeyFor(raw: String = cleanUrl()): String {
        return if (raw.trim().startsWith(AbyssLocalCosmeticsStore.DEFAULT_SUPABASE_URL, ignoreCase = true)) {
            AbyssLocalCosmeticsStore.DEFAULT_SUPABASE_PUBLISHABLE_KEY
        } else {
            ""
        }
    }

    private fun validateHttps(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty() || trimmed.contains('\n') || trimmed.contains('\r') || trimmed.contains('\\')) {
            throw IOException("Enter a valid HTTPS Portal URL.")
        }
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: throw IOException("Portal URL format is invalid.")
        val isLocal = uri.host == "localhost" || uri.host == "127.0.0.1"
        if (!uri.scheme.equals("https", ignoreCase = true) && !isLocal) {
            throw IOException("Portal URL must use HTTPS.")
        }
        if (uri.host.isNullOrBlank() || uri.userInfo != null || uri.query != null || uri.fragment != null) {
            throw IOException("Portal URL contains unsupported components.")
        }
        return trimmed
    }

    private suspend fun executeAbs(
        fullUrl: String,
        method: String = "GET",
        body: JSONObject? = null,
        bearerToken: String? = token,
        apiKey: String? = null
    ): Pair<Int, JSONObject> = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(fullUrl)
            .header("Accept", "application/json")
        if (!apiKey.isNullOrBlank()) {
            builder.header("apikey", apiKey)
        }
        if (!bearerToken.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $bearerToken")
        }
        val reqBody = body?.toString()?.toRequestBody(jsonMedia)
        when (method.uppercase()) {
            "GET" -> builder.get()
            "DELETE" -> builder.delete(reqBody)
            "PUT" -> builder.put(reqBody ?: "{}".toRequestBody(jsonMedia))
            else -> builder.post(reqBody ?: "{}".toRequestBody(jsonMedia))
        }
        http.newCall(builder.build()).execute().use { resp ->
            val raw = resp.body.string()
            val obj = runCatching { JSONObject(raw) }.getOrNull() ?: JSONObject()
            resp.code to obj
        }
    }

    private fun friendlyError(code: Int, obj: JSONObject): String {
        val msg = obj.optString("error")
            .ifBlank { obj.optString("error_description") }
            .ifBlank { obj.optString("msg") }
            .ifBlank { obj.optString("message") }
        if (msg.isNotBlank()) return msg
        return when (code) {
            400 -> "Invalid request or credentials."
            401 -> "Session expired or invalid email/password."
            403 -> "Access denied."
            404 -> "Account or endpoint not found."
            409 -> "Conflict — already exists."
            429 -> "Too many attempts. Please wait a moment."
            else -> "Server error (HTTP $code)."
        }
    }

    private suspend fun call(
        path: String,
        method: String = "GET",
        body: JSONObject? = null,
        auth: Boolean = true
    ): JSONObject {
        val safeBase = validateHttps(cleanUrl())
        val (code, obj) = executeAbs(
            fullUrl = "$safeBase$path",
            method = method,
            body = body,
            bearerToken = if (auth) token else null,
            apiKey = if (isSupabaseBackend(safeBase)) publishableKeyFor(safeBase).ifBlank { null } else null
        )
        if (code !in 200..299) {
            throw IOException(friendlyError(code, obj))
        }
        return obj
    }

    suspend fun checkHealth(): BackendHealth = runCatching {
        val safeBase = validateHttps(cleanUrl())
        if (safeBase.startsWith(AbyssLocalCosmeticsStore.LEGACY_PORTAL_URL, ignoreCase = true)) {
            return BackendHealth(ok = false, message = "Legacy URL — reset to Supabase abyss-api")
        }
        val path = if (isSupabaseBackend(safeBase)) "/api/world-share/health" else "/api/health"
        val (code, obj) = executeAbs("$safeBase$path", "GET", bearerToken = null)
        if (code in 200..299 && obj.optBoolean("ok", true)) {
            BackendHealth(
                ok = true,
                version = obj.optString("version", ""),
                mode = obj.optString("mode", if (isSupabaseBackend(safeBase)) "supabase" else "custom"),
                p2pEnabled = obj.optBoolean("p2pEnabled", false),
                message = "Online"
            )
        } else {
            BackendHealth(ok = false, message = "Offline (HTTP $code)")
        }
    }.getOrElse { ex ->
        BackendHealth(ok = false, message = ex.message ?: "Unreachable")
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
        val showServer = when {
            prObj != null -> prObj.optBoolean("showServer", true)
            o.has("shareServer") -> o.optBoolean("shareServer", true)
            else -> true
        }
        val showOnline = when {
            prObj != null -> prObj.optBoolean("showOnline", true)
            o.has("invisible") -> !o.optBoolean("invisible", false)
            else -> true
        }
        val privacy = SocialPrivacy(
            showOnline = showOnline,
            showServer = showServer,
            allowFriendRequests = prObj?.optBoolean("allowFriendRequests", true) ?: true,
            allowDms = prObj?.optBoolean("allowDms", true) ?: true,
            allowGifts = prObj?.optBoolean("allowGifts", true) ?: true
        )
        return SocialUser(
            id = o.optString("id").ifBlank { o.optString("uid") },
            abyssId = o.optString("abyssId"),
            username = o.optString("username"),
            online = o.optBoolean("online", false),
            inGame = o.optBoolean("inGame", false),
            serverIp = if (o.isNull("serverIp")) null else o.optString("serverIp").takeIf { it.isNotBlank() },
            coins = o.optInt("coins", 0),
            ownedCosmetics = owned,
            equipped = eq,
            favorites = favs,
            unreadCount = o.optInt("unreadCount", 0),
            isFriend = o.optBoolean("isFriend", false),
            pendingOut = o.optBoolean("pendingOut", false),
            pendingIn = o.optBoolean("pendingIn", false),
            requestId = if (o.isNull("requestId")) null else o.optString("requestId").takeIf { it.isNotBlank() },
            privacy = privacy
        )
    }

    private fun parseMessage(o: JSONObject): SocialMessage {
        val readRaw = when {
            o.isNull("readAt") -> null
            else -> o.optString("readAt").takeIf { it.isNotBlank() && it != "null" }
        }
        return SocialMessage(
            id = o.optString("id"),
            fromId = o.optString("fromUid").ifBlank { o.optString("fromId") },
            toId = o.optString("toUid").ifBlank { o.optString("toId") },
            body = o.optString("body"),
            readAt = readRaw
        )
    }

    private fun parseBootstrap(res: JSONObject): BootstrapData {
        val meObj = res.optJSONObject("profile") ?: res.optJSONObject("user") ?: JSONObject()
        val me = parseUser(meObj)
        val friendsArr = res.optJSONArray("friends") ?: JSONArray()
        val friends = List(friendsArr.length()) { parseUser(friendsArr.getJSONObject(it)) }
        val incArr = res.optJSONArray("incoming") ?: JSONArray()
        val incoming = List(incArr.length()) { i ->
            val r = incArr.getJSONObject(i)
            val fromObj = r.optJSONObject("from") ?: JSONObject().apply {
                put("id", r.optString("fromUid"))
                put("username", r.optString("fromUsername", "Player"))
                put("abyssId", r.optString("fromAbyssId", ""))
            }
            SocialRequest(r.optString("id"), from = parseUser(fromObj))
        }
        val outArr = res.optJSONArray("outgoing") ?: JSONArray()
        val outgoing = List(outArr.length()) { i ->
            val r = outArr.getJSONObject(i)
            val toObj = r.optJSONObject("to") ?: JSONObject().apply {
                put("id", r.optString("toUid"))
                put("username", r.optString("toUsername", "Player"))
                put("abyssId", r.optString("toAbyssId", ""))
            }
            SocialRequest(r.optString("id"), to = parseUser(toObj))
        }
        val notesArr = res.optJSONArray("notifications") ?: JSONArray()
        val notifs = List(notesArr.length()) { i ->
            val n = notesArr.getJSONObject(i)
            val isRead = if (n.has("read")) n.optBoolean("read", false) else (!n.isNull("readAt") && n.optString("readAt").isNotBlank())
            SocialNotification(n.optString("id"), n.optString("title"), n.optString("body"), isRead)
        }
        return BootstrapData(me, friends, incoming, outgoing, notifs, res.optInt("unreadNotifs", notifs.count { !it.read }))
    }

    // ---- Authentication (Live Supabase GoTrue + abyss-api OR legacy custom /api/v1) ----

    suspend fun login(identifierOrEmail: String, password: String): SocialUser {
        val safeBase = validateHttps(cleanUrl())
        val id = identifierOrEmail.trim()
        if (id.isEmpty()) throw IOException(if (isSupabaseBackend(safeBase)) "Enter your email address." else "Enter your username or Abyss ID.")
        if (password.isEmpty()) throw IOException("Enter your password.")

        if (isSupabaseBackend(safeBase)) {
            if (!id.contains("@")) {
                throw IOException("Enter your registered email address for Supabase Sign In.")
            }
            val apiKey = publishableKeyFor(safeBase)
            if (apiKey.isBlank()) {
                throw IOException("Custom Supabase URL requires the Token Login tab.")
            }
            val (code, obj) = executeAbs(
                fullUrl = "${supabaseOrigin(safeBase)}/auth/v1/token?grant_type=password",
                method = "POST",
                body = JSONObject().put("email", id).put("password", password),
                bearerToken = null,
                apiKey = apiKey
            )
            if (code !in 200..299) throw IOException(friendlyError(code, obj))
            val jwt = obj.optString("access_token").trim()
            if (jwt.isEmpty()) throw IOException("Supabase returned no access token.")
            token = jwt

            val (pCode, pObj) = executeAbs(
                fullUrl = "$safeBase/api/launcher/login",
                method = "POST",
                body = JSONObject(),
                bearerToken = jwt,
                apiKey = apiKey
            )
            if (pCode == 404) {
                token = null
                throw IOException("Abyss profile not created yet. Switch to Create Account tab once.")
            }
            if (pCode !in 200..299) {
                token = null
                throw IOException(friendlyError(pCode, pObj))
            }
            val profile = pObj.optJSONObject("profile") ?: pObj.optJSONObject("user")
                ?: return bootstrap().user
            return parseUser(profile)
        }

        val res = call("/api/v1/auth/login", "POST", JSONObject().apply {
            put("username", id)
            put("password", password)
        }, auth = false)
        token = res.optString("token")
        return parseUser(res.getJSONObject("user"))
    }

    suspend fun register(username: String, password: String, email: String = ""): SocialUser {
        val safeBase = validateHttps(cleanUrl())
        val cleanUser = username.trim()
        if (!Regex("^[A-Za-z0-9_]{3,24}$").matches(cleanUser)) {
            throw IOException("Username must be 3–24 letters, numbers, or underscores.")
        }
        if (password.length < 6) {
            throw IOException("Password must be at least 6 characters.")
        }

        if (isSupabaseBackend(safeBase)) {
            val cleanEmail = email.trim()
            if (!cleanEmail.contains("@")) {
                throw IOException("Enter a valid email address to create your Abyss account.")
            }
            val apiKey = publishableKeyFor(safeBase)
            if (apiKey.isBlank()) {
                throw IOException("Custom Supabase URL requires the Token Login tab.")
            }
            val (code, obj) = executeAbs(
                fullUrl = "${supabaseOrigin(safeBase)}/auth/v1/signup",
                method = "POST",
                body = JSONObject().apply {
                    put("email", cleanEmail)
                    put("password", password)
                    put("data", JSONObject().apply {
                        put("username", cleanUser)
                        put("display_name", cleanUser)
                    })
                },
                bearerToken = null,
                apiKey = apiKey
            )
            if (code !in 200..299) throw IOException(friendlyError(code, obj))
            val jwt = obj.optString("access_token").trim()
            if (jwt.isEmpty()) {
                throw IOException("Account created! Verify your email inbox, then Sign In.")
            }
            token = jwt
            val (pCode, pObj) = executeAbs(
                fullUrl = "$safeBase/api/launcher/register",
                method = "POST",
                body = JSONObject().put("username", cleanUser),
                bearerToken = jwt,
                apiKey = apiKey
            )
            if (pCode !in 200..299) {
                token = null
                throw IOException(friendlyError(pCode, pObj))
            }
            val profile = pObj.optJSONObject("profile") ?: pObj.optJSONObject("user")
                ?: return bootstrap().user
            return parseUser(profile)
        }

        val res = call("/api/v1/auth/register", "POST", JSONObject().apply {
            put("username", cleanUser)
            put("password", password)
        }, auth = false)
        token = res.optString("token")
        return parseUser(res.getJSONObject("user"))
    }

    suspend fun loginWithToken(rawToken: String): SocialUser {
        val clean = rawToken.trim()
        if (clean.isEmpty() || clean.length > 8192) {
            throw IOException("Paste a valid session bearer token.")
        }
        val prev = token
        token = clean
        return try {
            me()
        } catch (ex: Exception) {
            token = prev
            throw ex
        }
    }

    suspend fun logout() {
        val safeBase = runCatching { validateHttps(cleanUrl()) }.getOrNull()
        if (safeBase != null && !token.isNullOrBlank()) {
            if (isSupabaseBackend(safeBase)) {
                runCatching { executeAbs("$safeBase/api/launcher/logout", "POST", JSONObject()) }
                val apiKey = publishableKeyFor(safeBase)
                if (apiKey.isNotBlank()) {
                    runCatching { executeAbs("${supabaseOrigin(safeBase)}/auth/v1/logout", "POST", JSONObject(), apiKey = apiKey) }
                }
            } else {
                runCatching { call("/api/v1/auth/logout", "POST") }
            }
        }
        disconnectWs()
        token = null
    }

    // ---- Profile, Bootstrap & Presence ----

    suspend fun bootstrap(): BootstrapData {
        return if (isSupabaseBackend()) {
            parseBootstrap(call("/api/launcher/bootstrap"))
        } else {
            val u = parseUser(call("/api/v1/me").getJSONObject("user"))
            val f = friends()
            val (inc, out) = requests()
            val n = notifications()
            BootstrapData(u, f, inc, out, n, n.count { !it.read })
        }
    }

    suspend fun me(): SocialUser = if (isSupabaseBackend()) bootstrap().user else parseUser(call("/api/v1/me").getJSONObject("user"))

    suspend fun catalog(): List<SocialCosmetic> {
        // Live Supabase abyss-api keeps all 72+ cosmetics free & bundled client-side.
        if (isSupabaseBackend()) return emptyList()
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

    suspend fun buy(cosmeticId: String) = if (isSupabaseBackend()) {
        JSONObject().put("ok", true).put("free", true)
    } else call("/api/v1/cosmetics/buy", "POST", JSONObject().put("cosmeticId", cosmeticId))

    suspend fun equip(slot: String, cosmeticId: String?) = if (isSupabaseBackend()) {
        JSONObject().put("ok", true).put("localOnly", true)
    } else call("/api/v1/cosmetics/equip", "POST", JSONObject().apply {
        put("slot", slot)
        put("cosmeticId", cosmeticId ?: JSONObject.NULL)
    })

    suspend fun toggleFavorite(cosmeticId: String) = if (isSupabaseBackend()) {
        JSONObject().put("ok", true).put("localOnly", true)
    } else call("/api/v1/cosmetics/favorite", "POST", JSONObject().put("cosmeticId", cosmeticId))

    suspend fun gift(recipientId: String, cosmeticId: String) = if (isSupabaseBackend()) {
        throw IOException("All cosmetics are already 100% FREE for every player!")
    } else call("/api/v1/cosmetics/gift", "POST", JSONObject().apply {
        put("recipientUserId", recipientId)
        put("cosmeticId", cosmeticId)
    })

    suspend fun updatePrivacy(showServer: Boolean, invisible: Boolean? = null): SocialPrivacy {
        if (isSupabaseBackend()) {
            val body = JSONObject().apply {
                put("status", if (invisible == true) "offline" else "online")
                put("source", "launcher")
                put("shareServer", showServer)
                if (invisible != null) put("invisible", invisible)
            }
            val p = call("/api/presence", "POST", body).optJSONObject("presence")
            return SocialPrivacy(
                showOnline = !(p?.optBoolean("invisible", false) ?: false),
                showServer = p?.optBoolean("shareServer", showServer) ?: showServer
            )
        }
        val p = call("/api/v1/me/privacy", "PUT", JSONObject().put("showServer", showServer)).optJSONObject("privacy")
        return SocialPrivacy(
            showOnline = p?.optBoolean("showOnline", true) ?: true,
            showServer = p?.optBoolean("showServer", true) ?: true
        )
    }

    // ---- Friends ----

    suspend fun friends(): List<SocialUser> {
        if (isSupabaseBackend()) return bootstrap().friends
        val arr = call("/api/v1/friends").optJSONArray("friends") ?: JSONArray()
        return List(arr.length()) { parseUser(arr.getJSONObject(it)) }
    }

    suspend fun requests(): Pair<List<SocialRequest>, List<SocialRequest>> {
        if (isSupabaseBackend()) {
            val b = bootstrap()
            return b.incoming to b.outgoing
        }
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
        val path = if (isSupabaseBackend()) "/api/friends/search?q=$enc" else "/api/v1/friends/search?q=$enc"
        val arr = call(path).optJSONArray("results") ?: JSONArray()
        return List(arr.length()) { parseUser(arr.getJSONObject(it)) }
    }

    suspend fun sendRequest(ref: String): JSONObject {
        val clean = ref.trim()
        val path = if (isSupabaseBackend()) "/api/friends/request" else "/api/v1/friends/request"
        return call(path, "POST", JSONObject().apply {
            put("ref", clean)
            put("username", clean)
            put("abyssId", clean)
        })
    }

    suspend fun acceptRequest(id: String): JSONObject = if (isSupabaseBackend()) {
        call("/api/friends/respond", "POST", JSONObject().put("requestId", id).put("action", "accept"))
    } else call("/api/v1/friends/accept", "POST", JSONObject().put("requestId", id))

    suspend fun rejectRequest(id: String): JSONObject = if (isSupabaseBackend()) {
        call("/api/friends/respond", "POST", JSONObject().put("requestId", id).put("action", "reject"))
    } else call("/api/v1/friends/reject", "POST", JSONObject().put("requestId", id))

    suspend fun removeFriend(uid: String): JSONObject = if (isSupabaseBackend()) {
        call("/api/friends/remove", "POST", JSONObject().put("friendUid", uid))
    } else call("/api/v1/friends/remove", "POST", JSONObject().put("userId", uid))

    suspend fun blockUser(uid: String): JSONObject = if (isSupabaseBackend()) {
        // Live abyss-api v0.4.x currently uses removeFriend for unfriending; reject cleanly if block route absent.
        call("/api/friends/remove", "POST", JSONObject().put("friendUid", uid))
    } else call("/api/v1/friends/block", "POST", JSONObject().put("userId", uid))

    // ---- Messages & Notifications ----

    suspend fun messages(peerId: String): List<SocialMessage> {
        val enc = URLEncoder.encode(peerId, "UTF-8")
        val path = if (isSupabaseBackend()) "/api/launcher/messages?peerUid=$enc" else "/api/v1/messages/$enc"
        val arr = call(path).optJSONArray("messages") ?: JSONArray()
        return List(arr.length()) { parseMessage(arr.getJSONObject(it)) }
    }

    suspend fun sendMessage(peerId: String, body: String): JSONObject = if (isSupabaseBackend()) {
        call("/api/messages/send", "POST", JSONObject().put("toUid", peerId).put("body", body))
    } else call("/api/v1/messages/${URLEncoder.encode(peerId, "UTF-8")}", "POST", JSONObject().put("body", body))

    suspend fun markRead(peerId: String): JSONObject = if (isSupabaseBackend()) {
        call("/api/messages/read", "POST", JSONObject().put("peerUid", peerId))
    } else call("/api/v1/messages/${URLEncoder.encode(peerId, "UTF-8")}/read", "POST")

    suspend fun notifications(): List<SocialNotification> {
        if (isSupabaseBackend()) return bootstrap().notifications
        val arr = call("/api/v1/notifications").optJSONArray("notifications") ?: JSONArray()
        return List(arr.length()) {
            val o = arr.getJSONObject(it)
            SocialNotification(o.optString("id"), o.optString("title"), o.optString("body"), o.optBoolean("read", false))
        }
    }

    suspend fun markNotificationsRead(): JSONObject = if (isSupabaseBackend()) {
        call("/api/notifications/read", "POST", JSONObject())
    } else JSONObject().put("ok", true)

    // ---- Realtime (Supabase Phoenix Channels OR legacy /ws) ----

    fun connectWs(onEvent: (String) -> Unit, onState: (Boolean) -> Unit) {
        disconnectWs()
        val tok = token ?: return
        val safeBase = runCatching { validateHttps(cleanUrl()) }.getOrNull() ?: return
        if (isSupabaseBackend(safeBase)) {
            val apiKey = publishableKeyFor(safeBase)
            if (apiKey.isBlank()) {
                onState(false)
                return
            }
            val wsUrl = supabaseOrigin(safeBase).replace(Regex("^http", RegexOption.IGNORE_CASE), "ws") +
                "/realtime/v1/websocket?apikey=${URLEncoder.encode(apiKey, "UTF-8")}&vsn=1.0.0"
            socket = http.newWebSocket(Request.Builder().url(wsUrl).build(), object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    onState(true)
                    val tables = listOf("friend_requests", "friendships", "messages", "notifications", "presence")
                    val pgChanges = JSONArray().apply {
                        tables.forEach { t ->
                            put(JSONObject().put("event", "*").put("schema", "public").put("table", t))
                        }
                    }
                    val join = JSONObject()
                        .put("topic", "realtime:public")
                        .put("event", "phx_join")
                        .put("payload", JSONObject()
                            .put("config", JSONObject().put("postgres_changes", pgChanges))
                            .put("access_token", tok))
                        .put("ref", "1")
                    webSocket.send(join.toString())
                }
                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = onState(false)
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = onState(false)
                override fun onMessage(webSocket: WebSocket, text: String) {
                    runCatching {
                        val msg = JSONObject(text)
                        if (msg.optString("event") == "postgres_changes") {
                            val table = msg.optJSONObject("payload")?.optJSONObject("data")?.optString("table").orEmpty()
                            onEvent(if (table == "messages") "message:new" else "social:$table")
                        }
                    }
                }
            })
            return
        }
        val wsUrl = safeBase.replace(Regex("^http", RegexOption.IGNORE_CASE), "ws") +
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
