# Datapack compatibility authoring

This guide covers the 1.2.1 datapack extension for an unusual cold ingot item that already has a usable Neo Tinkers melting and material route. A route may be an ordinary casting-fluid recipe or a composite-fluid recipe with a declared input material. It does not add item registrations or invent a new Tinkers material. The server's item tags and recipe data remain the source of truth, so the same eligibility is used by casting, forging, JEI, and EMI.

## Explicitly allow an unusual source item

Add the source item to `tinkers_overgeared:casting_heat_ingots` in a datapack. This is an exact opt-in for item IDs whose names and existing tags do not identify their material clearly.

Example layout:

```text
my_compat_pack/
└── data/
    └── tinkers_overgeared/
        └── tags/
            └── item/
                └── casting_heat_ingots.json
```

`data/tinkers_overgeared/tags/item/casting_heat_ingots.json`:

```json
{
  "replace": false,
  "values": [
    "examplemod:foundry_puck"
  ]
}
```

Replace `examplemod:foundry_puck` with the real cold source item ID. The item still must satisfy all of these checks:

1. Neo Tinkers can melt the item to a fluid.
2. Neo Tinkers maps that fluid through a material-casting or composite-fluid route to a known material. For a composite route, its declared input material must make the route valid.
3. That material is supported by the forged Tinkers part when the ingot is later used at an anvil.
4. A heated item is available. Prefer a compatibility item already registered for the resolved material. If the item path ends in `_ingot`, the engine can also use `overgeared:heated_<source path>` when that existing item is in `overgeared:heated_metals`.
5. The heated item belongs to `tinkers_overgeared:heated_ingots`, which is the ingredient tag used by the dynamic anvil recipes. If using the Overgeared fallback item, add it to this tag too.

The compatibility tag bypasses the detector's item-name and ordinary metal-tag heuristics. Explicit item exclusions still take precedence. It does not bypass the Neo Tinkers melt/material route, part-stat validation, or availability of a heated output. Adding a broad tag such as `c:ingots` does not by itself opt an item into this explicit path.

## Inspect an item in game

Hold the cold source item and run this operator command:

```text
/tinkers_overgeared compat inspect
```

Use the report to check its item ID, matching item tags, Tinkers melting-fluid route, resolved material, and final detector result. Composite routes include their required input material in the report. If the route is missing, adding the compatibility tag cannot make the item a valid forging input. Fix or add the Tinkers melting/material route first.

## Add a missing heat source

The block below a Tinkers casting table must be in `tinkers_overgeared:casting_heat_sources`. A datapack can extend the tag with an existing block:

```text
data/tinkers_overgeared/tags/block/casting_heat_sources.json
```

```json
{
  "replace": false,
  "values": [
    "examplemod:industrial_burner"
  ]
}
```

This checks block identity only. It does not inspect a lit state or block entity state.

## Add a heated fallback item to forging inputs

When the resolved material does not have a compatibility-owned heated item, the source ID ends in `_ingot`, and an appropriately named Overgeared heated item already exists, add that item to the compatibility recipe ingredient tag if it is not already present:

```text
data/tinkers_overgeared/tags/item/heated_ingots.json
```

```json
{
  "replace": false,
  "values": [
    "overgeared:heated_example_ingot"
  ]
}
```

The detector still checks the cold source item stored on the heated stack. Dynamic viewer variants are created only when the cold item has an exact Tinkers material route, including a valid composite route, and the heated item satisfies the actual recipe ingredient. This keeps JEI/EMI choices aligned with runtime forging.

## What a datapack cannot add

Minecraft freezes item registries before a world loads datapacks. A datapack cannot create `tinkers_overgeared:heated_<new material>_ingot` for a material that this mod did not register at startup. Use an existing Overgeared heated-item alias where its item ID and material route fit, or request a compatibility mod update for a new heated output. A client-only or server-only guessed mapping is not enough for multiplayer recipe display and forging.

This 1.2.1 slice makes explicit source-item eligibility reloadable through tags and routes viewer variants through the same heated-item resolver. Existing Overgeared recipe JSON and blueprint-family tags can already be replaced or extended by datapacks. It does not yet provide a second recipe-family schema for declaring entirely new anvil pattern families; that work needs its own validation and client-sync design.

## Troubleshooting

- **The cast stays cold:** check the heat-source block tag, `casting_heat_ingots`, and the Tinkers melt/material-casting route. Confirm an available heated output exists.
- **The cast gets hot but cannot enter an anvil recipe:** ensure the resulting heated item is in `tinkers_overgeared:heated_ingots` and the chosen part has stats for the resolved Tinkers material.
- **The anvil works but JEI/EMI has no entry:** confirm the client received the datapack, the cold item resolves to an exact `MaterialId`, and the heated item passes that recipe's `requires_heated` ingredient.
- **The item is accepted as the wrong material:** the Tinkers melt-fluid to material-casting route is authoritative. Correct that route instead of relying on the source item's name.
