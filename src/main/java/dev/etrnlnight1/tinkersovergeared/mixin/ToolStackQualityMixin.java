package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.MappedPartRecipe;
import dev.etrnlnight1.tinkersovergeared.TinkersOvergeared;
import dev.etrnlnight1.tinkersovergeared.ToolQualityBreakdown;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.stirdrem.overgeared.components.ModComponents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.tools.nbt.StatsNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/** Keep the original assembly grade when Neo Tinkers rebuilds a tool's stats. */
@Mixin(ToolStack.class)
abstract class ToolStackQualityMixin {
    @Shadow private CompoundTag nbt;
    @Unique private ToolQualityBreakdown tinkersOvergeared$breakdown;
    @Unique private String tinkersOvergeared$creator;

    @Inject(method = "from(Lnet/minecraft/world/item/ItemStack;Z)Lslimeknights/tconstruct/library/tools/nbt/ToolStack;",
            at = @At("RETURN"))
    private static void tinkersOvergeared$readAssembly(ItemStack source, boolean copy,
                                                     CallbackInfoReturnable<ToolStack> cir) {
        if (!TinkersOvergeared.ASSEMBLED_QUALITY.isBound()) return;
        var tool = (ToolStackQualityMixin) (Object) cir.getReturnValue();
        tool.tinkersOvergeared$creator = source.get(ModComponents.CREATOR.get());
        tool.tinkersOvergeared$breakdown = source.get(TinkersOvergeared.TOOL_QUALITY_BREAKDOWN);
        // Older tools only stored the tier on the item. Neo Tinkers has already
        // copied the tag here, so this doesn't edit the source stack.
        Integer tier = source.get(TinkersOvergeared.ASSEMBLED_QUALITY);
        if (tier != null) tool.nbt.putInt(MappedPartRecipe.QUALITY_TIER_KEY, tier);
    }

    @Inject(method = "copy", at = @At("RETURN"))
    private void tinkersOvergeared$copyAssembly(CallbackInfoReturnable<ToolStack> cir) {
        var copy = (ToolStackQualityMixin) (Object) cir.getReturnValue();
        copy.tinkersOvergeared$breakdown = tinkersOvergeared$breakdown;
        copy.tinkersOvergeared$creator = tinkersOvergeared$creator;
    }

    // createStack makes a new ItemStack, unlike copyStack which keeps the original components.
    @Inject(method = "createStack(I)Lnet/minecraft/world/item/ItemStack;", at = @At("RETURN"))
    private void tinkersOvergeared$restoreAssembly(int count, CallbackInfoReturnable<ItemStack> cir) {
        var result = cir.getReturnValue();
        if (result.isEmpty()) return;
        if (tinkersOvergeared$breakdown != null) tinkersOvergeared$breakdown.applyTo(result);
        else if (nbt.contains(MappedPartRecipe.QUALITY_TIER_KEY))
            result.set(TinkersOvergeared.ASSEMBLED_QUALITY, nbt.getInt(MappedPartRecipe.QUALITY_TIER_KEY));
        if (tinkersOvergeared$creator != null)
            result.set(ModComponents.CREATOR.get(), tinkersOvergeared$creator);
    }

    @ModifyArg(method = "rebuildStats", at = @At(value = "INVOKE",
            target = "Lslimeknights/tconstruct/library/tools/nbt/ToolStack;setStats(Lslimeknights/tconstruct/library/tools/nbt/StatsNBT;)V"))
    private StatsNBT tinkersOvergeared$scaleFreshStats(StatsNBT fresh) {
        if (!nbt.contains(MappedPartRecipe.QUALITY_TIER_KEY)) return fresh;
        CompoundTag stats = fresh.serializeToNBT();
        MappedPartRecipe.scaleFreshStats(stats, nbt.getInt(MappedPartRecipe.QUALITY_TIER_KEY));
        return StatsNBT.readFromNBT(stats);
    }
}
