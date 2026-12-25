package dev.etrnlnight1.tinkersovergeared;

import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.stirdrem.overgeared.ForgingQuality;
import slimeknights.tconstruct.library.tools.nbt.ToolDataComponents;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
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
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

import javax.annotation.Nullable;
import java.util.List;

/** Supply one external part to the standard tool builder without changing the station inventory. */
public record MappedPartRecipe(ToolBuildingRecipe building, Ingredient input, IToolPart part,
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
        // Leave ordinary native parts to the standard Tinkers recipe. This recipe
        // exists to carry quality from marked/Overgeared parts onto the tool.
        boolean hasQuality = false;
        int partCount = building.getToolParts().size();
        for (int i = 0; i < Math.min(partCount, station.getInputCount()); i++) {
            if (getQuality(station.getInput(i)) != null) {
                hasQuality = true;
                break;
            }
        }
        if (!hasQuality) return false;
        ITinkerStationContainer view = mappedInputs(station);
        return view != null && building.matches(view, level);
    }

    @Override
    public RecipeResult<LazyToolStack> getValidatedResult(ITinkerStationContainer station, RegistryAccess access) {
        ITinkerStationContainer view = mappedInputs(station);
        if(view==null) return RecipeResult.pass();
        var result=building.getValidatedResult(view,access);
        if(!result.isSuccess()) return result;
        ItemStack stack=result.getResult().getStack();
        int partCount = building.getToolParts().size();
        // Use the same virtual inputs the builder used, so the breakdown records the
        // resolved material for a dynamically mapped external part.
        ToolQualityBreakdown breakdown = ToolQualityBreakdown.from(station, view, partCount);
        if (!breakdown.hasAnyQuality()) return result;
        breakdown.applyTo(stack);
        int qualityTier = breakdown.finalTier();
        TinkersOvergeared.setAssembledCreators(stack, station, partCount);
        applyOvergearedQuality(stack, qualityTier);
        return RecipeResult.success(LazyToolStack.from(stack));
    }

    public static final String QUALITY_TIER_KEY = "tinkers_overgeared:assembled_quality";

    public static void applyOvergearedQuality(ItemStack stack, int tier) {
        ToolDataComponents.update(stack, toolData -> {
            toolData.putInt(QUALITY_TIER_KEY, tier);
            scaleFreshStats(toolData.getCompound("tic_stats"), tier);
        });
    }

    /** Only call on the original builder stats or a fresh Neo Tinkers rebuild. */
    public static void scaleFreshStats(CompoundTag stats, int tier) {
        ForgingQuality quality = switch (tier) {
            case 0 -> ForgingQuality.POOR;
            case 2 -> ForgingQuality.EXPERT;
            case 3 -> ForgingQuality.PERFECT;
            case 4 -> ForgingQuality.MASTER;
            default -> ForgingQuality.WELL;
        };
        String durabilityKey = ToolStats.DURABILITY.getName().toString();
        String miningKey = ToolStats.MINING_SPEED.getName().toString();
        if (stats.contains(durabilityKey)) stats.putInt(durabilityKey,
                Math.max(1, Math.round(stats.getInt(durabilityKey) * quality.getDurabilityMultiplier())));
        if (stats.contains(miningKey)) stats.putFloat(miningKey,
                Math.max(0.1f, stats.getFloat(miningKey) * quality.getMiningSpeedMultiplier()));
    }

    @SuppressWarnings({"rawtypes","unchecked"})
    public static String getQuality(ItemStack stack) {
        try {
            var type=net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE.get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("overgeared","forging_quality"));
            if(type==null) return null;
            Object value=stack.get((net.minecraft.core.component.DataComponentType)type);
            if(value instanceof Enum<?> grade && !grade.name().equals("NONE"))
                return grade.name().toLowerCase(java.util.Locale.ROOT);
        } catch(IllegalArgumentException ignored) {
            // Overgeared's component is unavailable on this stack.
        }
        return null;
    }

    public static int qualityValue(String quality) {
        return switch(quality) {
            case "poor" -> 0;
            case "well" -> 1;
            case "expert" -> 2;
            case "perfect" -> 3;
            case "master" -> 4;
            default -> 0;
        };
    }

    /** Overgeared lowers the resulting quality once when any ingredient is unpolished. */
    public static int applyUnpolishedPenalty(int sum, ITinkerStationContainer station) {
        return applyUnpolishedPenalty(sum, station, station.getInputCount());
    }

    /** Applies one quality tier of unpolished penalty per assembled tool part. */
    @SuppressWarnings("unchecked")
    public static int applyUnpolishedPenalty(int sum, ITinkerStationContainer station, int partCount) {
        net.minecraft.core.component.DataComponentType<?> type =
                net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE.get(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("overgeared", "polished"));
        var polishedType = type == null ? null
                : (net.minecraft.core.component.DataComponentType<Boolean>) type;
        for (int i = 0; i < Math.min(partCount, station.getInputCount()); i++) {
            ItemStack part = station.getInput(i);
            boolean unpolishedOvergearedPart = polishedType != null && Boolean.FALSE.equals(part.get(polishedType));
            if (!part.isEmpty() && unpolishedOvergearedPart) {
                return Math.max(0, sum - Math.max(1, partCount));
            }
        }
        return sum;
    }

    @Nullable
    private ITinkerStationContainer mappedInputs(ITinkerStationContainer station) {
        List<IToolPart> parts = building.getToolParts();
        int slot = parts.indexOf(part);
        if (slot < 0 || slot >= station.getInputCount() || !input.test(station.getInput(slot))
                || !part.canUseMaterial(material.getId())) {
            return null;
        }
        // Only the explicitly mapped external part may be substituted. The
        // builder must see every other item's real identity and material.
        if (station.getInput(slot).getItem() == part.asItem()) {
            return material.equals(IMaterialItem.getMaterialFromStack(station.getInput(slot))) ? station : null;
        }
        ItemStack[] replacements = new ItemStack[station.getInputCount()];
        for (int i = 0; i < replacements.length; i++) replacements[i] = station.getInput(i);
        replacements[slot] = part.withMaterial(material);
        return new PartView(station, replacements);
    }

    private record PartView(ITinkerStationContainer station, ItemStack[] replacements)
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
            return replacements[index];
        }

        @Override
        @Nullable
        public MaterialRecipe getInputMaterial(int index) {
            // Raw material recipes belong to the original inputs, never to the virtual part.
            return replacements[index] != station.getInput(index) ? null : station.getInputMaterial(index);
        }
    }
}
