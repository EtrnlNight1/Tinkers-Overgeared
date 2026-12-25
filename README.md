# Tinkers' Construct × Overgeared

**A NeoForge compatibility mod that connects Tinkers' metalworking with Overgeared's heated forging system.**

Cast eligible Tinkers ingots on a heated casting table, forge native Tinkers parts at an Overgeared anvil, and carry part quality into newly assembled Tinkers tools.

**Minecraft:** 1.21.1  
**Mod loader:** NeoForge 21.1.268  
**Current release** — [1.4.1 — Material-Dependent Cooling and Forging Fixes](https://github.com/EtrnlNight1/Tinkers-Overgeared/releases/tag/v1.4.1)

See the [1.4.1 notes](versions/1.4.1.md) for cooling examples, server settings and the revised adze and hammer head recipes.

**Status:** Twilight Forest Steeleaf, Fiery, and Knightmetal Tinkers material paths are supported; Fiery casting and heated texture behavior were confirmed in game

## What it adds

### Connected fuel tanks (1.4.0)

Build a solid rectangle of Seared Fuel Tanks or Scorched Fuel Tanks. Each floor can be 1–3 blocks wide and 1–3 blocks deep. Stack up to 32 identical floors. Each block contributes its normal 4,000 mB. A 2×3 tank with three floors stores 72,000 mB.

Right-click an exposed top or bottom face with more matching tanks to complete the next layer. A 3×3 layer costs nine tanks, or eight if one is already in place. Hold Shift to place just one block. If something blocks the layer or your held stack is short, only the clicked block is placed.

Use a bucket or pipe on any block. Sneak and right-click with an empty hand to see the contents and capacity. Fluid fills from the bottom and drains from the top, including when a Smeltery or Foundry takes fuel. A comparator at any height reads the overall fill fraction.

Only matching fuel tanks join. Different fluids stay separate. When you break a tank, its dropped item carries the amount in that block. The remaining blocks regroup. See [tank behavior and test instructions](docs/connected-fuel-tanks.md).

### Heated casting

- Recognizes configured metals from ingot tags and converts eligible casting-table outputs into heated ingots.
- Supports fire, soul fire, lava, and magma blocks beneath the casting table.
- Uses existing Overgeared heated items when available, with compatibility-owned heated items for additional materials.
- Stores the original cold ingot ID on each heated stack, so quenching or timer cooling restores the exact source item.
- Generates heated textures for recognized Neo Tinkers ingots while preserving fallback textures for unknown materials.
- A directly connected faucet passes the recorded heating temperature to the casting table. Working time depends on the metal's melting recipe, the heat source below the table and the part's casting cost. A burning furnace or blast furnace pauses a heated ingot's running timer.
- The tooltip distinguishes the recipe's minimum melting temperature from the time remaining on the hot cast. Use `/tinkers_overgeared diagnostics` as an operator for the active compatibility report.

### Native Tinkers parts through Overgeared anvils

Generic forging recipes cover the mapped Overgeared part patterns:

| Tinkers part | Metal eligibility |
| --- | --- |
| Pick head | Detected metals with a matching Tinkers material and part stats |
| Small axe head (both mirrored patterns) | Detected metals with a matching Tinkers material and part stats |
| Small blade | Detected metals with a matching Tinkers material and part stats |
| Adze head (two ingots diagonally from bottom left to top right) | Detected metals with a matching Tinkers material and part stats |
| Hammer head (eight ingots around an empty center) | Detected metals with a matching Tinkers material and part stats |
| Tool handle | Detected metals with a matching Tinkers material and part stats |
| Tool binding | Detected metals with a matching Tinkers material and part stats |
| Broad axe head and broad blade | Detected metals with matching Tinkers head stats |
| Tough handle and tough binding | Detected metals with matching Tinkers handle/binding stats |
| Bow limb and bow grip | Detected metals with matching Tinkers limb/grip stats |
| Large plate, armor plating, and maille | Detected metals with matching Tinkers part stats |

The anvil resolves each heated ingot back to its source item and selects a Tinkers material the output part supports. All ingots in a pattern must resolve to the same material. The ghost preview and crafted output use the same resolved material.

Each forging pattern uses Overgeared's anvil minigame and quality rules. Blueprints, polishing, and quenching remain part of the forging process. Normal handle and binding recipes accept optional dedicated blueprints; without a matching blueprint, their quality is capped at **Well**. Each normal recipe uses two heated ingots with one empty slot between them and returns two parts. Tough handles and tough bindings each use three heated ingots and return one part. The additional recipes use the same number of ingots as Tinkers' direct casting cost for one part. Overgeared accepts each pattern anywhere in the anvil grid; it does not rotate the patterns.

### Reforge cast Tinkers parts

Cast a metal part from a Tinkers smeltery or foundry over a heat source to make it hot. The hot part can then be worked at an Overgeared anvil using a compatible blueprint and the normal forging minigame. Its Tinkers item and material are preserved, and Overgeared applies the resulting quality, polishing, and quenching state. Without a blueprint, the normal no-blueprint quality cap applies. Parts that already have Overgeared quality cannot be reforged again.

JEI and EMI show material-specific outputs for dynamic heated-ingot forging and concrete Tinkers part/material variants for cast-part reforging. Blueprint families and hit counts follow the registered recipe data. When both viewers are installed, Overgeared's recipe data uses the JEI integration; EMI's inventory overlay remains active if EMI itself is installed. Disable EMI to use the standalone JEI overlay.

Copper and steel Tinkers hammer heads can also be forged into matching Overgeared smithing hammers. The recipes preserve the part's Tinkers material and Overgeared quality.

### Tool quality

When a tool is assembled at a Tinker Station:

- Nonempty parts contribute their Overgeared quality tier to the average.
- Parts without quality contribute zero.
- An unpolished part lowers the result by one tier.
- The assembled tool receives a synced quality tier that appears in its tooltip.
- Quality multipliers affect tool durability and mining speed.
- A tooltip records each part's quality or no-quality state, the average before penalty, whether the unpolished penalty applied, and the final tier.

The assembly grade stays fixed when you modify the tool. Each time Tinkers rebuilds the stats, the original grade applies once to the new values.

## Requirements

Install these dependencies on both the client and server:

| Dependency | Tested version |
| --- | --- |
| Minecraft | 1.21.1 |
| Java | 21 |
| NeoForge | 21.1.268 |
| [Neo Tinkers](https://www.curseforge.com/minecraft/mc-mods/neotinkers/files/10422682) | 1.21.1-3.12.1-v41 |
| [Neo Mantle](https://www.curseforge.com/minecraft/mc-mods/neomantle/files/10422731) | 1.21.1-1.21.0-v31 |
| [Overgeared](https://www.curseforge.com/minecraft/mc-mods/overgeared/files/10437022) | 1.21.1-1.7.5 NeoForge |

Twilight Forest is optional. With Twilight Forest `1.21.1-4.8.3345` and Neo Tinkers v41 installed, this mod recognizes Steeleaf and Fiery using their existing material/fluid data. Knightmetal compatibility was already supported. Ironwood and Twilight Forest's ordinary finished tools are outside this metal Tinkers-part path.

Other versions may work, but have not been verified and are not guaranteed to be compatible.

## License

The project's original contributions are licensed under the Apache License, Version 2.0, subject to the Commons Clause License Condition v1.0. Read [LICENSE](LICENSE) for the complete terms, [NOTICE](NOTICE) for material included in distributions, [THIRD-PARTY-LICENSES](THIRD-PARTY-LICENSES/) for upstream license texts, and [CONTRIBUTING.md](CONTRIBUTING.md) for contribution expectations. The Commons Clause restricts selling the Software as defined in the license; this is source-available and is not an open-source license under the OSI definition.

This project license does not grant rights to Minecraft or third-party mods, assets, or other materials. Those remain subject to their respective terms.


## Installation

1. Install NeoForge for Minecraft 1.21.1.
2. Install Neo Tinkers, Neo Mantle, and Overgeared.
3. Copy the latest released `tinkers-overgeared-1.21.1-<version>.jar` into your profile's `mods` folder.
4. Start the game or server.

The mod registers the `axe`, `sword`, `hammer`, `handle`, `binding`, `bow`, and `armor` blueprint types through Overgeared's datapack reload system. No manual `availableToolTypes` config edit is needed.

## CurseForge profile

Build an importable CurseForge profile with:

```powershell
.\gradlew.bat curseForgeProfile
```

The generated ZIP is written to `build/distributions/` and includes the pinned dependency downloads in its manifest.

## Build from source

Use JDK 21:

```powershell
.\gradlew.bat build
```

The compiled mod jar is written to `build/libs/`.

## Technical documentation

- [Version 1.4.1 notes](versions/1.4.1.md) — material-dependent cooling, revised forging patterns and persistent tool quality
- [Version 1.4.0 notes](versions/1.4.0.md) — connected fuel tanks, temperature-based cooling, diagnostics and steel compatibility
- [Version 1.3.0 notes](versions/1.3.0.md) — Twilight Forest material compatibility and animated heated texture metadata
- [Version 1.2.2 notes](versions/1.2.2.md) — add-on provider API foundation and diagnostics
- [Version 1.2.1 notes](versions/1.2.1.md) — datapack compatibility authoring in progress
- [Version 1.2.0 notes](versions/1.2.0.md) — internal compatibility diagnostics and route-backed recipe variants
- [Version 1.1.0 notes](versions/1.1.0.md) — improved JEI/EMI recipe viewer integration and tool quality breakdown
- [Compatibility inspection](docs/compatibility-inspection.md) — operator command for explaining item and Tinkers part detection
- [Datapack compatibility authoring](docs/datapack-compatibility.md) — exact source-item opt-in, route requirements, heated-output limits, and troubleshooting
- [Compatibility add-on API](docs/compatibility-api.md) — draft provider contracts, lifecycle, and current integration status
- [Metal ingot detection](docs/metal-ingot-detection.md) — material rules, casting eligibility, and cooling behavior
- [Heat texture engine](docs/heat-texture-engine.md) — pixel mapping and build-time texture generation
- [Version 1.0.0 notes](versions/1.0.0.md) — first stable release and complete manufacturing paths

## Transform any texture PNG

Give the standalone tool any PNG texture and an output path. No item ID, material name, or part lookup is required:

```powershell
.\gradlew.bat heatTexture `
  "-PheatInput=D:\textures\steel_ingot.png" `
  "-PheatOutput=D:\textures\steel_ingot_heated_preview.png"
```

Replace `D:\textures\steel_ingot.png` with any still PNG texture. The output keeps the same dimensions and alpha. Minecraft `.png.mcmeta` animations are detected and rejected with a clear message because this tool does not transform animation frames or rewrite metadata. Runtime resource lookup and atlas registration are separate steps.

## Coverage and limits

The compatibility covers the mapped Overgeared metal toolhead recipes and the added Tinkers broad axe head, broad blade, tough handle, tough binding, bow limb, bow grip, large plate, four armor plating parts, and maille. Eligibility depends on the configured metal rules, a Tinkers melting/material route, and stats that the target part accepts. Composite-fluid routes are supported for materials such as Fiery.

Arrow parts, bowstrings, shield cores, and Slimesuit parts remain outside the heated-metal recipe path because they are builder-only, non-metal, or composite parts in Tinkers. The new anvil patterns for additional parts are compatibility recipes and do not reproduce an Overgeared source pattern. Third-party material coverage has not been verified.

## Steel compatibility

Overgeared's steel holder points to `tconstruct:steel_ingot`. A NeoForge registry alias resolves the old `overgeared:steel_ingot` ID to that same item, including in Overgeared's required tag entries. Both `c:ingots` and `c:ingots/steel` keep contributions from the installed mods. Generated data overrides change exact item references and preserve the original recipe, advancement and loot modifier IDs. The stock Overgeared jar stays installed.
