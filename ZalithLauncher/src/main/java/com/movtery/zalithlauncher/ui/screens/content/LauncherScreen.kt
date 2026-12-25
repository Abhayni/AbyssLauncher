/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 * Abyss Launcher UI Redesign by Abhay (@Abhayni)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.screens.content

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.guide.GuideSide
import com.movtery.guide.guideNode
import com.movtery.petlib.PetAnimation
import com.movtery.petlib.PetTapReaction
import com.movtery.petlib.engine.AbyssPetAnimConfig
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.abyss.AbyssCapeManager
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.getAccountTypeName
import com.movtery.zalithlauncher.game.account.isMicrosoftAccount
import com.movtery.zalithlauncher.game.account.wardrobe.cape.AccountCapeStore
import com.movtery.zalithlauncher.game.account.wardrobe.skin.AccountSkinStore
import com.movtery.zalithlauncher.game.account.wardrobe.skin.ResolvedAccountSkin
import com.movtery.zalithlauncher.game.account.wardrobe.skin.toArmModel
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.PetModelView
import com.movtery.zalithlauncher.ui.guide.GuideKeys
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.content.elements.PlayerFace
import com.movtery.zalithlauncher.ui.screens.content.elements.VersionIconImage
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.viewmodel.ScreenBackStackViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "LauncherScreen"

