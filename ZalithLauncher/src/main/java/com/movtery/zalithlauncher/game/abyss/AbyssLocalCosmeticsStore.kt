/*
 * Abyss Launcher — Built-In 72 FREE 3D Cosmetics Catalog & Offline Persistence (Android)
 * Matches AbyssLauncher-PC & AbyssWardrobeMod v1.7.0 IDs 1:1 so equipped items render LIVE in-game!
 * Created by Abhay (@Abhayni) — License: GPL-3.0
 */

package com.movtery.zalithlauncher.game.abyss

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object AbyssLocalCosmeticsStore {
    private const val PREFS = "abyss_cosmetics_v1"
    private const val KEY_EQUIPPED = "equipped_json"
    private const val KEY_FAVS = "favorites_json"
    private const val KEY_REMOTE_URL = "portal_url"
    private const val KEY_SESSION_TOKEN = "session_token"
    private const val KEY_SESSION_UID = "session_uid"
    private const val KEY_SESSION_USERNAME = "session_username"
    private const val KEY_SESSION_ABYSS_ID = "session_abyss_id"
    private const val KEY_SESSION_EMAIL = "session_email"

    const val DEFAULT_PORTAL_URL = "https://pxevwfkhrlesfsllsoqm.supabase.co/functions/v1/abyss-api"
    const val DEFAULT_WEB_URL = "https://abhayni.github.io/abyss-accounts/"
    const val LEGACY_CLOUD_RUN_URL = "https://abyss-launcher.cloud.run"
    const val LEGACY_SUPABASE_API_URL = "https://pxevwfkhrlesfsllsoqm.supabase.co/functions/v1/abyss-api"
    const val DEFAULT_SUPABASE_URL = "https://pxevwfkhrlesfsllsoqm.supabase.co"
    const val DEFAULT_SUPABASE_PUBLISHABLE_KEY = "sb_publishable_FD16I_-Chtq84rw60nj4lA_KmvRSwex"

    data class SavedSession(
        val token: String,
        val userId: String,
        val username: String,
        val abyssId: String,
        val email: String
    )

    val CATALOG: List<SocialCosmetic> = listOf(
        // CAPES (12)
        SocialCosmetic("cape_abyss_vortex", "Abyss Vortex Cape", "cape", "cape", "legendary", 0, true, listOf("#1a0810", "#d22a16", "#fff08c"), "Molten swirling crimson-orange vortex cape rendered in-game."),
        SocialCosmetic("cape_abyss_void", "Abyss Void Pulse Cape", "cape", "cape", "epic", 0, true, listOf("#0d0618", "#7E22CE", "#00E5FF"), "Signature obsidian cape with electric-blue edge glow."),
        SocialCosmetic("cape_blood_moon", "Blood Moon Eclipse Cape", "cape", "cape", "mythic", 0, true, listOf("#1a040a", "#e11d48", "#fda4af"), "Midnight crimson cape stamped with a glowing crescent blood moon."),
        SocialCosmetic("cape_galaxy_rift", "Galaxy Rift Star Cape", "cape", "cape", "mythic", 0, true, listOf("#0c0424", "#7c3aed", "#22d3ee"), "Deep-space starfield cloak split by a neon cosmic rift."),
        SocialCosmetic("cape_glacier_frost", "Glacier Frost Cape", "cape", "cape", "legendary", 0, true, listOf("#082f49", "#0284c7", "#e0f2fe"), "Sub-zero crystalline cloak shining with diamond frost."),
        SocialCosmetic("cape_sakura_bloom", "Sakura Blossom Cape", "cape", "cape", "epic", 0, true, listOf("#2e0b22", "#be185d", "#fbcfe8"), "Drifting cherry-blossom petals over midnight plum silk."),
        SocialCosmetic("cape_toxic_neon", "Toxic Bio-Neon Cape", "cape", "cape", "epic", 0, true, listOf("#05170d", "#16a34a", "#bef264"), "Acid-green neon bio-waves pulsing along obsidian cloth."),
        SocialCosmetic("cape_royal_gold", "Royal Sovereign Gold Cape", "cape", "cape", "legendary", 0, true, listOf("#1c140a", "#d97706", "#fde047"), "Imperial gold-trimmed cloak with gleaming diamond emblem."),
        SocialCosmetic("cape_magma_phoenix", "Magma Phoenix Cape", "cape", "cape", "mythic", 0, true, listOf("#2b0b08", "#ff5722", "#fbbf24"), "Rising molten embers & golden phoenix crest."),
        SocialCosmetic("cape_obsidian_rift", "Obsidian Blood Rift Cape", "cape", "cape", "epic", 0, true, listOf("#110709", "#dc2626", "#fb7185"), "Dark cracked obsidian cape glowing crimson from within."),
        SocialCosmetic("cape_cosmic_nebula", "Cosmic Nebula Cape", "cape", "cape", "legendary", 0, true, listOf("#1E1B4B", "#A855F7", "#38BDF8"), "Animated starfield drift cape with violet nebula bands."),
        SocialCosmetic("cape_electric_dragon", "Electric Dragon Cape", "cape", "cape", "mythic", 0, true, listOf("#090D1A", "#22D3EE", "#C084FC"), "Crackling cyan lightning crest across midnight silk."),

        // WINGS (17 — ALL 3D FLAPPING IN-GAME!)
        SocialCosmetic("wings_magma_inferno", "Inferno Dragon Wings", "dragon_wings", "wings", "mythic", 0, true, listOf("#220908", "#ff5722", "#fbbf24"), "3D blazing dragon wings that flap faster when gliding."),
        SocialCosmetic("wings_dragon_abyss", "Abyss Dragon Wings", "dragon_wings", "wings", "mythic", 0, true, listOf("#0F0720", "#9333EA", "#00E5FF"), "3D obsidian dragon wings with cyan plasma veins."),
        SocialCosmetic("wings_angel_seraph", "Celestial Angel Wings", "angel_wings", "wings", "legendary", 0, true, listOf("#E0F2FE", "#38BDF8", "#C084FC"), "3D feathered angel wings that gently glide in-game."),
        SocialCosmetic("wings_demon_void", "Void Demon Wings", "demon_wings", "wings", "epic", 0, true, listOf("#1A0618", "#E11D48", "#A855F7"), "3D horned demon wings pulsing crimson-violet."),
        SocialCosmetic("wings_cyber_valkyrie", "Cyber Valkyrie Wings", "cyber_wings", "wings", "legendary", 0, true, listOf("#0c192c", "#f97316", "#fde047"), "3D blade wings built for PvP legends."),
        SocialCosmetic("wings_phoenix_flare", "Phoenix Flare Wings", "dragon_wings", "wings", "mythic", 0, true, listOf("#3b0d0a", "#fb923c", "#fef08a"), "Multi-bone solar phoenix wings radiating fire plumes."),
        SocialCosmetic("wings_shadow_eclipse", "Shadow Eclipse Wings", "demon_wings", "wings", "legendary", 0, true, listOf("#090612", "#312e81", "#a855f7"), "Dark eclipse wings pulsing with violet void energy."),
        SocialCosmetic("wings_ice_frostbite", "Ice Frostbite Wings", "angel_wings", "wings", "epic", 0, true, listOf("#0c2238", "#38bdf8", "#e0f2fe"), "Crystalline glacier wings shimmering with frost."),
        SocialCosmetic("wings_galaxy_rift", "Galaxy Rift Wings", "dragon_wings", "wings", "mythic", 0, true, listOf("#120a2a", "#7c3aed", "#38bdf8"), "Cosmic starfield wings tearing open the Abyss rift."),
        SocialCosmetic("wings_nether_wyrm", "Nether Wyrm Wings", "demon_wings", "wings", "epic", 0, true, listOf("#230808", "#dc2626", "#f97316"), "Forged nether dragon wings dripping magma sparks."),
        SocialCosmetic("wings_ender_sovereign", "Ender Sovereign Wings", "dragon_wings", "wings", "legendary", 0, true, listOf("#0b0614", "#9333ea", "#f472b6"), "Royal End-forged wings with magenta energy veins."),
        SocialCosmetic("wings_crystal_prism", "Crystal Prism Wings", "angel_wings", "wings", "rare", 0, true, listOf("#102030", "#22d3ee", "#f0abfc"), "Refractive prism wings casting neon highlights."),
        SocialCosmetic("wings_sakura_blossom", "Sakura Blossom Wings", "angel_wings", "wings", "legendary", 0, true, listOf("#3b0d24", "#f472b6", "#fce7f3"), "Layered pink petal wings drifting gently in-game."),
        SocialCosmetic("wings_toxic_venom", "Toxic Venom Wings", "demon_wings", "wings", "epic", 0, true, listOf("#061a0e", "#22c55e", "#bef264"), "Acid-veined bio-dragon wings glowing neon lime."),
        SocialCosmetic("wings_blood_moon", "Blood Moon Bat Wings", "demon_wings", "wings", "mythic", 0, true, listOf("#1a0408", "#e11d48", "#fda4af"), "Razor-spined crimson bat wings forged under a blood moon."),
        SocialCosmetic("wings_mechanical_gear", "Mechanical Chrono Wings", "cyber_wings", "wings", "legendary", 0, true, listOf("#111827", "#d97706", "#fde047"), "Heavy brass-and-steel clockwork thruster wings."),
        SocialCosmetic("wings_butterfly_aurora", "Aurora Butterfly Wings", "angel_wings", "wings", "mythic", 0, true, listOf("#0b1d2e", "#0d9488", "#fde68a"), "Iridescent teal-violet butterfly wings with gold shimmer."),

        // BACK (4 — 3D IN-GAME!)
        SocialCosmetic("back_void_katana", "Void Rift Twin Katana", "katana", "back", "mythic", 0, true, listOf("#14090c", "#ef4444", "#fbbf24"), "3D crossed glowing twin katanas strapped across your back."),
        SocialCosmetic("back_abyss_scythe", "Crimson Abyss Scythe", "katana", "back", "mythic", 0, true, listOf("#1e1b2e", "#e11d48", "#fde047"), "Massive curved glowing war scythe strapped across your back."),
        SocialCosmetic("back_inferno_jetpack", "Inferno Thruster Jetpack", "katana", "back", "legendary", 0, true, listOf("#1e293b", "#f97316", "#fef08a"), "Twin-barrel plasma jetpack with animated exhaust cones."),
        SocialCosmetic("back_dragon_pack", "Abyss Dragon Backpack", "katana", "back", "epic", 0, true, listOf("#18101c", "#f97316", "#fbbf24"), "Armored voxel dragon pack strapped across your back."),

        // HEAD & FACE (11 — 3D IN-GAME!)
        SocialCosmetic("hat_solar_halo", "Magma Halo Aura", "hat", "head", "legendary", 0, true, listOf("#2b1305", "#f97316", "#fde047"), "3D rotating multi-ring molten halo with 8 rune shards."),
        SocialCosmetic("hat_angel_halo", "Celestial Angel Halo", "hat", "head", "epic", 0, true, listOf("#1e1b2e", "#fde047", "#ffffff"), "Pure radiant multi-ring halo orbiting your head."),
        SocialCosmetic("hat_magma_horns", "Shadow Horns", "hat", "head", "epic", 0, true, listOf("#170908", "#463856", "#7c3aed"), "5-segment curved dark obsidian pixel horns."),
        SocialCosmetic("hat_nether_horns", "Nether Lord Horns", "hat", "head", "mythic", 0, true, listOf("#1e0707", "#ef4444", "#fde047"), "Massive ribbed netherite horns cracked with lava."),
        SocialCosmetic("hat_cyber_crown", "Cyber Sovereign Crown", "hat", "head", "legendary", 0, true, listOf("#1c140a", "#fbbf24", "#00E5FF"), "3D rotating sovereign golden crown above your head."),
        SocialCosmetic("hat_ice_crown", "Glacier Ice Crown", "hat", "head", "legendary", 0, true, listOf("#0c2238", "#38bdf8", "#ffffff"), "Floating crystalline ice crown above your head."),
        SocialCosmetic("hat_wizard_abyss", "Abyss Archmage Hat", "hat", "head", "epic", 0, true, listOf("#1e1033", "#a855f7", "#fbbf24"), "Pointed arcane wizard hat with glowing gold band."),
        SocialCosmetic("hat_neko_ears", "Sakura Neko Ears", "hat", "head", "rare", 0, true, listOf("#1f1624", "#f472b6", "#fbcfe8"), "Cute glowing cat ears angled atop your head."),
        SocialCosmetic("mask_oni_demon", "Crimson Oni Demon Mask", "mask", "face", "mythic", 0, true, listOf("#1f070c", "#dc2626", "#fde047"), "Fierce fanged samurai Oni mask on your face in-game."),
        SocialCosmetic("mask_void_kitsune", "Void Kitsune Mask", "mask", "face", "epic", 0, true, listOf("#1a0b1e", "#ec4899", "#00E5FF"), "3D spirit kitsune mask with glowing neon accents."),
        SocialCosmetic("visor_cyber_neo", "Neon Cyber Visor", "mask", "face", "legendary", 0, true, listOf("#0f172a", "#00e5ff", "#a855f7"), "Glowing wrap-around sci-fi HUD visor glasses in-game."),

        // PETS (9 — 3D ORBITING & FLAPPING IN-GAME!)
        SocialCosmetic("pet_mini_phoenix", "Ember Phoenix Pet", "shoulder_pet", "shoulder_pet", "legendary", 0, true, listOf("#260a08", "#ff6b2b", "#fde047"), "3D voxel fiery phoenix with crest & flame tail."),
        SocialCosmetic("pet_shoulder_dragon", "Mini Ender Dragon", "shoulder_pet", "shoulder_pet", "legendary", 0, true, listOf("#09090B", "#A855F7", "#EC4899"), "3D flapping mini Ender dragon companion."),
        SocialCosmetic("pet_shadow_wolf", "Abyss Shadow Wolf", "shoulder_pet", "shoulder_pet", "epic", 0, true, listOf("#0e0d16", "#7c3aed", "#22d3ee"), "3D glowing shadow wolf orbiting beside you."),
        SocialCosmetic("pet_floating_wisp", "Abyss Star Wisp", "floating_pet", "floating_pet", "rare", 0, true, listOf("#101c30", "#00E5FF", "#FFFFFF"), "3D orbiting cosmic energy orb with glowing ring."),
        SocialCosmetic("pet_mini_spirit", "Floating Abyss Spirit", "floating_pet", "floating_pet", "rare", 0, true, listOf("#0c1c30", "#38bdf8", "#e0f2fe"), "Loyal glowing floating spirit companion."),
        SocialCosmetic("pet_mini_bee", "Golden Ember Bee", "floating_pet", "floating_pet", "rare", 0, true, listOf("#291808", "#f59e0b", "#fef08a"), "Cute buzzing golden bee orbiting your shoulder."),
        SocialCosmetic("pet_cyber_robot", "Mini Cyber Drone Bot", "floating_pet", "floating_pet", "legendary", 0, true, listOf("#1e293b", "#38bdf8", "#f97316"), "Hovering mech drone with glowing visor & thruster."),
        SocialCosmetic("pet_baby_slime", "Glowing Baby Slime", "shoulder_pet", "shoulder_pet", "rare", 0, true, listOf("#14532d", "#4ade80", "#dcfce7"), "Bouncing emerald slime cube riding beside you."),
        SocialCosmetic("pet_mini_bat", "Vampire Shadow Bat", "floating_pet", "floating_pet", "epic", 0, true, listOf("#181024", "#a855f7", "#f43f5e"), "Rapid-flapping night bat with glowing crimson eyes."),
        SocialCosmetic("pet_magical_fox", "Ember Spirit Fox", "shoulder_pet", "shoulder_pet", "legendary", 0, true, listOf("#9a3412", "#fb923c", "#fff7ed"), "Fluffy glowing spirit fox with wagging tail."),

        // AURAS (6)
        SocialCosmetic("aura_infernal_core", "Infernal Core Aura", "aura", "aura", "mythic", 0, true, listOf("#2b0907", "#ff5722", "#fbbf24"), "Swirling molten magma particles orbiting around you."),
        SocialCosmetic("aura_electric_storm", "Electric Storm Aura", "aura", "aura", "mythic", 0, true, listOf("#091224", "#00E5FF", "#A855F7"), "Swirling electric-blue plasma sparks."),
        SocialCosmetic("aura_shadow_storm", "Abyss Shadow Aura", "aura", "aura", "legendary", 0, true, listOf("#0e0618", "#7c3aed", "#f43f5e"), "Dark swirling portal vortex orbiting your player."),
        SocialCosmetic("aura_ice_blizzard", "Frost Blizzard Aura", "aura", "aura", "legendary", 0, true, listOf("#082f49", "#38bdf8", "#e0f2fe"), "Swirling icy wind rings & snowflakes."),
        SocialCosmetic("aura_sakura_vortex", "Sakura Petal Aura", "aura", "aura", "epic", 0, true, listOf("#3b0d24", "#f472b6", "#fce7f3"), "Spiral vortex of cherry blossom petals."),
        SocialCosmetic("aura_toxic_surge", "Toxic Acid Aura", "aura", "aura", "epic", 0, true, listOf("#052010", "#22c55e", "#bef264"), "Radioactive lime energy rings around your feet."),

        // TRAILS (6)
        SocialCosmetic("trail_lava_steps", "Lava Trail", "footstep_trail", "trail", "epic", 0, true, listOf("#1e0907", "#ff5722", "#fbbf24"), "Leaves blazing molten lava & flame footprints."),
        SocialCosmetic("trail_neon_steps", "Neon Cyber Footsteps", "footstep_trail", "trail", "epic", 0, true, listOf("#09101f", "#00E5FF", "#A855F7"), "Leaves glowing soul-fire cyan footprints."),
        SocialCosmetic("trail_soul_steps", "Soul Fire Footsteps", "footstep_trail", "trail", "epic", 0, true, listOf("#071822", "#22d3ee", "#e0f2fe"), "Leaves eerie cyan soul-flame footprints."),
        SocialCosmetic("trail_sakura_steps", "Sakura Petal Trail", "footstep_trail", "trail", "rare", 0, true, listOf("#3b0d24", "#f472b6", "#fce7f3"), "Scatters cherry blossom petals behind every step."),
        SocialCosmetic("trail_frost_steps", "Glacier Frost Trail", "footstep_trail", "trail", "epic", 0, true, listOf("#082f49", "#38bdf8", "#ffffff"), "Freezes glowing snowflake sparks as you walk."),
        SocialCosmetic("trail_galaxy_steps", "Galaxy Starlight Trail", "footstep_trail", "trail", "mythic", 0, true, listOf("#0c0424", "#7c3aed", "#22d3ee"), "Leaves a trail of floating nebula stars behind you."),

        // PARTICLES (3)
        SocialCosmetic("particles_void_sparks", "Void Starlight Sparks", "particles", "particles", "rare", 0, true, listOf("#1a0b2e", "#A855F7", "#38BDF8"), "Floating rising end-rod starlight sparks."),
        SocialCosmetic("particles_sakura_petals", "Drifting Sakura Petals", "particles", "particles", "rare", 0, true, listOf("#3b0d24", "#f472b6", "#fbcfe8"), "Soft cherry blossoms drifting peacefully."),
        SocialCosmetic("particles_frost_snow", "Winter Frost Snow", "particles", "particles", "common", 0, true, listOf("#0c2238", "#7dd3fc", "#ffffff"), "Shimmering snowflakes swirling around you."),

        // NAME TAG & EMOTES (3)
        SocialCosmetic("nametag_abyss_glow", "Abyss Gradient Name Tag", "name_tag", "name_tag", "rare", 0, true, listOf("#1e0c0d", "#ff6b2b", "#fbbf24"), "Molten orange-gold glowing name tag."),
        SocialCosmetic("emote_cosmic_wave", "Cosmic Wave Emote", "emote", "emote", "common", 0, true, listOf("#181024", "#38BDF8", "#A855F7"), "Friendly wave emote (in-game [B] wheel)."),
        SocialCosmetic("emote_void_backflip", "Void Backflip Emote", "emote", "emote", "epic", 0, true, listOf("#1e0c18", "#ff6b2b", "#fbbf24"), "Zero-gravity backflip emote (in-game [B] wheel).")
    )

    fun loadEquipped(context: Context): Map<String, String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_EQUIPPED, null)
            ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { k ->
                    val v = obj.optString(k)
                    if (v.isNotBlank()) put(k, v)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun saveEquipped(context: Context, equipped: Map<String, String>) {
        val obj = JSONObject()
        equipped.forEach { (k, v) -> if (v.isNotBlank()) obj.put(k, v) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_EQUIPPED, obj.toString()).apply()
    }

    fun toggleEquip(context: Context, slot: String, cosmeticId: String): Map<String, String> {
        val cur = loadEquipped(context).toMutableMap()
        if (cur[slot] == cosmeticId) cur.remove(slot) else cur[slot] = cosmeticId
        saveEquipped(context, cur)
        return cur
    }

    fun loadFavorites(context: Context): Set<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_FAVS, null)
            ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet { for (i in 0 until arr.length()) add(arr.optString(i)) }
        }.getOrDefault(emptySet())
    }

    fun toggleFavorite(context: Context, cosmeticId: String): Set<String> {
        val cur = loadFavorites(context).toMutableSet()
        if (!cur.add(cosmeticId)) cur.remove(cosmeticId)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_FAVS, JSONArray(cur.toList()).toString()).apply()
        return cur
    }

    fun clearAllEquipped(context: Context) {
        saveEquipped(context, emptyMap())
    }

    fun getPortalUrl(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_REMOTE_URL, null)?.trim()?.trimEnd('/')
        if (saved.isNullOrBlank() || saved.equals(LEGACY_CLOUD_RUN_URL, ignoreCase = true)) {
            if (!saved.isNullOrBlank()) {
                prefs.edit().putString(KEY_REMOTE_URL, DEFAULT_PORTAL_URL).apply()
            }
            return DEFAULT_PORTAL_URL
        }
        return saved
    }

    fun setPortalUrl(context: Context, url: String) {
        val clean = url.trim().trimEnd('/').ifEmpty { DEFAULT_PORTAL_URL }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_REMOTE_URL, clean).apply()
    }

    fun saveSession(
        context: Context,
        token: String,
        userId: String = "",
        username: String = "",
        abyssId: String = "",
        email: String = ""
    ) {
        val clean = token.trim()
        if (clean.isEmpty()) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_SESSION_TOKEN, clean)
            .putString(KEY_SESSION_UID, userId.trim())
            .putString(KEY_SESSION_USERNAME, username.trim())
            .putString(KEY_SESSION_ABYSS_ID, abyssId.trim())
            .putString(KEY_SESSION_EMAIL, email.trim())
            .apply()
    }

    fun loadSessionToken(context: Context): String? {
        val tok = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SESSION_TOKEN, null)?.trim()
        return if (tok.isNullOrBlank()) null else tok
    }

    fun loadSession(context: Context): SavedSession? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val tok = prefs.getString(KEY_SESSION_TOKEN, null)?.trim().orEmpty()
        if (tok.isEmpty()) return null
        return SavedSession(
            token = tok,
            userId = prefs.getString(KEY_SESSION_UID, "").orEmpty(),
            username = prefs.getString(KEY_SESSION_USERNAME, "").orEmpty(),
            abyssId = prefs.getString(KEY_SESSION_ABYSS_ID, "").orEmpty(),
            email = prefs.getString(KEY_SESSION_EMAIL, "").orEmpty()
        )
    }

    fun clearSession(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove(KEY_SESSION_TOKEN)
            .remove(KEY_SESSION_UID)
            .remove(KEY_SESSION_USERNAME)
            .remove(KEY_SESSION_ABYSS_ID)
            .remove(KEY_SESSION_EMAIL)
            .apply()
    }
}
