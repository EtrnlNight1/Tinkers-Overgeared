# Tinkers’ Construct × Overgeared

Version 0.1.0 adds one way to build a **Hand Axe** in the Tinker Station. An Overgeared Iron Axe Head fills the Small Axe Head slot and supplies the Tinkers’ iron material.

## Quick install

Open the [prototype release](https://github.com/EtrnlNight1/Tinkers-construct-x-Overgeared/releases/tag/v0.1.0-prototype) and download **tinkers-overgeared-1.21.1-0.1.0-curseforge.zip** under Assets. Leave it zipped. In the CurseForge app, select Minecraft → Import → Choose .zip file. The new profile includes this mod and downloads its three dependencies. GitHub’s automatic source archives are for developers.

## Adding the mod to an existing profile

Use Minecraft Java 1.21.1 with Java 21. Install the compatibility jar and the three mods below on both the client and the server. These are the versions used for development.

| Dependency | Version |
| --- | --- |
| [NeoForge](https://neoforged.net/) | 21.1.268 |
| [Neo Tinkers’](https://www.curseforge.com/minecraft/mc-mods/neotinkers/files/10124931) | 1.21.1-3.12.1-v40 |
| [Neo Mantle](https://www.curseforge.com/minecraft/mc-mods/neomantle/files/10298224) | 1.21.1-1.21.0-v30 |
| [Overgeared](https://www.curseforge.com/minecraft/mc-mods/overgeared/files/10268552) | 1.21.1-1.7.3 for NeoForge |

## Making a hand axe

Open the **Tinker Station** and select **Hand Axe**. Place one part in each slot.

| Slot | Input |
| --- | --- |
| Top | Overgeared Iron Axe Head |
| Lower left | Tinkers’ Tool Handle in your chosen material |
| Right | Tinkers’ Tool Binding in your chosen material |

Take the axe from the output slot. The handle and binding keep their own materials. The head’s forging quality has no effect in this prototype. Native Tinkers’ small axe heads still use the original recipe.

This version covers new hand axes only. Part swapping and recipe viewer integration are outside this prototype.

## Building

Use a JDK 21 installation. Run `./gradlew assemble` on Linux or macOS, or `.\gradlew.bat assemble` in PowerShell. The compatibility jar is written to `build/libs/`. The wrapper downloads Gradle and resolves the pinned dependencies. No sibling repositories are required.

Run the `curseForgeProfile` task to build the import ZIP in `build/distributions/`. It includes the compatibility jar and a manifest referencing the upstream releases.

For development, `runClient` and `runServer` are available through the wrapper. Gradle extracts the mod inside Neo Mantle’s loader for the development classpath. Players should install the original Neo Mantle download.

## How the recipe works

The [hand axe layout](src/main/resources/data/tconstruct/tinkering/station_layouts/hand_axe.json) allows the native head and the [tag of external iron heads](src/main/resources/data/tinkers_overgeared/tags/item/iron_small_axe_heads.json). A higher priority data pack replacing the same layout must retain both choices.

The [recipe](src/main/resources/data/tinkers_overgeared/recipe/hand_axe/iron_head.json) names the output, external input, equivalent part and material. [MappedPartRecipe](src/main/java/dev/etrnlnight1/tinkersovergeared/MappedPartRecipe.java) finds the part in the tool definition and presents a temporary native part to Neo Tinkers’ for matching and construction. The station consumes the original inputs when the player takes the result. Viewing the preview never converts the item in the slot.
