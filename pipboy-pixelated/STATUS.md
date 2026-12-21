# Pip-Boy Pixelated - status

Target: Minecraft Java 26.1.2, Fabric, Java 25. Base: Stage 2 (`stage2-rich-text`) plus Stage 3 below.

## Stage 3 - ITEMS (this drop)

| ID | Requirement | State |
|----|-------------|-------|
| IT-01 | Registry index built off the render thread, started on world join, released on disconnect | written, NOT run in game |
| IT-02 | Item icons in the list and detail (reflection bridge, text-initial fallback) | written, NOT run in game |
| IT-03 | Search with prefix lookup, `@mod`, `#category` / `#tag`, `$tooltip`, AND of several tokens, capped results | **tested** (data layer) |
| IT-04 | Filter chips (ALL, BLOCKS, TOOLS, COMBAT, FOOD, REDSTONE, BREWING, DECOR, MATERIALS, FAVORITES, RECENT) | filter logic **tested**, UI not run |
| IT-05 | Sort A-Z / Z-A / MOD / RECENT (saved in config) | **tested** (data layer) |
| IT-06 | Favorites (200), recents (30), pinned quick bar (10, right-click unpins) | written, NOT run in game |
| IT-07 | History back/forward (50), Backspace / Shift+Backspace | written, NOT run in game |
| IT-08 | Recipes read from game + mod data files: shaped, shapeless, transmute, smelting, blasting, smoking, campfire, stonecutting, smithing; old and new JSON formats | **tested** (data layer) |
| IT-09 | Tag ingredients cycle once a second and show the tag name on hover | written, NOT run in game |
| IT-10 | Cheapest-recipe badge, never follows compress/decompress loops | **tested** (data layer) |
| IT-11 | OBTAIN from loot tables: mining (with best tool from block tags), mob drops, chests, fishing, other; conditional drops marked | **tested** (data layer) |
| IT-12 | USED IN, with click-through to that recipe | **tested** (data layer), UI not run |
| IT-13 | INFO: stack size, durability, food, saturation, enchantability, tooltip lines, optional compare of two items | written, NOT run in game |
| IT-14 | CALC: raw materials for N items, optional "subtract my inventory" (re-read once a second, only while open), to-do export, copy list | calculator **tested**, UI not run |
| IT-15 | Copy registry ID, copy recipe as text | text formatter **tested**, clipboard not run |
| IT-16 | Session memory of query, chip, tab and last item | written, NOT run in game |

### Honest limits (shown in the UI where they apply)
* Recipes and loot come from the data files of the game jar and installed mods. World datapacks, modded machine recipes, brewing, villager trades and fuel values are **not** readable by a client and show as unknown.
* Category chips are rule based (item tags + block/food flags + names). They never hide an item from ALL.
* Rows are 20 px tall with a 16 px icon, not 24 px (a 24 px icon would need fractional scaling, which the art rules forbid).
* Everything is mixed with the existing hard-coded English strings; moving all UI text into `lang/en_us.json` is still open.

### Not done in Stage 3
* Custom item labels.
* Terminal-tinted item icons (optional in the spec).
* Item search inside the global Ctrl+K search.

## How it was verified
* `tools/run_items_tests.sh` compiles and runs the Minecraft-free data layer (`items/`): **124 checks, 0 failed**. Two deliberate code breaks were confirmed to make it fail.
* The Minecraft-facing files (`mc/`, `ItemsPage`, `IconList`, `Canvas`, `Toasts`, hooks) were compiled only against minimal stand-in classes, which checks my own types and syntax. They were **not** compiled against real Minecraft 26.1.2 and never launched.

## Unverified Minecraft calls (check these first if the build fails)
Direct: `new ItemStack(Item)`, `getHoverName`, `getMaxStackSize`, `isDamageableItem`, `getMaxDamage`, `BlockItem`, `Inventory.getContainerSize/getItem`, `BuiltInRegistries.ITEM.forEach/getKey`, `Component.translatable`, `FabricLoader.getAllMods`, `ModContainer.getRootPaths`, `ClientPlayConnectionEvents.JOIN/DISCONNECT`.
Reflection (degrades safely): item icon draw on `GuiGraphicsExtractor`, `ItemStack.getTooltipLines`, `DataComponents.FOOD` / `ENCHANTABLE`.
Unknown until run: whether the game jar's root path really exposes `data/` (the footer shows the recipe count; 0 means it does not).

## Earlier stages
Stage 0-2 as in the repo: theme, font, icons, frames, shell, GAMES hub, rich text editor. Stages 4-16 not started.

## Stage 4 — wrist model, label, LOD, tab dial (source only, NOT compiled or run in-game)

