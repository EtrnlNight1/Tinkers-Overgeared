package dev.etrnlnight1.tinkersovergeared.mixin;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import slimeknights.tconstruct.library.recipe.casting.ICastingRecipe;
import slimeknights.tconstruct.library.recipe.casting.ICastingContainer;
import slimeknights.tconstruct.library.recipe.melting.MeltingRecipeLookup;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.smeltery.block.entity.CastingBlockEntity;
import dev.etrnlnight1.tinkersovergeared.TinkersOvergeared;
import dev.etrnlnight1.tinkersovergeared.materials.MetalIngotDetector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Turns eligible Tinkers ingot casts into Overgeared hot ingots over tagged heat sources. */
@Mixin(CastingBlockEntity.class)
abstract class CastingHeatMixin {
    private static final TagKey<Block> CASTING_HEAT_SOURCES = TagKey.create(
            Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("tinkers_overgeared", "casting_heat_sources"));
    private static final TagKey<Item> CASTING_HEAT_INGOTS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("tinkers_overgeared", "casting_heat_ingots"));
    private static final TagKey<Item> OVERGEARED_HEATED_METALS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("overgeared", "heated_metals"));

    @Redirect(
            method = "serverTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lslimeknights/tconstruct/library/recipe/casting/ICastingRecipe;assemble(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack tinkersOvergeared$heatCastOutput(ICastingRecipe recipe, RecipeInput input,
                                                       HolderLookup.Provider registries) {
        return tinkersOvergeared$heatedOutput(recipe.assemble((ICastingContainer) input, registries));
    }

    /** Re-evaluate the display result each time, since the heat block is not part of Tinkers' output cache key. */
    @Inject(method = "getRecipeOutput", at = @At("RETURN"), cancellable = true)
    private void tinkersOvergeared$refreshHeatedPreview(CallbackInfoReturnable<ItemStack> cir) {
        ItemStack output = cir.getReturnValue();
        if (output != null && !output.isEmpty()) {
            cir.setReturnValue(tinkersOvergeared$heatedOutput(output));
        }
    }

    private ItemStack tinkersOvergeared$heatedOutput(ItemStack output) {
        BlockEntity castingTable = (BlockEntity) (Object) this;
        BlockState tableState = castingTable.getBlockState();
        if (output.isEmpty() || !(tableState.is(TinkerSmeltery.searedTable.get())
                || tableState.is(TinkerSmeltery.scorchedTable.get()))) {
            return output;
        }

        Level level = castingTable.getLevel();
        BlockState heatSource = level == null ? null : level.getBlockState(castingTable.getBlockPos().below());
        if (heatSource == null || !heatSource.is(CASTING_HEAT_SOURCES)) {
            return output;
        }

        // Material parts are cast as the same Tinkers item with a material variant
        // component. Keep that identity and all material/stat data while marking the
        // result hot for the normal Overgeared cooling and anvil systems.
        if (MetalIngotDetector.findMetalPart(output) != null) {
            ItemStack heatedPart = output.copy();
            heatedPart.set(net.stirdrem.overgeared.components.ModComponents.HEATED_COMPONENT.get(), true);
            heatedPart.remove(net.stirdrem.overgeared.components.ModComponents.HEATED_TIME.get());
            return heatedPart;
        }

        MetalIngotDetector.Match material = MetalIngotDetector.find(output);
        boolean legacyAllowed = output.is(CASTING_HEAT_INGOTS);
        if (material == null && !legacyAllowed) return output;
        if (!MeltingRecipeLookup.canMelt(output.getItem())) return output;

        ResourceLocation coldId = BuiltInRegistries.ITEM.getKey(output.getItem());
        String path = coldId.getPath();
        // Cast metal ingots always use the compatibility item. This keeps them
        // separate from Overgeared's native heated items and avoids recipe overlap.
        Item heatedItem = material == null ? null : TinkersOvergeared.heatedIngot(material.material());
        if (heatedItem == null && path.endsWith("_ingot")) {
            ResourceLocation heatedId = ResourceLocation.fromNamespaceAndPath("overgeared", "heated_" + path);
            Item existing = BuiltInRegistries.ITEM.get(heatedId);
            if (existing != null && existing != net.minecraft.world.item.Items.AIR
                    && existing.builtInRegistryHolder().is(OVERGEARED_HEATED_METALS)) {
                heatedItem = existing;
            }
        }
        if (heatedItem == null) return output;

        ItemStack heated = output.transmuteCopy(heatedItem, output.getCount());
        heated.set(TinkersOvergeared.HEATED_SOURCE_ITEM, coldId.toString());
        return heated;
    }
}
