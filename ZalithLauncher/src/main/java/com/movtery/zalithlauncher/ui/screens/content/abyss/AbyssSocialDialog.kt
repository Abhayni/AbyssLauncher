/*
 * Abyss Launcher — Built-In 72 FREE 3D Cosmetics, Essentials Guide, Friends & Real-Time Chat (Jetpack Compose)
 * Directly integrated inside Abyss Home Header — works offline for Cosmetics & syncs with AbyssLauncher-PC & AbyssWardrobeMod v1.7.0!
 * Created by Abhay (@Abhayni) — License: GPL-3.0
 */

package com.movtery.zalithlauncher.ui.screens.content.abyss

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.movtery.zalithlauncher.game.abyss.AbyssLocalCosmeticsStore
import com.movtery.zalithlauncher.game.abyss.AbyssSocialClient
import com.movtery.zalithlauncher.game.abyss.AbyssWardrobeSync
import com.movtery.zalithlauncher.game.abyss.SocialCosmetic
import com.movtery.zalithlauncher.game.abyss.SocialMessage
import com.movtery.zalithlauncher.game.abyss.SocialNotification
import com.movtery.zalithlauncher.game.abyss.SocialRequest
import com.movtery.zalithlauncher.game.abyss.SocialUser
import kotlinx.coroutines.launch

private val BgDark = Color(0xFF0A0608)
private val SurfaceGlass = Color(0xE8170F12)
private val MagmaOrange = Color(0xFFFF6B2B)
private val ElectricCyan = Color(0xFF00E5FF)
private val AbyssPurple = Color(0xFFA855F7)
private val CoinGold = Color(0xFFFBBF24)
private val EmeraldOk = Color(0xFF34D399)
private val Muted = Color(0xFFA8A29E)

private val QUICK_EMOJIS = listOf("🔥", "💜", "⚡", "👑", "🐉", "GG", "✨")

private fun parseHexColor(hex: String, fallback: Color = MagmaOrange): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(fallback)

private fun rarityColor(rarity: String): Color = when (rarity.lowercase()) {
    "mythic" -> MagmaOrange
    "legendary" -> CoinGold
    "epic" -> AbyssPurple
    "rare" -> Color(0xFF38BDF8)
    else -> Color(0xFF94A3B8)
}

