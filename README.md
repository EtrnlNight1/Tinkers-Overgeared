# Tinkers' Construct x Overgeared

A private NeoForge compatibility mod for Minecraft 1.21.1. It routes eligible Tinkers' metal ingots through Overgeared's heated anvil process and returns native Tinkers' parts, then carries Overgeared part quality into newly assembled Tinkers' tools.

## Requirements

Install the compatibility jar and dependencies on both the client and server:

| Dependency | Pinned version |
| --- | --- |
| Minecraft | 1.21.1 |
| Java | 21 |
| NeoForge | 21.1.268 |
| [Neo Tinkers' (experimental v40-exp.3)](https://www.curseforge.com/minecraft/mc-mods/neotinkers/files/10194664) | 1.21.1-3.12.1-v40-exp.3 |
| [Neo Mantle](https://www.curseforge.com/minecraft/mc-mods/neomantle/files/10298224) | 1.21.1-1.21.0-v30 |
| [Overgeared](https://www.curseforge.com/minecraft/mc-mods/overgeared/files/10268552) | 1.21.1-1.7.3 NeoForge |

## Included mechanics

### Hot ingot casting

If an eligible ingot is cast on a Tinkers' casting table with a supported heat source directly underneath, the finished output becomes Overgeared's corresponding heated ingot. The preview and completed cast use the same rule. Campfires are excluded because they are not hot enough.

By default, eligible ingots are iron, copper, and Tinkers' steel. Supported blocks are fire, soul fire, lava, and magma blocks. The block and item lists are data tags, so datapacks can extend them.

### Overgeared anvil recipes for Tinkers' parts

Overgeared's heated forging patterns output native Tinkers' parts with the correct material data:

| Part | Materials |
| --- | --- |
| Pick head | Iron, copper, steel |
| Small axe head (both mirrored patterns) | Iron, copper, steel |
| Small blade | Iron, copper, steel |
| Adze head (from the Overgeared shovel-head pattern) | Iron, copper, steel |
| Hammer head | Copper, steel |

The Overgeared minigame and its quality, polishing, quenching, and blueprint behavior are kept where the upstream forging recipe uses them. Matching blueprints are accepted but remain optional, as in Overgeared's current recipes. Each forging produces one Tinkers' part.

### Quality on assembled tools

When a new tool is assembled in the Tinker Station, the mod averages quality over nonempty part inputs. Parts without quality contribute zero. If no part has quality, the tool receives no quality adjustment. An unpolished part lowers the result by one tier. The quality multipliers are applied to tool durability and mining speed.

Existing tools being modified are not recalculated, so quality multipliers are not applied repeatedly.

## Coverage limits

This prototype covers direct Overgeared metal-head patterns with Tinkers counterparts. Tinkers broad axe heads and blades, handles, bindings, bow parts, armor parts, and statless arrow parts do not have direct matching Overgeared anvil recipes. Overgeared iron and copper plates do not match Tinkers' large-plate costs or quality flow cleanly, and Overgeared steel plate forging is disabled upstream.

This build is source-complete for the listed mechanics but still needs in-game validation with the pinned mod profile. In particular, test each heat source, the cast preview/output, every anvil pattern, material assignment, quality and polishing, quenching, tool stats, and save/reload behavior.

## Install

For an existing profile, place `build/libs/tinkers-overgeared-1.21.1-0.1.4.jar` in its `mods` folder alongside the dependencies above.

To generate an importable CurseForge profile ZIP, run the `curseForgeProfile` Gradle task; it places the ZIP in `build/distributions/`.

## Build

Use a JDK 21 installation:

```bash
# Linux or macOS
./gradlew jar

# Windows PowerShell
.\gradlew.bat jar
```

For development, use `runClient` or `runServer`. Gradle extracts bundled Neo Tinkers' and Neo Mantle jars for compilation and development; players should install the regular CurseForge downloads above.
