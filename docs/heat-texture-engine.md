# Heat texture engine

The heat engine has a pure ARGB pixel mapper, a standalone caller-driven PNG tool, a runtime resource API, and a build resource-generation task. The generator creates configured heated ingot assets and heated material sprites for Tinkers parts. The pixel transform itself does not require item IDs, material names, or fixed dimensions.

## Pixel mapper

`IngotHeatMapper` is a pure pixel transform: straight `0xAARRGGBB[]` in, heated `0xAARRGGBB[]` out. It does not access registries, resources, IDs, files, or the texture atlas. `HeatedTextureService.heatArgb(...)` and `heatImage(...)` expose caller-owned pixel-array and `BufferedImage` input paths without resource IDs.

For each pixel with alpha greater than zero, the mapper calculates luminance as `Y = 0.2126R + 0.7152G + 0.0722B`. It finds the 5th and 95th percentile luminances using nearest-rank selection. Each visible pixel counts once, including partially transparent pixels. It computes `n = clamp((Y - lo) / (hi - lo), 0, 1)`, using `n = 0.5` when `hi == lo`, then `heatPosition = 0.12 + 0.88 * n^0.8`.

The fixed RGB palette is `(75,0,0)` at 0.00, `(155,5,0)` at 0.20, `(235,35,0)` at 0.45, `(255,125,0)` at 0.70, and `(255,238,160)` at 1.00. The heat color is interpolated between those points, then output channels blend 20% source RGB with 80% heat RGB. Fully transparent pixels remain unchanged and all source alpha is preserved exactly. This is recoloring, not compositing a translucent overlay.

Callers may supply immutable `HeatParameters` to adjust the percentile bounds, heat-position floor and exponent, or source blend while the palette stays fixed. Defaults are 0.05, 0.95, 0.12, 0.8, and 0.20. Textures normalize independently, so equal source luminance may yield different heat colors in different images by design.

## Runtime resource API

The client-only `HeatedTextureService.resolve(...)` accepts a `ResourceLocation` and the active Minecraft `ResourceManager`. It supports any namespace and uses the current resource-pack stack. It returns a result status, dimensions, a read-only ARGB `IntBuffer` for upload-oriented callers, or an independent `BufferedImage` copy when needed. It does not register or stitch an atlas sprite.

`HeatSettings` wraps the mapper's value-based heat parameters. `Limits` lets callers set maximum source bytes, metadata bytes, pixels, and cached bytes. Defaults are 16 MiB per encoded texture, 1 MiB metadata, 4,194,304 pixels, and a 32 MiB cache budget. The cache key includes resource, settings, limits, and reload generation. Client resource reloads invalidate the cache. Textures with animation metadata or multiple image frames are rejected with an unsupported status. In-memory pixel arrays with nonpositive or mismatched dimensions return an invalid-input status; inputs over the configured pixel limit return too-large.

## Arbitrary PNG tool

`tools/HeatTextureCli.java` accepts any still PNG file path and an output path. It has no Minecraft item ID, material, namespace, filename, or shape assumptions. It wraps the mapper with source-byte and pixel-count limits, then writes a temporary PNG and replaces the output atomically when supported:

```powershell
.\gradlew.bat heatTexture `
  "-PheatInput=D:\textures\steel_ingot.png" `
  "-PheatOutput=D:\textures\steel_ingot_heated_preview.png"
```

The input can be an ingot, tool part, block, or other PNG texture. The output keeps the input dimensions and pixel alpha. The command applies the default heat palette mapping. It detects Minecraft `.png.mcmeta` animation metadata and multi-image inputs and reports that animation is unsupported instead of silently transforming only one frame. Runtime resource lookup and atlas registration are separate from this file-based tool.

## Prototype checks

The default transform was previewed on dark steel, Manyullyn, iron binding, copper hand-axe head, and vanilla stone textures. A synthetic 37×23 image with transparent, partial-alpha, and opaque pixels retained its dimensions and had zero alpha mismatches after heating. Separate 32×32 synthetic previews were generated from a transparent material-overlay layer and from a base texture with that layer composited first. Both paths preserve the caller's choice of composition. Visual prototypes were inspected outside the game. Runtime resource-pack invalidation and atlas-backed rendering still require client validation.

## Heated Tinkers part integration

`generateHeatedIngotResources` reads the configured material lists, creates heated ingot models and tags, searches the pinned Neo Tinkers jar for matching ingot source textures, and transforms matching Tinkers material-part sprites. It writes each sprite as an `_heated.png` sibling under the Tinkers texture namespace and adds single-sprite sources to a generated copy of the pinned Tinkers block-atlas source file. It transforms every pixel in vertically stacked frame images and copies each source `.png.mcmeta` beside the heated image, preserving frame timing and interpolation. Metadata larger than 1 MiB fails generation. This preserves the base atlas entries from the pinned Tinkers jar and registers the generated variants.

Generated heated ingot IDs are added to both `tinkers_overgeared:heated_ingots` and Overgeared's `heated_metals` item tag. The generated sprites cover material textures whose resource names end with a configured material path. The generator only sees source textures in the pinned Neo Tinkers jar; add-on-owned namespaces and materials absent from the configured list need explicit support later.

When a validated Tinkers metal part is heated during casting, the same item and material components are retained and Overgeared's synced `HEATED_COMPONENT` is set. A focused client mixin uses a separate material-model cache for hot stacks and requests the `_heated` atlas sprite while retaining Tinkers' material tint and emissivity. Cold item stacks keep their original material sprite. Overgeared forging recipes already mark `need_quenching` results heated and unpolished; the existing generated heated-ingot tag supplies their metal inputs.

The generated block atlas JSON starts from the pinned Tinkers atlas source and appends the hot sprites. This covers the current Tinkers and Overgeared supported-mod set. Other mods that replace the same `assets/minecraft/atlases/blocks.json` resource may need an atlas source integration adjustment before third-party compatibility is claimed.

## Future work

- The generated heated item is shared by material, while the synced source-item component preserves the exact cold item for quenching and timer cooling.
- A datapack-reloadable material vocabulary and external mod coverage remain future work.
- Revisit tag composition before adding third-party compatibility; the current `c:ingots` replacement is intentionally limited to the pinned Neo Tinkers set.
