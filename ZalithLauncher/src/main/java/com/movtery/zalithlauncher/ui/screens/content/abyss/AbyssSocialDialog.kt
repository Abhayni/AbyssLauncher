/*
 * Abyss Launcher — Built-In Friends, Real-Time Chat & Cosmetics Shop Dialog (Jetpack Compose)
 * Directly integrated inside AbyssHomeHeader — no separate launcher needed!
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import com.movtery.zalithlauncher.game.abyss.AbyssSocialClient
import com.movtery.zalithlauncher.game.abyss.SocialCosmetic
import com.movtery.zalithlauncher.game.abyss.SocialMessage
import com.movtery.zalithlauncher.game.abyss.SocialNotification
import com.movtery.zalithlauncher.game.abyss.SocialRequest
import com.movtery.zalithlauncher.game.abyss.SocialUser

private val BgDark = Color(0xFF05050A)
private val SurfaceGlass = Color(0xE00E1222)
private val ElectricCyan = Color(0xFF00E5FF)
private val AbyssPurple = Color(0xFFA855F7)
private val CoinGold = Color(0xFFFBBF24)
private val Muted = Color(0xFF94A3B8)

private val QUICK_EMOJIS = listOf("🔥", "💜", "⚡", "👑", "🐉", "GG", "✨")

@Composable
fun AbyssSocialDialog(
    initialTab: String = "friends",
    client: AbyssSocialClient = remember { AbyssSocialClient() },
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(initialTab) }
    var user by remember { mutableStateOf<SocialUser?>(null) }
    var wsLive by remember { mutableStateOf(false) }
    var backendUrl by remember { mutableStateOf(client.baseUrl) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isRegister by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var catalog by remember { mutableStateOf<List<SocialCosmetic>>(emptyList()) }
    var friends by remember { mutableStateOf<List<SocialUser>>(emptyList()) }
    var incoming by remember { mutableStateOf<List<SocialRequest>>(emptyList()) }
    var searchQ by remember { mutableStateOf("") }
    var searchHits by remember { mutableStateOf<List<SocialUser>>(emptyList()) }
    var activePeer by remember { mutableStateOf<SocialUser?>(null) }
    var messages by remember { mutableStateOf<List<SocialMessage>>(emptyList()) }
    var chatText by remember { mutableStateOf("") }
    var notifs by remember { mutableStateOf<List<SocialNotification>>(emptyList()) }

    suspend fun refresh() {
        runCatching { catalog = client.catalog() }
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
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(20.dp))
                .background(BgDark)
                .border(1.dp, Color(0x6600E5FF), RoundedCornerShape(20.dp))
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0C1224))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("ABYSS FRIENDS & COSMETICS", color = ElectricCyan, fontWeight = FontWeight.Black, fontSize = 14.sp)
                    Text(
                        user?.let { "${it.abyssId} • ${if (wsLive) "● Live Sync" else "○ Offline"}" } ?: "Sign in to sync PC & Android",
                        color = Muted,
                        fontSize = 10.sp
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    user?.let { Text("✦ ${it.coins}", color = CoinGold, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                    TextButton(onClick = onDismiss) { Text("Close", color = Color.White) }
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

            val me = user
            if (me == null) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
                ) {
                    Text(if (isRegister) "Create Abyss Account" else "Sign In — Abyss Account", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    OutlinedTextField(value = backendUrl, onValueChange = { backendUrl = it }, label = { Text("Abyss Backend URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username or ABY-XXXX-XXXX") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(
                        onClick = {
                            scope.launch {
                                client.baseUrl = backendUrl.trim()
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
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = BgDark),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (isRegister) "Register (+1000 Coins)" else "Sign In", fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { isRegister = !isRegister }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text(if (isRegister) "Have an account? Sign In" else "New? Create Account", color = AbyssPurple)
                    }
                }
            } else {
                // Tabs bar
                Row(
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF0A1020)).padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf(
                        "cosmetics" to "Cosmetics",
                        "friends" to "Friends${if (incoming.isNotEmpty()) " (${incoming.size})" else ""}",
                        "chat" to "Chat${friends.sumOf { it.unreadCount }.let { if (it > 0) " ($it)" else "" }}",
                        "account" to "Account"
                    ).forEach { (id, label) ->
                        val active = tab == id
                        Text(
                            label,
                            color = if (active) BgDark else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) ElectricCyan else Color(0x18FFFFFF))
                                .clickable { tab = id }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(12.dp)) {
                    when (tab) {
                        "cosmetics" -> {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(catalog, key = { it.id }) { item ->
                                    val owned = me.ownedCosmetics.contains(item.id)
                                    val equipped = me.equipped[item.slot] == item.id
                                    val fav = me.favorites.contains(item.id)
                                    Column(
                                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SurfaceGlass).padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${item.rarity.uppercase()} • ${item.category.replace("_", " ")}", color = AbyssPurple, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(if (item.inGameSupported) "IN-GAME" else "PREVIEW", color = if (item.inGameSupported) Color(0xFF34D399) else Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                Text(if (fav) "★" else "☆", color = if (fav) CoinGold else Muted, modifier = Modifier.clickable {
                                                    scope.launch { runCatching { client.toggleFavorite(item.id) }; refresh() }
                                                })
                                            }
                                        }
                                        Text(item.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text(item.description, color = Muted, fontSize = 10.sp)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (owned) {
                                                Button(
                                                    onClick = { scope.launch { runCatching { client.equip(item.slot, if (equipped) null else item.id) }; refresh() } },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = if (equipped) Color(0xFF1E293B) else ElectricCyan,
                                                        contentColor = if (equipped) Color.White else BgDark
                                                    )
                                                ) { Text(if (equipped) "Unequip" else "Equip", fontSize = 11.sp) }
                                            } else {
                                                Button(
                                                    onClick = {
                                                        scope.launch {
                                                            runCatching { client.buy(item.id) }
                                                                .onSuccess { status = "Bought ${item.name}!"; refresh() }
                                                                .onFailure { status = it.message }
                                                        }
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = AbyssPurple, contentColor = Color.White)
                                                ) { Text("Buy ✦ ${item.priceCoins}", fontSize = 11.sp) }
                                                friends.firstOrNull()?.let { f ->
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

                        "friends" -> {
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
                                            Text(if (u.isFriend) "Friends" else "Pending", color = Color(0xFF34D399), fontSize = 11.sp)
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
                        }

                        "chat" -> {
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
                                        Column(Modifier.fillMaxWidth().padding(start = if (mine) 40.dp else 0.dp, end = if (mine) 0.dp else 40.dp).clip(RoundedCornerShape(10.dp)).background(if (mine) Color(0x55A855F7) else SurfaceGlass).padding(8.dp)) {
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
                        }

                        else -> {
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
                                item {
                                    OutlinedButton(
                                        onClick = { scope.launch { client.logout(); user = null; friends = emptyList(); messages = emptyList(); status = "Signed out (data preserved)." } },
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
