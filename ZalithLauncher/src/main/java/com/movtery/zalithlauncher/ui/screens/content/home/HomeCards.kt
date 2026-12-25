/*
 * Abyss Launcher — Redesigned Home Dashboard (Engine powered by ZalithLauncher 2, GPL-3.0)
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
import com.movtery.zalithlauncher.BuildConfig
import com.movtery.zalithlauncher.game.abyss.AbyssCapeManager
import com.movtery.zalithlauncher.game.abyss.AbyssModpackHelper
import com.movtery.zalithlauncher.game.abyss.LocalAbyssModpackImporter
import com.movtery.zalithlauncher.setting.AbyssCapePreset
import com.movtery.zalithlauncher.setting.AbyssParticleEffect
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
    const val VERSION_CARD_TYPE_ID = "version_card"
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

    fun versionCardType(): CardType = versionCardType
    fun serverCardType(): CardType = serverCardType

    val userCardTypes: List<CardType> = listOf(versionCardType, serverCardType)

    /** Redesigned 2-module Abyss Home Command Center */
    fun systemCards(): List<SystemCard> = listOf(
        abyssFpsCommandCard(),
        abyssQuickStudioCard()
    )

    private fun abyssFpsCommandCard() = SystemCard(id = "system_abyss_fps_command") {
        val currentRenderer = RendererSettings.renderer.state
        val currentScale = RendererSettings.resolutionRatio.state
        val currentRam = GameSettings.ramAllocation.state ?: 2048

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
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF1F1147).copy(alpha = 0.90f),
                            Color(0xFF0A0F24).copy(alpha = 0.92f),
                            Color(0xFF072638).copy(alpha = 0.90f)
                        )
                    )
                )
                .border(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color(0xFFA78BFA).copy(alpha = 0.85f),
                            Color(0xFF22D3EE).copy(alpha = 0.70f),
                            Color(0xFFF472B6).copy(alpha = 0.55f)
                        )
                    ),
                    shape = RoundedCornerShape(22.dp)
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
                            text = "ABYSS LAUNCHER · v${BuildConfig.VERSION_NAME}",
                            color = Color(0xFF22D3EE),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.2.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "Performance Command Center",
                            color = Color(0xFFE5E9FF),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Surface(
                        color = Color(0xFF5B21B6).copy(alpha = 0.65f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, Color(0xFFA78BFA).copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = "$activeMode",
                            color = Color(0xFFEDE9FE),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // 3-stat metric strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricTile("RENDERER", rendererLabel, Color(0xFF22D3EE), Modifier.weight(1f))
                    MetricTile("SCALE", "${currentScale}%", Color(0xFFF472B6), Modifier.weight(0.7f))
                    MetricTile("HEAP RAM", "${currentRam}MB", Color(0xFFA78BFA), Modifier.weight(0.85f))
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
            }
        }
    }

    private fun abyssQuickStudioCard() = SystemCard(id = "system_abyss_quick_studio") {
        val context = LocalContext.current
        val importer = LocalAbyssModpackImporter.current
        val activeFx = LauncherSettings.abyssParticleEffect.state
        val activeCape = LauncherSettings.abyssCapePreset.state

        val fxCycle = listOf(
            AbyssParticleEffect.ABYSS_EMBERS,
            AbyssParticleEffect.STARFIELD,
            AbyssParticleEffect.SNOW,
            AbyssParticleEffect.RAIN,
            AbyssParticleEffect.FIREFLIES,
            AbyssParticleEffect.FIREWORKS,
            AbyssParticleEffect.BAT_SWARM,
            AbyssParticleEffect.HEARTS,
            AbyssParticleEffect.OFF
        )
        val capeCycle = listOf(
            AbyssCapePreset.ABYSS_VOID,
            AbyssCapePreset.NEON_RIFT,
            AbyssCapePreset.CYBER_CYAN,
            AbyssCapePreset.CRIMSON_CORE,
            AbyssCapePreset.EMERALD_PULSE,
            AbyssCapePreset.NONE
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0B0F1E).copy(alpha = 0.88f))
                .border(1.dp, Color(0xFF252D4F), RoundedCornerShape(18.dp))
                .padding(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionPill(
                        label = "BG ANIMATION",
                        value = activeFx.label,
                        accent = Color(0xFFA78BFA),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val idx = fxCycle.indexOf(activeFx)
                            val next = fxCycle[(idx + 1) % fxCycle.size]
                            LauncherSettings.abyssParticleEffect.save(next)
                            LauncherSettings.launcherFestivalEffects.save(next != AbyssParticleEffect.OFF)
                        }
                    )
                    QuickActionPill(
                        label = "3D CAPE",
                        value = activeCape.label,
                        accent = Color(0xFF22D3EE),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val idx = capeCycle.indexOf(activeCape)
                            val next = capeCycle[(idx + 1) % capeCycle.size]
                            AbyssCapeManager.applyPreset(context, next)
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                    text = "ABYSS PACK ${pack.mcVersion}",
                                    color = Color(0xFFCFFAFE),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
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
    private fun MetricTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF060812).copy(alpha = 0.72f))
                .border(1.dp, Color(0xFF252D4F), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Text(
                text = label,
                color = Color(0xFF8390B8),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
            Text(
                text = value,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                maxLines = 1
            )
        }
    }

    @Composable
    private fun QuickActionPill(
        label: String,
        value: String,
        accent: Color,
        modifier: Modifier = Modifier,
        onClick: () -> Unit
    ) {
        Surface(
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick),
            color = accent.copy(alpha = 0.14f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(label, color = Color(0xFF9AA5CC), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                    Text(value, color = Color(0xFFE5E9FF), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
                Text("↻", color = accent, fontSize = 14.sp, fontWeight = FontWeight.Black)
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
            color = if (selected) accent.copy(alpha = 0.24f) else Color(0xFF060812).copy(alpha = 0.65f),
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
