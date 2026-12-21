# Pip-Boy Pixelated

A client-side Fabric mod for **Minecraft Java 26.1.2** (Java 25). It is an original, chunky-pixel retro terminal inspired by the gameplay role of the Pip-Boy. It does not contain Fallout artwork, fonts, models, sounds, music, or other game assets.

**PIP = Person Information Processor.**

> Inspired by the Pip-Boy from the Fallout series. Not affiliated with or endorsed by Bethesda Softworks, ZeniMax Media or Microsoft. Fallout and Pip-Boy are trademarks of their respective owners. This mod contains no Fallout assets.

## Build and install

- Requires Minecraft **26.1.2**, Fabric Loader **0.19.5+**, Fabric API **0.155.3+26.1.2**, and Java **25**.
- Build with JDK 25 and Gradle 9.9.4: `cd pipboy-pixelated && gradle clean build`.
- Install the compiled mod JAR from `pipboy-pixelated/build/libs/` into the instance's `mods/` directory.
- The mod is client-only. It does not need to be installed on a multiplayer server.

## Controls

- **P** opens the full Pip-Boy interface.
- **Left Alt (hold)** shows the compact peek overlay.
- **Ctrl+K** opens global tab/game navigation.
- Mouse, number keys, Q/E and the mouse wheel navigate tabs. The P and Left Alt bindings can be changed in Minecraft's Controls menu.

## Implemented in this beta

- Pixel-art theme foundation, integer-scaled rendering, reusable widgets, boot/shutdown transitions, sound effects, four theme presets and a widget showcase.
- STAT dashboard with live health, hunger, saturation, air, XP, coordinates, dimension, held-item and armor-durability information.
- ITEMS registry browser with asynchronous indexing, search prefixes and local favourites.
- ENCHANTS reference pages and held-item identity/details.
- MAP coordinate view with local persistent waypoints, tracking and deletion.
- DATA notes, task list and local activity log, stored in `config/pipboy_pixelated.json`.
- RADIO library scan for user-provided OGG/MP3 files under `.minecraft/pipboy_pixelated/music/`. Selecting a track opens it with the operating system's associated player.
- GUIDE chapters for common Minecraft mechanics.
- ARCADE with Block Breakers, Vault Hacker, Creeper Dash and Redstone Relay; scores and playtime are saved locally.
- Danger LED scan (toggleable), a configurable hold-to-peek overlay, scanline and reduced-motion options.
- Original synthesized UI sound effects. Resource-pack-compatible assets are under `assets/pipboy_pixelated/`.

## Known limitations

This is a **beta build, not the finished implementation of every feature in the full design specification**. In particular:

- The wrist-mounted 3D model, arm raise/check-wrist animation, animated player-skin display, inventory mini-panel and other-player LOD rendering are not implemented.
- RADIO currently indexes local files and opens the selected track in an external player. In-game OGG/MP3 streaming, cover-art decoding, timed lyrics and lyric editing are not implemented.
- ITEMS currently provides registry browsing and favourites; recipe layouts, obtain/drop sources, used-in search, recipe trees and item comparison are not implemented.
- ENCHANTS is a guide and held-item information panel, not a complete enchantment registry/planner.
- MAP is a coordinate-grid overview with waypoints, not a rendered explored-terrain map.
- DATA supports simple note titles, tasks and log entries; rich-text editing, folders, nested tasks, templates, import/export and backup management are not implemented.
- CRT shader effects, full glitch/overload/hack/reboot sequences, and full in-world device model variants are not implemented.
- Redstone Relay currently uses generated routing boards rather than forty individually authored handcrafted levels. The other games also remain early gameplay implementations.

The build passing CI confirms Java compilation and packaging. It does not replace in-game testing. Please report any new crash report or unexpected behavior with the exact mod JAR and Minecraft version.

## User music and lyrics

Place music you have the right to use in `.minecraft/pipboy_pixelated/music/`, then use **Rescan** in RADIO. Files are not downloaded by the mod. In this beta, playback is handed to your operating system's default audio player. Lyrics, embedded tags and cover art are not currently parsed or displayed.

## Resource-pack overrides and credits

All custom assets are placed in resource-pack-compatible paths under `assets/pipboy_pixelated/`. Preserve the icon atlas cell order described in `gfx/Icon.java` when replacing the atlas. See [CREDITS.md](CREDITS.md) for asset and library licenses.


## Wrist device (0.4.0-beta2)

The device is an original low-poly Minecraft-style forearm computer built from cuboids and a custom 64x64 pixel texture. Press **P** to raise the wrist, look down toward its display, then open the full screen. Closing the UI lowers the arm again. The wrist pose is supported in first person (pixel-art close-up overlay) and third person (animated avatar arm with the 3D cuff). In **SETTINGS > DEVICE**, toggle the device, first-person check, third-person pose, and left/right arm placement. It is client-side: it does not need server installation.

## Radio
Put your own music in `<game dir>/pipboy_pixelated/music/` (`.ogg`, `.mp3`, `.wav`; each sub-folder becomes a station). Only add music you have the right to use. Covers: a same-name image, embedded art, then `cover.png`/`folder.jpg`. This mod does not include or download music or lyrics.

## Lyrics
Put a `.lrc` or `.txt` file with the same name as your song in the same folder (`song.mp3` and `song.lrc`), or in a `lyrics` sub-folder. Embedded lyrics are also read. This mod doesn't include or download lyrics.
