# Tinkers' Construct × Overgeared

**A NeoForge compatibility mod that connects Tinkers' metalworking with Overgeared's heated forging system.**

Cast eligible Tinkers ingots on a heated casting table, forge native Tinkers parts at an Overgeared anvil, and carry part quality into newly assembled Tinkers tools.

**Minecraft:** 1.21.1
**Mod loader:** NeoForge 21.1.268
**Current mod version:** 0.2.2
**Status:** Prototype

## What it adds

### Heated casting

- Recognizes configured metals from ingot tags and converts eligible casting-table outputs into heated ingots.
- Supports fire, soul fire, lava, and magma blocks beneath the casting table.
- Uses existing Overgeared heated items when available, with compatibility-owned heated items for additional materials.
- Stores the original cold ingot ID on each heated stack, so quenching or timer cooling restores the exact source item.
- Generates heated textures for recognized Neo Tinkers ingots while preserving fallback textures for unknown materials.

### Native Tinkers parts through Overgeared anvils

The mod provides Overgeared forging recipes that output real Tinkers parts with the correct material:

| Tinkers part | Supported materials |
| --- | --- |
| Pick head | Iron, copper, steel |
| Small axe head | Iron, copper, steel |
| Small blade | Iron, copper, steel |
| Adze head | Iron, copper, steel |
| Hammer head | Iron, copper, steel |
| Tool handle | Iron, copper, steel |
| Tool binding | Iron, copper, steel |

Each forging pattern uses Overgeared's anvil minigame and quality rules. Optional handle and binding blueprints allow normal blueprint quality progression; without a matching blueprint, their quality is capped at **Well**.

Copper and steel Tinkers hammer heads can also be forged into matching Overgeared smithing hammers. The recipes preserve the part's Tinkers material and Overgeared quality.

### Tool quality

When a tool is assembled at a Tinker Station:

- Nonempty parts contribute their Overgeared quality tier to the average.
- Parts without quality contribute zero.
- An unpolished part lowers the result by one tier.
- The assembled tool receives a synced quality tier that appears in its tooltip.
- Quality multipliers affect tool durability and mining speed.

Existing tools are not recalculated when modified.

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

Other versions may work, but they are not guaranteed to be compatible.

## Installation

1. Install NeoForge for Minecraft 1.21.1.
2. Install Neo Tinkers, Neo Mantle, and Overgeared.
3. Copy `tinkers-overgeared-1.21.1-0.2.2.jar` into your profile's `mods` folder.
4. Start the game or server.

For dedicated servers, add `handle` and `binding` to Overgeared's `availableToolTypes` server config list. This lets the client blueprint workbench expose both compatibility tool types.

### CurseForge profile

Build an importable CurseForge profile with:

```bash
./gradlew curseForgeProfile
```

The generated ZIP is written to `build/distributions/` and includes the pinned dependency downloads in its manifest.

## Build from source

Use JDK 21:

```bash
# Linux or macOS
./gradlew jar

# Windows PowerShell
.\gradlew.bat jar
```

The compiled mod jar is written to `build/libs/`.

Run a development client or server:

```bash
./gradlew runClient
./gradlew runServer
```

Gradle extracts the pinned Neo Tinkers and Neo Mantle jars for compilation and development, while generated heated-ingot resources and Overgeared data overrides are added during the build.

## Technical documentation

- [Metal ingot detection](docs/metal-ingot-detection.md) — material rules, casting eligibility, and cooling behavior
- [Heat texture engine](docs/heat-texture-engine.md) — pixel mapping and build-time texture generation
- [Version 0.2.2 notes](versions/0.2.2.md) — changes, verification, and known limits

## Heat texture preview

The standalone heat texture preview tool accepts any PNG and does not require an item ID:

```powershell
.\gradlew.bat heatTexture `
  "-PheatInput=D:\textures\steel_ingot.png" `
  "-PheatOutput=D:\textures\steel_ingot_heated_preview.png"
```

This command only previews the color transform. Runtime item mappings and the build-generated texture resources are handled separately.

## Coverage and limits

The compatibility currently covers:

- Every Overgeared metal toolhead recipe with a matching Tinkers counterpart
- Iron, copper, and steel handles and bindings
- Copper and steel Tinkers smithing hammers
- Iron, copper, steel, and recognized material ingots where the required Tinkers melting route exists

Not directly covered:

- Tinkers broad axe heads and broad blades
- Bows and armor parts
- Statless arrow parts
- Overgeared plates that do not match Tinkers part costs or quality behavior

The metal detector is data-driven, but its rules are loaded from the mod jar and require a rebuild to change. Third-party material coverage and datapack-reloadable rules are outside the current prototype scope.

## Steel compatibility

Overgeared's steel registration is redirected by a mixin, and generated higher-priority data overrides replace its steel recipe and tag references. The stock Overgeared jar remains installed, but only `tconstruct:steel_ingot` is treated as the registered steel ingot.
