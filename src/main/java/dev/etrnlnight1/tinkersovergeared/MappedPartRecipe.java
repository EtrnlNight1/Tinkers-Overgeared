package dev.etrnlnight1.tinkersovergeared;

import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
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
        int sum=0;
        int qualityCount=0;
        int partCount = building.getToolParts().size();
        for(int i=0;i<partCount && i<station.getInputCount();i++) {
            String q=getQuality(station.getInput(i));
            if(q!=null) {
                qualityCount++;
                sum+=qualityValue(q);
            }
        }
        if(qualityCount==0) return result;
        sum = applyUnpolishedPenalty(sum, station, partCount);
        CustomData current = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        CompoundTag tag = current == null ? new CompoundTag() : current.copyTag();
        tag.putInt("tinkers_overgeared_quality_sum",sum);
        tag.putInt("tinkers_overgeared_quality_parts",partCount);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,CustomData.of(tag));
        int qualityTier = Math.max(0,Math.min(4,Math.round((float)sum / partCount)));
        stack.set(TinkersOvergeared.ASSEMBLED_QUALITY, qualityTier);
        TinkersOvergeared.setAssembledCreators(stack, station, partCount);
        applyOvergearedQuality(stack, qualityTier);
        return RecipeResult.success(LazyToolStack.from(stack));
    }

    @SuppressWarnings({"rawtypes","unchecked"})
    public static void applyOvergearedQuality(ItemStack stack, int tier) {
        try {
            Class<? extends Enum> qualityClass=(Class<? extends Enum>)Class.forName("net.stirdrem.overgeared.ForgingQuality");
            String quality=switch(tier) { case 0 -> "POOR"; case 1 -> "WELL"; case 2 -> "EXPERT"; case 3 -> "PERFECT"; default -> "MASTER"; };
            Enum value=Enum.valueOf(qualityClass,quality);
            float durability=(float)qualityClass.getMethod("getDurabilityMultiplier").invoke(value);
            float miningSpeed=(float)qualityClass.getMethod("getMiningSpeedMultiplier").invoke(value);
            slimeknights.tconstruct.library.tools.nbt.ToolDataComponents.update(stack, toolData -> {
                CompoundTag stats=toolData.getCompound("tic_stats");
                String durabilityKey=slimeknights.tconstruct.library.tools.stat.ToolStats.DURABILITY.getName().toString();
                String miningKey=slimeknights.tconstruct.library.tools.stat.ToolStats.MINING_SPEED.getName().toString();
                if(stats.contains(durabilityKey)) stats.putInt(durabilityKey,
                        Math.max(1,Math.round(stats.getInt(durabilityKey)*durability)));
                if(stats.contains(miningKey)) stats.putFloat(miningKey,
                        Math.max(0.1f,stats.getFloat(miningKey)*miningSpeed));
                toolData.put("tic_stats",stats);
            });
        } catch (ReflectiveOperationException | IllegalArgumentException ex) {
            TinkersOvergeared.LOGGER.error("Could not apply Overgeared quality to assembled Tinkers tool",ex);
        }
    }

    @SuppressWarnings({"rawtypes","unchecked"})
    public static String getQuality(ItemStack stack) {
        String testQuality=stack.get(TinkersOvergeared.PART_QUALITY);
        if(testQuality!=null) return testQuality.toLowerCase(java.util.Locale.ROOT);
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
            boolean unpolishedTestPart = part.has(TinkersOvergeared.PART_QUALITY)
                    && !Boolean.TRUE.equals(part.get(TinkersOvergeared.TEST_PART_POLISHED));
            boolean unpolishedOvergearedPart = polishedType != null && Boolean.FALSE.equals(part.get(polishedType));
            if (!part.isEmpty() && (unpolishedTestPart || unpolishedOvergearedPart)) {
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
        if(station.getInput(slot).getItem()==part.asItem()
                && !IMaterialItem.getMaterialFromStack(station.getInput(slot)).equals(material))
            return null;
        ItemStack[] replacements = new ItemStack[station.getInputCount()];
        for (int i=0;i<replacements.length;i++) replacements[i]=station.getInput(i);
        replacements[slot]=part.withMaterial(material);
        for(int i=0;i<parts.size() && i<station.getInputCount();i++) {
            ItemStack original=station.getInput(i);
            String quality=getQuality(original);
            if(quality==null) continue;
            if(i>0 && i<parts.size() && parts.get(i).canUseMaterial(material.getId()))
                replacements[i]=parts.get(i).withMaterial(material);
        }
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
