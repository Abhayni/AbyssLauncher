package com.movtery.zalithlauncher.ui.screens.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.abyss.AbyssModpackHelper
import com.movtery.zalithlauncher.setting.AbyssBackgroundPreset
import com.movtery.zalithlauncher.setting.AbyssCapePreset
import com.movtery.zalithlauncher.setting.AbyssParticleEffect
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.viewmodel.ModpackImportViewModel

@Composable
fun AbyssQuickStudioDialog(
    modpackImportViewModel: ModpackImportViewModel?,
    onDismiss: () -> Unit,
    onOpenFullSettings: () -> Unit
) {
    val context = LocalContext.current
    val cyan = Color(0xFF22D3EE)
    val glassBg = Color(0xEE0B1322)

    val activeParticle = LauncherSettings.abyssParticleEffect.state
    val activeBg = LauncherSettings.abyssBackgroundPreset.state
    val activeCape = LauncherSettings.abyssCapePreset.state
    val showCape = LauncherSettings.abyssShowCapeOnHome.state
    val charAnim = LauncherSettings.abyssCharacterAnimation.state
    val capeAnim = LauncherSettings.abyssCapeAnimation.state

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .heightIn(max = 520.dp),
            shape = RoundedCornerShape(22.dp),
            color = glassBg,
            border = BorderStroke(1.dp, Color(0x38FFFFFF))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Abyss Quick Studio",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFF8FAFC)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0x2822D3EE))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "v3.0",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = cyan
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Close",
                            tint = Color(0xFFCBD5E1)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Wallpaper / Backdrop Preset
                    StudioSectionTitle("Backdrop Wallpaper")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AbyssBackgroundPreset.entries.forEach { preset ->
                            val selected = preset == activeBg
                            val gradient = when (preset) {
                                AbyssBackgroundPreset.ABYSS_SPACE -> listOf(Color(0xFF0A1D35), Color(0xFF22D3EE))
                                AbyssBackgroundPreset.ABYSS_VOID -> listOf(Color(0xFF4C1D95), Color(0xFF0E7490))
                                AbyssBackgroundPreset.NEON_RIFT -> listOf(Color(0xFF7E22CE), Color(0xFFBE185D))
                                AbyssBackgroundPreset.CYBER_CYAN -> listOf(Color(0xFF0891B2), Color(0xFF060812))
                                AbyssBackgroundPreset.MIDNIGHT_NEBULA -> listOf(Color(0xFF4338CA), Color(0xFF6D28D9))
                                AbyssBackgroundPreset.OLED_BLACK -> listOf(Color(0xFF050505), Color(0xFF18181B))
                            }
                            Column(
                                modifier = Modifier
                                    .width(74.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) cyan else Color(0x28FFFFFF),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { LauncherSettings.abyssBackgroundPreset.save(preset) }
                                    .padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Brush.linearGradient(gradient))
                                )
                                Text(
                                    text = preset.label.substringBefore(" "),
                                    fontSize = 10.sp,
                                    color = if (selected) cyan else Color(0xFFCBD5E1),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Background Particle Animation
                    StudioSectionTitle("Background Animation")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AbyssParticleEffect.entries.forEach { effect ->
                            StudioChip(
                                label = effect.label,
                                selected = activeParticle == effect,
                                onClick = {
                                    LauncherSettings.abyssParticleEffect.save(effect)
                                    LauncherSettings.launcherFestivalEffects.save(effect != AbyssParticleEffect.OFF)
                                }
                            )
                        }
                    }

                    // 3D Cape Preset
                    StudioSectionTitle("Abyss 3D Cape")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            AbyssCapePreset.ABYSS_VOID,
                            AbyssCapePreset.NEON_RIFT,
                            AbyssCapePreset.CYBER_CYAN,
                            AbyssCapePreset.CRIMSON_CORE,
                            AbyssCapePreset.EMERALD_PULSE,
                            AbyssCapePreset.NONE
                        ).forEach { cape ->
                            StudioChip(
                                label = cape.label,
                                selected = activeCape == cape,
                                onClick = {
                                    com.movtery.zalithlauncher.game.abyss.AbyssCapeManager.applyPreset(context, cape)
                                }
                            )
                        }
                    }

                    // Independent 3D Animation Toggles
                    StudioSectionTitle("3D Character & Cape Animation")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StudioTogglePill(
                            label = "Show Cape",
                            checked = showCape,
                            onCheckedChange = {
                                LauncherSettings.abyssShowCapeOnHome.save(it)
                                com.movtery.zalithlauncher.game.abyss.AbyssWardrobeSync.syncAllInstancesAsync(context)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        StudioTogglePill(
                            label = "Char Anim",
                            checked = charAnim,
                            onCheckedChange = { LauncherSettings.abyssCharacterAnimation.save(it) },
                            modifier = Modifier.weight(1f)
                        )
                        StudioTogglePill(
                            label = "Cape Anim",
                            checked = capeAnim,
                            onCheckedChange = { LauncherSettings.abyssCapeAnimation.save(it) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Abyss Core 15-Mod FPS Pack Quick Install
                    StudioSectionTitle("Abyss FPS Core Pack (15 Real Fabric Mods)")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AbyssModpackHelper.packs.forEach { pack ->
                            Button(
                                onClick = {
                                    AbyssModpackHelper.launchPackImport(context, modpackImportViewModel, pack)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0x2822D3EE),
                                    contentColor = Color(0xFFECFEFF)
                                ),
                                border = BorderStroke(1.dp, Color(0x5522D3EE))
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_download_2_filled),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = cyan
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "MC ${pack.mcVersion}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onOpenFullSettings) {
                        Text(
                            text = "Open Full Settings",
                            color = cyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(0xFF94A3B8),
        letterSpacing = 0.4.sp
    )
}

@Composable
private fun StudioChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val cyan = Color(0xFF22D3EE)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0x3322D3EE) else Color(0x18FFFFFF))
            .border(
                width = 1.dp,
                color = if (selected) cyan else Color(0x26FFFFFF),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color(0xFFECFEFF) else Color(0xFFCBD5E1),
            maxLines = 1
        )
    }
}

@Composable
private fun StudioTogglePill(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val cyan = Color(0xFF22D3EE)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x16FFFFFF))
            .border(1.dp, Color(if (checked) 0x5522D3EE else 0x22FFFFFF), RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = if (checked) Color(0xFFECFEFF) else Color(0xFF94A3B8),
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF06101B),
                checkedTrackColor = cyan,
                uncheckedThumbColor = Color(0xFF94A3B8),
                uncheckedTrackColor = Color(0xFF1E293B)
            )
        )
    }
}
