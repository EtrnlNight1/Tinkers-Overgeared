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
    private static final TagKey<Item> HEATED_INGOTS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("tinkers_overgeared", "heated_ingots"));

    private ForgeMaterialResolver() {}

    public static boolean isDynamicPart(ItemStack stack) {
        if (stack.isEmpty() || !stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)) return false;
        return stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA)
                .copyTag().getBoolean(DYNAMIC_MATERIAL);
    }

    /** Removes the runtime-only marker from the static fallback shown in recipe viewers such as EMI. */
    public static ItemStack resolveEmiPreview(ItemStack result) {
        if (!isDynamicPart(result)) return result;
        ItemStack preview = result.copy();
        CustomData.update(DataComponents.CUSTOM_DATA, preview, tag -> tag.remove(DYNAMIC_MATERIAL));
        return preview;
    }

    public static ItemStack findSourceIngot(RecipeInput input) {
        for (int i = 0; i < input.size(); i++) {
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
        String wanted = MetalIngotDetector.registryMaterialPath(detected.material());
        if (wanted.equals("aluminium")) wanted = "aluminum";
        if (wanted.equals("caesium")) wanted = "cesium";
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
        if (!isDynamicPart(preview) || !(preview.getItem() instanceof IToolPart part)) return null;
        MaterialId material = resolveMaterial(findSourceIngot(input), part);
        return material != null && allPatternIngotsUseMaterial(input, part, material) ? material : null;
    }

    /** Builds the dynamic result used by both the anvil output and its client ghost preview. */
    public static ItemStack resolveDynamicResultItem(ForgingRecipe recipe, RecipeInput input,
                                                      net.minecraft.core.HolderLookup.Provider registries) {
        ItemStack result = recipe.getResultItem(registries);
        if (!isDynamicPart(result) || !(result.getItem() instanceof IToolPart part)) return result;
        MaterialId material = resolveDynamicRecipeMaterial(recipe, input, registries);
        if (material == null) return result;
        part.setMaterial(result, material);
        CustomData.update(DataComponents.CUSTOM_DATA, result, tag -> tag.remove(DYNAMIC_MATERIAL));
        return result;
    }
}
