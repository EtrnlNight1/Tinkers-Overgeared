# Heat texture engine

This mapper and build-time resource pipeline are used by the 0.2.2 heated-ingot work. The pixel mapper itself is independent of item IDs; the resource generator uses the shared material rules to choose generated outputs.

## Pixel mapper

`IngotHeatMapper` is a pure pixel transform: `0xAARRGGBB[]` in, heated `0xAARRGGBB[]` out. It does not access registries, resources, IDs, files, or the texture atlas.

- Fully transparent pixels are unchanged, and each non-transparent pixel retains its original alpha.
- Four reference palettes provide exact mappings for matching source palettes.
- Other textures are mapped by luminance rank, blending brightness range with the source image's color frequency.
- Reference palettes are preprocessed once. The per-image fallback builds a 256-entry luminance lookup table; each pixel then needs one table lookup.
- Callers may supply other reference palettes without changing the item resource generator.

## Preview tool

`tools/HeatTextureCli.java` wraps the mapper with bounded PNG input, pixel-count checks, and a temporary output file followed by an atomic replacement when supported. It accepts a source path and output path:

```powershell
.\gradlew.bat heatTexture `
  "-PheatInput=D:\textures\steel_ingot.png" `
  "-PheatOutput=D:\textures\steel_ingot_heated_preview.png"
```

## 0.2.2 resource generation

`generateHeatedIngotResources` reads the three configured material lists, creates models and tags for each unique material path, and searches the pinned Neo Tinkers jar for a matching material ingot texture. When found, it applies `IngotHeatMapper` and writes a generated heated PNG. When no matching texture exists, the generated model inherits Overgeared's heated iron model.

Generated heated item IDs are added to both `tinkers_overgeared:heated_ingots` and Overgeared's `heated_metals` item tag. The current build emits 126 heated item models, including 13 transformed PNG textures.

The prototype does not replace `assets/minecraft/atlases/blocks.json` or inject sprites at runtime. Item selection and texture output are build-generated from the material rules and the pinned dependency jar.

## Future work

- The generated heated item is shared by material, while the synced source-item component preserves the exact cold item for quenching and timer cooling.
- A datapack-reloadable material vocabulary and external mod coverage remain future work.
- Revisit tag composition before adding third-party compatibility; the current `c:ingots` replacement is intentionally limited to the pinned Neo Tinkers set.
