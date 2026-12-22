package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.emi.emi.api.EmiRegistry;
import dev.etrnlnight1.tinkersovergeared.client.emi.DynamicForgingEmiSupport;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces Overgeared's static placeholders with data-backed dynamic EMI entries. */
@Pseudo
@Mixin(targets = "net.stirdrem.overgeared.compat.emi.OvergearedEmiPlugin", remap = false)
abstract class DynamicForgingEmiPluginMixin {
    @Inject(method = "register", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void tinkersOvergeared$skipEmiWhenJeiPreferred(EmiRegistry registry, CallbackInfo ci) {
        if (ModList.get().isLoaded("jei")) ci.cancel();
    }

    @Inject(method = "register", at = @At("RETURN"), remap = false, require = 0)
    private void tinkersOvergeared$registerDynamicForgingPreviews(EmiRegistry registry, CallbackInfo ci) {
        DynamicForgingEmiSupport.replaceDynamicEntries(registry);
    }
}
