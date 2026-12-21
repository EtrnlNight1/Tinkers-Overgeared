# Heated Tinkers parts: source assessment and plan

## Implementation status (2026-12-21)

The build-time sprite generator now creates heated siblings for the configured metal material textures found in the pinned Neo Tinkers jar and appends their sprite IDs to a generated copy of Tinkers' block-atlas source. `CastingHeatMixin` marks a valid cast metal part with Overgeared's existing synced heated component while preserving the same item and all other components. A client-only mixin selects the heated sprite only for hot stacks and keeps the original material tint and emissivity. The existing Overgeared metal forging recipes remain tag-driven: all 21 `metal_*.json` recipes consume `tinkers_overgeared:heated_ingots`, which is generated from the same configured material vocabulary.

The cast heating, cooling, and hot/cold texture swap have been confirmed in-game. The reforge path uses one recipe against Tinkers' `tconstruct:parts` tag, rather than enumerating part item IDs. Runtime matching requires a real `IToolPart`, a detected metal material with a casting route, a hot component, and no existing Overgeared forging quality. The output item and material are copied from the input, then Overgeared applies regular minigame quality, unpolished state, and post-forging heat. Optional blueprint matching uses data-driven part-family tags under `tinkers_overgeared:reforge_blueprints/`; unsupported blueprint types do not match, and compatible add-ons can append their items to those tags. Hammer count follows the existing ingot-to-part recipe for the same output item and blueprint family; unsupported part types fall back to four hits. Initial tests exposed overly broad blueprint matching and a fixed two-hit count; both were corrected. The user confirmed that the final reforge behavior works in-game, including blueprint matching, hit count, and rejection of parts that already have quality.

## Source-based assessment

The existing `IngotHeatMapper` is a reusable pixel transform. It consumes straight ARGB pixels, keeps dimensions and alpha, and has no item or resource assumptions. The build task that currently uses it is narrower: it searches the pinned Neo Tinkers jar for material ingot textures, writes transformed PNGs, and generates heated-ingot item models. It does not participate in Tinkers part rendering.

Neo Tinkers registers parts such as `tconstruct:small_axe_head` as material-aware part items. The material is stored on each stack through `IMaterialItem` in the stack's `CUSTOM_DATA` under `Material`. Material-aware rendering resolves `MaterialRenderInfo` for that material and asks for a suffixed sprite from the block atlas. The material texture is therefore already data-driven and independent of a separate item ID for each material.

This is a resource/model hook, rather than evidence for a need to replace the full renderer. The mapper can generate heated variants of material part sprites. The unresolved rendering issue is selecting a heated sprite for only stacks carrying heated state while preserving the normal material sprite for cold stacks. Tinkers' current material render lookup is material-based and does not itself select on arbitrary stack components. A component-sensitive model override, item-model property, or narrowly scoped Tinkers render extension must be proven against the pinned v41 implementation before choosing the hook. A global atlas/material texture swap would incorrectly heat cold parts of the same material.

The local Overgeared source checkout has a synced `HEATED_COMPONENT` boolean. Its `HeatedItem.isHeated` recognizes that component, its inventory cooling path initializes `HEATED_TIME` on the first inventory tick, its same-item cooling branch clears the heated flag in place, and its forging ingredient predicate accepts the heated flag. This appears to provide the needed state, timer, cooling, and forging support without a new compatibility component. The checkout is older than the pinned 1.7.5 dependency, so confirm those APIs in the pinned jar before relying on them. Never replace `CUSTOM_DATA` when adding heat state. Read and update components with `ItemStack` component APIs so `Material`, quality, polish, and any other part data survive.

## Implementation plan

