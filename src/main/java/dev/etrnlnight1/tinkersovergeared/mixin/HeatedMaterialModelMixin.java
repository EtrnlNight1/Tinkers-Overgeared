package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.client.HeatedMaterialSpriteContext;
import dev.etrnlnight1.tinkersovergeared.materials.MetalIngotDetector;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.stirdrem.overgeared.components.ModComponents;
import net.minecraft.resources.ResourceLocation;
import slimeknights.tconstruct.library.client.materials.MaterialRenderInfo.TintedSprite;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** Keeps normal part models cold and bakes a separate material model for hot parts. */
@Mixin(targets = "slimeknights.tconstruct.library.client.model.tools.MaterialModel$MaterialOverrideHandler")
abstract class HeatedMaterialModelMixin {
    @Unique
    private final Map<MaterialVariantId, BakedModel> tinkersOvergeared$heatedCache = new ConcurrentHashMap<>();

    @Shadow
    private BakedModel bakeDynamic(MaterialVariantId variant) {
        throw new AssertionError("Mixin shadow");
    }

    @Inject(method = "resolve", at = @At("HEAD"), cancellable = true)
    private void tinkersOvergeared$resolveHeated(BakedModel original, ItemStack stack, ClientLevel level,
                                                  LivingEntity entity, int seed,
                                                  CallbackInfoReturnable<BakedModel> cir) {
        if (!stack.getOrDefault(ModComponents.HEATED_COMPONENT.get(), false)
                || MetalIngotDetector.findMetalPart(stack) == null) return;
        MaterialVariantId variant = IMaterialItem.getMaterialFromStack(stack);
        if (variant == null) return;
        BakedModel heated = tinkersOvergeared$heatedCache.computeIfAbsent(variant,
                key -> HeatedMaterialSpriteContext.duringHeatedBake(() -> bakeDynamic(key)));
        cir.setReturnValue(heated);
    }
}

/** Substitutes only the material sprite selected during a validated heated part bake. */
@Mixin(targets = "slimeknights.tconstruct.library.client.model.tools.MaterialModel")
abstract class HeatedMaterialSpriteMixin {
    @Inject(method = "getMaterialSprite", at = @At("RETURN"), cancellable = true)
    private static void tinkersOvergeared$selectHeatedSprite(
            Function<Material, net.minecraft.client.renderer.texture.TextureAtlasSprite> spriteGetter,
            Material material, MaterialVariantId variant, CallbackInfoReturnable<TintedSprite> cir) {
        if (!HeatedMaterialSpriteContext.isHeatedBake()) return;
        TintedSprite normal = cir.getReturnValue();
        if (normal == null) return;
        ResourceLocation normalId = normal.sprite().contents().name();
        ResourceLocation heatedId = normalId.withPath(normalId.getPath() + "_heated");
        var heated = spriteGetter.apply(new Material(normal.sprite().atlasLocation(), heatedId));
        if (!MissingTextureAtlasSprite.getLocation().equals(heated.contents().name())) {
            cir.setReturnValue(new TintedSprite(heated, normal.color(), normal.emissivity()));
        }
    }
}