| ID | Item | State |
|----|------|-------|
| W-01 | Model detail parts: upper/lower straps, brass buckles, 3-knob cluster, 4-slat speaker grille, 5 buttons, back plate, antenna stub (`WristDeviceModel`, patches via `tools/gen_wrist_extra.py`) | written, unverified in-game (check UVs/orientation) |
| W-02 | Distance LOD (`deviceLodBlocks`, default 24, slider in SETTINGS > DEVICE); own device always drawn. Uses `AvatarRenderState.distanceToCameraSq` | unverified field name |
| W-03 | Custom device label (`deviceLabel`) on screen bottom bar + first-person overlay; "SHOW OWNER NAME" off => PIP-BOY | written, no UI text field yet (config-file only) |
| W-04 | Tab dial (`widget/TabDial`): ridged drum beside the screen, 150 ms eased one-ridge turn, click top/bottom half, only shown if window has margin; toggle in SETTINGS | written, unverified visually |
| W-05 | SETTINGS duplicate toggle block removed (DEVICE toggles were added twice) | done |
| W-06 | Arm raise/lower, handedness, first/third-person toggles | pre-existing, untouched |
| W-07 | Name engraved on the 3D plate (un-mirrored text texture) | NOT done — needs a dynamic texture API I have not verified for 26.1.2 |
| W-08 | Respect armor/sleeves, model variants | NOT done (variants are Stage 5) |

## Stage 5 — colors, picker, model variants (source only, NOT compiled or run in-game)

| ID | Item | State |
|----|------|-------|
| C-01 | `color/PipColors`: HSV, hex parse (invalid -> -1), glow ramp, recolor, weathering | 17 checks pass standalone (no Minecraft) |
| C-02 | `widget/ColorPicker`: HSV square + hue slider, validated hex (red when invalid, not applied), RGB fields (type or Up/Down), before/after, COPY/PASTE, presets (green/amber/blue/white), recent 8, RESET, UNDO | written, unverified; clipboard calls least certain |
| C-03 | SETTINGS > COLORS & MODEL: primary / secondary / glow targets, "use glow for UI" toggle (UI ramp derived from glow), model variant button, weathering button, flat pixel preview | written, unverified |
| C-04 | In-world tint: `render/WristTexture` recolors the base PNG on the CPU (ImageIO) and registers a dynamic texture; falls back to the untinted texture if `DynamicTexture` is unavailable | unverified API |
| C-05 | Variants Classic / Slim / Compact / Retro (`WristDeviceModel`, scaled about the arm axis, per-variant features) | written, check clipping vs. arm in-game |
| C-06 | Live rotatable **3D** preview, colors in peek preview / mini panel | NOT done (peek / mini panel are later stages; preview is 2D) |
| C-07 | Separate texture per variant | NOT done: variants share one texture layout |

## Stage 6 — CRT effects with quality levels (source only, NOT compiled or run in-game)

| ID | Item | State |
|----|------|-------|
| F-01 | `crt/CrtGovernor`: effective quality, hashing, auto-fallback HIGH -> LOW after 8 ms avg frame time held for 2 s | 8 checks pass standalone |
| F-02 | `crt/CrtEffect`: one overlay pass in virtual pixels. LOW (~95 fills): grid-aligned scanlines every 4th row, stepped vignette, rounded corners, flicker. HIGH (~230 fills + 48 blits): scanlines every 2nd row, 6-band vignette, glow tint, rolling band, tearing rows, static tiles | written, unverified visually |
| F-03 | Static uses pre-generated `textures/gui/noise.png` (tools/gen_noise.py), 64x64 tiles choosing one of 4 variants every 90 ms | blit of sub-regions unverified |
| F-04 | SETTINGS > EFFECTS: quality button, 5 intensity sliders; reduced motion keeps scanlines/vignette but drops flicker, tearing, static; performance mode = fully off | written |
| F-05 | Real bloom, shader-based curvature | NOT done: approximated by a faint glow tint and a stepped vignette (a shader pass needs a pipeline API I have not verified) |
| F-06 | Old `scanlinesEnabled` toggle | superseded by `crtQuality` (field kept for old configs) |

## Stage 6b — Sound system (source only, NOT compiled or run in-game)

