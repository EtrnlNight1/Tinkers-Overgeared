# Compatibility inspection command

Operators can inspect the item in their main hand with:

```text
/tinkers_overgeared compat inspect
```

The command requires permission level 2 and runs on the logical server. It examines only the held stack. It reports matching effective ingot tags, whether an exact item exclusion or inclusion applies, Tinkers melting/material-casting evidence, configured name/tag matches, and the final ingot detector decision. For Tinkers part items it also reports the material, compatibility-tag evidence, and casting-route result or the first relevant rejection reason.

The report is diagnostic only and uses the existing detector rules; it does not change which items or parts are accepted. An exact `include_ids` match only opts an item into detection and does not assign a Tinkers material. If the item ID is included but has no name, tag, or recipe-backed material mapping, it remains unusable as a dynamic forging material.

This first version does not inspect offhand/inventory contents, enumerate possible part families for an ingot, or run a full recipe simulation. A future 1.2.1 authoring format can add richer mapping validation separately.
