package dev.etrnlnight1.tinkersovergeared.materials;

import dev.etrnlnight1.tinkersovergeared.TinkersOvergeared;
import dev.etrnlnight1.tinkersovergeared.api.CompatibilityProviders;
import dev.etrnlnight1.tinkersovergeared.api.PartMaterialAdapter;
import dev.etrnlnight1.tinkersovergeared.diagnostics.CompatibilityDiagnostics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.stirdrem.overgeared.recipe.ModRecipeTypes;
import net.stirdrem.overgeared.components.BlueprintData;
import net.stirdrem.overgeared.components.ModComponents;
import net.stirdrem.overgeared.recipe.ForgingRecipe;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.recipe.melting.MeltingRecipeLookup;
import slimeknights.tconstruct.library.tools.part.IToolPart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Shared helpers for resolving an Overgeared heated ingot to a usable Tinkers material. */
public final class ForgeMaterialResolver {
    public static final String DYNAMIC_MATERIAL = "tinkers_overgeared_dynamic_material";
    public static final String DYNAMIC_REFORGE = "tinkers_overgeared_dynamic_reforge";
    private static final TagKey<Item> HEATED_INGOTS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("tinkers_overgeared", "heated_ingots"));
    private static final Map<MaterialLookupKey, Optional<MaterialId>> MATERIAL_CACHE = new ConcurrentHashMap<>();
    private static final AtomicLong MATERIAL_CACHE_GENERATION = new AtomicLong();
    private static final Map<net.minecraft.world.item.crafting.RecipeManager, ReforgeHammeringIndex>
            REFORGE_HAMMERING_CACHE = Collections.synchronizedMap(new WeakHashMap<>());

    private ForgeMaterialResolver() {}

    public static boolean isDynamicPart(ItemStack stack) {
        if (stack.isEmpty() || !stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)) return false;
        return stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA)
                .copyTag().getBoolean(DYNAMIC_MATERIAL);
    }

    public static boolean isDynamicReforge(ItemStack stack) {
        if (!isDynamicPart(stack)) return false;
        return stack.get(DataComponents.CUSTOM_DATA).copyTag().getBoolean(DYNAMIC_REFORGE);
    }

    /** Removes the runtime-only marker from the static fallback shown in recipe viewers such as EMI. */
    public static ItemStack resolveEmiPreview(ItemStack result) {
        return clearDynamicMarkers(result);
    }

    /** Returns a copy of a dynamic result without the private recipe-expansion markers. */
    public static ItemStack clearDynamicMarkers(ItemStack result) {
        if (!isDynamicPart(result)) return result;
        ItemStack preview = result.copy();
        CustomData.update(DataComponents.CUSTOM_DATA, preview,
                tag -> { tag.remove(DYNAMIC_MATERIAL); tag.remove(DYNAMIC_REFORGE); });
        return preview;
    }

    public static ItemStack findSourceIngot(RecipeInput input) {
        for (int i = 0; i < Math.min(input.size(), 9); i++) {
            ItemStack source = findSourceIngot(input.getItem(i));
            if (!source.isEmpty()) return source;
        }
        return ItemStack.EMPTY;
    }

    public static ItemStack findSourceIngot(ItemStack heatedStack) {
        String sourceId = heatedStack.get(TinkersOvergeared.HEATED_SOURCE_ITEM);
        if (sourceId == null) return ItemStack.EMPTY;
        ResourceLocation id = ResourceLocation.tryParse(sourceId);
        if (id == null) return ItemStack.EMPTY;
        Item sourceItem = BuiltInRegistries.ITEM.get(id);
        if (sourceItem == Items.AIR) return ItemStack.EMPTY;
        ItemStack source = new ItemStack(sourceItem);
        MetalIngotDetector.Match match = MetalIngotDetector.find(source);
        if (match == null || match.materialId() == null
                || (!MeltingRecipeLookup.canMelt(sourceItem) && !match.explicitItem())) return ItemStack.EMPTY;
        return source;
    }

    public static MaterialId resolveMaterial(ItemStack source, IToolPart part) {
        if (source.isEmpty()) return null;
        while (true) {
            long generation = MATERIAL_CACHE_GENERATION.get();
            MaterialLookupKey key = new MaterialLookupKey(source.getItem(), part, generation);
            Optional<MaterialId> resolved = MATERIAL_CACHE.computeIfAbsent(key,
                    ignored -> Optional.ofNullable(resolveMaterialUncached(source, part)));
            if (generation == MATERIAL_CACHE_GENERATION.get()) return resolved.orElse(null);
            MATERIAL_CACHE.remove(key, resolved);
        }
    }

    /** Resolves a material against either a native Tinkers part or a registered part adapter. */
    public static MaterialId resolveMaterial(ItemStack source, ItemStack partTemplate) {
        if (source.isEmpty() || partTemplate.isEmpty()) return null;
        if (partTemplate.getItem() instanceof IToolPart part) return resolveMaterial(source, part);
        MetalIngotDetector.Match detected = MetalIngotDetector.find(source);
        if (detected == null || detected.materialId() == null) return null;
        PartMaterialAdapterResolution resolution = findPartAdapter(partTemplate, detected.materialId());
        return resolution.ambiguous() || resolution.adapter() == null ? null : detected.materialId();
    }

    private static MaterialId resolveMaterialUncached(ItemStack source, IToolPart part) {
        if (source.isEmpty()) return null;
        MetalIngotDetector.Match detected = MetalIngotDetector.find(source);
        if (detected == null || detected.material() == null) return null;
        MaterialId exact = detected.materialId();
        if (exact != null && part.canUseMaterial(exact)
                && MaterialRegistry.getInstance().getMaterialStats(exact, part.getStatType()).isPresent()) {
            return exact;
        }
        String wanted = MetalIngotDetector.registryMaterialPath(detected.material());
        List<IMaterial> candidates = new ArrayList<>();
        for (IMaterial material : MaterialRegistry.getInstance().getAllMaterials()) {
            MaterialId id = material.getIdentifier();
            String path = id.getPath().toLowerCase(Locale.ROOT);
            if (path.equals(wanted) && part.canUseMaterial(id)
                    && MaterialRegistry.getInstance().getMaterialStats(id, part.getStatType()).isPresent()) {
                candidates.add(material);
            }
        }
        if (candidates.isEmpty()) return null;
        String sourceNamespace = BuiltInRegistries.ITEM.getKey(source.getItem()).getNamespace();
        for (IMaterial candidate : candidates) {
            if (candidate.getIdentifier().getNamespace().equals(sourceNamespace)) return candidate.getIdentifier();
        }
        for (IMaterial candidate : candidates) {
            if (candidate.getIdentifier().getNamespace().equals("tconstruct")) return candidate.getIdentifier();
        }
        return candidates.size() == 1 ? candidates.get(0).getIdentifier() : null;
    }

    public static boolean allPatternIngotsUseMaterial(RecipeInput input, IToolPart part, MaterialId expected) {
        boolean found = false;
        for (int i = 0; i < Math.min(input.size(), 9); i++) {
            ItemStack heated = input.getItem(i);
            if (!heated.is(HEATED_INGOTS)) continue;
            MaterialId actual = resolveMaterial(findSourceIngot(heated), part);
            if (actual == null || !actual.equals(expected)) return false;
            found = true;
        }
        return found;
    }

    private static boolean allPatternIngotsUseMaterial(RecipeInput input, ItemStack partTemplate, MaterialId expected) {
        boolean found = false;
        for (int i = 0; i < Math.min(input.size(), 9); i++) {
            ItemStack heated = input.getItem(i);
            if (!heated.is(HEATED_INGOTS)) continue;
            ItemStack source = findSourceIngot(heated);
            MaterialId actual = resolveMaterial(source, partTemplate);
            if (actual == null || !actual.equals(expected)) return false;
            found = true;
        }
        return found;
    }

    public static MaterialId resolveDynamicRecipeMaterial(ForgingRecipe recipe, RecipeInput input,
                                                            net.minecraft.core.HolderLookup.Provider registries) {
        ItemStack preview = recipe.getResultItem(registries);
        if (!isDynamicPart(preview)) return null;
        if (isDynamicReforge(preview)) {
            ItemStack reforgeInput = findHeatedMetalPartInput(input);
            if (reforgeInput.isEmpty()) return null;
            var match = MetalIngotDetector.findMetalPart(reforgeInput);
            return match == null ? null : match.materialId();
        }
        MaterialId material = resolveMaterial(findSourceIngot(input), preview);
        return material != null && allPatternIngotsUseMaterial(input, preview, material) ? material : null;
    }

    /** Builds the dynamic result used by both the anvil output and its client ghost preview. */
    public static ItemStack resolveDynamicResultItem(ForgingRecipe recipe, RecipeInput input,
                                                      net.minecraft.core.HolderLookup.Provider registries) {
        ItemStack result = recipe.getResultItem(registries);
        if (!isDynamicPart(result)) return result;
        if (isDynamicReforge(result)) {
            ItemStack reforgeInput = findHeatedMetalPartInput(input);
            if (reforgeInput.isEmpty()) return ItemStack.EMPTY;
            // The original includes the complete material variant and its running
            // timer. Only the final anvil output converts that to time remaining.
            result = reforgeInput.copyWithCount(result.getCount());
            result.remove(TinkersOvergeared.HEATED_SOURCE_ITEM);
            return clearDynamicMarkers(result);
        }
        MaterialId material = resolveDynamicRecipeMaterial(recipe, input, registries);
        if (material == null) return ItemStack.EMPTY;
        ItemStack materialized = applyMaterial(result, material);
        if (materialized.isEmpty()) return ItemStack.EMPTY;
        result = materialized;
        CustomData.update(DataComponents.CUSTOM_DATA, result,
                tag -> { tag.remove(DYNAMIC_MATERIAL); tag.remove(DYNAMIC_REFORGE); });
        return result;
    }

    private static ItemStack applyMaterial(ItemStack stack, MaterialId material) {
        if (stack.getItem() instanceof IToolPart part) {
            if (!part.canUseMaterial(material)
                    || MaterialRegistry.getInstance().getMaterialStats(material, part.getStatType()).isEmpty()) {
                return ItemStack.EMPTY;
            }
            part.setMaterial(stack, material);
            return stack;
        }
        PartMaterialAdapterResolution resolution = findPartAdapter(stack, material);
        if (resolution.ambiguous() || resolution.adapter() == null) return ItemStack.EMPTY;
        try {
            ItemStack output = resolution.adapter().withMaterial(stack.copy(), material);
            if (output == null || output.isEmpty() || !resolution.adapter().supports(output.copy(), material)) {
                CompatibilityDiagnostics.resolutionFailure("part adapter returned an invalid materialized stack",
                        BuiltInRegistries.ITEM.getKey(stack.getItem()), material.getId(),
                        new IllegalStateException("Adapter " + resolution.providerId()));
                return ItemStack.EMPTY;
            }
            return output;
        } catch (RuntimeException exception) {
            CompatibilityDiagnostics.providerFailure("part material", resolution.providerId(),
                    BuiltInRegistries.ITEM.getKey(stack.getItem()), material.getId(), exception);
            return ItemStack.EMPTY;
        }
    }

    private static PartMaterialAdapterResolution findPartAdapter(ItemStack stack, MaterialId material) {
        List<CompatibilityProviders.RegisteredPartMaterialAdapter> matches = new ArrayList<>();
        for (CompatibilityProviders.RegisteredPartMaterialAdapter registration
                : CompatibilityProviders.snapshot().partAdapters()) {
            try {
                if (registration.adapter().supports(stack.copy(), material)) matches.add(registration);
            } catch (RuntimeException exception) {
                CompatibilityDiagnostics.providerFailure("part material", registration.id(),
                        BuiltInRegistries.ITEM.getKey(stack.getItem()), material.getId(), exception);
            }
        }
        if (matches.size() > 1) {
            CompatibilityDiagnostics.resolutionFailure("ambiguous part adapters for "
                            + BuiltInRegistries.ITEM.getKey(stack.getItem()),
                    BuiltInRegistries.ITEM.getKey(stack.getItem()), material.getId(),
                    new IllegalStateException(matches.stream()
                            .map(CompatibilityProviders.RegisteredPartMaterialAdapter::id).toList().toString()));
            return new PartMaterialAdapterResolution(null, null, true);
        }
        if (matches.isEmpty()) return new PartMaterialAdapterResolution(null, null, false);
        var registration = matches.get(0);
        return new PartMaterialAdapterResolution(registration.id(), registration.adapter(), false);
    }

    private record PartMaterialAdapterResolution(ResourceLocation providerId, PartMaterialAdapter adapter,
                                                 boolean ambiguous) {}

    /** Finds any hot, unqualified Tinkers part with a real metal casting route. */
    public static ItemStack findHeatedMetalPartInput(RecipeInput input) {
        for (int i = 0; i < Math.min(input.size(), 9); i++) {
            ItemStack candidate = input.getItem(i);
            if (candidate.isEmpty()
                    || !Boolean.TRUE.equals(candidate.get(ModComponents.HEATED_COMPONENT.get()))
                    || candidate.has(ModComponents.FORGING_QUALITY.get())) continue;
            if (MetalIngotDetector.findMetalPart(candidate) != null) return candidate;
        }
        return ItemStack.EMPTY;
    }

    /** Reuses the hit count from the corresponding ingot-to-part recipe and blueprint family. */
    public static int reforgeHammeringRequired(ForgingRecipe reforgeRecipe, RecipeInput input, Level level) {
        int fallback = reforgeRecipe.getHammeringRequired();
        ItemStack template = reforgeRecipe.getResultItem(level.registryAccess());
        if (!isDynamicReforge(template)) return fallback;
        ItemStack part = findHeatedMetalPartInput(input);
        if (part.isEmpty()) return fallback;

        String blueprintType = null;
        if (input.size() > 11) {
            BlueprintData blueprint = input.getItem(11).get(ModComponents.BLUEPRINT_DATA.get());
            if (blueprint != null && !blueprint.toolType().isBlank()) {
                blueprintType = blueprint.toolType().toLowerCase(Locale.ROOT);
            }
        }

        net.minecraft.world.item.crafting.RecipeManager recipeManager = level.getRecipeManager();
        ReforgeHammeringIndex index;
        synchronized (REFORGE_HAMMERING_CACHE) {
            index = REFORGE_HAMMERING_CACHE.computeIfAbsent(recipeManager,
                    manager -> ReforgeHammeringIndex.create(manager, level.registryAccess()));
        }
        int matchedHits = index.find(part.getItem(), blueprintType);
        return matchedHits > 0 ? matchedHits : fallback;
    }

    /** Clear indexes whose inputs can change during a datapack or material reload. */
    public static void clearCaches() {
        MATERIAL_CACHE_GENERATION.incrementAndGet();
        MATERIAL_CACHE.clear();
        synchronized (REFORGE_HAMMERING_CACHE) {
            REFORGE_HAMMERING_CACHE.clear();
        }
    }

    private record MaterialLookupKey(Item sourceItem, IToolPart part, long generation) {}

    private static final class ReforgeHammeringIndex {
        private final Map<Item, PartHammering> byPart;

        private ReforgeHammeringIndex(Map<Item, PartHammering> byPart) {
            this.byPart = Map.copyOf(byPart);
        }

        private int find(Item part, String blueprintType) {
            PartHammering hammering = byPart.get(part);
            return hammering == null ? 0 : hammering.find(blueprintType);
        }

        private static ReforgeHammeringIndex create(
                net.minecraft.world.item.crafting.RecipeManager manager,
                net.minecraft.core.HolderLookup.Provider registries) {
            Map<Item, MutablePartHammering> mutable = new HashMap<>();
            for (var holder : manager.getAllRecipesFor(ModRecipeTypes.FORGING.get())) {
                ForgingRecipe recipe = holder.value();
                ItemStack result = recipe.getResultItem(registries);
                if (result.isEmpty() || isDynamicReforge(result)) continue;
                MutablePartHammering entry = mutable.computeIfAbsent(result.getItem(), ignored -> new MutablePartHammering());
                int hits = recipe.getHammeringRequired();
                entry.anyBlueprint = Math.max(entry.anyBlueprint, hits);
                Set<String> blueprintTypes = recipe.getBlueprintTypes();
                if (blueprintTypes.isEmpty()) {
                    entry.noBlueprint = Math.max(entry.noBlueprint, hits);
                } else {
                    for (String type : blueprintTypes) {
                        String normalized = type.toLowerCase(Locale.ROOT);
                        entry.byBlueprint.merge(normalized, hits, Math::max);
                    }
                }
            }
            Map<Item, PartHammering> byPart = new HashMap<>();
            mutable.forEach((item, entry) -> byPart.put(item,
                    new PartHammering(entry.anyBlueprint, entry.noBlueprint, Map.copyOf(entry.byBlueprint))));
            return new ReforgeHammeringIndex(byPart);
        }
    }

    private static final class MutablePartHammering {
        private int anyBlueprint;
        private int noBlueprint;
        private final Map<String, Integer> byBlueprint = new HashMap<>();
    }

    private record PartHammering(int anyBlueprint, int noBlueprint, Map<String, Integer> byBlueprint) {
        private int find(String blueprintType) {
            if (blueprintType == null) return anyBlueprint;
            return Math.max(noBlueprint, byBlueprint.getOrDefault(blueprintType.toLowerCase(Locale.ROOT), 0));
        }
    }

}
