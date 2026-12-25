package dev.etrnlnight1.tinkersovergeared.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.etrnlnight1.tinkersovergeared.heat.HeatSettings;
import dev.etrnlnight1.tinkersovergeared.heat.MaterialCooling;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.stirdrem.overgeared.components.ModComponents;
import net.stirdrem.overgeared.heateditem.HeatedItem;
import net.stirdrem.overgeared.util.ModTags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractFurnaceBlockEntity.class)
abstract class FurnaceHeatMixin {
    // Vanilla compares the assembled stack twice. Both comparisons must see the
    // same components or a second ingot can stall or be consumed without output.
    @Unique private static final String TINKERS_OVERGEARED_ASSEMBLE =
            "Lnet/minecraft/world/item/crafting/AbstractCookingRecipe;assemble(Lnet/minecraft/world/item/crafting/SingleRecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;";

    @ModifyExpressionValue(method = "canBurn", at = @At(value = "INVOKE", target = TINKERS_OVERGEARED_ASSEMBLE))
    private static ItemStack tinkersOvergeared$checkOutput(ItemStack result,
            @Local(argsOnly = true) AbstractFurnaceBlockEntity furnace) {
        if (!furnace.getItem(2).is(result.getItem())) return result;
        return MaterialCooling.furnaceOutput(furnace, result);
    }

    @ModifyExpressionValue(method = "burn", at = @At(value = "INVOKE", target = TINKERS_OVERGEARED_ASSEMBLE))
    private static ItemStack tinkersOvergeared$heatOutput(ItemStack result,
            @Local(argsOnly = true) AbstractFurnaceBlockEntity furnace) {
        return MaterialCooling.furnaceOutput(furnace, result);
    }

    @Unique private static final String TINKERS_OVERGEARED_PAUSED = "tinkers_overgeared:last_paused_tick";
    @Unique private long tinkersOvergeared$lastPausedTick;

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void tinkersOvergeared$savePause(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (tinkersOvergeared$lastPausedTick > 0)
            tag.putLong(TINKERS_OVERGEARED_PAUSED, tinkersOvergeared$lastPausedTick);
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void tinkersOvergeared$loadPause(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        tinkersOvergeared$lastPausedTick = tag.getLong(TINKERS_OVERGEARED_PAUSED);
    }

    @Inject(method = "serverTick", at = @At("HEAD"))
    private static void tinkersOvergeared$holdHeat(Level level, BlockPos pos, BlockState state,
                                                  AbstractFurnaceBlockEntity furnace, CallbackInfo ci) {
        if (!state.is(Blocks.FURNACE) && !state.is(Blocks.BLAST_FURNACE)) return;
        boolean burning = state.getValue(AbstractFurnaceBlock.LIT) && HeatSettings.PAUSE.get();
        var self = (FurnaceHeatMixin) (Object) furnace;
        long previous = self.tinkersOvergeared$lastPausedTick;
        self.tinkersOvergeared$lastPausedTick = 0;
        long now = level.getGameTime();
        for (int i = 0; i < furnace.getContainerSize(); i++) {
            var stack = furnace.getItem(i);
            if (stack.isEmpty() || !stack.is(ModTags.Items.HEATED_METALS)) continue;
            Long start = stack.get(ModComponents.HEATED_TIME.get());
            // Fresh outputs still start on pickup.
            if (start == null) continue;
            if (burning) {
                self.tinkersOvergeared$lastPausedTick = now;
                if (start < now) {
                    // Unloaded furnaces consume no fuel. Preserve the pause across that gap,
                    // without crediting an ingot whose timer started after the previous tick.
                    long elapsed = previous > 0 && start <= previous && previous < now ? now - previous : 1;
                    stack.set(ModComponents.HEATED_TIME.get(), start + elapsed);
                    level.blockEntityChanged(pos);
                }
            } else if (level.getGameTime() % 10 == 0) {
                HeatedItem.handleCoolingContainer(new Slot(furnace, i, 0, 0), level);
            }
        }
    }
}