@Composable
fun LauncherScreen(
    backStackViewModel: ScreenBackStackViewModel,
    navigateToVersions: (Version) -> Unit,
    onLaunchGame: (Version?) -> Unit,
    onQuickPlayServer: (Version?, String) -> Unit,
    onOpenLink: (String) -> Unit,
    startGuideOnce: (GuideKeys.Keys) -> Unit,
) {
    LaunchedEffect(Unit) {
        startGuideOnce(GuideKeys.Main)
    }

    BaseScreen(
        screenKey = NormalNavKey.LauncherMain,
        currentKey = backStackViewModel.mainScreen.currentKey
    ) {
        val versions by VersionsManager.versions.collectAsStateWithLifecycle()
        val currentVersion by VersionsManager.currentVersion.collectAsStateWithLifecycle()
        val isRefreshing by VersionsManager.isRefreshing.collectAsStateWithLifecycle()
        val account by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()

        var showInstanceSwitcher by remember { mutableStateOf(false) }

        val toAccountManageScreen: () -> Unit = {
            backStackViewModel.mainScreen.navigateTo(
                screenKey = NestedNavKey.AccountManager(FirstLoginMenu.NONE),
                useClassEquality = true
            )
        }
        val toVersionManageScreen: () -> Unit = {
            backStackViewModel.mainScreen.removeAndNavigateTo(
                remove = NestedNavKey.VersionSettings::class,
                screenKey = NormalNavKey.VersionsManager
            )
        }
        val toDownloadScreen: () -> Unit = {
            backStackViewModel.navigateToDownload()
        }

        Box(modifier = Modifier.fillMaxSize()) {
            // Right-side 3D Character Showcase standing on glowing holographic cyan pedestal ring
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = 74.dp)
                    .fillMaxWidth(0.36f)
                    .fillMaxHeight(0.84f),
                contentAlignment = Alignment.BottomCenter
            ) {
                // Holographic Cyan Ellipse Pedestal Ring
                HolographicPedestal(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = (-4).dp)
                        .fillMaxWidth(0.84f)
                        .height(62.dp)
                )

                // Live 3D Player Model wearing Skin + Abyss Cape
                HomeCharacterShowcase(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 18.dp)
                )
            }

            // Floating Frosted-Glass Bottom Launch Dock
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Main Launch Bar (Instance Pill + Bright Cyan PLAY Button)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .guideNode(
                            key = GuideKeys.Main.Step.VersionList,
                            holeShape = RoundedCornerShape(18.dp),
                            preferSide = GuideSide.Above
                        ),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xCC0A1322),
                    border = BorderStroke(1.dp, Color(0x2EFFFFFF))
                ) {
                    if (isRefreshing) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = Color(0xFF22D3EE)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Instance Selector Pill
                            val version = currentVersion
                            Row(
                                modifier = Modifier
                                    .widthIn(min = 170.dp, max = 270.dp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x1EFFFFFF))
                                    .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(12.dp))
                                    .clickable { showInstanceSwitcher = true }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (version != null) {
                                    VersionIconImage(
                                        version = version,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f, fill = false)) {
                                        Text(
                                            text = version.getVersionName(),
                                            color = Color(0xFFF8FAFC),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_add),
                                        contentDescription = null,
                                        tint = Color(0xFF22D3EE),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Add Instance",
                                        color = Color(0xFFE2E8F0),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                                    contentDescription = "Switch Instance",
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            // Bright Electric Cyan PLAY Button
                            val canPlay = currentVersion != null
                            Box(
                                modifier = Modifier
                                    .height(42.dp)
                                    .shadow(
                                        elevation = if (canPlay) 12.dp else 0.dp,
                                        shape = RoundedCornerShape(12.dp),
                                        ambientColor = Color(0xFF22D3EE),
                                        spotColor = Color(0xFF22D3EE)
                                    )
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            if (canPlay) {
                                                listOf(Color(0xFF4BF3FF), Color(0xFF1AD1EC))
                                            } else {
                                                listOf(Color(0xFF38BDF8).copy(alpha = 0.7f), Color(0xFF0EA5E9).copy(alpha = 0.7f))
                                            }
                                        )
                                    )
                                    .clickable {
                                        if (canPlay) {
                                            onLaunchGame(null)
                                        } else {
                                            toDownloadScreen()
                                        }
                                    }
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_play_arrow_filled),
                                        contentDescription = stringResource(R.string.main_launch_game),
                                        tint = Color(0xFF04131E),
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Text(
                                        text = if (canPlay) "PLAY" else "INSTALL",
                                        color = Color(0xFF04131E),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.6.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            // Quick gear button inside dock to jump straight to selected instance FPS/Mods
                            currentVersion?.let { activeVer ->
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0x18FFFFFF))
                                        .clickable { navigateToVersions(activeVer) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_settings_filled),
                                        contentDescription = "Instance FPS Settings",
                                        tint = Color(0xFFCBD5E1),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Right Account / Wardrobe Pill
                Surface(
                    modifier = Modifier
                        .widthIn(min = 190.dp, max = 240.dp)
                        .height(56.dp)
                        .guideNode(
                            key = GuideKeys.Main.Step.Account,
                            holeShape = RoundedCornerShape(18.dp),
                            preferSide = GuideSide.Above
                        ),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xCC0A1322),
                    border = BorderStroke(1.dp, Color(0x2EFFFFFF)),
                    onClick = toAccountManageScreen
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (account != null) {
                            PlayerFace(
                                account = account!!,
                                avatarSize = 36.dp
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x22FFFFFF)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_add),
                                    contentDescription = null,
                                    tint = Color(0xFF22D3EE),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = account?.username ?: stringResource(R.string.account_add_new_account),
                                color = Color(0xFFF8FAFC),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (account != null) {
                                val isMs = account!!.isMicrosoftAccount()
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (isMs) Color(0xFF34D399) else Color(0xFF94A3B8))
                                    )
                                    Text(
                                        text = getAccountTypeName(account!!),
                                        color = Color(0xFF94A3B8),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Subtle four-point sparkle emblem matching reference dock
                        FourPointSparkle(
                            modifier = Modifier.size(22.dp),
                            color = Color(0xFF94A3B8).copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }

        if (showInstanceSwitcher) {
            AbyssInstanceSwitcherDialog(
                versions = versions,
                currentVersion = currentVersion,
                onSelect = { showInstanceSwitcher = false },
                onPlay = { version ->
                    showInstanceSwitcher = false
                    onLaunchGame(version)
                },
                onConfigure = { version ->
                    showInstanceSwitcher = false
                    navigateToVersions(version)
                },
                onManageAll = {
                    showInstanceSwitcher = false
                    toVersionManageScreen()
                },
                onNewInstance = {
                    showInstanceSwitcher = false
                    toDownloadScreen()
                },
                onDismiss = { showInstanceSwitcher = false }
            )
        }
    }
}

