# Abyss Launcher

**Abyss Launcher** is a high-FPS Android Minecraft: Java Edition launcher created by **Abhay ([@Abhayni](https://github.com/Abhayni))**, featuring the custom **Abyss Void** theme, **Abyss Background Studio**, and baked-in maximum-FPS mobile defaults.

## Key Features
- **All Minecraft: Java Edition versions** (`1.0 → 1.21.x` + Snapshots) with bundled **JRE 8, JRE 17, JRE 21 & JRE 25 (`arm64-v8a`)**
- **Abyss Void Theme** — Deep obsidian `#060812`, Neon Violet `#A78BFA`, Bioluminescent Cyan `#22D3EE`, Plasma Magenta `#F472B6`
- **Abyss Background Studio** — Zero-overhead built-in backdrops (`Abyss Void`, `Neon Rift`, `Cyber Cyan`, `Nebula`, `OLED Off`) + custom image/video/blur/opacity
- **Home Abyss FPS Command Card** — 1-tap `ULTRA FPS` (60% · MG), `BALANCED` (75% · MG), and `VULKAN HD` (90% · Zink)
- **MAX-FPS Defaults Built-In**:
  - Default renderer: **MobileGlues (`opengles3_mobileglues`)**
  - **128MB GLSL shader cache** (reduced chunk/shader stutter)
  - Default **75% resolution scale** & **90/120/144Hz unlocked** (`VSync OFF`)
  - Smart Auto-RAM tiers (4GB → `1280MB`, 6GB → `1792MB`, 8GB → `2560MB`, 10GB+ → `4096MB`)
  - Low-stutter JVM flags (`-XX:+DisableExplicitGC -XX:MaxGCPauseMillis=35`)
  - Live **FPS + RAM** overlay ON by default
- **Mod Loaders & Tools**: Fabric, Forge, NeoForge, Quilt, OptiFine, Modrinth downloader, custom touch HUD editor, Terracotta multiplayer

## Credits & License
- **Creator & Customization:** Abhay ([@Abhayni](https://github.com/Abhayni))
- **Core Open-Source Engine:** Built on [ZalithLauncher 2](https://github.com/ZalithLauncher/ZalithLauncher2) by MovTery and contributors under **GPL-3.0** (`LICENSE`).