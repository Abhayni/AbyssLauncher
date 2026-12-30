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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.content.Intent
import android.net.Uri
import com.movtery.zalithlauncher.game.abyss.AbyssEssentialsModInstaller
import com.movtery.zalithlauncher.game.abyss.AbyssLocalCosmeticsStore
import com.movtery.zalithlauncher.game.abyss.AbyssSocialClient
import com.movtery.zalithlauncher.game.abyss.AbyssWardrobeSync
import com.movtery.zalithlauncher.game.abyss.BackendHealth
import com.movtery.zalithlauncher.game.abyss.PartySnapshot
import com.movtery.zalithlauncher.game.abyss.SocialCosmetic
import com.movtery.zalithlauncher.game.abyss.SocialMessage
import com.movtery.zalithlauncher.game.abyss.SocialNotification
import com.movtery.zalithlauncher.game.abyss.SocialRequest
import com.movtery.zalithlauncher.game.abyss.SocialUser
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import java.io.File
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
    var authMode by remember { mutableStateOf("signin") } // signin | register | token
    var email by remember { mutableStateOf(AbyssLocalCosmeticsStore.loadSession(context)?.email.orEmpty()) }
    var username by remember { mutableStateOf(AbyssLocalCosmeticsStore.loadSession(context)?.username.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var bearerTokenInput by remember { mutableStateOf("") }
    var showServerField by remember { mutableStateOf(false) }
    var authBusy by remember { mutableStateOf(false) }
    var backendHealth by remember { mutableStateOf<BackendHealth?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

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
    var partySnapshot by remember { mutableStateOf(PartySnapshot()) }
    var partyBusy by remember { mutableStateOf(false) }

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

    suspend fun refreshHealth() {
        client.baseUrl = backendUrl.trim().ifEmpty { AbyssLocalCosmeticsStore.DEFAULT_PORTAL_URL }
        backendHealth = client.checkHealth()
    }

    suspend fun refreshParty() {
        if (client.token.isNullOrBlank()) return
        runCatching { client.getParty() }.onSuccess { partySnapshot = it }
    }

    suspend fun refresh() {
        client.baseUrl = backendUrl.trim().ifEmpty { AbyssLocalCosmeticsStore.DEFAULT_PORTAL_URL }
        runCatching { remoteCatalog = client.catalog() }
        if (client.token.isNullOrBlank()) return
        runCatching { client.bootstrap() }
            .onSuccess { b ->
                user = b.user
                friends = b.friends
                incoming = b.incoming
                notifs = b.notifications
                client.token?.let { tok ->
                    AbyssLocalCosmeticsStore.saveSession(
                        context = context,
                        token = tok,
                        userId = b.user.id,
                        username = b.user.username,
                        abyssId = b.user.abyssId,
                        email = email
                    )
                }
                refreshParty()
            }
            .onFailure { ex ->
                if (ex.message?.contains("expired", ignoreCase = true) == true || ex.message?.contains("401") == true) {
                    client.token = null
                    user = null
                    partySnapshot = PartySnapshot()
                    AbyssLocalCosmeticsStore.clearSession(context)
                    status = "Session expired — please sign in again."
                    statusIsError = true
                }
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

    LaunchedEffect(Unit) {
        if (client.token.isNullOrBlank()) {
            AbyssLocalCosmeticsStore.loadSessionToken(context)?.let { savedTok ->
                client.token = savedTok
            }
        }
        refreshHealth()
        refresh()
        if (user != null) attachWs()
    }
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
                    "essentials" to "Essentials 1.21.4",
                    "friends" to "Friends${if (incoming.isNotEmpty()) " (${incoming.size})" else ""}",
                    "party" to "Party${if (partySnapshot.invites.isNotEmpty()) " (${partySnapshot.invites.size})" else if (partySnapshot.party != null) " (${partySnapshot.party!!.members.size})" else ""}",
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
                val fg = if (statusIsError) Color(0xFFFF9A8B) else ElectricCyan
                val bg = if (statusIsError) Color(0x33EF4444) else Color(0x2200E5FF)
                Text(
                    it,
                    color = fg,
                    fontSize = 11.sp,
                    modifier = Modifier.fillMaxWidth().background(bg).padding(horizontal = 14.dp, vertical = 5.dp)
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

                    // ---------- 2. ESSENTIALS MOD DOWNLOAD & IN-GAME SUITE GUIDE ----------
                    "essentials" -> {
                        val currentVer = remember { VersionsManager.currentVersion.value?.takeIf { it.isValid() } }
                        val targetModsDir = remember(currentVer) { currentVer?.let { File(it.getGameDir(), "mods") } }
                        var modInstalling by remember { mutableStateOf(false) }
                        var modProgress by remember { mutableStateOf(0f) }
                        var modStatus by remember { mutableStateOf<String?>(null) }
                        var modInstalled by remember { mutableStateOf(AbyssEssentialsModInstaller.isInstalled(targetModsDir)) }

                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                Column(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0x33FF6B2B))
                                        .border(1.dp, MagmaOrange.copy(alpha = 0.7f), RoundedCornerShape(14.dp)).padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Abyss Essentials Mod • ${AbyssEssentialsModInstaller.MOD_VERSION_LABEL}", color = CoinGold, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                    Text(
                                        "23.51 MB • 227 FREE 3D Cosmetics (1024×1024 HD Wings + 3-Layer Animated Halos + Full Main Pack + 3 Armor Sets), Friends, Emotes, Real Title Skin & Direct P2P!",
                                        color = Color.White, fontSize = 11.sp
                                    )
                                    if (currentVer != null) {
                                        Text(
                                            "Active instance: ${currentVer.getVersionName()} (${if (modInstalled) "✓ Installed & SHA-256 verified" else "Ready to install"})",
                                            color = if (modInstalled) EmeraldOk else ElectricCyan,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        Text(
                                            "Select a Minecraft 1.21.4 Fabric instance first, or download the JAR directly below.",
                                            color = Muted,
                                            fontSize = 10.sp
                                        )
                                    }
                                    if (modInstalling || modProgress > 0f) {
                                        LinearProgressIndicator(
                                            progress = { modProgress.coerceIn(0f, 1f) },
                                            color = ElectricCyan,
                                            trackColor = Color(0x33FFFFFF),
                                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                                        )
                                    }
                                    modStatus?.let {
                                        Text(it, color = if (modInstalled) EmeraldOk else ElectricCyan, fontSize = 10.sp)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        Button(
                                            enabled = !modInstalling && targetModsDir != null,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (modInstalled) Color(0xFF064E3B) else MagmaOrange,
                                                contentColor = Color.White
                                            ),
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                val dir = targetModsDir ?: return@Button
                                                modInstalling = true
                                                modProgress = 0.05f
                                                modStatus = "Starting install..."
                                                scope.launch {
                                                    val res = AbyssEssentialsModInstaller.install(context, dir) { msg, p ->
                                                        modStatus = msg
                                                        modProgress = p
                                                    }
                                                    modInstalling = false
                                                    modInstalled = res.ok
                                                    modStatus = res.message
                                                    status = res.message
                                                    statusIsError = !res.ok
                                                }
                                            }
                                        ) {
                                            Text(
                                                when {
                                                    modInstalling -> "Installing..."
                                                    modInstalled -> "✓ Installed (1.21.4)"
                                                    else -> "Download & Install Mod"
                                                },
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { AbyssEssentialsModInstaller.openDownloadInBrowser(context) }
                                        ) {
                                            Text("Direct JAR", color = ElectricCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            items(
                                listOf(
                                    "[G]" to "Abyss Wardrobe Studio — 227 FREE 3D Cosmetics (117 Abyss 3D + 107 Packs+ + 3 Armor Sets)",
                                    "[O]" to "Abyss Social — Friends, Search, Requests, Direct Messages & Parties (live abyss-launcher.cloud.run)",
                                    "[H]" to "World Hosting — Direct P2P + STUN (max 5 players, no port forwarding)",
                                    "[B]" to "Radial Emote Wheel — 12 animated emotes with 3×8 customizable wheels",
                                    "[P]" to "Abyss Screenshots — In-game Gallery, Favorites, Rename & Delete"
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
                                    "Note: Installing Abyss Essentials 1.21.4 automatically removes any duplicate older abyss-wardrobe-1.21.4 JAR from that instance so menus never overlap. Session tokens auto-sync into <gameDir>/abyss_essentials/session.json on Launch.",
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
                            val h = backendHealth
                            val isSupa = client.isSupabaseBackend(backendUrl)
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Live Abyss Portal Backend Status Card
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SurfaceGlass)
                                        .border(1.dp, if (h?.ok == true) EmeraldOk.copy(alpha = 0.45f) else MagmaOrange.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            when {
                                                h == null -> "● Checking Abyss Portal..."
                                                h.ok -> "● ${if (isSupa) "Supabase API" else "Portal"} Online${if (h.version.isNotBlank()) " v${h.version}" else ""}"
                                                else -> "● ${h.message.ifBlank { "Offline" }}"
                                            },
                                            color = when {
                                                h == null -> CoinGold
                                                h.ok -> EmeraldOk
                                                else -> Color(0xFFFF8D7D)
                                            },
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            backendUrl.trim().removePrefix("https://").removePrefix("http://").take(46),
                                            color = Muted,
                                            fontSize = 9.sp,
                                            maxLines = 1
                                        )
                                    }
                                    TextButton(onClick = { scope.launch { refreshHealth() } }) {
                                        Text("Recheck", color = ElectricCyan, fontSize = 10.sp)
                                    }
                                }

                                // Title
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        when (authMode) {
                                            "register" -> "Create Abyss Account"
                                            "token" -> "Session Token Sign In"
                                            else -> "Sign In to Abyss Portal"
                                        },
                                        color = Color.White,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 17.sp
                                    )
                                    Text(
                                        "Sync Friends, Chat, Party & P2P World Invites via abyss-launcher.cloud.run. Session auto-syncs into Minecraft on Launch!",
                                        color = Muted,
                                        fontSize = 11.sp
                                    )
                                }

                                // 3-mode auth segmented bar: Sign In | Create Account | Token
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF140B0E))
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(
                                        "signin" to "Sign In",
                                        "register" to "Create Account",
                                        "token" to "Token"
                                    ).forEach { (mid, mlabel) ->
                                        val active = authMode == mid
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (active) MagmaOrange else Color.Transparent)
                                                .clickable(enabled = !authBusy) {
                                                    authMode = mid
                                                    status = null
                                                    statusIsError = false
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                mlabel,
                                                color = if (active) Color.White else Muted,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                // Mode-specific fields
                                if (authMode == "token") {
                                    OutlinedTextField(
                                        value = bearerTokenInput,
                                        onValueChange = { bearerTokenInput = it },
                                        label = { Text("Portal Session Token (Bearer)") },
                                        modifier = Modifier.fillMaxWidth(),
                                        minLines = 2,
                                        maxLines = 4,
                                        enabled = !authBusy
                                    )
                                } else if (authMode == "register" && !isSupa) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(SurfaceGlass)
                                            .border(1.dp, ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            "Create your free Abyss Account on the web portal, then return here and Sign In with your Abyss ID / Username & Password.",
                                            color = Color.White,
                                            fontSize = 11.sp
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                runCatching {
                                                    val target = backendUrl.trim().ifEmpty { AbyssLocalCosmeticsStore.DEFAULT_PORTAL_URL }
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    })
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Open abyss-launcher.cloud.run", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        }
                                    }
                                } else {
                                    if (authMode == "register") {
                                        OutlinedTextField(
                                            value = username,
                                            onValueChange = { username = it },
                                            label = { Text("Username (3–24 chars, A–Z / 0–9 / _)") },
                                            modifier = Modifier.fillMaxWidth(),
                                            singleLine = true,
                                            enabled = !authBusy
                                        )
                                    }
                                    OutlinedTextField(
                                        value = email,
                                        onValueChange = { email = it },
                                        label = { Text(if (isSupa) "Email Address" else "Abyss ID / Username / Email") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        enabled = !authBusy
                                    )
                                    OutlinedTextField(
                                        value = password,
                                        onValueChange = { password = it },
                                        label = { Text(if (authMode == "register") "Password (min 6 chars)" else "Launcher Password") },
                                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            TextButton(onClick = { showPassword = !showPassword }) {
                                                Text(if (showPassword) "Hide" else "Show", color = ElectricCyan, fontSize = 10.sp)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        enabled = !authBusy
                                    )
                                }

                                // Primary Submit Button with live loading indicator
                                if (!(authMode == "register" && !isSupa)) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                authBusy = true
                                                status = null
                                                statusIsError = false
                                                val cleanUrl = backendUrl.trim().ifEmpty { AbyssLocalCosmeticsStore.DEFAULT_PORTAL_URL }
                                                AbyssLocalCosmeticsStore.setPortalUrl(context, cleanUrl)
                                                client.baseUrl = cleanUrl
                                                val result = runCatching {
                                                    when (authMode) {
                                                        "register" -> client.register(username, password, email)
                                                        "token" -> client.loginWithToken(bearerTokenInput)
                                                        else -> client.login(email, password)
                                                    }
                                                }
                                                authBusy = false
                                                result.onSuccess { u ->
                                                    user = u
                                                    password = ""
                                                    bearerTokenInput = ""
                                                    client.token?.let { tok ->
                                                        AbyssLocalCosmeticsStore.saveSession(
                                                            context = context,
                                                            token = tok,
                                                            userId = u.id,
                                                            username = u.username,
                                                            abyssId = u.abyssId,
                                                            email = email
                                                        )
                                                    }
                                                    status = "Signed in as ${u.username} (${u.abyssId}) — auto-syncs on Launch!"
                                                    statusIsError = false
                                                    attachWs()
                                                    refresh()
                                                }.onFailure { err ->
                                                    status = err.message ?: "Authentication failed."
                                                    statusIsError = true
                                                }
                                            }
                                        },
                                        enabled = !authBusy,
                                        colors = ButtonDefaults.buttonColors(containerColor = MagmaOrange, contentColor = Color.White),
                                        modifier = Modifier.fillMaxWidth().height(46.dp)
                                    ) {
                                        if (authBusy) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.size(8.dp))
                                            Text("Connecting...", fontWeight = FontWeight.Bold)
                                        } else {
                                            Text(
                                                when (authMode) {
                                                    "register" -> "Create Account"
                                                    "token" -> "Verify & Sign In"
                                                    else -> "Sign In"
                                                },
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                // Collapsible Server / Advanced URL toggle
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { showServerField = !showServerField }) {
                                        Text(
                                            if (showServerField) "Hide Server URL" else "Server URL (Advanced)",
                                            color = Muted,
                                            fontSize = 11.sp
                                        )
                                    }
                                    if (backendUrl.trim() != AbyssLocalCosmeticsStore.DEFAULT_PORTAL_URL) {
                                        TextButton(onClick = {
                                            backendUrl = AbyssLocalCosmeticsStore.DEFAULT_PORTAL_URL
                                            AbyssLocalCosmeticsStore.setPortalUrl(context, backendUrl)
                                            scope.launch { refreshHealth() }
                                        }) {
                                            Text("Reset to Portal", color = ElectricCyan, fontSize = 11.sp)
                                        }
                                    }
                                }

                                if (showServerField) {
                                    OutlinedTextField(
                                        value = backendUrl,
                                        onValueChange = { backendUrl = it },
                                        label = { Text("Abyss Portal URL (default: https://abyss-launcher.cloud.run)") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        enabled = !authBusy
                                    )
                                }

                                Text(
                                    "Security: Passwords are sent directly over HTTPS and are NEVER saved on your phone.",
                                    color = Muted,
                                    fontSize = 10.sp
                                )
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
                        } else if (tab == "party") {
                            val p = partySnapshot.party
                            val isLeader = p != null && p.leaderUid == me.id
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            if (p != null) "Active Party (${p.members.size})" else "Abyss Party",
                                            color = MagmaOrange,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp
                                        )
                                        TextButton(
                                            enabled = !partyBusy,
                                            onClick = { scope.launch { refreshParty() } }
                                        ) { Text("Refresh", color = ElectricCyan, fontSize = 11.sp) }
                                    }
                                }

                                if (partySnapshot.invites.isNotEmpty()) {
                                    item { Text("Incoming Party Invites", color = AbyssPurple, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                                    items(partySnapshot.invites, key = { it.id }) { inv ->
                                        Row(
                                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(SurfaceGlass).padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(inv.fromUsername, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                if (inv.fromAbyssId.isNotBlank()) {
                                                    Text(inv.fromAbyssId, color = ElectricCyan, fontSize = 10.sp)
                                                }
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Button(
                                                    enabled = !partyBusy,
                                                    onClick = {
                                                        scope.launch {
                                                            partyBusy = true
                                                            runCatching { client.respondPartyInvite(inv.id, "accept") }
                                                                .onSuccess { partySnapshot = it; status = "Joined party!"; statusIsError = false }
                                                                .onFailure { status = it.message; statusIsError = true }
                                                            partyBusy = false
                                                        }
                                                    }
                                                ) { Text("Accept", fontSize = 10.sp) }
                                                OutlinedButton(
                                                    enabled = !partyBusy,
                                                    onClick = {
                                                        scope.launch {
                                                            partyBusy = true
                                                            runCatching { client.respondPartyInvite(inv.id, "decline") }
                                                                .onSuccess { partySnapshot = it; status = "Invite declined."; statusIsError = false }
                                                                .onFailure { status = it.message; statusIsError = true }
                                                            partyBusy = false
                                                        }
                                                    }
                                                ) { Text("Decline", fontSize = 10.sp) }
                                            }
                                        }
                                    }
                                }

                                if (p == null) {
                                    item {
                                        Column(
                                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SurfaceGlass).padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                "No active party yet. Create one to invite friends & join worlds together via abyss-launcher.cloud.run!",
                                                color = Muted,
                                                fontSize = 11.sp
                                            )
                                            Button(
                                                enabled = !partyBusy,
                                                colors = ButtonDefaults.buttonColors(containerColor = MagmaOrange, contentColor = Color.White),
                                                onClick = {
                                                    scope.launch {
                                                        partyBusy = true
                                                        runCatching { client.createParty() }
                                                            .onSuccess { partySnapshot = it; status = "Party created!"; statusIsError = false }
                                                            .onFailure { status = it.message; statusIsError = true }
                                                        partyBusy = false
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            ) { Text("Create Party", fontWeight = FontWeight.Bold) }
                                        }
                                    }
                                } else {
                                    item { Text("Members (${p.members.size})", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                                    items(p.members, key = { it.uid }) { m ->
                                        val isRowLeader = m.uid == p.leaderUid
                                        Row(
                                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(SurfaceGlass).padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    "${if (isRowLeader) "👑 " else ""}${m.username}",
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                )
                                                Text(
                                                    (if (m.inGame) "In Game" else if (m.online) "Online" else "Offline") +
                                                        if (m.abyssId.isNotBlank()) " • ${m.abyssId}" else "",
                                                    color = Muted,
                                                    fontSize = 10.sp
                                                )
                                            }
                                            if (isLeader && !isRowLeader) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    OutlinedButton(
                                                        enabled = !partyBusy,
                                                        onClick = {
                                                            scope.launch {
                                                                partyBusy = true
                                                                runCatching { client.promotePartyMember(m.uid) }
                                                                    .onSuccess { partySnapshot = it; status = "Promoted ${m.username}."; statusIsError = false }
                                                                    .onFailure { status = it.message; statusIsError = true }
                                                                partyBusy = false
                                                            }
                                                        }
                                                    ) { Text("Crown", fontSize = 10.sp) }
                                                    OutlinedButton(
                                                        enabled = !partyBusy,
                                                        onClick = {
                                                            scope.launch {
                                                                partyBusy = true
                                                                runCatching { client.kickPartyMember(m.uid) }
                                                                    .onSuccess { partySnapshot = it; status = "Removed ${m.username}."; statusIsError = false }
                                                                    .onFailure { status = it.message; statusIsError = true }
                                                                partyBusy = false
                                                            }
                                                        }
                                                    ) { Text("Kick", fontSize = 10.sp, color = Color(0xFFFB7185)) }
                                                }
                                            }
                                        }
                                    }
                                    item {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            OutlinedButton(
                                                enabled = !partyBusy,
                                                modifier = Modifier.weight(1f),
                                                onClick = {
                                                    scope.launch {
                                                        partyBusy = true
                                                        runCatching { client.leaveParty() }
                                                            .onSuccess { partySnapshot = it; status = "Left party."; statusIsError = false }
                                                            .onFailure { status = it.message; statusIsError = true }
                                                        partyBusy = false
                                                    }
                                                }
                                            ) { Text("Leave Party", fontSize = 11.sp) }
                                            if (isLeader) {
                                                OutlinedButton(
                                                    enabled = !partyBusy,
                                                    modifier = Modifier.weight(1f),
                                                    onClick = {
                                                        scope.launch {
                                                            partyBusy = true
                                                            runCatching { client.disbandParty() }
                                                                .onSuccess { partySnapshot = it; status = "Party disbanded."; statusIsError = false }
                                                                .onFailure { status = it.message; statusIsError = true }
                                                            partyBusy = false
                                                        }
                                                    }
                                                ) { Text("Disband", color = Color(0xFFFB7185), fontSize = 11.sp) }
                                            }
                                        }
                                    }
                                    val memberIds = p.members.map { it.uid }.toSet()
                                    val invitable = friends.filter { !memberIds.contains(it.id) }
                                    if (invitable.isNotEmpty()) {
                                        item { Text("Invite Friends", color = CoinGold, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                                        items(invitable, key = { "pinv_${it.id}" }) { f ->
                                            Row(
                                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(SurfaceGlass).padding(10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "${if (f.inGame) "🎮" else if (f.online) "🟢" else "⚫"} ${f.username}",
                                                    color = Color.White,
                                                    fontSize = 12.sp
                                                )
                                                Button(
                                                    enabled = !partyBusy,
                                                    onClick = {
                                                        scope.launch {
                                                            partyBusy = true
                                                            runCatching { client.inviteToParty(f.id) }
                                                                .onSuccess { status = "Party invite sent to ${f.username}!"; statusIsError = false }
                                                                .onFailure { status = it.message; statusIsError = true }
                                                            partyBusy = false
                                                        }
                                                    }
                                                ) { Text("Invite", fontSize = 10.sp) }
                                            }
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
                                    Column(
                                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SurfaceGlass)
                                            .border(1.dp, EmeraldOk.copy(alpha = 0.35f), RoundedCornerShape(12.dp)).padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text("${me.username} (${me.abyssId})", color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                        Text(
                                            if (client.isSupabaseBackend(backendUrl)) "● Connected to Supabase abyss-api • Auto-syncs on Launch"
                                            else "● Connected to ${backendUrl.removePrefix("https://").take(42)} • Auto-syncs on Launch",
                                            color = EmeraldOk, fontSize = 10.sp
                                        )
                                        if (me.coins > 0) {
                                            Text("Balance: ✦ ${me.coins} ABYSS COINS", color = CoinGold, fontSize = 12.sp)
                                        }
                                    }
                                }
                                item {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Show Server IP When In-Game", color = Color.White, fontSize = 12.sp)
                                        Switch(checked = me.privacy.showServer, onCheckedChange = { v -> scope.launch { runCatching { client.updatePrivacy(v) }; refresh() } })
                                    }
                                }
                                item {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Appear Online to Friends", color = Color.White, fontSize = 12.sp)
                                        Switch(checked = me.privacy.showOnline, onCheckedChange = { v -> scope.launch { runCatching { client.updatePrivacy(me.privacy.showServer, invisible = !v) }; refresh() } })
                                    }
                                }
                                item {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Notifications (${notifs.size})", color = AbyssPurple, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        if (notifs.any { !it.read }) {
                                            TextButton(onClick = { scope.launch { runCatching { client.markNotificationsRead() }; refresh() } }) {
                                                Text("Mark all read", color = ElectricCyan, fontSize = 10.sp)
                                            }
                                        }
                                    }
                                }
                                items(notifs.take(8), key = { it.id }) { n ->
                                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(SurfaceGlass).padding(8.dp)) {
                                        Text(n.title, color = if (n.read) Muted else ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        Text(n.body, color = Muted, fontSize = 10.sp)
                                    }
                                }
                                item { Spacer(Modifier.height(4.dp)) }
                                item {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                client.logout()
                                                AbyssLocalCosmeticsStore.clearSession(context)
                                                user = null
                                                friends = emptyList()
                                                incoming = emptyList()
                                                messages = emptyList()
                                                notifs = emptyList()
                                                partySnapshot = PartySnapshot()
                                                wsLive = false
                                                status = "Signed out (local 72 cosmetics preserved)."
                                                statusIsError = false
                                            }
                                        },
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