| ID | Item | State |
|----|------|-------|
| S-01 | `tools/gen_sounds.py`: one catalog drives 106 mono 44.1 kHz Vorbis files (521 KiB, budget 2 MiB), `sounds.json`, subtitles in `lang/en_us.json` and the generated `audio/Snd.java` | generated; all 106 events and subtitles cross-checked against Java by script |
| S-02 | 53 sounds from the spec list (device, boot, shutdown, UI, search, color, radio, LED, glitch/hack, games, hum). Boot is one 1.2 s sound (thump, rising blips, chime) instead of three | files present, **not listened to** (no audio device here): check for pops/loudness by ear |
| S-03 | `audio/SoundManager`: variant per event (never same twice), +/-4 % pitch, +/-5 % volume, 40 ms identical-retrigger guard, scroll ticks max 20/s, max 6 concurrent UI sounds with low priority dropped first, critical sounds always play | written, unverified in-game |
| S-04 | Categories UI / Radio / Alerts / Games / Ambience with sliders (defaults 60/70/50/60/30 %), mute all, mute in combat (red LED), visual sound cues, low-stimulation preset (alerts x0.4, no hum) | written |
| S-05 | Sound themes: retro, amber, blue, minimal for tab, button, select, toggles, confirm; follows visual preset or chosen separately | written |
| S-06 | Ducking API for later stages: `duckFactor()` (UI duck <= 15 % for 150 ms, alarm 40 %), `setRadioPlaying`, `setAlarmActive`; UI/hum mix down 15 % while radio plays | API only; radio stage must call it |
| S-07 | Loops (`LoopSound`): hum + code stream with 300 ms fade, stop on world exit / window focus loss / UI close | uses `AbstractTickableSoundInstance`, `isWindowActive()` - unverified names |
| S-08 | SETTINGS > SOUND TEST: one button per sound, loops toggle, PLAY ALL CATEGORIES demo, paged | written |
| S-09 | Hooks: toggles (on/off), text typing, list scrolling, search open, shutdown, boot cut-off when skipped | done; other events are hooked by their own stages |
| S-10 | LED/hack/glitch sounds, radio static bed, per-game variants and game music loops | catalog entries exist, triggers come with stages 7/9/14/14b; radio static bed and game loops NOT made |
| S-11 | Loudness | RMS-leveled with 3 ms fades and a peak cap, not measured in LUFS |

## Stage 7 — Radio and audio decoding (source only, NOT compiled or run in-game)

| ID | Item | State |
|----|------|-------|
| R-01 | Pure-Java layer: `Sniffer` (header check), `WavDecoder`, `Id3` (v2.2/2.3/2.4, v1, APIC, USLT, MP3 duration), `VorbisTags` (comments, cover, duration), `MusicLibrary` (stations, JSON index cache, bad-file list), `CoverFinder`, `PlayQueue` | **tested here with ffmpeg-made files: ALL PASSED** (tags, embedded cover, durations, renamed/fake files, cache rescan, queue/shuffle/repeat) |
| R-02 | `OggDecoder` (LWJGL stb_vorbis, memory-mapped), `Mp3Decoder` (JLayer, jar-in-jar `include`) | unverified: needs real compile + playback; JLayer coordinates `javazoom:jlayer:1.0.1` not checked offline |
| R-03 | `RadioStream` / `RadioSoundInstance`: PCM goes through Minecraft's own streaming engine (`sounds.json` event `radio.stream`, silent placeholder file) | unverified: `getStream` override and `isActive` names |
| R-04 | `RadioPlayer`: play/pause (re-open at position), seek, next/prev, repeat-one inside the stream, auto-advance, bad file skipped and listed | written |
| R-05 | `CoverCache`: background decode, square crop, 32/48/64 px, optional retro posterize, 64-texture LRU, placeholder otherwise; `DynTex` shared with the wrist texture | unverified API |
| R-06 | RADIO tab: stations, favorites, track list, play-next "+", cover, seek bar, shuffle/repeat, "BAD FILES" popup; SETTINGS > RADIO (MP3 toggle, max tracks, covers, size, retro) | written |
| R-07 | FLAC decoder | NOT done (reported as unsupported in the bad-files list) |
| R-08 | MP3 background frame index, crossfade, sleep timer, per-station volume, HUD track toast, cover in peek/mini panel/search, playback pause on window unfocus | NOT done |
| R-09 | Embedded OGG cover (`flacPicture`) | untested (no test file made) |
| R-10 | Lyrics | Stage 7b (parsers for embedded lyrics already return text) |

## Stage 7b — Lyrics (source only, NOT compiled or run in-game)

| ID | Item | State |
|----|------|-------|
| L-01 | `LrcParser`: [mm:ss.xx]/[mm:ss.xxx], several stamps per line, ti/ar/al/offset, enhanced word tags stripped, plain text, UTF-8 (BOM)/UTF-16, 256 KB / 2000 line caps, malformed lines counted and warned once | **tested: ALL PASSED** |
| L-02 | `LyricsLoader`: sidecar .lrc/.txt, then embedded (ID3 USLT, Vorbis LYRICS/UNSYNCEDLYRICS), then `lyrics/` sub-folder; LRU 20; background thread | tested (sidecar, subfolder, none, embedded OGG); embedded MP3 USLT untested |
| L-03 | `Lyrics.currentIndex`: forward pointer, binary search only after a backwards jump | tested |
| L-04 | RADIO tab: LYRICS/TRACKS button only when the track has lyrics ("Loading lyrics..." / "No lyrics" label otherwise), smooth-scrolling synced view, click a line to seek, offset -/+ 0.1 s saved per track (+/-5 s), FOLLOW/RESUME, COPY, plain view with mouse-wheel scroll | written, unverified visually |
| L-05 | Lyrics panel position setting (right/below), font size, "No lyrics" label toggle, slow auto-scroll for plain text, "missing characters" notice | NOT done (panel replaces the track list) |
| L-06 | Single-line lyric in peek preview / inventory mini panel / HUD karaoke line; lyric sync editor | NOT done |

