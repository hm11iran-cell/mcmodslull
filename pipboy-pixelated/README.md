# Pip-Boy Pixelated (Stage 0)

Client-side Fabric mod for **Minecraft 26.1.2** (Java 25). A retro-terminal wrist computer in chunky pixel art.
**PIP = Person Information Processor.**

> Inspired by the Pip-Boy from the Fallout series. Not affiliated with or endorsed by Bethesda Softworks, ZeniMax Media or Microsoft. Fallout and Pip-Boy are trademarks of their respective owners. This mod contains no Fallout assets.

## Stage 0 contents
Theme and art foundation only: shared `Theme` class (4 presets), original pixel font, original 8x8 icon atlas,
procedural 9-slice pixel frames, integer-scaled `Canvas`, and a widget showcase screen (key **P**).

## Build
Needs JDK 25. `cd pipboy-pixelated && gradle build` (Gradle 9.x). CI: `.github/workflows/pipboy-pixelated.yml` uploads the jar.
Install: drop the jar from `build/libs/` into `mods/` with Fabric Loader 0.19.5+ and Fabric API 0.155.3+26.1.2.

## Resource-pack overrides
Everything lives under `assets/pipboy_pixelated/`: `font/terminal.png`, `font/terminal.json`, `textures/gui/icons.png`, `lang/*.json`.
Replace any of them in a resource pack. The icon atlas must keep the same cell order (see `gfx/Icon.java`).

## Music, covers, lyrics (later stages)
Put `.ogg`/`.mp3` files in `.minecraft/pipboy_pixelated/music/`. Put a `.lrc` or `.txt` file with the same name as your song in the same folder
(`song.mp3` and `song.lrc`). Embedded lyrics are also read. This mod doesn't include or download lyrics or music.
Only add music you have the right to use.
