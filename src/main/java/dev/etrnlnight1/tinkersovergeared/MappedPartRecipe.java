package dev.etrnlnight1.tinkersovergeared;

import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import slimeknights.mantle.data.loadable.common.IngredientLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.library.json.TinkerLoadables;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.recipe.RecipeResult;
import slimeknights.tconstruct.library.recipe.material.MaterialRecipe;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationContainer;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationRecipe;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.ToolBuildingRecipe;
import slimeknights.tconstruct.library.tools.nbt.LazyToolStack;
import slimeknights.tconstruct.library.tools.part.IToolPart;

import javax.annotation.Nullable;
import java.util.List;

/** Supply one external part to the standard tool builder without changing the station inventory. */
record MappedPartRecipe(ToolBuildingRecipe building, Ingredient input, IToolPart part,
                        MaterialVariantId material) implements ITinkerStationRecipe {
    static final RecordLoadable<MappedPartRecipe> LOADER = RecordLoadable.create(
            ToolBuildingRecipe.LOADER.directField(MappedPartRecipe::building),
            IngredientLoadable.DISALLOW_EMPTY.requiredField("input", MappedPartRecipe::input),
            TinkerLoadables.TOOL_PART_ITEM.requiredField("part", MappedPartRecipe::part),
            MaterialVariantId.LOADABLE.requiredField("material", MappedPartRecipe::material),
            MappedPartRecipe::new);

    @Override
    public RecipeSerializer<?> getSerializer() {
        return TinkersOvergeared.MAPPED_PART.get();
    }

    @Override
    public boolean matches(ITinkerStationContainer station, Level level) {
        ITinkerStationContainer view = mappedInputs(station);
        return view != null && building.matches(view, level);
    }

    @Override
    public RecipeResult<LazyToolStack> getValidatedResult(ITinkerStationContainer station, RegistryAccess access) {
        ITinkerStationContainer view = mappedInputs(station);
        return view == null ? RecipeResult.pass() : building.getValidatedResult(view, access);
    }

    @Nullable
    private ITinkerStationContainer mappedInputs(ITinkerStationContainer station) {
        List<IToolPart> parts = building.getToolParts();
        int slot = parts.indexOf(part);
        if (slot < 0 || slot >= station.getInputCount() || !input.test(station.getInput(slot))
                || !part.canUseMaterial(material.getId())) {
            return null;
        }
        // A fresh stack carries only the mapped material. The real head retains all of its
        // components until ITinkerStationRecipe.updateInputs consumes it on pickup.
        return new PartView(station, slot, part.withMaterial(material));
    }

    private record PartView(ITinkerStationContainer station, int slot, ItemStack replacement)
            implements ITinkerStationContainer {
        @Override
        public ItemStack getTinkerableStack() {
            return station.getTinkerableStack();
        }

        @Override
        public int getInputCount() {
            return station.getInputCount();
        }

        @Override
        public ItemStack getInput(int index) {
            return index == slot ? replacement : station.getInput(index);
        }

        @Override
        @Nullable
        public MaterialRecipe getInputMaterial(int index) {
            // Raw material recipes belong to the original inputs, never to the virtual part.
            return index == slot ? null : station.getInputMaterial(index);
        }
    }
}