@Composable
private fun HomeCharacterShowcase(modifier: Modifier = Modifier) {
    val account by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()
    val refreshWardrobe by AccountsManager.refreshWardrobe.collectAsStateWithLifecycle()
    val skinRevision by AccountSkinStore.revision.collectAsStateWithLifecycle()
    val homeContext = LocalContext.current

    var skin by remember { mutableStateOf<ResolvedAccountSkin?>(null) }
    LaunchedEffect(account, skinRevision) {
        skin = withContext(Dispatchers.IO) {
            runCatching { account?.let(AccountSkinStore::currentSkin) }
                .onFailure { Logger.error(TAG, "Failed to resolve the account skin", it) }
                .getOrNull()
        }
    }
    val armModel = skin?.model?.toArmModel()
    val abyssCapePreset = LauncherSettings.abyssCapePreset.state
    val showCapeOnHome = LauncherSettings.abyssShowCapeOnHome.state
    val charAnimEnabled = LauncherSettings.abyssCharacterAnimation.state
    val capeAnimEnabled = LauncherSettings.abyssCapeAnimation.state

    LaunchedEffect(charAnimEnabled, capeAnimEnabled) {
        AbyssPetAnimConfig.characterAnimationEnabled = charAnimEnabled
        AbyssPetAnimConfig.capeAnimationEnabled = capeAnimEnabled
    }

    var capeBytes by remember { mutableStateOf<ByteArray?>(null) }
    LaunchedEffect(account, refreshWardrobe, abyssCapePreset, showCapeOnHome) {
        capeBytes = withContext(Dispatchers.IO) {
            if (!showCapeOnHome) {
                null
            } else {
                val accountCape = account?.let {
                    runCatching { AccountCapeStore.currentCape(it)?.bytes }
                        .onFailure { Logger.error(TAG, "Failed to resolve the account cape", it) }
                        .getOrNull()
                }
                accountCape ?: AbyssCapeManager.activeCapeBytes(homeContext)
            }
        }
    }

    // Angle slightly left toward the cosmic citadel just like the reference image
    val initialYaw = remember { Math.toRadians(-24.0).toFloat() }

    PetModelView(
        modifier = modifier,
        skin = skin?.bytes,
        cape = capeBytes,
        arm = armModel,
        yaw = initialYaw,
        lightAzimuth = -18f,
        animation = if (charAnimEnabled) PetAnimation.Idle else null,
        tapReaction = if (charAnimEnabled) PetTapReaction.Interact else PetTapReaction.None,
        dragYaw = true
    )
}

@Composable
private fun HolographicPedestal(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cyan = Color(0xFF22D3EE)

        // Soft glowing base fill
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    cyan.copy(alpha = 0.28f),
                    Color(0xFF0E7490).copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = Offset(w / 2f, h / 2f),
                radius = w * 0.52f
            ),
            topLeft = Offset(0f, h * 0.1f),
            size = Size(w, h * 0.8f)
        )

        // Outer neon ring
        drawOval(
            color = cyan.copy(alpha = 0.72f),
            topLeft = Offset(w * 0.03f, h * 0.16f),
            size = Size(w * 0.94f, h * 0.68f),
            style = Stroke(width = 2.2.dp.toPx())
        )

        // Secondary crisp inner ring
        drawOval(
            color = Color(0xFF67E8F9).copy(alpha = 0.35f),
            topLeft = Offset(w * 0.12f, h * 0.24f),
            size = Size(w * 0.76f, h * 0.52f),
            style = Stroke(width = 1.dp.toPx())
        )

        // Faint lower halo rim for depth
        drawOval(
            color = cyan.copy(alpha = 0.22f),
            topLeft = Offset(w * 0.03f, h * 0.27f),
            size = Size(w * 0.94f, h * 0.64f),
            style = Stroke(width = 1.2.dp.toPx())
        )
    }
}

@Composable
private fun FourPointSparkle(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension / 2f
        val inner = r * 0.24f
        val path = Path().apply {
            moveTo(cx, cy - r)
            quadraticTo(cx + inner, cy - inner, cx + r, cy)
            quadraticTo(cx + inner, cy + inner, cx, cy + r)
            quadraticTo(cx - inner, cy + inner, cx - r, cy)
            quadraticTo(cx - inner, cy - inner, cx, cy - r)
            close()
        }
        drawPath(path, color = color)
    }
}
