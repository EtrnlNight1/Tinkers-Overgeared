# Tinkers' Construct x Overgeared

A private NeoForge compatibility mod for Minecraft 1.21.1. It routes eligible Tinkers' metal ingots through Overgeared's heated anvil process and returns native Tinkers' parts, then carries Overgeared part quality into newly assembled Tinkers' tools.

## Requirements

Install the compatibility jar and dependencies on both the client and server:

| Dependency | Pinned version |
| --- | --- |
| Minecraft | 1.21.1 |
| Java | 21 |
| NeoForge | 21.1.268 |
| [Neo Tinkers'](https://www.curseforge.com/minecraft/mc-mods/neotinkers/files/10422682) | 1.21.1-3.12.1-v41 |
| [Neo Mantle](https://www.curseforge.com/minecraft/mc-mods/neomantle/files/10422731) | 1.21.1-1.21.0-v31 |
| [Overgeared](https://www.curseforge.com/minecraft/mc-mods/overgeared/files/10437022) | 1.21.1-1.7.5 NeoForge |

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
| Tool handle | Iron, copper, steel |
| Tool binding | Iron, copper, steel |

The Overgeared minigame and its quality, polishing, quenching, and blueprint behavior are kept where the forging recipe uses them. Matching blueprints are accepted but remain optional for the head patterns. Handles and bindings do not require a blueprint. Each forging produces one Tinkers' part. Forged handles and bindings each consume one heated ingot, matching Tinkers' direct-cast cost of one ingot per part.

### Quality on assembled tools

When a new tool is assembled in the Tinker Station, the mod averages quality over nonempty part inputs. Parts without quality contribute zero. If no part has quality, the tool receives no quality adjustment. An unpolished part lowers the result by one tier. The quality multipliers are applied to tool durability and mining speed.

Existing tools being modified are not recalculated, so quality multipliers are not applied repeatedly.

## Coverage limits

This prototype covers every current Overgeared metal toolhead recipe that has a Tinkers counterpart, plus iron, copper, and steel tool handles and bindings. There is no iron hammer-head recipe in Overgeared. Tinkers broad axe heads and blades, bow parts, armor parts, and statless arrow parts do not have direct matching Overgeared anvil recipes. Overgeared plates do not match Tinkers' large-plate costs or quality flow cleanly.

The 0.1.5 build is validated to load to the CurseForge profile's main menu. Test each new handle/binding recipe and verify their material, quality, and polish transfer in the Tinker Station in-game.

## Install

For an existing profile, place `build/libs/tinkers-overgeared-1.21.1-0.1.5.jar` in its `mods` folder alongside the dependencies above.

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