## Stage 8 — STAT pixel skin, MAP, DATA (source only, NOT compiled or run in-game)

| ID | Item | State |
|----|------|-------|
| K-01 | `skin/PixelSkin`: 2D sprite drawn straight from the skin texture (head/body/arms/legs + overlay layer, slim arms, integer scale 2x/3x/4x), no pixel readback, no atlas, zero cost when not drawn | written, unverified visually |
| K-02 | Animations: idle (breathing, blink), walk, run, sneak, swim, wave; AUTO follows real state; fps setting (default 8); click the sprite caption to cycle the mode | written. Sleeping/flying/riding use idle |
| K-03 | Armor (tinted slab + outline), held item, theme-palette tint, glow outline, sprite scanlines | simplified: armor is a colored overlay, not the real armor pixels |
| K-04 | Skin texture id / slim flag found through reflection (`SkinTex`) | unverified: `PlayerSkin` accessor names; falls back to "SKIN UNAVAILABLE" |
| K-05 | STAT tab: STATUS / EFFECTS / STATS sub-tabs; bars, armor with durability (warn < 15 %), callouts: time/day, biome, weather, position+facing, light, held item, danger LED, session time and distance | written; stats show 0 until the server sends them |
| K-06 | MAP: block map colors from loaded chunks (surface heightmap; nether-like dimensions scan down from the player), one texture rebuilt incrementally (<= 1500 cells/frame) on new chunk / zoom / dimension / 3 s, 4 zoom levels, drag to pan, Recenter, grid / chunk-border / waypoint layers (toggles in SETTINGS > PIXEL SKIN), 8:1 Nether conversion readout | written, unverified: `getMapColor`, `getHeight`, `hasChunkAt`, `getMinY/getMaxY` |
| K-07 | Rearrangeable callouts, pinned-stats HUD strip, cape/elytra, CRT tint on sprite, other-players/mobs layers, waypoint groups/icons/rich description, death waypoint, measure tool, clipboard share | NOT done |
| K-08 | DATA (notes, to-do, log) | unchanged from earlier stages (rich-text notes done in Stage 2; to-do extras like sub-tasks, priorities, due days, resource checklists NOT done) |

## Stage 9 - Danger LED and scan
| Item | State |
|---|---|
| `danger/DangerScan` (red: low HP, burning, lava, drowning, fall, boss, N hostiles in 8 blocks, lava/fire in a 5x5x3 probe; yellow: hostile in radius, low hunger, other dimension, dark at night, low durability on hand or armor) | written, NOT compiled against 26.1.2 |
| Hysteresis (up immediate, down after 1 s) | existing logic in `ClientStatus`, kept |
| `danger/LedStyle` (colour, colourblind shapes diamond/triangle, blink patterns, reduced-motion safe) | written, NOT compiled |
| LED cues: `LED_RED` only when "beep on red" (off by default), `LED_YELLOW` / `LED_GREEN_RESTORE` when "cue on yellow" | wired, not listened to |
| Settings: DANGER LED category (scanning, beeps, colourblind, radius 8-32, red HP %, hunger, tool wear %, red mob count) | written, layout not seen in game |
| Header icon, peek preview, STAT callout (shows the reason) | wired |
| Not done: LED emissive on the 3D model follows only the colour (no shapes there), inventory mini panel LED comes with Stage 13, `setAlarmActive` is reserved for the hack stage |
Unverified API names: `getEntities(Entity, AABB)`, `isBrightOutside()`, `getBrightness(LightLayer, BlockPos)`, `isFallFlying()`, `Warden`/`WitherBoss`/`EnderDragon` packages, `EquipmentSlot`.

## Stage 10 - ENCHANTS tab
| Item | State |
|---|---|
| `enchant/AnvilPlanner` (merge-tree search, Pareto per subset, XP curve, "Too Expensive" at 40) | pure Java, TESTED locally (`tools/tests/AnvilPlannerTest.java`: ALL PASSED, 8 wants in ~30 ms) |
| `enchant/EnchantIndex` (live registry, tags for curse/treasure/tradeable/table/loot, supported items, incompatibles, power ranges, held-item read, repair cost) | written, NOT compiled against 26.1.2; falls back to UNKNOWN |
| ENCHANTS tab: BROWSE (search + detail + ADD TO PLAN), HELD analyzer, PLAN (levels +/-, conflicts, steps, XP, send to To-do), GUIDE | written, layout not seen in game |
| `items/ItemNotes` "what it is for" + a joke for ~35 interesting vanilla items, shown at the top of the ITEMS > INFO tab | written |
| Not done: obtain-source detail beyond registry tags (no per-structure loot tables), level-by-level effect text (only enchanting power ranges are derivable), planner assumes one book per enchantment, "what it is for" is not yet on RECIPES/USED IN |
Unverified API names: `registryAccess().lookupOrThrow(Registries.ENCHANTMENT)`, `listElements()`, `Holder.unwrapKey()/is(TagKey)/getRegisteredName()`, `Enchantment.getAnvilCost/getWeight/getMinCost/getMaxCost/isSupportedItem/areCompatible`, `ItemEnchantments.entrySet()`, `DataComponents.REPAIR_COST/STORED_ENCHANTMENTS`, `ItemStack.isEnchantedBook()`, `Identifier.parse`.

