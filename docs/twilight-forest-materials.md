# Twilight Forest material compatibility

This integration uses the material and fluid data already supplied by Twilight Forest and Neo Tinkers. It does not add a new Tinkers material, item, or casting recipe.

## Steeleaf

Neo Tinkers v41 defines `tconstruct:steeleaf` when `c:ingots/steeleaf` is populated. Its material route uses `tconstruct:molten_steeleaf`. The compatibility detector resolves the ingot through the live Tinkers melt/casting data, validates the selected Tinkers part's material support and stats, and requires a casting-fluid route. When a cast part is produced above a tagged Overgeared heat source, the compatibility hook marks that same Tinkers part stack heated.

## Fiery

Neo Tinkers v41 defines `tconstruct:fiery` when `c:ingots/fiery` is populated. Fiery is a composite route: the fiery ingot melts into `tconstruct:fiery_liquid`, and Neo Tinkers' material-fluid recipe applies that fluid with `tconstruct:iron` as the input material. The detector therefore checks Tinkers composite-fluid routes for both source ingots and material-bearing parts. It rejects ambiguous fluid-to-material results unless the source item ID or its material-specific ingot tag identifies one output material.

When a fiery part is cast over a tagged heat source, the existing cast-output hook leaves the Tinkers item ID and material component intact and adds Overgeared's heated component. The same part can then enter the dynamic heated-part reforging path if it has valid material stats and a Tinkers casting or composite route.

## Heated ingots and dynamic recipes

Adding `steeleaf` and `fiery` to the configured material vocabulary registers `tinkers_overgeared:heated_steeleaf_ingot` and `tinkers_overgeared:heated_fiery_ingot` at startup. The existing source-aware cast hook creates those items from eligible cold ingot casts over tagged heat sources. The dynamic forging resolver uses the stored cold source item and live Tinkers route to choose the resulting part material. JEI/EMI variants use the same material detection and heated-item lookup.

The Neo Tinkers Fiery pick-head sprite is a 16×32 animated PNG with two 16×16 frames and an adjacent `.png.mcmeta` file (`frametime: 18`, interpolated). The first generated heated sprite preserved both frames in the PNG but omitted the metadata. Minecraft then treated the two stacked frames as one 16×32 image, rendering two separated copies on the part. The generator now copies source animation metadata with the heated image, so Minecraft displays the intended frame. Recheck the Fiery pick head in game to confirm the duplicate is gone.

Ironwood remains excluded. Its material exists, but its ingot melts into iron and gold rather than a dedicated Ironwood fluid route. Native Twilight Forest tools remain ordinary finished items, not Tinkers `IToolPart` stacks.

## In-game verification status

The user reports that the Fiery liquid-to-iron-pick-head cast works when enough fluid is present, and that the heated Fiery pick-head texture now renders correctly after the `.png.mcmeta` fix. Neo Tinkers uses a 250 mB base Fiery material-fluid amount and an item cost of 2 for pick heads, so the composite cast requires 500 mB. The user noticed an apparent bucket-fill issue and asked not to investigate it further.

The Java 21 build passes and the updated jar is installed in the CurseForge profile. Broader part-family checks were not individually reported, so the following remain useful regression checks:

1. Steeleaf ingot melts to molten Steeleaf; Fiery ingot melts to 250 mB of fiery liquid with its iron byproduct.
2. Steeleaf part casting uses molten Steeleaf. Fiery part casting uses fiery liquid and an iron material input. Tinkers assigns the pick head an item cost of 2, so Fiery's base 250 mB recipe scales to 500 mB for one pick head; use two Fiery ingots' worth of liquid.
3. Put a block in `tinkers_overgeared:casting_heat_sources` under a Tinkers casting table. Cast a Steeleaf part and a Fiery part; each output should retain its Tinkers material and be marked heated. Check that the heated Fiery pick head no longer appears doubled.
4. Run `/tinkers_overgeared compat inspect` while holding each cold ingot and each cast part. Fiery ingot inspection should name the composite route and `tconstruct:iron` input.
5. Use each heated part in the dynamic anvil reforge route; confirm material and quality data are preserved, then confirm normal cooling clears the heated state.
6. Check JEI output materials and recipe entries for both materials, and verify representative head, handle, and binding part families.

See also [Datapack compatibility authoring](datapack-compatibility.md) and [Compatibility inspection command](compatibility-inspection.md).
