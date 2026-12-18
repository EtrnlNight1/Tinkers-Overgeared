package dev.etrnlnight1.tinkersovergeared;

import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.library.recipe.RecipeResult;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationContainer;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationRecipe;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.ToolBuildingRecipe;
import slimeknights.tconstruct.library.tools.nbt.LazyToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

/** Native Hand Axe builder that carries Overgeared part quality onto the assembled tool. */
record QualityToolBuildingRecipe(ToolBuildingRecipe building) implements ITinkerStationRecipe {
    static final RecordLoadable<QualityToolBuildingRecipe> LOADER = RecordLoadable.create(
            ToolBuildingRecipe.LOADER.directField(QualityToolBuildingRecipe::building),
            QualityToolBuildingRecipe::new);

    @Override
    public RecipeSerializer<?> getSerializer() {
        return TinkersOvergeared.QUALITY_TOOL_BUILDING.get();
    }

    @Override
    public boolean matches(ITinkerStationContainer station, Level level) {
        return building.matches(station, level);
    }

    @Override
    public RecipeResult<LazyToolStack> getValidatedResult(ITinkerStationContainer station, RegistryAccess access) {
        RecipeResult<LazyToolStack> result = building.getValidatedResult(station, access);
        if (!result.isSuccess()) return result;

        int sum = 0;
        int count = 0;
        for (int i = 0; i < Math.min(3, station.getInputCount()); i++) {
            String quality = MappedPartRecipe.getQuality(station.getInput(i));
            if (quality != null) {
                sum += MappedPartRecipe.qualityValue(quality);
                count++;
            }
        }
        if (count == 0) return result;

        ItemStack stack = result.getResult().getStack();
        CompoundTag tag = new CompoundTag();
        tag.putInt("tinkers_overgeared_quality_sum", sum);
        tag.putInt("tinkers_overgeared_quality_parts", 3);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.of(tag));
        applyForgingQuality(stack, Math.max(0, Math.min(4, Math.round(sum / 3.0f))));
        return RecipeResult.success(LazyToolStack.from(stack));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void applyForgingQuality(ItemStack stack, int tier) {
        try {
            Class<? extends Enum> qualityClass = (Class<? extends Enum>) Class.forName("net.stirdrem.overgeared.ForgingQuality");
            String name = switch (tier) {
                case 0 -> "POOR";
                case 1 -> "WELL";
                case 2 -> "EXPERT";
                case 3 -> "PERFECT";
                default -> "MASTER";
            };
            Enum quality = Enum.valueOf(qualityClass, name);
            float durability = (float) qualityClass.getMethod("getDurabilityMultiplier").invoke(quality);
            float miningSpeed = (float) qualityClass.getMethod("getMiningSpeedMultiplier").invoke(quality);
            slimeknights.tconstruct.library.tools.nbt.ToolDataComponents.update(stack, data -> {
                CompoundTag stats = data.getCompound("tic_stats");
                String durabilityKey = ToolStats.DURABILITY.getName().toString();
                String miningSpeedKey = ToolStats.MINING_SPEED.getName().toString();
                if (stats.contains(durabilityKey)) {
                    stats.putInt(durabilityKey, Math.max(1, Math.round(stats.getInt(durabilityKey) * durability)));
                }
                if (stats.contains(miningSpeedKey)) {
                    stats.putFloat(miningSpeedKey, Math.max(0.1f, stats.getFloat(miningSpeedKey) * miningSpeed));
                }
                data.put("tic_stats", stats);
            });
        } catch (ReflectiveOperationException | IllegalArgumentException exception) {
            TinkersOvergeared.LOGGER.error("Could not apply Overgeared quality to assembled Tinkers tool", exception);
        }
    }
}
