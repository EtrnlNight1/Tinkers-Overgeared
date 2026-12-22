# Compatibility add-on API (draft)

The 1.2.2 work introduces common-side provider contracts for add-ons that need to resolve a source item or adapt a material-bearing part. This API is still under development and is not a stable compatibility promise.

## Provider contracts

- `SourceMaterialProvider` can resolve a cold source item to a full Neo Tinkers `MaterialId` plus a namespaced evidence ID. Return `Optional.empty()` when the provider does not own that item. The answer must depend only on `source.getItem()`: component- or count-dependent source mappings are not supported because heated-ingot state retains the source item ID and resolver caching is item-based. Provider calls should be cheap, thread-safe, and side-effect free because resolution may occur during recipe matching and viewer generation.
- `PartMaterialAdapter` can read a material from a part stack, validate a material for that part, and return a new stack with the material applied. Implementations must not mutate the supplied stack; checks should be cheap, thread-safe, and side-effect free because resolution may call them repeatedly.
- `RecipeFamilyProvider` expands an already synchronized dynamic Overgeared recipe into concrete viewer variants. Each variant names a base recipe in the supplied context and must truthfully represent that base recipe's server-side behavior. Treat recipe values and their ingredient/output objects as read-only; the context lists are immutable, but their contents are shared. Provider calls should be cheap, thread-safe, and side-effect free because JEI and EMI may invoke them separately.
- `CompatibilityProvider.id()` supplies a stable namespaced ID. IDs are unique within each provider kind; the same ID may be reused once in each of the source-material, part-adapter, and recipe-family kinds.

The initial registry is in `dev.etrnlnight1.tinkersovergeared.api.CompatibilityProviders`. Add-ons register during mod construction:

```java
CompatibilityProviders.registerSourceMaterialProvider(new ExampleSourceProvider());
CompatibilityProviders.registerPartMaterialAdapter(new ExamplePartAdapter());
```

The registry freezes during NeoForge common setup, after mod constructors have registered providers. Register from the add-on's mod construction path; do not defer registration to common-setup callbacks. Late registrations throw an exception. Snapshots are immutable and sorted by provider ID for deterministic processing.

## Current integration state

`MetalIngotDetector` invokes source providers and part adapters. Conflicting source answers or multiple applicable part adapters fail closed and are logged. `ForgeMaterialResolver` uses adapters to validate dynamic part templates and apply materials to dynamic forging/reforge outputs. Existing Tinkers `IToolPart` behavior remains the built-in path.

The shared JEI/EMI variant builder invokes recipe-family providers after its built-in expansion. Each returned variant must reference a dynamic recipe in the synchronized context and use an ID that does not collide with any synchronized recipe. The provider affects viewer display only; the associated Overgeared recipe remains responsible for server-side matching and output. Add-ons must supply an underlying server recipe through the normal recipe manager/data path.

This API remains provisional until example add-ons and in-game provider behavior have been verified. The Tinkers material-part renderer remains specific to Neo Tinkers `MaterialModel`; custom part model rendering belongs to the integration that owns that renderer.

Source providers supply material evidence, not heated item registrations. A source must still resolve to one of this mod's configured heated-ingot items or an existing Overgeared heated-ingot alias. For aliases, the current lookup expects an item path ending in `_ingot` and membership in Overgeared's `heated_metals` tag. Supporting another mod's custom heated item requires an add-on to provide its own registered item and include it in `tinkers_overgeared:heated_ingots` for pattern validation; the current provider interface does not register that item automatically.

## Logging

`CompatibilityDiagnostics` writes through NeoForge's normal logger to `logs/latest.log`. It logs provider registrations and counts, resolver/provider failures with context, source-material ambiguity, and cache invalidation after datapack reloads. Repeated failures are de-duplicated; detailed candidate rejections are DEBUG-only.