## Stage 11 - GUIDE
| Item | State |
|---|---|
| `guide/GuideData` + `assets/.../guide/en_us.json` (18 chapters, 38 pages, original text, translatable by adding `<lang>.json`) | pure Java, TESTED locally (`tools/tests/GuideDataTest.java`: ALL PASSED; ids unique, links valid, search, language fallback) |
| Chapters: the 12 beginner ones, FUN ON YOUR OWN, FUN WITH FRIENDS, roadmap, dragon, Wither, advancement guide | written; text is general and should be checked against the current version before release |
| `GuidePage`: TOC with read marks and search, paged reader, wheel and keys, jump links to ITEMS / ENCH / other chapters (`screen/Nav`, `Page.onNav`) | written, NOT compiled against 26.1.2, layout not seen in game |
| `guide/GuideArt`: 10 original 12x12 pixel illustrations | written, not seen |
| Live blocks: XP level, coordinates with Nether equivalent, advancement checklist (13 milestones, read by reflection over the client progress map, shows [?] if unreadable), Minecraft version from Fabric Loader | written, advancement read unverified |
| "New in this version" label | mechanism present (`since` field), no chapter is tagged yet |
| Not done: per-language translations beyond en_us, per-article version variants, links from guide to MAP/DATA tabs, illustrations beyond the 10 sprites |

## Stage 12 - Peek preview
| Item | State |
|---|---|
| `peek/PeekState` (200 ms eased in/out, reverses cleanly when released mid-animation, sticky toggle latch, dt capped) | pure Java, TESTED locally (`tools/tests/PeekStateTest.java`: ALL PASSED) |
| `peek/PeekHud` (content snapshot rebuilt max 4x/s, 4 corners, 12 toggleable rows, tracked waypoint with arrow and distance, next to-do, now-playing strip with progress bar, optional lyric line, LED with colourblind shapes) | written, NOT compiled against 26.1.2 |
| F1 state: vanilla HUD elements are wrapped (`HudElementRegistry.replaceElement` over every `VanillaHudElements` Identifier field, found by reflection) and skipped while the peek is visible; our own overlay is NOT wrapped so it stays visible. Setting "HIDE GAME HUD" (default on); never touches the player's own F1 setting, so nothing to restore | written, UNVERIFIED (`replaceElement`, `HudElement.render`, `VanillaHudElements` field types); if the call fails it logs once and peeks without hiding |
| Settings PEEK page: enable, sticky, hide HUD, corner, 13 content toggles | written, layout not seen |
| Resets on disconnect, opening any screen, or no player | wired |
| Not done: small pixel skin and cover art in the peek (cover art would need the CoverCache texture in HUD space), peek key rebinding UI beyond the vanilla controls screen, wrist raise animation is unchanged |

## Stage 13 - Inventory mini panel
| Item | State |
|---|---|
| `mini/MiniLayout` (side choice, avoids the recipe book and the potion-effects side, hides when there is no room) | pure Java, TESTED locally (`tools/tests/MiniLayoutTest.java`: ALL PASSED) |
| `mini/MiniPanel`: compact STAT (bars, XP, coords, time, LED with reason), ITEM (recent items, click opens them in the full UI), MAP (same sampler as the MAP tab, waypoints and you), DATA (to-do with click-to-tick), RAD (title, progress, prev/play/next, volume); wheel over the panel switches tabs; OPEN and CTRL+K buttons | written, NOT compiled against 26.1.2, layout not seen |
| Attached only to `InventoryScreen` and `CreativeModeInventoryScreen` via Fabric screen events; nothing runs when the inventory is closed | written, UNVERIFIED: `ScreenEvents.AFTER_INIT/afterRender/remove`, `ScreenMouseEvents.allowMouseClick/allowMouseScroll` lambda shapes, `MouseButtonEvent.x()/y()/button()` |
| Panel position read by reflection from `leftPos/topPos/imageWidth/imageHeight` (falls back to centred 176x166); recipe book detected by reflection on a field whose type name contains RecipeBook | UNVERIFIED |
| Settings: INVENTORY PANEL on/off and PANEL ON LEFT (PEEK & INVENTORY page) | written |
| Not done: typed quick search and a compact recipe in the ITEM tab (typing inside the inventory would fight its own key handling, so it shows recent items instead), pixel skin and cover art in the panel, detection of other mods' widgets (JEI/EMI/REI): the panel only avoids the vanilla recipe book and effects list and hides when space is short |

## Stage 8b - pixel skin motion from your example animations (source only, NOT compiled or run in-game)

The four example GIFs (kept in `tools/skin_examples/`) were measured frame by frame (`tools/analyze_skin_examples.py` ->
`src/test/resources/skin/motion_reference.json`). All four are 1.92 s loops on a 7 px grid.

