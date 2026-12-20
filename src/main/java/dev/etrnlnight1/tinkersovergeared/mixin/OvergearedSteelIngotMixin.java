package dev.etrnlnight1.tinkersovergeared.mixin;

import net.minecraft.world.item.Item;
import net.stirdrem.overgeared.item.ModItems;
import net.stirdrem.overgeared.registry.DeferredItem;
import dev.etrnlnight1.tinkersovergeared.compat.OvergearedSteelIngotHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(value = ModItems.class, remap = false)
public abstract class OvergearedSteelIngotMixin {
    @Inject(method = "registerSimpleItem", at = @At("HEAD"), cancellable = true, remap = false)
    private static void tinkers_overgeared$reuseTinkersSteel(String name,
            CallbackInfoReturnable<DeferredItem<Item>> cir) {
        if ("steel_ingot".equals(name)) {
            cir.setReturnValue(new OvergearedSteelIngotHolder());
        }
    }
}
