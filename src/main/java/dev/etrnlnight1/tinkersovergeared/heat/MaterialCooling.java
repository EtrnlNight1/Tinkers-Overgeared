package dev.etrnlnight1.tinkersovergeared.heat;

import dev.etrnlnight1.tinkersovergeared.TinkersOvergeared;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.neoforged.neoforge.common.Tags;
import net.stirdrem.overgeared.components.ModComponents;
import net.stirdrem.overgeared.config.ServerConfig;
import net.stirdrem.overgeared.heateditem.HeatedItem;
import net.stirdrem.overgeared.util.ItemUtils;
import net.stirdrem.overgeared.util.ModTags;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.casting.material.MaterialCastingLookup;
import slimeknights.tconstruct.library.recipe.melting.IMeltingContainer;
import slimeknights.tconstruct.library.recipe.melting.MeltingRecipeLookup;
import slimeknights.tconstruct.library.tools.part.IToolPart;

import java.util.concurrent.ConcurrentHashMap;

/** Resolve material properties only when a new hot item is made. */
public final class MaterialCooling {
    // With an occupied output, canBurn runs every tick. Cache the recipe mapping
    // for plain ingots only. Durations still use the current config and furnace.
    private static final ConcurrentHashMap<Item, Item> COOLED_ITEMS = new ConcurrentHashMap<>();

    private MaterialCooling() {}

    public static void clearCache() {
        COOLED_ITEMS.clear();
    }

    private static ItemStack cooledIngot(Level level, ItemStack hot) {
        if (hot.getCount() != 1 || !hot.getComponentsPatch().isEmpty()) {
            return ItemUtils.getCooledItem(hot, level);
        }
        Item cached = COOLED_ITEMS.get(hot.getItem());
        if (cached != null) return cached.getDefaultInstance();
        ItemStack cold = ItemUtils.getCooledItem(hot, level);
        if (!cold.isEmpty() && cold.getComponentsPatch().isEmpty()) {
            COOLED_ITEMS.put(hot.getItem(), cold.getItem());
        }
        return cold;
    }

    private record PartInput(ItemStack stack) implements IMeltingContainer {
        @Override public ItemStack getStack() { return stack; }
        @Override public IOreRate getOreRate() { return (rate, amount) -> amount; }
    }

    static int meltingPoint(Level level, ItemStack cold) {
        if (cold.getItem() instanceof IToolPart) {
            // Parts share a registry ID. The actual material on this stack selects the recipe.
            var input = new PartInput(cold);
            return level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.MELTING.get(), input, level)
                    .map(recipe -> recipe.value().getTemperature(input)).orElse(0);
        }
        var melt = MeltingRecipeLookup.findFluid(cold.getItem());
        return melt.isEmpty() ? 0 : melt.temperature();
    }

    static int cost(ItemStack stack) {
        return Math.max(1, MaterialCastingLookup.getItemCost(stack.getItem()));
    }

    /** Preserve the existing cooking recipe's item and use its cooling recipe to identify the ingot.
     * Raw ore inputs must cool into the ingot, never into the original ore. */
    public static ItemStack furnaceOutput(AbstractFurnaceBlockEntity furnace, ItemStack result) {
        if (result.isEmpty() || !result.is(ModTags.Items.HEATED_METALS)
                || HeatedItem.isEternallyHot(result) || result.has(TinkersOvergeared.COOLING_DURATION)) return result;
        Level level = furnace.getLevel();
        boolean blast = furnace.getBlockState().is(Blocks.BLAST_FURNACE);
        if (level == null || level.isClientSide || (!blast && !furnace.getBlockState().is(Blocks.FURNACE))) return result;
        ItemStack cold = cooledIngot(level, result);
        if (cold.isEmpty() || cold.is(result.getItem()) || HeatedItem.isHeated(cold)) return result;
        var id = BuiltInRegistries.ITEM.getKey(cold.getItem());
        if (!cold.is(Tags.Items.INGOTS) && !id.getPath().endsWith("_ingot")) return result;
        ItemStack output = result.copy();
        output.set(TinkersOvergeared.HEATED_SOURCE_ITEM, id.toString());
        output.set(TinkersOvergeared.COOLING_DURATION, HeatSettings.duration(
                HeatSettings.furnaceTemperature(blast), meltingPoint(level, cold), 1, 1));
        return output;
    }

    /** Overgeared takes one item from each occupied grid cell, excluding flux, output and blueprint. */
    public static void inherit(ItemStack output, RecipeInput input, long now, boolean reforge) {
        double total = 0;
        int count = 0;
        for (int i = 0; i < Math.min(9, input.size()); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty() || !HeatedItem.isHeated(stack) || HeatedItem.isEternallyHot(stack)) continue;
            int duration = stack.getOrDefault(TinkersOvergeared.COOLING_DURATION,
                    ServerConfig.HEATED_ITEM_COOLDOWN_TICKS.get());
            total += CoolingMath.remaining(duration, stack.get(ModComponents.HEATED_TIME.get()), now);
            count++;
        }
        if (count == 0) return;
        // A reforge works the very same part, so it already carries its size bonus.
        double factor = reforge ? 1 : HeatSettings.quantityFactor(cost(output));
        output.set(TinkersOvergeared.COOLING_DURATION, CoolingMath.ticks(total / count * factor));
        output.remove(ModComponents.HEATED_TIME.get());
    }
}
