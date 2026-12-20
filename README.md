# Tinkers' Construct x Overgeared

A private NeoForge compatibility mod for Minecraft 1.21.1. It routes eligible Tinkers' metal ingots through Overgeared's heated anvil process and returns native Tinkers' parts, then carries Overgeared part quality into newly assembled Tinkers' tools.

## Developed and tested against

The compatibility mod and its dependencies were developed and tested together with these versions. Install the same versions on both the client and server:

| Dependency | Version |
| --- | --- |
| Minecraft | 1.21.1 |
| Java | 21 |
| NeoForge | 21.1.268 |
| [Neo Tinkers'](https://www.curseforge.com/minecraft/mc-mods/neotinkers/files/10422682) | 1.21.1-3.12.1-v41 |
| [Neo Mantle](https://www.curseforge.com/minecraft/mc-mods/neomantle/files/10422731) | 1.21.1-1.21.0-v31 |
| [Overgeared](https://www.curseforge.com/minecraft/mc-mods/overgeared/files/10437022) | 1.21.1-1.7.5 NeoForge |

Other versions may work, but have not been verified and are not guaranteed to be compatible.

Overgeared's steel registration is redirected by a Mixin in this compatibility mod, and higher-priority data overrides replace its steel recipe and tag references. This keeps the stock Overgeared jar installed while using only `tconstruct:steel_ingot` as the registered steel ingot.

## Included mechanics

### Hot ingot casting

If an eligible ingot is cast on a Tinkers' casting table with a supported heat source directly underneath, the finished output becomes a heated ingot. The preview and completed cast use the same rule. Campfires are excluded because they are not hot enough.

Eligibility requires a configured metal name, membership in an aggregate or material-specific ingot tag, and a Tinkers melting recipe for the cold item. Existing Overgeared heated items are used where available. Otherwise, the mod returns a generated heated item carrying the cold source item ID. This item is also added to Overgeared's `heated_metals` tag. Supported blocks are fire, soul fire, lava, and magma blocks. Campfires are excluded.

The build generates heated textures from Tinkers ingot textures when present. Materials without a Tinkers source texture currently use Overgeared's heated iron sprite. The heated stack stores its cold source item ID, so quenching or timer cooling restores the exact item that was cast.

### Overgeared anvil recipes for Tinkers' parts

Overgeared's heated forging patterns output native Tinkers' parts with the correct material data:

| Part | Materials |
| --- | --- |
| Pick head | Iron, copper, steel |
| Small axe head (both mirrored patterns) | Iron, copper, steel |
| Small blade | Iron, copper, steel |
| Adze head (from the Overgeared shovel-head pattern) | Iron, copper, steel |
| Hammer head | Iron, copper, steel |
| Tool handle | Iron, copper, steel |
| Tool binding | Iron, copper, steel |

Iron hammer heads now use the same two-ingot diagonal pattern as copper and steel. Copper and steel Tinkers' hammer heads can also be crafted into their matching Overgeared smithing hammers; the recipes check the part's Tinkers material data and carry Overgeared quality through crafting.

The Overgeared minigame and its quality, polishing, quenching, and blueprint behavior are kept where the forging recipe uses them. Handle and binding recipes accept optional dedicated blueprints. Without a matching blueprint, Overgeared caps their quality at Well; matching blueprints allow normal blueprint quality progression. Both types use Overgeared's generic blueprint item and shared texture. A binding uses two heated ingots with one empty slot between them horizontally; a handle uses the same spaced pattern vertically. Each produces two parts, so both recipes cost one ingot per part. Overgeared accepts each pattern anywhere in the anvil grid; it does not rotate the patterns.

For dedicated servers, add `handle` and `binding` to Overgeared's server config `availableToolTypes` list so the client blueprint workbench can show both types.

### Quality on assembled tools

When a new tool is assembled in the Tinker Station, the mod averages quality over nonempty part inputs. Parts without quality contribute zero. If no part has quality, the tool receives no quality adjustment. An unpolished part lowers the result by one tier. The assembled tool stores a synced quality tier and displays the resulting Overgeared quality name in its tooltip. The quality multipliers are applied to tool durability and mining speed.

Existing tools being modified are not recalculated, so quality multipliers are not applied repeatedly.

## Coverage limits

This prototype covers every current Overgeared metal toolhead recipe that has a Tinkers counterpart, plus iron, copper, and steel tool handles and bindings. There is no iron hammer-head recipe in Overgeared. Tinkers broad axe heads and blades, bow parts, armor parts, and statless arrow parts do not have direct matching Overgeared anvil recipes. Overgeared plates do not match Tinkers' large-plate costs or quality flow cleanly.

The 0.1.7 build displays assembled tool quality using Overgeared's colored quality label and combines distinct creator names from the assembled parts into the tool's Made by tooltip.

## Install

For an existing profile, place `build/libs/tinkers-overgeared-1.21.1-0.2.2.jar` in its `mods` folder alongside the stock dependencies above. The `curseForgeProfile` task builds an importable profile ZIP using the stock Overgeared download.

To generate an importable CurseForge profile ZIP, run the `curseForgeProfile` Gradle task; it places the ZIP in `build/distributions/`.

## Build

Use a JDK 21 installation:

```bash
# Linux or macOS
./gradlew jar

# Windows PowerShell
.\gradlew.bat jar
```

For development, use `runClient` or `runServer`. Gradle extracts Neo Tinkers' and Neo Mantle jars for compilation and development, and generates data overrides from the pinned Overgeared jar for local runs and profile packaging.

## Heat texture preview tool

The standalone mapper can turn any PNG into a heated texture preview without knowing the item's registry ID. It preserves dimensions and transparency. Example in Windows PowerShell:

```powershell
.\gradlew.bat heatTexture `
  "-PheatInput=D:\textures\steel_ingot.png" `
  "-PheatOutput=D:\textures\steel_ingot_heated_preview.png"
```

The tool is for reviewing the color transform. The final item-to-texture mappings and atlas integration remain separate decisions; no runtime model scan or atlas replacement is used by this tool.