@Composable
fun AbyssSocialDialog(
    initialTab: String = "cosmetics",
    client: AbyssSocialClient = remember { AbyssSocialClient() },
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf(initialTab) }
    var user by remember { mutableStateOf<SocialUser?>(null) }
    var wsLive by remember { mutableStateOf(false) }
    var backendUrl by remember { mutableStateOf(AbyssLocalCosmeticsStore.getPortalUrl(context)) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isRegister by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    // Always populated with 72 FREE cosmetics — merged with remote catalog when online!
    var remoteCatalog by remember { mutableStateOf<List<SocialCosmetic>>(emptyList()) }
    var localEquipped by remember { mutableStateOf(AbyssLocalCosmeticsStore.loadEquipped(context)) }
    var localFavorites by remember { mutableStateOf(AbyssLocalCosmeticsStore.loadFavorites(context)) }
    var catFilter by remember { mutableStateOf("all") }
    var cosSearch by remember { mutableStateOf("") }

    var friends by remember { mutableStateOf<List<SocialUser>>(emptyList()) }
    var incoming by remember { mutableStateOf<List<SocialRequest>>(emptyList()) }
    var searchQ by remember { mutableStateOf("") }
    var searchHits by remember { mutableStateOf<List<SocialUser>>(emptyList()) }
    var activePeer by remember { mutableStateOf<SocialUser?>(null) }
    var messages by remember { mutableStateOf<List<SocialMessage>>(emptyList()) }
    var chatText by remember { mutableStateOf("") }
    var notifs by remember { mutableStateOf<List<SocialNotification>>(emptyList()) }

    val mergedCatalog = remember(remoteCatalog) {
        if (remoteCatalog.isEmpty()) AbyssLocalCosmeticsStore.CATALOG
        else {
            val map = LinkedHashMap<String, SocialCosmetic>()
            remoteCatalog.forEach { map[it.id] = it }
            AbyssLocalCosmeticsStore.CATALOG.forEach { loc -> if (!map.containsKey(loc.id)) map[loc.id] = loc }
            map.values.toList()
        }
    }

    val filteredCatalog = remember(mergedCatalog, catFilter, cosSearch, localFavorites) {
        val q = cosSearch.trim().lowercase()
        mergedCatalog.filter { item ->
            val catOk = when (catFilter) {
                "all" -> true
                "fav" -> localFavorites.contains(item.id)
                "head" -> item.slot == "head" || item.slot == "face"
                "pet" -> item.slot == "shoulder_pet" || item.slot == "floating_pet"
                "fx" -> item.slot in setOf("aura", "trail", "particles", "name_tag")
                else -> item.slot == catFilter
            }
            val qOk = q.isEmpty() || "${item.name} ${item.category} ${item.slot} ${item.rarity} ${item.description}".lowercase().contains(q)
            catOk && qOk
        }
    }

    suspend fun refresh() {
        client.baseUrl = backendUrl.trim().ifEmpty { AbyssLocalCosmeticsStore.DEFAULT_PORTAL_URL }
        runCatching { remoteCatalog = client.catalog() }
        if (client.token == null) return
        runCatching {
            user = client.me()
            friends = client.friends()
            incoming = client.requests().first
            notifs = client.notifications()
        }
    }

    fun attachWs() {
        client.connectWs(
            onState = { wsLive = it },
            onEvent = { ev ->
                scope.launch {
                    refresh()
                    if (ev == "message:new" || ev == "message:read") {
                        activePeer?.let { peer ->
                            runCatching {
                                messages = client.messages(peer.id)
                                if (ev == "message:new") client.markRead(peer.id)
                            }
                        }
                    }
                }
            }
        )
    }

    LaunchedEffect(Unit) { refresh() }
    DisposableEffect(Unit) { onDispose { client.disconnectWs() } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .clip(RoundedCornerShape(20.dp))
                .background(BgDark)
                .border(1.dp, MagmaOrange.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF160B0E))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("ABYSS ESSENTIALS • ${mergedCatalog.size} FREE", color = MagmaOrange, fontWeight = FontWeight.Black, fontSize = 14.sp)
                    Text(
                        user?.let { "${it.abyssId} • ${if (wsLive) "● Live Sync" else "○ Offline"}" }
                            ?: "Mod v${AbyssWardrobeSync.MOD_VERSION} • Equipped items auto-sync on Launch",
                        color = Muted,
                        fontSize = 10.sp
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    user?.let { Text("✦ ${it.coins}", color = CoinGold, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                    TextButton(onClick = onDismiss) { Text("Close", color = Color.White) }
                }
            }

            // Always-accessible Top Navigation Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF12080B))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "cosmetics" to "Cosmetics (${mergedCatalog.size})",
                    "essentials" to "Essentials v1.7",
                    "friends" to "Friends${if (incoming.isNotEmpty()) " (${incoming.size})" else ""}",
                    "chat" to "Chat${friends.sumOf { it.unreadCount }.let { if (it > 0) " ($it)" else "" }}",
                    "account" to if (user != null) "Account" else "Sign In"
                ).forEach { (id, label) ->
                    val active = tab == id
                    Text(
                        label,
                        color = if (active) BgDark else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) MagmaOrange else Color(0x1CFFFFFF))
                            .clickable { tab = id }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    )
                }
            }

            status?.let {
                Text(
                    it,
                    color = ElectricCyan,
                    fontSize = 11.sp,
                    modifier = Modifier.fillMaxWidth().background(Color(0x2200E5FF)).padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(12.dp)) {
                when (tab) {
                    // ---------- 1. COSMETICS (WORKS OFFLINE — 72 FREE!) ----------
                    "cosmetics" -> {
                        val me = user
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Search + Clear Equipped
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = cosSearch,
                                    onValueChange = { cosSearch = it },
                                    label = { Text("Search wings, capes, scythe, pets...", fontSize = 11.sp) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                if (localEquipped.isNotEmpty()) {
                                    OutlinedButton(onClick = {
                                        AbyssLocalCosmeticsStore.clearAllEquipped(context)
                                        localEquipped = emptyMap()
                                        status = "Cleared equipped cosmetics."
                                    }) { Text("Clear (${localEquipped.size})", color = MagmaOrange, fontSize = 10.sp) }
                                }
                            }

                            // Category filter chips
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "all" to "All",
                                    "wings" to "Wings (17)",
                                    "cape" to "Capes (12)",
                                    "head" to "Head & Face",
                                    "back" to "Back",
                                    "pet" to "Pets (10)",
                                    "fx" to "Auras & Trails",
                                    "emote" to "Emotes",
                                    "fav" to "★ Favs (${localFavorites.size})"
                                ).forEach { (cid, label) ->
                                    val sel = catFilter == cid
                                    Text(
                                        label,
                                        color = if (sel) BgDark else Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (sel) ElectricCyan else SurfaceGlass)
                                            .clickable { catFilter = cid }
                                            .padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            // Active loadout strip
                            if (localEquipped.isNotEmpty()) {
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0x33FF6B2B)).padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("ACTIVE:", color = CoinGold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    Text(
                                        localEquipped.keys.joinToString(" • ") { it.replace("_", " ").uppercase() },
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        maxLines = 1
                                    )
                                }
                            }

                            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(filteredCatalog, key = { it.id }) { item ->
                                    val rc = rarityColor(item.rarity)
                                    val equipped = localEquipped[item.slot] == item.id || me?.equipped?.get(item.slot) == item.id
                                    val fav = localFavorites.contains(item.id)
                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(SurfaceGlass)
                                            .border(1.dp, if (equipped) ElectricCyan else rc.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                // Color swatch trio
                                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    item.colors.take(3).forEach { hex ->
                                                        Box(
                                                            Modifier.size(10.dp).clip(CircleShape).background(parseHexColor(hex))
                                                        )
                                                    }
                                                }
                                                Text(
                                                    "${item.rarity.uppercase()} • ${item.slot.replace("_", " ").uppercase()}",
                                                    color = rc,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text("FREE", color = EmeraldOk, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                                if (item.inGameSupported) {
                                                    Text("IN-GAME 3D", color = ElectricCyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                                }
                                                Text(
                                                    if (fav) "★" else "☆",
                                                    color = if (fav) CoinGold else Muted,
                                                    fontSize = 14.sp,
                                                    modifier = Modifier.clickable {
                                                        localFavorites = AbyssLocalCosmeticsStore.toggleFavorite(context, item.id)
                                                        if (me != null) scope.launch { runCatching { client.toggleFavorite(item.id) } }
                                                    }
                                                )
                                            }
                                        }
                                        Text(item.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text(item.description, color = Muted, fontSize = 10.sp)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    localEquipped = AbyssLocalCosmeticsStore.toggleEquip(context, item.slot, item.id)
                                                    val nowEq = localEquipped[item.slot] == item.id
                                                    status = if (nowEq) "Equipped ${item.name} — auto-syncs into Minecraft on Launch!" else "Unequipped ${item.name}."
                                                    if (me != null) {
                                                        scope.launch {
                                                            runCatching { client.equip(item.slot, if (nowEq) item.id else null) }
                                                            refresh()
                                                        }
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (equipped) Color(0xFF2B1C20) else MagmaOrange,
                                                    contentColor = if (equipped) ElectricCyan else Color.White
                                                )
                                            ) { Text(if (equipped) "✓ Equipped" else "Equip 3D", fontSize = 11.sp, fontWeight = FontWeight.Bold) }

                                            if (me != null && friends.isNotEmpty() && !me.ownedCosmetics.contains(item.id) && item.priceCoins > 0) {
                                                val f = friends.first()
                                                OutlinedButton(onClick = {
                                                    scope.launch {
                                                        runCatching { client.gift(f.id, item.id) }
                                                            .onSuccess { status = "Gifted to ${f.username}!"; refresh() }
                                                            .onFailure { status = it.message }
                                                    }
                                                }) { Text("Gift ${f.username}", fontSize = 10.sp) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ---------- 2. ESSENTIALS v1.7 IN-GAME SUITE GUIDE ----------
                    "essentials" -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                Column(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0x33FF6B2B))
                                        .border(1.dp, MagmaOrange.copy(alpha = 0.6f), RoundedCornerShape(14.dp)).padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("Abyss Wardrobe & Essentials v1.7.0 (100% FREE)", color = CoinGold, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                    Text("Bundled offline for MC 1.21.11, 1.21.4 & 1.21.1 • Auto-downloads for all 14 Fabric versions (1.20.4–1.21.11) from Mods → Abyss Core.", color = Color.White, fontSize = 11.sp)
                                }
                            }
                            items(
                                listOf(
                                    "[K]" to "Abyss Wardrobe 3D — Paginated 12 Capes, Skins, 3D toggles (Wings, Halo, Horns, Hats, Masks, Pets, Scythe, Jetpack, Particles)",
                                    "[P]" to "Abyss Party — Create/Leave, Privacy cycle, Copy Invite, Members & Party Chat (local cache)",
                                    "[N]" to "Abyss Notifications — Unified Alert Center, Mute & Clear All (local cache)",
                                    "[I]" to "Abyss Screenshots — In-game Gallery, Open, Delete & Open Folder",
                                    "[H]" to "Abyss Friends & Chat — Online/Offline count, Chat tab, Copy Invite & Copy ID (local cache)",
                                    "[B]" to "Radial Emote Wheel — 8 animated emotes with particle bursts",
                                    "[C]" to "Smooth Zoom (Hold) — Exact FOV restore when released"
                                )
                            ) { (key, desc) ->
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(SurfaceGlass).padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier.clip(RoundedCornerShape(8.dp)).background(MagmaOrange).padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) { Text(key, color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp) }
                                    Text(desc, color = Color.White, fontSize = 11.sp)
                                }
                            }
                            item {
                                Text(
                                    "Note: Equipped phone cosmetics are written to <gameDir>/abyss_cosmetics/cosmetics.json and abyss_wardrobe/config.json every time you launch Minecraft. Social screens [P]/[H]/[N] use local cache until live Supabase cloud sync is connected.",
                                    color = Muted,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }

                    // ---------- 3. FRIENDS / CHAT / ACCOUNT ----------
                    else -> {
                        val me = user
                        if (me == null) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
                            ) {
                                Text(if (isRegister) "Create Abyss Account" else "Sign In for Online Friends & Chat", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("Cosmetics already work 100% offline above! Sign in to sync Friends, Chat & Cross-Device Profile with PC.", color = Muted, fontSize = 11.sp)
                                OutlinedTextField(value = backendUrl, onValueChange = { backendUrl = it }, label = { Text("Abyss Portal / Backend URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username or ABY-XXXX-XXXX") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true)
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val clean = backendUrl.trim().ifEmpty { AbyssLocalCosmeticsStore.DEFAULT_PORTAL_URL }
                                            AbyssLocalCosmeticsStore.setPortalUrl(context, clean)
                                            client.baseUrl = clean
                                            runCatching { if (isRegister) client.register(username, password) else client.login(username, password) }
                                                .onSuccess { u ->
                                                    user = u
                                                    status = "Synced as ${u.username} (${u.abyssId})"
                                                    attachWs()
                                                    refresh()
                                                }
                                                .onFailure { status = "Error: ${it.message}" }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MagmaOrange, contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text(if (isRegister) "Register (+1000 Coins)" else "Sign In", fontWeight = FontWeight.Bold) }
                                TextButton(onClick = { isRegister = !isRegister }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                    Text(if (isRegister) "Have an account? Sign In" else "New? Create Account", color = ElectricCyan)
                                }
                            }
                        } else if (tab == "friends") {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedTextField(value = searchQ, onValueChange = { searchQ = it }, label = { Text("Username / ABY-...") }, modifier = Modifier.weight(1f), singleLine = true)
                                        Button(onClick = { scope.launch { runCatching { searchHits = client.search(searchQ) }.onFailure { status = it.message } } }) { Text("Find") }
                                    }
                                }
                                items(searchHits, key = { "s_${it.id}" }) { u ->
                                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(SurfaceGlass).padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column { Text(u.username, color = Color.White, fontWeight = FontWeight.Bold); Text(u.abyssId, color = ElectricCyan, fontSize = 10.sp) }
                                        if (!u.isFriend && !u.pendingOut) {
                                            Button(onClick = { scope.launch { runCatching { client.sendRequest(u.abyssId) }.onSuccess { status = "Request sent!"; refresh() }.onFailure { status = it.message } } }) { Text("Add") }
                                        } else {
                                            Text(if (u.isFriend) "Friends" else "Pending", color = EmeraldOk, fontSize = 11.sp)
                                        }
                                    }
                                }
                                if (incoming.isNotEmpty()) {
                                    item { Text("Incoming Requests", color = AbyssPurple, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                                    items(incoming, key = { it.id }) { r ->
                                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(SurfaceGlass).padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("${r.from?.username} (${r.from?.abyssId})", color = Color.White, fontSize = 12.sp)
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Button(onClick = { scope.launch { client.acceptRequest(r.id); refresh() } }) { Text("Accept", fontSize = 10.sp) }
                                                OutlinedButton(onClick = { scope.launch { client.rejectRequest(r.id); refresh() } }) { Text("Reject", fontSize = 10.sp) }
                                            }
                                        }
                                    }
                                }
                                item { Text("Friends (${friends.size})", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                                items(friends, key = { it.id }) { f ->
                                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(SurfaceGlass).padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("${if (f.inGame) "🎮" else if (f.online) "🟢" else "⚫"} ${f.username}${if (f.unreadCount > 0) " (${f.unreadCount})" else ""}", color = Color.White, fontWeight = FontWeight.Bold)
                                        Text((if (f.inGame) "In Game${f.serverIp?.let { " • $it" } ?: ""}" else if (f.online) "Online" else "Offline") + " • ${f.equipped.keys.joinToString().ifEmpty { "Default" }}", color = Muted, fontSize = 10.sp)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = {
                                                activePeer = f
                                                tab = "chat"
                                                scope.launch { messages = client.messages(f.id); client.markRead(f.id); refresh() }
                                            }) { Text("Chat", fontSize = 10.sp) }
                                            OutlinedButton(onClick = { scope.launch { client.removeFriend(f.id); refresh() } }) { Text("Remove", fontSize = 10.sp) }
                                            OutlinedButton(onClick = { scope.launch { client.blockUser(f.id); refresh() } }) { Text("Block", fontSize = 10.sp) }
                                        }
                                    }
                                }
                            }
                        } else if (tab == "chat") {
                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    friends.forEach { f ->
                                        val sel = activePeer?.id == f.id
                                        Text(
                                            "${f.username}${if (f.unreadCount > 0) " (${f.unreadCount})" else ""}",
                                            color = if (sel) BgDark else Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (sel) ElectricCyan else SurfaceGlass).clickable {
                                                activePeer = f
                                                scope.launch { messages = client.messages(f.id); client.markRead(f.id); refresh() }
                                            }.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    items(messages, key = { it.id }) { m ->
                                        val mine = m.fromId == me.id
                                        Column(Modifier.fillMaxWidth().padding(start = if (mine) 40.dp else 0.dp, end = if (mine) 0.dp else 40.dp).clip(RoundedCornerShape(10.dp)).background(if (mine) Color(0x55FF6B2B) else SurfaceGlass).padding(8.dp)) {
                                            Text(m.body, color = Color.White, fontSize = 12.sp)
                                            if (mine) Text(if (m.readAt != null) "✓✓" else "✓", color = ElectricCyan, fontSize = 9.sp)
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    QUICK_EMOJIS.forEach { em ->
                                        Text(em, color = Color.White, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(SurfaceGlass).clickable { chatText += em }.padding(horizontal = 7.dp, vertical = 4.dp))
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(value = chatText, onValueChange = { chatText = it }, label = { Text("Message...") }, modifier = Modifier.weight(1f), singleLine = true)
                                    Button(onClick = {
                                        val peer = activePeer ?: return@Button
                                        val t = chatText.trim()
                                        if (t.isNotEmpty()) scope.launch {
                                            runCatching { client.sendMessage(peer.id, t) }.onSuccess {
                                                chatText = ""
                                                messages = client.messages(peer.id)
                                            }
                                        }
                                    }) { Text("Send") }
                                }
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    Text("Account: ${me.username} (${me.abyssId})", color = Color.White, fontWeight = FontWeight.Bold)
                                    Text("Balance: ✦ ${me.coins} ABYSS COINS", color = CoinGold, fontSize = 13.sp)
                                }
                                item {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Show Server IP When In-Game", color = Color.White, fontSize = 12.sp)
                                        Switch(checked = me.privacy.showServer, onCheckedChange = { v -> scope.launch { client.updatePrivacy(v); refresh() } })
                                    }
                                }
                                item { Text("Notifications (${notifs.size})", color = AbyssPurple, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                                items(notifs.take(8), key = { it.id }) { n ->
                                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(SurfaceGlass).padding(8.dp)) {
                                        Text(n.title, color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        Text(n.body, color = Muted, fontSize = 10.sp)
                                    }
                                }
                                item { Spacer(Modifier.height(4.dp)) }
                                item {
                                    OutlinedButton(
                                        onClick = { scope.launch { client.logout(); user = null; friends = emptyList(); messages = emptyList(); status = "Signed out (local cosmetics preserved)." } },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("Sign Out", color = Color(0xFFFB7185)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
