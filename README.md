# MoonGenerator

A Paper 26.3 world generator for a moon world: cratered regolith plains and highlands on the
surface, and a normal stone/deepslate underground with vanilla-like ore veins and caves. It was built
for the ATDisc server's Minetorio **Moon** planet (`plugins/Minetorio/planets.yml`, world `moon`).

It is a rewrite of [Yukiiro-Nite/moon-generator](https://github.com/Yukiiro-Nite/moon-generator)
(Spigot 1.16, MIT, [CurseForge](https://www.curseforge.com/minecraft/bukkit-plugins/moon-generator)).
The upstream git history is kept. From upstream it keeps the crater profile (parabolic bowl, raised
rim, sloping apron) and the idea of rolling regolith hills. It replaces upstream's Nether-style
underground (blackstone, basalt caverns, molten core) with stone and deepslate, so ores look like
vanilla ores.

## Using it

1. Put `MoonGenerator-<version>.jar` in `plugins/` and restart. It loads at STARTUP, before worlds,
   so Multiverse can use it.
2. Create the world: `/mv create moon normal -g MoonGenerator`
3. Optional, for the moon feel: `/mvm set weather false moon`, and while in the world
   `/gamerule doDaylightCycle false` + `/time set midnight`. (On ATDisc, Minetorio already halves
   the day speed and sets storms to 0 on the Moon.)

Terrain settings are in `plugins/MoonGenerator/config.yml`. They only affect chunks generated after a
restart, so settle them before exploring, or old and new chunks will meet at seams.

## What it generates

From the top of a column down:

| Layer | Blocks |
| :--- | :--- |
| Regolith (2-3 blocks) | **Maria** (dark lowlands): gray concrete powder, light-gray patches, tuff flecks. **Highlands**: light-gray concrete powder, andesite patches, calcite flecks. **Crater ejecta**: bright light-gray/white powder and calcite fading out from each crater. **Crater bowls**: no dust, bare andesite and tuff |
| Subsoil (3 blocks) | Smooth basalt under the maria, andesite under the highlands |
| Rock | Stone, turning into deepslate from y=8 down to y=0 (dithered like vanilla), bedrock floor |
| Ores | Coal, iron, copper, gold, redstone, lapis and diamond veins, vanilla-like heights. They only replace stone/deepslate, so the right ore variant always sits in the right background |
| Caves | Wide caverns plus winding tunnels, never within 8 blocks of the surface (the dust is gravity-affected, so it always stays supported). Caves at or below y=-54 are lava |

Surface heights run from roughly y=45 to y=120. All vanilla generation steps (trees, lakes,
structures, vanilla ores, mob spawning at generation) are off. Biome is configurable and is the
same everywhere (default `minecraft:plains`). **The biome matters for Minetorio:** its resource zones
spawn by biome rules (copper likes plains/savanna, iron likes cold areas and caves, oil needs warm
biomes, uranium cold ones).

## Building

```
./gradlew build      # compile + unit tests -> build/libs/MoonGenerator-<version>.jar
./gradlew preview    # render build/preview/{map,heights,slice}.png without a server
./gradlew preview -Pseed=42 -Psize=1024
./gradlew runServer  # local Paper 26.3 test server (needs eula.txt accepted in run/)
```

Java 25 and the Paper 26.3 API (`26.3.build.231-stable`, the ATDisc build).

## Code map

`io.vasuvo.moongenerator.terrain` is the terrain core. It is plain Java with no server calls
(only Bukkit's simplex noise classes), so tests and the preview tool run without a server.

- `MoonTerrain`: builds a chunk: surface shape, layers, caves (3D noise on a 4-block grid,
  trilinearly interpolated), ores.
- `CraterField`: deterministic craters. One crater at most per cell, derived from the seed, so no
  state is stored and chunks can generate in any order or in parallel.
- `OreSpec`, `TerrainSettings`, `ChunkBuffer`, `MoonBlock`, `Hash`.

`io.vasuvo.moongenerator` is the Bukkit adapter: `MoonGeneratorPlugin`, `MoonChunkGenerator`
(copies a `ChunkBuffer` into Paper's `ChunkData`), `SettingsLoader` (config.yml) and
`FixedBiomeProvider`.

Every random choice is a hash of the seed and coordinates. Features that cross chunk borders
(craters, ore veins) are recomputed by each chunk they touch.