| Example | Measured motion | Now used for |
|---------|-----------------|--------------|
| idle_bounce (8 x 240 ms) | whole figure rises 1 px every 240 ms | BOUNCE: riding a mount, hovering in creative flight |
| hand_flap (8 x 240 ms) | arm held out, hand toggles tall/short every 240 ms | WAVE hand timing |
| hop (16 frames, 160 ms ground / 80 ms air) | crouch, rise 2-3-4 px, hang, fall, land; head stretches +1 at the top and squashes -1 on the ground; ground shadow narrows | HOP: jumping and falling |
| breathe (4 x 480 ms) | head and torso dip 1 px, feet fixed | IDLE |

* New: `skin/SkinMotion` (pure data + timing), ground shadow under the sprite (setting "SHADOW UNDER SPRITE"), HOP and BOUNCE modes
  (selectable by clicking the ANIM caption, also picked automatically), 5 rows of headroom above the sprite in STAT.
* Animation speed slider scales all four (8 fps = recorded speed). Reduced motion turns HOP and BOUNCE off.
* Verified here: `tools/run_skin_tests.sh` - 152 checks that the tables reproduce every measured frame (duration, lift, stretch, hand state, shadow proportion).
* NOT verified: the drawing code (`PixelSkin`, `StatPage`) was only syntax-checked. Unverified Minecraft calls it uses: `LocalPlayer.onGround()`,
  `isPassenger()`, `onClimbable()` (the other calls already existed in the repo).
* Not done: your purple character itself is not used as art; the sprite is still built from the player's own skin. The sprite stays
  a 2D skin cut-out, so the horizontal pointing arm of the hand_flap example is a raised arm with the same hand timing.

## Stage 13c - Hover and click feel
| Item | State |
|---|---|
| Two new sound themes in `tools/gen_sounds.py`: SOFT (relaxing: rounded sine plucks, no noise) and CRISP (bright snap plus a short body thock), covering button press, tab, select, toggles and confirm | generated, NOT listened to |
| New `button_hover` sound (3 variants x 6 themes, 27-77 ms, about -33 dB RMS, quieter than any click) | generated; files and sounds.json events checked by script, levels measured, not listened to |
| Click-release tick after every button press (setting) | wired in `Button` |
| `Button` hover tick on pointer entry (never on a button that was just opened under the pointer), hover sweep animation, click flash animation; both off with reduced motion or the new BUTTON ANIMATIONS toggle | written, NOT compiled against 26.1.2 |
| SETTINGS > SOUND FEEL: 6 presets (RELAXING, CRISP + SATISFYING, CLASSIC CLICKY, TELETYPE, DIGITAL, QUIET), hover tick, release tick, button animations, hover volume and UI volume sliders, three TRY IT buttons. Changing any option switches the preset label to CUSTOM | written, layout not seen |
| Sound budget | 149 files, 696 KiB of 2048 KiB |
| Not done: hover/click sounds for non-Button widgets (toggles, sliders, list rows, tab bar keep their own sounds), a hover sound per sound theme chosen separately from the click theme |

## Stage 14 - Idle glitch, hack event, reboot smack
| Item | State |
|---|---|
| `fx/HackDirector` timeline: idle glitch every 20-60 s (configurable) lasting 200-500 ms; overload after N minutes (default 5, 0 = never) -> DEGRADED (more glitches) -> code STREAMS after 30 s -> COMPROMISED after 60 s -> [REBOOT] -> PRESS 220 ms -> SMACK -> FLASH 260 ms -> BOOT 700 ms -> timer reset | pure Java, TESTED locally (`tools/tests/HackDirectorTest.java`: ALL PASSED, 25 checks incl. accessible mode, never-degrade at 0, close resets) |
| Accessible mode (effects off or reduced motion): no glitches, no streams, no flash, no shake, no fist; at overload a static "REBOOT REQUIRED" banner and the reboot is a plain quick reboot with the sound | tested in the director; drawing not seen |
| `fx/HackOverlay`: glitch bars, scrolling code streams (columns of the pre-generated `glyphs.png`, scrolled by UV, no text built per frame), compromised panel, 2D fist sprite, flash, "REBOOTING" bar | written, NOT compiled against 26.1.2 |
| Tabs and pages are locked while compromised or rebooting; ESC and the close shortcut always close the device | wired in `PipBoyScreen` |
| Sounds: `glitch_burst`, `code_stream_loop`, `system_compromised_alarm` (+ radio ducking via `setAlarmActive`), `reboot_button_press`, `reboot_smack`, `reboot_success`; the stream and alarm stop on reboot and on close | wired, not listened to |
| Settings: GLITCH & HACK page (master switch, glitch gap min/max, overload minutes, flash, shake) | written |
| Not done: the hit is a 2D fist on the device screen, not the player's real arm model striking the 3D device; camera shake is the UI shaking (the world behind is not shaken); the glitch is overlay bars, not a real slice displacement of the rendered frame |
| Cost: streams draw about 20-30 columns x up to 4 blits only while degraded or compromised; nothing is drawn in the normal state |

