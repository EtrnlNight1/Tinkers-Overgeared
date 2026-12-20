package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.TinkersOvergeared;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Centers each minigame hit in its Perfect zone while the creative test hammer is held. */
@Mixin(targets = "net.stirdrem.overgeared.event.AnvilMinigameEvents", remap = false)
abstract class CreativeHammerMinigameMixin {
    @Shadow public static int perfectZoneStart;
    @Shadow public static int perfectZoneEnd;
    @Shadow private static float arrowPosition;

    @Inject(method = "handleHit", at = @At("HEAD"))
    private static void tinkersOvergeared$forcePerfectHit(CallbackInfoReturnable<String> cir) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null
                && minecraft.player.getMainHandItem().is(TinkersOvergeared.CREATIVE_PERFECT_HAMMER.get())) {
            arrowPosition = (perfectZoneStart + perfectZoneEnd) / 2.0f;
        }
    }
}
