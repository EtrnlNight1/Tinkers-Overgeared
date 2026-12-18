# Tinkers' Construct x Overgeared

A NeoForge compatibility mod that combines Overgeared parts with Neo Tinkers' tool recipes on Minecraft 1.21.1.

The current prototype adds support for building a **Hand Axe** with an Overgeared Iron Axe Head. It also adds test parts for validating quality propagation and applies an averaged Overgeared forging quality to assembled tools.

> This is a prototype. Native Tinkers' parts continue to use the standard recipes, and part swapping or recipe viewer integration is not supported.

## Requirements

Install the compatibility jar and all required mods on both the client and the server:

| Dependency | Required version |
| --- | --- |
| Minecraft | 1.21.1 |
| Java | 21 |
| [NeoForge](https://neoforged.net/) | 21.1.268 or newer compatible release |
| [Neo Tinkers'](https://www.curseforge.com/minecraft/mc-mods/neotinkers/files/10124931) | 1.21.1-3.12.1-v40 or compatible |
| [Neo Mantle](https://www.curseforge.com/minecraft/mc-mods/neomantle/files/10298224) | 1.21.1-1.21.0-v30 or compatible |
| [Overgeared](https://www.curseforge.com/minecraft/mc-mods/overgeared/files/10268552) | 1.21.1-1.7.3 for NeoForge |

The versions above are the versions pinned and used for development.

## Installation

The repository includes a CurseForge profile packaging task. A source build is also available for development.

### From a packaged profile

Import the generated `.zip` in the CurseForge app:

1. Open Minecraft, then select **Import**.
2. Choose the profile ZIP.
3. Launch the generated profile.

The profile manifest downloads NeoForge and the three dependency mods; the compatibility jar is stored in the profile's mod overrides.

### Existing profile

Place the compatibility jar from `build/libs/` in the profile's `mods` folder, alongside compatible NeoForge, Neo Tinkers', Neo Mantle, and Overgeared jars.

## Making a Hand Axe

Open the **Tinker Station** and select **Hand Axe**. Place one part in each slot.

| Slot | Input |
| --- | --- |
| Top | Overgeared Iron Axe Head or a native Tinkers' Small Axe Head |
| Lower left | A Tinkers' Tool Handle in the chosen material |
| Right | A Tinkers' Tool Binding in the chosen material |

The external head supplies the Tinkers' iron material. The handle and binding keep their selected materials.

## Quality test parts

The `Tinkers x Overgeared Test Parts` creative tab contains Poor and Expert versions of the three Hand Axe parts. Their tooltips display the test quality assigned by this mod.

For a tool assembled with test parts, the mod averages quality across the three inputs and rounds it to an Overgeared forging tier:

| Average | Overgeared result |
| --- | --- |
| 0 | Poor |
| 1 | Well |
| 2 | Expert |

Native or unmarked parts contribute `0`. The average is also stored in the assembled tool's custom data for development and tooltip display.

## How the compatibility recipe works

The [Hand Axe station layout](src/main/resources/data/tconstruct/tinkering/station_layouts/hand_axe.json) accepts both native Small Axe Heads and the [external iron head tag](src/main/resources/data/tinkers_overgeared/tags/item/iron_small_axe_heads.json).

The [mapped recipe](src/main/resources/data/tinkers_overgeared/recipe/hand_axe/iron_head.json) associates the external input with the native `tconstruct:small_axe_head` and Tinkers' iron material.

[MappedPartRecipe](src/main/java/dev/etrnlnight1/tinkersovergeared/MappedPartRecipe.java) replaces the external part with a temporary native part in a station-only view. This lets Neo Tinkers' match and assemble the tool without changing or consuming the original slot contents during preview.

## Building

Use JDK 21. The Gradle wrapper downloads Gradle and the pinned dependencies; no sibling repositories are required.

```bash
# Linux or macOS
./gradlew assemble

# Windows PowerShell
.\gradlew.bat assemble
```

The compatibility jar is written to `build/libs/`.

To build an importable CurseForge profile ZIP:

```bash
./gradlew curseForgeProfile
```

The ZIP is written to `build/distributions/`.

For development, run `./gradlew runClient` or `./gradlew runServer`. Gradle extracts the bundled mod from Neo Mantle for compilation and development runs. Players should install the normal Neo Mantle download.

## Scope

- New Hand Axe construction with an Overgeared or test Small Axe Head
- Native Tinkers' Small Axe Head recipes remain unchanged
- Averaged quality propagation for the three test-capable slots
- No part swapping
- No recipe viewer integration
- No general-purpose external-part mapping beyond the Hand Axe layout
