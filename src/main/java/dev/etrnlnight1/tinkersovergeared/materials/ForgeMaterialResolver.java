package dev.etrnlnight1.tinkersovergeared.materials;

import dev.etrnlnight1.tinkersovergeared.TinkersOvergeared;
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
import java.util.List;
import java.util.Locale;

/** Shared helpers for resolving an Overgeared heated ingot to a usable Tinkers material. */
public final class ForgeMaterialResolver {
    public static final String DYNAMIC_MATERIAL = "tinkers_overgeared_dynamic_material";
    public static final String DYNAMIC_REFORGE = "tinkers_overgeared_dynamic_reforge";
    private static final TagKey<Item> HEATED_INGOTS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("tinkers_overgeared", "heated_ingots"));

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
        if (sourceItem == Items.AIR || !MeltingRecipeLookup.canMelt(sourceItem)) return ItemStack.EMPTY;
        ItemStack source = new ItemStack(sourceItem);
        return MetalIngotDetector.find(source) == null ? ItemStack.EMPTY : source;
    }

    public static MaterialId resolveMaterial(ItemStack source, IToolPart part) {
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
            ItemStack source = findSourceIngot(heated);
            MaterialId actual = resolveMaterial(source, part);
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
            return MetalIngotDetector.findMetalPart(reforgeInput).materialId();
        }
        if (!(preview.getItem() instanceof IToolPart part)) return null;
        MaterialId material = resolveMaterial(findSourceIngot(input), part);
        return material != null && allPatternIngotsUseMaterial(input, part, material) ? material : null;
    }

    /** Builds the dynamic result used by both the anvil output and its client ghost preview. */
    public static ItemStack resolveDynamicResultItem(ForgingRecipe recipe, RecipeInput input,
                                                      net.minecraft.core.HolderLookup.Provider registries) {
        ItemStack result = recipe.getResultItem(registries);
        if (!isDynamicPart(result)) return result;
        MaterialId material = resolveDynamicRecipeMaterial(recipe, input, registries);
        if (material == null) return result;
        if (isDynamicReforge(result)) {
            ItemStack reforgeInput = findHeatedMetalPartInput(input);
            if (reforgeInput.isEmpty() || !(reforgeInput.getItem() instanceof IToolPart)) return result;
            result = new ItemStack(reforgeInput.getItem(), result.getCount());
            result.applyComponents(reforgeInput.getComponentsPatch());
            result.remove(ModComponents.HEATED_TIME.get());
            result.remove(TinkersOvergeared.HEATED_SOURCE_ITEM);
        }
        if (!(result.getItem() instanceof IToolPart part)) return result;
        part.setMaterial(result, material);
        CustomData.update(DataComponents.CUSTOM_DATA, result,
                tag -> { tag.remove(DYNAMIC_MATERIAL); tag.remove(DYNAMIC_REFORGE); });
        return result;
    }

    /** Finds any hot, unqualified Tinkers part with a real metal casting route. */
    public static ItemStack findHeatedMetalPartInput(RecipeInput input) {
        for (int i = 0; i < Math.min(input.size(), 9); i++) {
            ItemStack candidate = input.getItem(i);
            if (candidate.isEmpty() || !(candidate.getItem() instanceof IToolPart)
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

        int matchedHits = 0;
        for (var holder : level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.FORGING.get())) {
            ForgingRecipe candidate = holder.value();
            ItemStack result = candidate.getResultItem(level.registryAccess());
            if (isDynamicReforge(result) || result.getItem() != part.getItem()) continue;
            if (blueprintType != null && !candidate.getBlueprintTypes().isEmpty()
                    && !candidate.getBlueprintTypes().contains(blueprintType)) continue;
            matchedHits = Math.max(matchedHits, candidate.getHammeringRequired());
        }
        return matchedHits > 0 ? matchedHits : fallback;
    }

}
