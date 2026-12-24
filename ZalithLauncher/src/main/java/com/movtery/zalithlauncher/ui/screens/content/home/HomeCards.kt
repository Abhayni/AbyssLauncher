/*
 * Abyss Launcher — Custom Home Cards (Engine powered by ZalithLauncher 2, GPL-3.0)
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 * Abyss Launcher customizations by Abhay (@Abhayni)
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

package com.movtery.zalithlauncher.ui.screens.content.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.cardgrid.model.CardLimits
import com.movtery.cardgrid.model.CardType
import com.movtery.zalithlauncher.game.abyss.AbyssModpackHelper
import com.movtery.zalithlauncher.game.abyss.LocalAbyssModpackImporter
import com.movtery.zalithlauncher.setting.GameSettings
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.setting.RendererSettings
import com.movtery.zalithlauncher.ui.screens.content.home.server.ServerCardContent
import com.movtery.zalithlauncher.ui.screens.content.home.version.VersionCardContent

/** 系统卡片（不可变更），由启动器自行提供并绘制在网格之外 */
class SystemCard(val id: String, val content: @Composable () -> Unit)

/**
 * 用户卡片图标的圆角
 */
val CardIconShape = RoundedCornerShape(percent = 28)

/**
 * 主页卡片注册表
 */
object HomeCards {
    /** 版本卡片的类型 id */
    const val VERSION_CARD_TYPE_ID = "version_card"

    /** 服务器卡片的类型 id */
    const val SERVER_CARD_TYPE_ID = "server_card"

    private val versionCardType = CardType(
        typeId = VERSION_CARD_TYPE_ID,
        defaultSpan = IntOffset(10, 6),
        limits = CardLimits(
            minWidth = 10,
            minHeight = 4,
            maxHeight = 12
        ),
        content = { cardId ->
            VersionCardContent(cardId)
        }
    )

    /** 服务器卡片类型 */
    private val serverCardType = CardType(
        typeId = SERVER_CARD_TYPE_ID,
        defaultSpan = IntOffset(10, 6),
        limits = CardLimits(
            minWidth = 10,
            minHeight = 4,
            maxHeight = 12
        ),
        content = { cardId ->
            ServerCardContent(cardId)
        }
    )

    /** 版本卡片类型 */
    fun versionCardType(): CardType = versionCardType

    /** 服务器卡片类型 */
    fun serverCardType(): CardType = serverCardType

    /** 用户卡片类型注册表 */
    val userCardTypes: List<CardType> = listOf(versionCardType, serverCardType)

    /** 系统卡片（不可变更） */
    fun systemCards(): List<SystemCard> = listOf(
        abyssFpsCommandCard()
    )

    /**
     * Abyss Launcher custom MAX-FPS Command Card + 1-tap Abyss Core Modpack Installer.
     */
    private fun abyssFpsCommandCard() = SystemCard(id = "system_abyss_fps_command") {
        val context = LocalContext.current
        val importer = LocalAbyssModpackImporter.current
        val currentRenderer = RendererSettings.renderer.state
        val currentScale = RendererSettings.resolutionRatio.state
        val currentRam = GameSettings.ramAllocation.state ?: 2048
        val activeCape = LauncherSettings.abyssCapePreset.state

        val rendererLabel = when (currentRenderer) {
            "opengles3_mobileglues" -> "MobileGlues"
            "opengles3_desktopgl_zink_kopper" -> "Turnip/Zink"
            "opengles3" -> "NG-GL4ES"
            "opengles2" -> "GL4ES"
            else -> "Auto"
        }

        val activeMode = when {
            currentRenderer == "opengles3_mobileglues" && currentScale <= 62 -> "ULTRA"
            currentRenderer == "opengles3_mobileglues" && currentScale in 63..82 -> "BALANCED"
            currentRenderer == "opengles3_desktopgl_zink_kopper" -> "VULKAN"
            else -> "CUSTOM"
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF1A0F3B),
                            Color(0xFF0A0F24),
                            Color(0xFF082433)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color(0xFFA78BFA).copy(alpha = 0.7f),
                            Color(0xFF22D3EE).copy(alpha = 0.55f)
                        )
                    ),
                    shape = RoundedCornerShape(20.dp)
                )
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "ABYSS FPS ENGINE",
                            color = Color(0xFF22D3EE),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.2.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "$rendererLabel · ${currentScale}% · ${currentRam}MB · Cape: ${activeCape.label}",
                            color = Color(0xFFE5E9FF),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        color = Color(0xFF5B21B6).copy(alpha = 0.55f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, Color(0xFFA78BFA).copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "$activeMode MODE",
                            color = Color(0xFFEDE9FE),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // 1-Tap FPS Presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FpsModePill(
                        title = "ULTRA FPS",
                        subtitle = "60% · MG",
                        selected = activeMode == "ULTRA",
                        accent = Color(0xFFF472B6),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            RendererSettings.renderer.save("opengles3_mobileglues")
                            RendererSettings.resolutionRatio.save(60)
                            RendererSettings.requestMaxRefreshRate.save(true)
                            RendererSettings.vsyncInZink.save(false)
                        }
                    )
                    FpsModePill(
                        title = "BALANCED",
                        subtitle = "75% · MG",
                        selected = activeMode == "BALANCED",
                        accent = Color(0xFF22D3EE),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            RendererSettings.renderer.save("opengles3_mobileglues")
                            RendererSettings.resolutionRatio.save(75)
                            RendererSettings.requestMaxRefreshRate.save(true)
                            RendererSettings.vsyncInZink.save(false)
                        }
                    )
                    FpsModePill(
                        title = "VULKAN HD",
                        subtitle = "90% · Zink",
                        selected = activeMode == "VULKAN",
                        accent = Color(0xFFA78BFA),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            RendererSettings.renderer.save("opengles3_desktopgl_zink_kopper")
                            RendererSettings.resolutionRatio.save(90)
                            RendererSettings.requestMaxRefreshRate.save(true)
                            RendererSettings.vsyncInZink.save(false)
                        }
                    )
                }

                // 1-Tap Abyss Merged Mod Pack Installer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AbyssModpackHelper.packs.forEach { pack ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    AbyssModpackHelper.launchPackImport(context, importer, pack)
                                },
                            color = Color(0xFF0E4F62).copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.5f))
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 7.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "INSTALL ABYSS PACK ${pack.mcVersion}",
                                    color = Color(0xFFCFFAFE),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.3.sp,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${pack.modCount} merged FPS & Cape mods",
                                    color = Color(0xFF67E8F9),
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun FpsModePill(
        title: String,
        subtitle: String,
        selected: Boolean,
        accent: Color,
        modifier: Modifier = Modifier,
        onClick: () -> Unit
    ) {
        Surface(
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick),
            color = if (selected) accent.copy(alpha = 0.22f) else Color(0xFF060812).copy(alpha = 0.65f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(
                width = 1.dp,
                color = if (selected) accent else Color(0xFF252D4F)
            )
        ) {
            Column(
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    color = if (selected) Color(0xFFFFFFFF) else Color(0xFFC4CEF0),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.4.sp
                )
                Text(
                    text = subtitle,
                    color = if (selected) accent else Color(0xFF8390B8),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
