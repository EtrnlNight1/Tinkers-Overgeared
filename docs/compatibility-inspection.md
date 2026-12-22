# Compatibility inspection command

Operators can inspect the item in their main hand with:

```text
/tinkers_overgeared compat inspect
```

The command requires permission level 2 and runs on the logical server. It examines only the held stack. It reports matching effective ingot tags, whether an exact item exclusion or inclusion applies, whether the datapack `tinkers_overgeared:casting_heat_ingots` opt-in applies, Tinkers melting/material-casting or composite-route evidence, configured name/tag matches, and the final ingot detector decision. For Tinkers part items it also reports the material, compatibility-tag evidence, and casting/composite-route result or the first relevant rejection reason.

The report is diagnostic only and uses the existing detector rules; it does not change which items or parts are accepted. An exact `include_ids` match only opts an item into detection and does not assign a Tinkers material. The datapack tag is also an opt-in, but requires a live Tinkers melting-fluid to material-casting or composite-fluid route and does not assign a material itself.

This command does not inspect offhand/inventory contents, enumerate every possible part family for an ingot, or run a full recipe simulation. See [Datapack compatibility authoring](datapack-compatibility.md) for the supported tag-based extension and its heated-output limits.