### Left/right arm test checklist (please run in game)
1. Device on the RIGHT arm: set `overloadMinutes` to 1 in Settings, keep the UI open a minute, wait for COMPROMISED, press REBOOT. The fist should come from the LEFT edge of the screen, hit the frame, then flash, shake, show REBOOTING and return to normal.
2. Device on the LEFT arm (Settings > DEVICE): repeat; the fist must come from the RIGHT edge.
3. Turn "show device on arm" off: repeat; there must be no fist, only flash and sound.
4. Turn GLITCH + HACK EFFECTS off (or reduced motion on): after the overload time you should see only the plain REBOOT REQUIRED banner, no flashing; reboot works.
5. While compromised, tabs and keys must not respond, but ESC closes the device.
6. After a reboot the code-stream hum and the alarm must be silent, and the timer must start again.

## Stage 14b - Arcade changes + camera follow
Removed: BLOCK BREAKERS, REDSTONE RELAY. Added (all original names/art/rules): LOCKPICK (pin-tumbler lock), SKY SWARM (drone invaders), CORE GUARD (center turret, 360 aim). CIRCUIT SNAKE and DEBRIS DODGE are now registered. 7 games, menu pages 4 per page (LEFT/RIGHT or click moves page).
Camera follow: the whole device drifts a few pixels toward the cursor (smoothed, from raw mouse pos). Settings > EFFECTS: CAMERA FOLLOWS CURSOR + FOLLOW STRENGTH. Off with REDUCED MOTION and during boot.

| Item | State |
|---|---|
| javac syntax pass (symbols filtered) | done |
| Game feel / balance, any of the 3 new games | NOT played |
| Menu paging, camera drift, Settings row positions (y+172/192 in EFFECTS) | NOT run in game |
| Best-score keys for new game ids | uses existing per-id store, untested |

## Stage 15 - Detailed map, per-server waypoints, 3 device models
Models (WristDeviceModel, 3 variants): MODEL 3000, MODEL 3000 SLIM, MODEL OVERSEER. Old COMPACT/RETRO removed; saved variant >2 resets to 0. OVERSEER = sleek luxury look: full glass face, hairline glow-color light lines, thin lower lip, flush clasp, matching hairline inner frame on the UI. No gold/brass, no antenna. Reuses existing texture regions (no new PNG), so how it looks is only known once seen in game.
Map: remembered map (MapMemory, 4x4 samples per chunk, per world and dimension, saved to config/pipboy_maps/, capped 24000 chunks) drawn darkened where chunks are not loaded; per-world waypoints (WorldKey: sp:<level> / mp:<address>); legacy waypoints are claimed by the first world that opens MAP; RENAME, COLOR, HIDE/SHOW, DELETE (click twice), click a pin to select, cursor coordinates, labels on selected/tracked pins; SERVERS view lists every world with waypoint count and map size and deletes waypoints or map memory (click twice).

| Item | State |
|---|---|
| MapMemory (save/load/cap/corrupt file) | tested ALL PASSED (tools/tests/MapMemoryTest.java) |
| javac syntax pass (symbols filtered) | done |
| WorldKey: getSingleplayerServer().getWorldData().getLevelName(), getCurrentServer().ip | NOT verified, falls back to "unknown" |
| Model look, strap fit, glow on glass parts | NOT seen in game |
| MapPage layout/clicks, SERVERS view | NOT run in game |
| Tracked waypoint is matched by name, so same name on two worlds tracks both | known limit |

### Stage 15b - map zoom buttons + waypoint drawer
ZOOM + / - buttons on the map (also = and - keys, wheel as before; 4 levels). Arrow tab on the map's right edge opens a drawer over the map: each waypoint shows coordinates + dimension, EDIT (loads name into the field, Enter renames) and DEL (click twice); clicking a row selects it and centers the map on it; wheel scrolls. Editing coordinates is not included. Unverified in game; javac symbol-filtered pass only.

### Stage 15c - wheel fix
PipBoyScreen.mouseScrolled swallowed the wheel whenever a page had a focused text field (MAP name box), so map zoom did nothing after clicking it. Pages now get the wheel first. Unverified in game.

### Stage 15d - wheel zoom
Zoom is now 6 levels (1:1 to 1:32), mouse wheel up = zoom in, down = zoom out over the map. A zoom or dimension change restarts the map rebuild immediately instead of waiting for the previous one. Unverified in game.

### Stage 15e - clouds, ME button, player face
Unexplored map areas (no loaded chunk and no memory) show animated pixel clouds (CloudField: 2 octaves of value noise, drifts sideways and morphs; 4x4 px blocks, merged into runs; static with REDUCED MOTION, coarser with PERFORMANCE MODE). Same clouds in the inventory mini map. ME button + C / Home keys jump back to the player (pan = 0); an off-screen player shows as an edge marker. Player marker = skin face + hat layer (SkinTex, reflection) in a dark frame with a small pip in the look direction; arrow icon if the skin can't be resolved.

