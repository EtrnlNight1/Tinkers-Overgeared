# Tinkers' Construct x Overgeared

A NeoForge compatibility mod that lets Overgeared forge Tinkers' parts and carries Overgeared quality into Tinkers' tools on Minecraft 1.21.1.

The current prototype adds an Overgeared anvil recipe that shapes three heated iron ingots into a native Tinkers' Iron Small Axe Head. The result receives Overgeared's forging quality, heated, and unpolished components. When used in a **Hand Axe**, the compatibility averages quality across the three parts and applies the corresponding tool stat changes.

> This is a prototype. Native Tinkers' parts continue to use the standard recipes, and part swapping or recipe viewer integration is not supported.

## Requirements

Install the compatibility jar and all required mods on both the client and the server:

| Dependency | Required version |
| --- | --- |
| Minecraft | 1.21.1 |
| Java | 21 |
| [NeoForge](https://neoforged.net/) | 21.1.268 or newer compatible release |
| [Neo Tinkers' (experimental v40-exp.3)](https://www.curseforge.com/minecraft/mc-mods/neotinkers/files/10194664) | 1.21.1-3.12.1-v40-exp.3 (Alpha) |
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
| Top | Tinkers' Iron Small Axe Head forged on the Overgeared anvil, or another native Tinkers' Small Axe Head |
| Lower left | A Tinkers' Tool Handle in the chosen material |
| Right | A Tinkers' Tool Binding in the chosen material |

The forged head already contains Tinkers' iron material data. The handle and binding keep their selected materials.

## Quality test parts

The `Tinkers x Overgeared Test Parts` creative tab contains Poor and Expert versions of the three Hand Axe parts. Their tooltips display the test quality assigned by this mod.

For a tool assembled with test parts, the mod averages quality across the three inputs and rounds it to an Overgeared forging tier:

| Average | Overgeared result |
| --- | --- |
| 0 | Poor |
| 1 | Well |
| 2 | Expert |

Native or unmarked parts contribute `0`. If any quality-bearing ingredient is unpolished, the resulting average is lowered by one tier, matching Overgeared's crafting penalty. The effective average is stored in the assembled tool's custom data and shown in its tooltip.

## Forging the Iron Small Axe Head

Heat three iron ingots and shape them in the Overgeared smithing anvil using the axe head pattern. The [forging recipe](src/main/resources/data/tinkers_overgeared/recipe/iron_small_axe_head.json) outputs `tconstruct:small_axe_head` with its Iron material data. Overgeared adds the forging-quality data component to the result.

The [Hand Axe station layout](src/main/resources/data/tconstruct/tinkering/station_layouts/hand_axe.json) uses the native Tinkers' Small Axe Head slot. A Tinker Station hook reads Overgeared quality after the normal Hand Axe builder runs, preserving standard material combinations and handling whichever matching builder recipe Tinkers selects.

[MappedPartRecipe](src/main/java/dev/etrnlnight1/tinkersovergeared/MappedPartRecipe.java) operates only when at least one input part has quality data. Ordinary ungraded parts continue through Tinkers' standard recipe, so they receive no compatibility quality bonus or penalty.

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

For development, run `./gradlew runClient` or `./gradlew runServer`. Gradle extracts the bundled Neo Tinkers and Neo Mantle mod jars for compilation and development runs. Players should install the regular CurseForge downloads listed above.

## Scope

- Native Tinkers' Iron Small Axe Head forged through Overgeared
- Overgeared quality propagation from the parts into Hand Axes
- Ordinary ungraded Hand Axe construction remains neutral
- Averaged quality propagation for the three test-capable slots
- No part swapping
- No recipe viewer integration
- No general-purpose external-part mapping beyond the Hand Axe layout
