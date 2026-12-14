# Our changes to MoonGenerator

MoonGenerator is made by Yukiiro-Nite (MIT according to its CurseForge page). This file lists everything ATDisc changed in it.
Anything not listed here is the author's original code. The author's code alone is on the branch `original`;
`python tools/fork.py diff MoonGenerator` in the ATDisc workspace shows the exact difference.

Our version is a full rewrite, so nearly every file differs. The author's last commit is from 2020.

Each entry needs What, Why, Files (in backticks, `*` allowed), Since and Status. How it works:
`plugins/MODIFYING.md` in the workspace.

## C1: Rewritten for Paper 26.3

- **What:** New generator code, Gradle build, tests and a preview tool. Nothing of the author's Java code is left.
- **Why:** The original was made for Minecraft 1.16, and its craters were written into neighbouring chunks, which could start endless generation.
- **Files:** `*`
- **Since:** 2.0.0 (6ae2404)
- **Status:** active

## C2: Different moon

- **What:** Grey surface blocks, mostly stone and deepslate underground so ores fit in, no vanilla caves or decoration, and a configurable biome.
- **Why:** For Minetorio's Moon planet, whose resource zones go by biome.
- **Files:** `src/main/java/io/vasuvo/moongenerator/*`, `src/main/resources/config.yml`
- **Since:** 2.0.0 (6ae2404, ea29be3)
- **Status:** active

## Updates from the author

| Date | Author's version | Our version | Notes |
| :--- | :--- | :--- | :--- |
| 2026-12-05 | 1.0.2 | 2.0.0 | Starting point (81d6d24) |
