package dev.etrnlnight1.tinkersovergeared.heat;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.BlastFurnaceMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.stirdrem.overgeared.config.ServerConfig;
import net.stirdrem.overgeared.util.ModTags;

import java.util.List;

public final class HeatSettings {
    public static final TagKey<Block> SOURCES = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("tinkers_overgeared", "casting_heat_sources"));
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue CASTING = BUILDER.comment("Allow hot casting on tagged heat sources.")
            .define("heatedCasting", true);
    public static final ModConfigSpec.BooleanValue PAUSE = BUILDER.comment("Pause active ingot timers while a furnace or blast furnace burns.")
            .define("pauseInBurningFurnace", true);
    private static final ModConfigSpec.IntValue BASE = BUILDER.comment("Base cooling time in ticks. Zero inherits Overgeared.")
            .defineInRange("baseCooldownTicks", 0, 0, Integer.MAX_VALUE);
    private static final ModConfigSpec.BooleanValue SCALE = BUILDER.comment("Apply the temperature factor when the heating temperature is known.")
            .define("scaleByTemperature", true);
    private static final ModConfigSpec.BooleanValue MATERIAL = BUILDER.comment("Use recipe melting points. Disable to use 1.4.0 temperature scaling.")
            .define("materialDependentCooling", true);
    private static final ModConfigSpec.BooleanValue QUANTITY = BUILDER.comment("Scale part cooling by its casting cost, independent of stack count.")
            .define("quantityDependentCooling", true);
    private static final ModConfigSpec.DoubleValue MINIMUM = BUILDER.comment("Base fraction at or below the melting point.")
            .defineInRange("minimumTemperatureMultiplier", 0.8, 0.0, 100.0);
    private static final ModConfigSpec.DoubleValue BONUS = BUILDER.comment("Fraction of the base added per 100 C above the melting point.")
            .defineInRange("temperatureBonusPer100C", 0.1, 0.0, 100.0);
    private static final ModConfigSpec.IntValue THRESHOLD = BUILDER.comment("Degrees above the melting point before diminishing returns.")
            .defineInRange("diminishingReturnsThreshold", 700, 0, Integer.MAX_VALUE);
    private static final ModConfigSpec.IntValue SCALE_DEGREES = BUILDER.comment("Maximum additional effective degrees beyond the threshold.")
            .defineInRange("diminishingReturnsScale", 500, 1, Integer.MAX_VALUE);
    private static final ModConfigSpec.DoubleValue SIZE_BONUS = BUILDER.comment("Fraction of the base added per doubling of material cost.")
            .defineInRange("quantityBonusPerDoubling", 0.15, 0.0, 100.0);
    private static final ModConfigSpec.IntValue FURNACE = BUILDER.comment("Assumed temperature in C for existing furnace heating recipes.")
            .defineInRange("furnaceTemperature", 700, 1, Integer.MAX_VALUE);
    private static final ModConfigSpec.IntValue BLAST = BUILDER.comment("Assumed temperature in C for existing blast furnace heating recipes.")
            .defineInRange("blastFurnaceTemperature", 900, 1, Integer.MAX_VALUE);
    private static final ModConfigSpec.ConfigValue<List<? extends String>> FACTORS = BUILDER
            .comment("block_id=multiplier for tagged casting heat sources. Unlisted tagged blocks use 1.0.")
            .defineListAllowEmpty("heatSourceMultipliers", List.of("minecraft:fire=0.8", "minecraft:soul_fire=0.9",
                    "minecraft:magma_block=0.95", "minecraft:lava=1.0"), () -> "minecraft:lava=1.0", HeatSettings::valid);
    public static final ModConfigSpec SPEC = BUILDER.build();

    private HeatSettings() {}

    public static boolean pausedInMenu(AbstractContainerMenu menu, ItemStack stack) {
        if (!(menu instanceof FurnaceMenu || menu instanceof BlastFurnaceMenu)
                || !((AbstractFurnaceMenu) menu).isLit() || !PAUSE.get()
                || !stack.is(ModTags.Items.HEATED_METALS)) return false;
        // Only the actual furnace slots are paused. Matching stacks in the player's bag keep cooling.
        for (int i = 0; i < AbstractFurnaceMenu.SLOT_COUNT; i++) {
            if (menu.getSlot(i).getItem() == stack) return true;
        }
        return false;
    }

    private static boolean valid(Object value) {
        if (!(value instanceof String entry)) return false;
        int i = entry.indexOf('=');
        if (i < 1 || ResourceLocation.tryParse(entry.substring(0, i)) == null) return false;
        try {
            double n = Double.parseDouble(entry.substring(i + 1));
            return n > 0 && Double.isFinite(n);
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    public static int baseTicks() {
        int ticks = BASE.get();
        return ticks == 0 ? ServerConfig.HEATED_ITEM_COOLDOWN_TICKS.get() : ticks;
    }

    public static boolean scalesByTemperature() {
        return SCALE.get();
    }

    public static double multiplier(BlockState source) {
        var id = BuiltInRegistries.BLOCK.getKey(source.getBlock());
        for (String entry : FACTORS.get()) {
            int i = entry.indexOf('=');
            if (i > 0 && id.equals(ResourceLocation.tryParse(entry.substring(0, i)))) {
                return Double.parseDouble(entry.substring(i + 1));
            }
        }
        return 1;
    }

    public static int furnaceTemperature(boolean blast) {
        return blast ? BLAST.get() : FURNACE.get();
    }

    public static boolean materialCooling() {
        return SCALE.get() && MATERIAL.get();
    }

    public static double quantityFactor(int cost) {
        return QUANTITY.get() ? CoolingMath.quantity(cost, SIZE_BONUS.get()) : 1;
    }

    public static int duration(int heat, int meltingPoint, int cost, double sourceFactor) {
        double factor = 1;
        if (heat > 0 && SCALE.get()) {
            factor = MATERIAL.get()
                    ? CoolingMath.temperature(heat, meltingPoint, MINIMUM.get(), BONUS.get(), THRESHOLD.get(), SCALE_DEGREES.get())
                    : heat / 1000.0;
        }
        return CoolingMath.ticks(baseTicks() * factor * sourceFactor * quantityFactor(cost));
    }
}
