# CLAUDE.md: working notes for MoonGenerator

The README holds the user-facing docs. This file records the history, decisions and gotchas.

## Origin

- Started 2026-12-05 as a port of Yukiiro-Nite/moon-generator 1.0.2 (Spigot 1.16, last updated
  2020). The upstream GitHub repo has no LICENSE file, but its CurseForge page lists MIT. LICENSE
  credits both authors under MIT.
- Branch `original` holds only the author's code, and ATDISC-CHANGES.md lists what we changed (workspace
  `plugins/MODIFYING.md`).
- The upstream history is kept. The remote `upstream` is Yukiiro-Nite's repo, and `origin` is
  vasuvo/MoonGenerator. The first vasuvo commit removes the Maven build and rewrites everything.
- Purpose: the `moon` world for Minetorio's Moon planet on ATDisc. Minetorio's Moon settings (in
  ATDisc `plugins/Minetorio/planets.yml`): gravity 0.5, no atmosphere, temperature 0, Sun Mod 2,
  resource zones `ALL:0.1, RAW_COPPER:3, RAW_IRON:3`, richness `ALL:0.5`. Minetorio's resource
  zones are virtual. They come from Minetorio, not from the ores this plugin places, and spawn by
  **biome**, which is why the biome is configurable.

## Decisions (with the owner)

- Surface palette: concrete powder, tuff, andesite, smooth basalt, calcite (grey moon, not the
  upstream gravel and Nether look).
- **Underground must be mostly stone/deepslate, so ores sit in a vanilla background** (the owner's
  requirement). Ores only replace STONE and DEEPSLATE. Crater-floor bare rock avoids plain stone on
  purpose, so no ore shows in the surface layers. `undergroundIsMostlyStoneAndDeepslate` checks for
  more than 95% (this test is the requirement).
- Craters were rewritten to be stateless and per cell. Upstream stored pending craters in YAML
  and wrote into other chunks from a populator (`world.getChunkAt` inside generation), which its
  author noted could cause run-away generation.
- Vanilla carvers and decorations are off. Vanilla carvers don't treat concrete powder as
  replaceable and could leave floating powder ceilings. Decorations would add biome trees, lakes
  and ores we don't control.
- Compiled straight against the Paper 26.3 API (Java 25). There's no multi-version support, unlike
  Grapple, because this only runs on ATDisc.

## Tuning

- `./gradlew preview` renders map, heights and slice PNGs and prints block shares. Use it after any
  change to the terrain constants. Reference run (seed 1234, 512x512): about 1.6 ms per chunk,
  surface y 46..117, cave air about 3% of all blocks.
- Crater density came from preview iterations: cell 48, chance 0.6, radius 5..80, size skew 2.8.
  The first try (cell 96, chance 0.55, radius 8..72, skew 2.2) looked far too sparse.
- Terrain settings must not change after the live `moon` world exists (seams).

## Live server facts

- v2.0.0 deployed 2026-12-05 21:49 CET as `plugins/MoonGenerator.jar`. Expected log lines:
  `Enabling MoonGenerator v2.0.0` and `Moon terrain ready: biome minecraft:plains, craters on,
  caves on, 8 ore layers.`
- **"Providing moon terrain for world 'world'" at startup is harmless.** Multiverse-Core 5 asks
  every plugin for a generator while it enables, to find generator plugins. By then the overworld
  is already loaded with its own generator (VoidWorldGenerator, from bukkit.yml and Multiverse
  worlds.yml). Consider making that log line debug-level in the next release.

## Working rules (same as the other ATDisc plugins)

- GitHub: **vasuvo only** (repo-local identity and gh credential helper are set). Commit messages end
  with the attribution line from the current reminder.
- Release and deploy go through the ATDisc workspace: bump `version` in build.gradle.kts, then
  `bash tools/release.sh plugins/MoonGenerator`, `pull-file`, move into `/plugins`, restart, and
  check the log for `MoonGenerator`.
- Don't accept the EULA in `run/` on the owner's behalf.