| Item | State |
|---|---|
| CloudField (range, deterministic, animates, static when off, 0.35 ms/frame) | tested ALL PASSED (tools/tests/CloudFieldTest.java) |
| javac syntax pass (symbols filtered) | done |
| Cloud look/readability, skin face UVs (8,8 and 40,8), look-direction pip | NOT seen in game |

## Stage 16 - Search everything, backup, high contrast
- Ctrl+K search now also finds: waypoints of this world (jumps to MAP, selects and centers it), notes, to-dos (open DATA), guide chapters (open that chapter), settings sections (open that section), plus the old GO TO / PLAY entries. Entries are rebuilt each time search opens. Items and enchants are NOT indexed here (they have their own search boxes).
- HIGH CONTRAST preset (black, white, yellow highlight, no scanlines). Preset buttons are now 2 columns in APPEARANCE.
- ABOUT: EXPORT BACKUP (zip of settings/data JSON + saved maps to config/pipboy_backups) and RESTORE NEWEST BACKUP (click twice; previous JSON kept as .before_import). Restore ignores unsafe zip entries.

| Item | State |
|---|---|
| BackupIO export/list/restore, path-escape rejection, non-backup zip rejected | tested ALL PASSED (tools/tests/BackupIOTest.java) |
| javac syntax pass (symbols filtered) | done |
| Search entries/jumps, preset 2-column layout, ABOUT buttons position (y+160/180/202) | NOT run in game |
| Restore while the game runs: settings page may need reopening; maps reload on next map open | by design, unverified |
| Full keyboard navigation of every page, profiler overlay, performance mode pass | NOT done (Stage 16b) |

## Stage 17 - First-run guide + state vignette
- First time the device opens (config onboardingDone = false), after the boot animation: WELCOME -> CHOOSE MODEL (3 cards with flat previews; hovering sets WristDeviceModel.previewVariant so the arm layer shows that model before you choose) -> CHOOSE THEME (hover recolors the whole screen live) -> 4-step highlighted tour (tabs, shortcuts/search, pages, status bar). Esc skips and keeps the choices so far. SET > ABOUT > REPLAY INTRO GUIDE plays it again. Existing users also see it once (skip with Esc).
- Vignette (Canvas.vignette, 3 px bands): red pulse at low HP (<30%), soft red on danger red, soft amber on danger yellow, strong red while compromised, dark edge behind the guide. Toggle: SET > GLITCH & HACK > STATE VIGNETTE; steady (no pulse) with reduced motion.

| Item | State |
|---|---|
| OnboardFlow (steps, hover vs choose, clamp, skip, terminal done) | tested ALL PASSED (tools/tests/OnboardFlowTest.java) |
| javac syntax pass (symbols filtered) | done |
| Arm preview while hovering: the layer may not draw on your own arm in first person, then only the flat card preview shows | NOT verified |
| Guide layout, tour rectangles vs real layout (tabs y6, shortcuts y26, page y44, bar H-24), vignette look/cost | NOT seen in game |

## Credits page (source only, NOT compiled or run in-game)
* SETTINGS has a new CREDITS category (last in the list): "made by lull and falajaude", with a note that the mod was built with Claude,
  an AI assistant made by Anthropic, thanks to FabricMC, JLayer and stb_vorbis, the CC0 note for the original art and sound, and the
  "not affiliated with Mojang, Microsoft or Bethesda" line.
* The category list panel now grows with the number of categories (it was a fixed 176 px and the last entries hung out of it).
* `fabric.mod.json` lists lull and falajaude as authors and Claude (Anthropic) as a contributor; `CREDITS.md` starts with the same line.

## Stage 16b - profiler, auto performance, keyboard focus (built on the CREDITS version of 17b)
- Profiler overlay: Ctrl+Shift+P while the device is open. Shows avg, p95, max frame cost, FPS-equivalent, performance-mode state and the cost of the current page (FrameProfiler, 240-frame ring).
- AUTO PERFORMANCE (SET > PERFORMANCE): switches performance mode on after 3 s above 10 ms and off after 10 s below 5 ms, at most every 8 s (PerfGovernor, hysteresis).
- Keyboard: Tab / Shift+Tab walk the current page's controls in reading order with a pulsing focus ring; Enter or Space presses. Uses each page's hoverables() list, so a control a page does not list is skipped. Tab bar still uses Q/E and 1-9; text boxes keep their own keys.

| Item | State |
|---|---|
| FrameProfiler + PerfGovernor (stats, wrap, hysteresis, no flapping) | tested ALL PASSED (tools/tests/PerfTest.java) |
| javac syntax pass (symbols filtered) | done |
| Overlay position/readability, focus ring look, Tab order on every page, Enter on sliders/lists | NOT run in game |
| Art-consistency pass over icons/spacing/colors | NOT done |
