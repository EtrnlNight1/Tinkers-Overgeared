package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.heat.HeatSettings;
import net.minecraft.core.BlockPos;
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
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractFurnaceBlockEntity.class)
abstract class FurnaceHeatMixin {
    @Inject(method = "serverTick", at = @At("HEAD"))
    private static void tinkersOvergeared$holdHeat(Level level, BlockPos pos, BlockState state,
                                                  AbstractFurnaceBlockEntity furnace, CallbackInfo ci) {
        if (!state.is(Blocks.FURNACE) && !state.is(Blocks.BLAST_FURNACE)) return;
        boolean burning = state.getValue(AbstractFurnaceBlock.LIT) && HeatSettings.PAUSE.get();
        for (int i = 0; i < furnace.getContainerSize(); i++) {
            var stack = furnace.getItem(i);
            if (stack.isEmpty() || !stack.is(ModTags.Items.HEATED_METALS)) continue;
            Long start = stack.get(ModComponents.HEATED_TIME.get());
            // Fresh outputs still start on pickup. Advance an existing timestamp by
            // exactly the elapsed burning tick, so extraction requires no special path.
            if (start == null) continue;
            if (burning) {
                if (start < level.getGameTime()) {
                    stack.set(ModComponents.HEATED_TIME.get(), start + 1);
                    level.blockEntityChanged(pos);
                }
            } else if (level.getGameTime() % 10 == 0) {
                HeatedItem.handleCoolingContainer(new Slot(furnace, i, 0, 0), level);
            }
        }
    }
}
