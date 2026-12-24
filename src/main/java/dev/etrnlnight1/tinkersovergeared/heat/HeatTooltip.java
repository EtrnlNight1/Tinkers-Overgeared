package dev.etrnlnight1.tinkersovergeared.heat;

import dev.etrnlnight1.tinkersovergeared.TinkersOvergeared;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.stirdrem.overgeared.components.ModComponents;
import net.stirdrem.overgeared.heateditem.HeatedItem;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.melting.IMeltingContainer;
import slimeknights.tconstruct.library.recipe.melting.MeltingRecipeLookup;
import slimeknights.tconstruct.library.tools.part.IToolPart;

public final class HeatTooltip {
    private HeatTooltip() {}

    private record PartInput(ItemStack stack) implements IMeltingContainer {
        @Override public ItemStack getStack() { return stack; }
        @Override public IOreRate getOreRate() { return (rate, amount) -> amount; }
    }

    public static void add(ItemTooltipEvent event) {
        var player = event.getEntity();
        if (player == null || !player.level().isClientSide) return;
        var stack = event.getItemStack();
        var level = player.level();
        int temperature = 0;
        if (stack.getItem() instanceof IToolPart) {
            // Parts with different materials share the same registered item.
            var input = new PartInput(stack);
            temperature = level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.MELTING.get(), input, level)
                    .map(recipe -> recipe.value().getTemperature(input)).orElse(0);
        } else {
            var item = stack.getItem();
            var source = stack.get(TinkersOvergeared.HEATED_SOURCE_ITEM);
            if (source != null) {
                var id = ResourceLocation.tryParse(source);
                if (id != null) item = BuiltInRegistries.ITEM.get(id);
            }
            if (source != null || BuiltInRegistries.ITEM.getKey(item).getPath().endsWith("_ingot")
                    || stack.is(net.neoforged.neoforge.common.Tags.Items.INGOTS)) {
                var melt = MeltingRecipeLookup.findFluid(item);
                if (!melt.isEmpty()) temperature = melt.temperature();
            }
        }
        if (temperature > 0) event.getToolTip().add(Component.translatable(
                "tooltip.tinkers_overgeared.melting", temperature).withStyle(ChatFormatting.GRAY));
        Integer duration = stack.get(TinkersOvergeared.COOLING_DURATION);
        Long since = stack.get(ModComponents.HEATED_TIME.get());
        if ((duration == null && since == null) || HeatedItem.isEternallyHot(stack)) return;
        net.minecraft.network.chat.MutableComponent timer;
        if (since != null && HeatSettings.pausedInMenu(player.containerMenu, stack)) {
            timer = Component.translatable("tooltip.tinkers_overgeared.paused");
        } else if (duration != null) {
            long elapsed = since == null ? 0 : Math.max(0, level.getGameTime() - since);
            timer = Component.translatable(since == null
                    ? "tooltip.tinkers_overgeared.duration" : "tooltip.overgeared.cools_in",
                    (Math.max(0L, duration - elapsed) + 19) / 20);
        } else {
            return; // Overgeared already displays the right duration for its own items.
        }
        // Keep the native line's position and localization, but use the actual cast duration.
        var lines = event.getToolTip();
        var display = timer.withStyle(ChatFormatting.GOLD);
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).getContents() instanceof TranslatableContents text
                    && text.getKey().equals("tooltip.overgeared.cools_in")) {
                lines.set(i, display);
                return;
            }
        }
        lines.add(display);
    }
}
