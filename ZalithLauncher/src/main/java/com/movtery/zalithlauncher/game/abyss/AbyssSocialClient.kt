/*
 * Abyss Launcher — Live Abyss Portal (https://abyss-launcher.cloud.run v0.4.1) Social & Party Client (OkHttp)
 * Shares exact /api/* contracts with AbyssEssentials MC 1.21.4 mod (Login, Friends, Chat, Party & World Share).
 * Optionally supports custom *.supabase.co/functions/v1/* URLs if configured manually in Advanced Server URL.
 *
 * SECURITY: Never embed service_role / secret keys or store user passwords.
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

data class PartyMember(
    val uid: String,
    val username: String,
    val abyssId: String = "",
    val online: Boolean = false,
    val inGame: Boolean = false
)

data class PartyInvite(
    val id: String,
    val partyId: String = "",
    val fromUid: String = "",
    val fromUsername: String = "Player",
    val fromAbyssId: String = ""
)

data class SocialParty(
    val id: String,
    val leaderUid: String,
    val serverIp: String = "",
    val members: List<PartyMember> = emptyList()
)

data class PartySnapshot(
    val party: SocialParty? = null,
    val invites: List<PartyInvite> = emptyList()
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
        val isSupa = isSupabaseBackend(safeBase)
        val (code, obj) = executeAbs("$safeBase/api/world-share/health", "GET", bearerToken = null)
        if (code in 200..299 && obj.optBoolean("ok", true)) {
            BackendHealth(
                ok = true,
                version = obj.optString("version", ""),
                mode = obj.optString("mode", if (isSupa) "supabase" else "portal"),
                p2pEnabled = obj.optBoolean("p2pEnabled", false),
                message = "Online"
            )
        } else {
            val (hCode, hObj) = executeAbs("$safeBase/api/health", "GET", bearerToken = null)
            if (hCode in 200..299 && hObj.optBoolean("ok", true)) {
                BackendHealth(
                    ok = true,
                    version = hObj.optString("version", ""),
                    mode = if (isSupa) "supabase" else "portal",
                    p2pEnabled = false,
                    message = "Online"
                )
            } else {
                BackendHealth(ok = false, message = "Offline (HTTP $code)")
            }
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

    // ---- Authentication (Live Abyss Portal https://abyss-launcher.cloud.run OR optional custom Supabase) ----

    private fun extractToken(obj: JSONObject): String {
        val direct = obj.optString("token").ifBlank { obj.optString("access_token") }.trim()
        if (direct.isNotEmpty()) return direct
        return obj.optJSONObject("session")?.optString("access_token")?.trim().orEmpty()
    }

    suspend fun login(identifierOrEmail: String, password: String): SocialUser {
        val safeBase = validateHttps(cleanUrl())
        val id = identifierOrEmail.trim()
        if (id.isEmpty()) throw IOException(if (isSupabaseBackend(safeBase)) "Enter your email address." else "Enter your Abyss ID, username, or email.")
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

        // Primary live Abyss Portal: POST https://abyss-launcher.cloud.run/api/launcher/login
        val res = call("/api/launcher/login", "POST", JSONObject().apply {
            put("identifier", id)
            put("password", password)
            put("client", "Abyss Launcher Android")
        }, auth = false)
        val issued = extractToken(res)
        if (issued.isEmpty()) {
            throw IOException("Portal responded without a session token. Try the Token tab.")
        }
        token = issued
        val profile = res.optJSONObject("profile") ?: res.optJSONObject("user")
            ?: return bootstrap().user
        return parseUser(profile)
    }

    suspend fun register(username: String, password: String, email: String = ""): SocialUser {
        val safeBase = validateHttps(cleanUrl())
        if (!isSupabaseBackend(safeBase)) {
            throw IOException("Create your free Abyss account at $safeBase in your browser, then Sign In here with your Abyss ID / Username & Password.")
        }
        val cleanUser = username.trim()
        if (!Regex("^[A-Za-z0-9_]{3,24}$").matches(cleanUser)) {
            throw IOException("Username must be 3–24 letters, numbers, or underscores.")
        }
        if (password.length < 6) {
            throw IOException("Password must be at least 6 characters.")
        }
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
            }
        }
        disconnectWs()
        token = null
    }

    // ---- Profile, Bootstrap & Presence ----

    suspend fun bootstrap(): BootstrapData = parseBootstrap(call("/api/launcher/bootstrap"))

    suspend fun me(): SocialUser = bootstrap().user

    suspend fun catalog(): List<SocialCosmetic> = emptyList() // All 227 cosmetics are free & bundled locally!

    suspend fun buy(cosmeticId: String): JSONObject = JSONObject().put("ok", true).put("free", true)

    suspend fun equip(slot: String, cosmeticId: String?): JSONObject =
        runCatching {
            call("/api/cosmetics/equip", "POST", JSONObject().apply {
                put("slot", slot)
                put("cosmeticId", cosmeticId ?: JSONObject.NULL)
            })
        }.getOrElse { JSONObject().put("ok", true).put("localOnly", true) }

    suspend fun toggleFavorite(cosmeticId: String): JSONObject =
        runCatching {
            call("/api/cosmetics/favorite", "POST", JSONObject().put("cosmeticId", cosmeticId))
        }.getOrElse { JSONObject().put("ok", true).put("localOnly", true) }

    suspend fun gift(recipientId: String, cosmeticId: String): JSONObject {
        throw IOException("All cosmetics are already 100% FREE for every player!")
    }

    suspend fun updatePrivacy(showServer: Boolean, invisible: Boolean? = null): SocialPrivacy {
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

    // ---- Friends ----

    suspend fun friends(): List<SocialUser> = bootstrap().friends

    suspend fun requests(): Pair<List<SocialRequest>, List<SocialRequest>> {
        val b = bootstrap()
        return b.incoming to b.outgoing
    }

    suspend fun search(q: String): List<SocialUser> {
        val enc = URLEncoder.encode(q.trim(), "UTF-8")
        val arr = call("/api/friends/search?q=$enc").optJSONArray("results") ?: JSONArray()
        return List(arr.length()) { parseUser(arr.getJSONObject(it)) }
    }

    suspend fun sendRequest(ref: String): JSONObject {
        val clean = ref.trim()
        return call("/api/friends/request", "POST", JSONObject().apply {
            put("ref", clean)
            put("username", clean)
            put("abyssId", clean)
        })
    }

    suspend fun acceptRequest(id: String): JSONObject =
        call("/api/friends/respond", "POST", JSONObject().put("requestId", id).put("action", "accept"))

    suspend fun rejectRequest(id: String): JSONObject =
        call("/api/friends/respond", "POST", JSONObject().put("requestId", id).put("action", "reject"))

    suspend fun removeFriend(uid: String): JSONObject =
        call("/api/friends/remove", "POST", JSONObject().put("friendUid", uid))

    suspend fun blockUser(uid: String): JSONObject =
        call("/api/friends/remove", "POST", JSONObject().put("friendUid", uid))

    // ---- Parties (Live on https://abyss-launcher.cloud.run/api/party*) ----

    private fun parsePartySnapshot(obj: JSONObject): PartySnapshot {
        val pObj = obj.optJSONObject("party")
        val party = if (pObj != null) {
            val pid = pObj.optString("id").ifBlank { pObj.optString("partyId") }
            if (pid.isNotBlank()) {
                val mArr = pObj.optJSONArray("members") ?: JSONArray()
                val members = List(mArr.length()) { i ->
                    val m = mArr.getJSONObject(i)
                    PartyMember(
                        uid = m.optString("uid").ifBlank { m.optString("id") },
                        username = m.optString("username", "Player"),
                        abyssId = m.optString("abyssId", ""),
                        online = m.optBoolean("online", false),
                        inGame = m.optBoolean("inGame", false)
                    )
                }
                SocialParty(
                    id = pid,
                    leaderUid = pObj.optString("leaderUid").ifBlank { pObj.optString("leaderId") },
                    serverIp = pObj.optString("serverIp").ifBlank { pObj.optString("serverAddress") },
                    members = members
                )
            } else null
        } else null

        val invArr = obj.optJSONArray("invites") ?: obj.optJSONArray("partyInvites") ?: JSONArray()
        val invites = List(invArr.length()) { i ->
            val inv = invArr.getJSONObject(i)
            PartyInvite(
                id = inv.optString("id").ifBlank { inv.optString("inviteId") },
                partyId = inv.optString("partyId"),
                fromUid = inv.optString("fromUid"),
                fromUsername = inv.optString("fromUsername").ifBlank {
                    inv.optJSONObject("from")?.optString("username").orEmpty().ifBlank { "Player" }
                },
                fromAbyssId = inv.optString("fromAbyssId").ifBlank {
                    inv.optJSONObject("from")?.optString("abyssId").orEmpty()
                }
            )
        }
        return PartySnapshot(party = party, invites = invites)
    }

    suspend fun getParty(): PartySnapshot = parsePartySnapshot(call("/api/party"))

    suspend fun createParty(): PartySnapshot = parsePartySnapshot(call("/api/party/create", "POST", JSONObject()))

    suspend fun inviteToParty(friendUid: String): JSONObject =
        call("/api/party/invite", "POST", JSONObject().put("friendUid", friendUid))

    suspend fun respondPartyInvite(inviteId: String, action: String): PartySnapshot =
        parsePartySnapshot(call("/api/party/respond", "POST", JSONObject().put("inviteId", inviteId).put("action", action)))

    suspend fun leaveParty(): PartySnapshot =
        parsePartySnapshot(call("/api/party/leave", "POST", JSONObject()))

    suspend fun disbandParty(): PartySnapshot =
        parsePartySnapshot(call("/api/party/disband", "POST", JSONObject()))

    suspend fun kickPartyMember(memberUid: String): PartySnapshot =
        parsePartySnapshot(call("/api/party/kick", "POST", JSONObject().put("memberUid", memberUid)))

    suspend fun promotePartyMember(memberUid: String): PartySnapshot =
        parsePartySnapshot(call("/api/party/promote", "POST", JSONObject().put("memberUid", memberUid)))

    // ---- World Share (Live on https://abyss-launcher.cloud.run/api/world-share*) ----

    suspend fun worldShareStatus(): JSONObject = call("/api/world-share")

    // ---- Messages & Notifications ----

    suspend fun messages(peerId: String): List<SocialMessage> {
        val enc = URLEncoder.encode(peerId, "UTF-8")
        val arr = call("/api/launcher/messages?peerUid=$enc").optJSONArray("messages") ?: JSONArray()
        return List(arr.length()) { parseMessage(arr.getJSONObject(it)) }
    }

    suspend fun sendMessage(peerId: String, body: String): JSONObject =
        call("/api/messages/send", "POST", JSONObject().put("toUid", peerId).put("body", body))

    suspend fun markRead(peerId: String): JSONObject =
        call("/api/messages/read", "POST", JSONObject().put("peerUid", peerId))

    suspend fun notifications(): List<SocialNotification> = bootstrap().notifications

    suspend fun markNotificationsRead(): JSONObject =
        call("/api/notifications/read", "POST", JSONObject())

    // ---- Realtime (Optional Supabase Phoenix Channels when configured; REST polling on cloud.run) ----

    fun connectWs(onEvent: (String) -> Unit, onState: (Boolean) -> Unit) {
        disconnectWs()
        val tok = token ?: return
        val safeBase = runCatching { validateHttps(cleanUrl()) }.getOrNull() ?: return
        if (!isSupabaseBackend(safeBase)) {
            onState(false)
            return
        }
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
    }

    fun disconnectWs() {
        runCatching { socket?.close(1000, "close") }
        socket = null
    }
}
