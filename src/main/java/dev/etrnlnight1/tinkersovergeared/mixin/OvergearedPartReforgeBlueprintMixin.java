package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.TinkersOvergeared;
import dev.etrnlnight1.tinkersovergeared.materials.ForgeMaterialResolver;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.Level;
import net.stirdrem.overgeared.components.BlueprintData;
import net.stirdrem.overgeared.components.ModComponents;
import net.stirdrem.overgeared.recipe.ForgingRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Locale;

/** Requires an optional Overgeared blueprint to match the actual Tinkers part family. */
@Mixin(value = ForgingRecipe.class, remap = false)
abstract class OvergearedPartReforgeBlueprintMixin {
    private static final int BLUEPRINT_SLOT = 11;

    @Inject(method = "matches", at = @At("RETURN"), cancellable = true, remap = false)
    private void tinkersOvergeared$checkReforgeBlueprint(RecipeInput input, Level level,
            CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) return;
        ForgingRecipe recipe = (ForgingRecipe) (Object) this;
        ItemStack template = recipe.getResultItem(level.registryAccess());
        if (!ForgeMaterialResolver.isDynamicReforge(template)) return;

        ItemStack part = ForgeMaterialResolver.findHeatedMetalPartInput(input);
        if (part.isEmpty()) {
            cir.setReturnValue(false);
            return;
        }
        if (input.size() <= BLUEPRINT_SLOT) return;

        ItemStack blueprint = input.getItem(BLUEPRINT_SLOT);
        if (blueprint.isEmpty()) return;
        BlueprintData data = blueprint.get(ModComponents.BLUEPRINT_DATA.get());
        if (data == null || data.toolType().isBlank()) {
            cir.setReturnValue(false);
            return;
        }

        String type = data.toolType().toLowerCase(Locale.ROOT);
        try {
            TagKey<Item> acceptedParts = TagKey.create(Registries.ITEM,
                    ResourceLocation.fromNamespaceAndPath(TinkersOvergeared.MOD_ID, "reforge_blueprints/" + type));
            if (!part.is(acceptedParts)) cir.setReturnValue(false);
        } catch (RuntimeException invalidBlueprintType) {
            cir.setReturnValue(false);
        }
    }
}
