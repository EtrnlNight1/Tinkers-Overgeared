# Metal ingot detection

The 0.2.2 hot-casting path uses this data-driven detector to select eligible Tinkers casting outputs. The material rules live in `src/main/resources/tinkers_overgeared/metal_ingot_rules.json`. That JSON is loaded at startup by the detector and also drives build-time heated item resource generation.

## Rules

The file holds three distinct material vocabularies:

- `periodic_table_metals`: named elements classified as metals. Metalloids such as silicon and boron are intentionally absent.
- `vanilla_and_common_materials`: Netherite and familiar alloys or Minecraft materials that are not element names.
- `modded_and_extra_materials`: known modded materials, initially covering Tinkers' alloys and materials found in the local profile audit.

Material names are matched as complete underscore-separated phrases. This avoids substring matches such as `iron` in `ironwood`; the longest matching phrase wins, so `cast_iron` is identified as one material instead of only `iron`. Hyphens and periods normalize to underscores. Add spelling variants and registry-name aliases directly to the appropriate list.

An item must be in an effective item tag whose path is exactly `ingots` or begins with `ingots/`, and its registry path or a matching material-specific tag must name a configured material. Tag keys are enumerated from the live item registry and membership is checked against the effective item stack tags. This handles root tags and material tags such as `c:ingots/steel`, including datapack tag composition.

`include_ids` can opt in exceptional item IDs that lack an ingot tag. `exclude_ids` always wins. `excluded_words` rejects forms such as heated items, dusts, nuggets, plates, and scraps even when a material word or ingot tag matches. The word `cast` is deliberately not excluded by itself, so `cast_iron` can be recognized.

## Casting flow

For a casting-table result to heat, it must match a configured material (or the legacy `casting_heat_ingots` tag), pass Tinkers' `MeltingRecipeLookup.canMelt` check, and have an allowed heat source directly below the table. The heat sources are fire, soul fire, lava, and magma blocks. The casting preview and completed cast run through the same conversion logic.

One heated item is registered for each unique configured material path before the item registry freezes. Where an appropriately tagged Overgeared heated ingot exists, it is used. Otherwise, the compatibility item is used. Every heated casting output stores the cold source ingot ID in a synced data component. Overgeared's quenching and timer-cooling paths read that component to restore the exact source item without requiring a fixed cooling recipe for every ingot.

The cooling timer starts on the first player-inventory or container tick; time spent as a newly dropped item does not start it. Once started, the timer continues if dropped. Quenching it with water or a water cauldron cools it immediately.

## Known limits

- The JSON is data-driven but loaded from the mod jar at startup; editing it requires rebuilding the mod. Datapack-reloadable rules are future work.
- `MeltingRecipeLookup.canMelt` may miss items accepted only through dynamic or material-based melting routes. Those items can remain cold and need separate validation before being claimed as supported.
- The configured lists are an audited starting set, not a claim that every mod's material vocabulary is complete. Unknown material names need explicit additions.
- Shared `c:ingots` tags are replaced with the pinned Neo Tinkers set so the removed Overgeared steel item cannot leave invalid references. Third-party additions are intentionally outside the current supported-mod scope.

## Coverage checks

Before extending the supported lists, inspect runtime tags with representative items: vanilla metals, Tinkers steel/cobalt and named alloys, Overgeared steel/heated forms, and items with only `c:ingots/<material>` membership. Keep exclusions for confirmed false positives and preserve the rule that the material's Tinkers melting route must be verified.
