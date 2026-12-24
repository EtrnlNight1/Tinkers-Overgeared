# Metal ingot detection

The 0.2.2 hot-casting path uses this data-driven detector to select eligible Tinkers casting outputs. The material rules live in `src/main/resources/tinkers_overgeared/metal_ingot_rules.json`. That JSON is loaded at startup by the detector and also drives build-time heated item resource generation.

## Rules

The file holds three distinct material vocabularies:

- `periodic_table_metals`: named elements classified as metals. Metalloids such as silicon and boron are intentionally absent.
- `vanilla_and_common_materials`: Netherite and familiar alloys or Minecraft materials that are not element names.
- `modded_and_extra_materials`: known modded materials, initially covering Tinkers' alloys and materials found in the local profile audit.

Material names are matched as complete underscore-separated phrases. This avoids substring matches such as `iron` in `ironwood`; the longest matching phrase wins, so `cast_iron` is identified as one material instead of only `iron`. Hyphens and periods normalize to underscores. Add spelling variants and registry-name aliases directly to the appropriate list. The known spelling pairs `aluminum`/`aluminium` and `cesium`/`caesium` share one canonical heated item path, avoiding duplicate output item registrations.

The detector first rules out items tagged `tconstruct:casts` for both ingot and part heating. A gold mold can melt back into gold and still needs to stay a mold when the player makes it above a heat source. For automatic ingot detection, the item must have an ingot tag or the complete word `ingot` in its normalized registry path. Excluded forms such as nuggets, plates and scraps are checked before material lookup. Explicit item includes, the datapack opt-in and a source provider can identify unusual ingot forms. The cast exclusion always applies.

For eligible ingots, the detector checks Tinkers' live melting route. If the item's melting fluid maps through Tinkers' active material-casting lookup to a material in Tinkers' `compatibility_metals` or `compatibility_metals/alloys` tags, or to a configured material, the detector returns that material. The exact `MaterialId`, including its namespace, is retained for downstream tool-part material resolution.

If no recipe-backed metal route is available, the conservative fallback requires an effective item tag whose path is exactly `ingots` or begins with `ingots/`, unless the item ID is explicitly included. Tag keys are enumerated from the live item registry and membership is checked against effective stack tags. This handles root tags and material tags such as `c:ingots/steel`, including datapack tag composition. The detector then matches the registry path or a material-specific tag against the configured vocabulary. `include_ids` can opt in exceptional item IDs that lack an ingot tag. `exclude_ids` always wins. `excluded_words` rejects item forms such as heated items, dusts, nuggets, plates, and scraps. `exclude_material_ids` removes known non-metal materials that Tinkers includes in broad compatibility-metal tags.

Datapacks can explicitly opt an unusual source item into the recipe-backed route with the compatibility-owned `tinkers_overgeared:casting_heat_ingots` item tag. This bypasses only the detector's metal-name/tag evidence check: the item still needs a Tinkers melting route whose fluid resolves to a material-casting result. The resolved `MaterialId` remains authoritative. Since this is an explicit allowlist, only add actual cold ingots with a valid Tinkers melt/cast route. See [Datapack compatibility authoring](datapack-compatibility.md) for a working tag example and the heated-output limits.

`MetalIngotDetector.findMetalPart(ItemStack)` detects material-bearing Tinkers tool parts directly. It requires an `IToolPart`, a valid `IMaterialItem` material, support for that material and its part stat type, a Tinkers compatibility-metal/alloy material tag or legacy configured-material match, and an active Tinkers material casting-fluid route. It returns the full `MaterialId` and the tag evidence. The `exclude_material_ids` list can remove materials that use compatibility metal features but should not count as metal parts.

`include_ids` can opt in exceptional item IDs that lack an ingot tag. `exclude_ids` always wins. `excluded_words` rejects forms such as heated items, dusts, nuggets, plates, and scraps even when a material word or ingot tag matches. The word `cast` is deliberately not excluded by itself, so `cast_iron` can be recognized.

## Casting flow

For an ingot casting-table result to heat, it must match a configured material or have a recipe-backed route explicitly opted into with the `tinkers_overgeared:casting_heat_ingots` tag, pass Tinkers' `MeltingRecipeLookup.canMelt` check, resolve to an available heated output item, and have an allowed heat source directly below the table. For a material-bearing part, `findMetalPart` validates the Tinkers part, material stats, metal/alloy evidence, and material casting-fluid route. The heat sources are fire, soul fire, lava, and magma blocks. The casting preview and completed cast run through the same conversion logic.

One heated item is registered for each unique configured material path before the item registry freezes. Where an appropriately tagged Overgeared heated ingot exists, it is used. Otherwise, the compatibility item is used. Every heated casting output stores the cold source ingot ID in a synced data component. Overgeared's quenching and timer-cooling paths read that component to restore the exact source item without requiring a fixed cooling recipe for every ingot.

Heated Tinkers parts keep their original part item and material data. Casting sets Overgeared's synced `HEATED_COMPONENT` and clears stale heated-time state. The client renderer uses a separate material-model cache for stacks carrying that heated component; while baking that model it requests the `_heated` sibling sprite and retains the original material tint and emissivity. Cold stacks continue using the original sprite.

The existing Overgeared anvil recipe set consumes the generated `tinkers_overgeared:heated_ingots` tag and creates material parts. Recipes using `need_quenching: true` already mark their output heated and unpolished in Overgeared. The configured-material list feeds those heated-ingot tags and generated hot material-part sprites. Add missed supported materials to the configured vocabulary; use `exclude_material_ids` for tagged materials that must not be treated as metals.

The cooling timer starts on the first player-inventory or container tick; time spent as a newly dropped item does not start it. Once started, the timer continues if dropped. Quenching it with water or a water cauldron cools it immediately.

## Known limits

- The broad vocabulary and exclusion rules in `metal_ingot_rules.json` are loaded from the mod jar; changing those lists requires rebuilding the mod. The `casting_heat_ingots` item tag is datapack-reloadable and provides a narrow exact opt-in for unusual source IDs without weakening route validation.
- The recipe-backed ingot map follows Tinkers' registered melting-fluid and material-casting lookups. Items handled only by third-party custom melting logic outside those lookups need an explicit item include or legacy vocabulary rule.
- Heated item types are registered before registry freeze from the configured material lists. A datapack can use an already registered Overgeared `heated_<source path>` item when that item is in `overgeared:heated_metals`; otherwise an unknown material still needs a mod update to register a heated item. Datapacks cannot add item registry entries after startup. Build-time heated sprites likewise cover configured materials and source textures found in the pinned Neo Tinkers jar.
- The configured lists are an audited starting set, not a claim that every mod's material vocabulary is complete. Unknown material names need explicit additions.
- A NeoForge item registry alias resolves `overgeared:steel_ingot` to `tconstruct:steel_ingot` before tag validation. The shared `c:ingots` and `c:ingots/steel` tags use the installed packs' contributions. A tag entry alone does not establish a supported melting route.

## Coverage checks

Before extending the supported lists, inspect runtime tags with representative items: vanilla metals, Tinkers steel/cobalt and named alloys, Overgeared steel/heated forms, and items with only `c:ingots/<material>` membership. Keep exclusions for confirmed false positives and preserve the rule that the material's Tinkers melting route must be verified.