1. Inspect the pinned Neo Tinkers v41 part model JSON, material sprite registration, item-model override support, and Overgeared 1.7.5 heated component/cooling predicates. Record the exact call path and determine if component-driven alternate model selection works without a Tinkers mixin.
2. Extend build-time texture generation to discover material part sprites and write a heated sibling sprite for each supported source texture using `IngotHeatMapper`. Keep generated paths deterministic and discoverable from material IDs and texture suffixes. Add checks for missing and duplicate texture inputs.
3. Set Overgeared's existing synced heated component on the original part stack, preserving its item ID and all existing components. Reuse its server-authoritative cooling timer and verify it starts on pickup/first inventory tick.
4. Implement the smallest validated client appearance selector. Prefer an item-model override keyed by the synced heated component. If Tinkers' custom material renderer bypasses ordinary item model overrides, use a focused client hook at the material sprite selection point that receives the stack; avoid changing material IDs or registrations.
5. Make cooling clear only heated state, and make the existing forging input predicate recognize heated Tinkers parts. Do not change recipes, quality propagation, or output material data in this rendering slice.
6. Build and document compile/build verification plus an in-game checklist for atlas sprite registration, cold-versus-hot appearance, multiplayer synchronization, material retention after heating/cooling, inventory timer start, and preservation of quality/polish components.

## Initial scope decision

The source check supports a texture-pipeline extension and a focused stack-sensitive render hook. Neo Tinkers v40 source shows `IMaterialItem` preserving `CUSTOM_DATA` through `CustomData.update`, and the part model delegates material sprite resolution through `MaterialModel` and `MaterialRenderInfo`. Overgeared's local source suggests its existing synced heated component and cooling lifecycle can be reused. The available Neo Tinkers checkout is v40 and the Overgeared checkout is older than the pinned 1.7.5 artifact, so confirm both paths against pinned dependencies before gameplay changes. No heated part registrations or release artifacts are in scope.

## Generic texture engine direction

The current engine exposes caller-driven paths. `IngotHeatMapper` transforms arbitrary ARGB arrays. `HeatTextureService` accepts caller-owned ARGB pixels or a `BufferedImage`, and also accepts a namespaced Minecraft `ResourceLocation` plus `ResourceManager`. It applies caller-provided heat parameters and returns private pixel storage through read-only access, or an explicit image copy. Its bounded byte-budget LRU cache key includes the source resource, heat settings, limits, and resource generation. A client mod-bus reload listener clears the cache and advances the generation.

The current fixed palette normalizes luminance between nearest-rank 5th and 95th percentile values. Every nontransparent pixel counts equally, including partial alpha. It applies the requested `0.12 + 0.88 * n^0.8` heat position, interpolates the five palette colors, and blends 20% source color with 80% heat color. Fully transparent pixels and all alpha are preserved. The mapper recolors pixels and does not composite a separate translucent heat overlay.

The runtime service defaults to a 16 MiB encoded-resource limit, 1 MiB metadata limit, 4,194,304-pixel limit, and 32 MiB cache byte budget. Callers can provide alternate limits and heat parameters. It returns explicit statuses for missing, unsupported, too-large, and I/O failure results. It rejects textures with animation metadata, and the CLI rejects animation metadata and multi-image files. Animated frame transformation is not implemented.

The returned image is not automatically registered as a Minecraft atlas sprite. This means the generic service is usable by callers that consume pixels directly, while an atlas-based model needs a separate atlas registration/rendering adapter. No Tinkers part rendering hook or part heating gameplay path is active in this engine slice. The earlier `_heated` Tinkers part sprite scan and its component-sensitive mixin were removed from this scope.

## Verification and remaining checks

- `gradlew clean build` passed after the generic service and fixed-palette changes.
- The standalone CLI was exercised on Minecraft stone, Tinkers steel, Manyullyn handle, iron binding, copper hand-axe head, and a synthetic non-square 37×23 texture. A partial-alpha synthetic input retained all source alpha values with zero mismatches.
- Heated previews were generated from different source textures and the same material texture lookup has no place in the generic API. Runtime `ResourceLocation` lookup accepts any namespace by construction. Actual resource-pack override lookup and cache invalidation after an in-game reload still need client validation.
- Animated CLI rejection was verified earlier. Resource-based animation rejection is compile-verified but still needs client runtime validation.
- No material-only overlay composition was added. A caller may transform the overlay by itself or composite it first, then pass the resulting image to the generic service.
- Atlas stitching and Tinkers cold-versus-heated rendering remain future integration checks.
