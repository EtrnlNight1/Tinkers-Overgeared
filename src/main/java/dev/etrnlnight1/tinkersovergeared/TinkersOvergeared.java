package dev.etrnlnight1.tinkersovergeared;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import slimeknights.mantle.recipe.helper.LoadableRecipeSerializer;

@Mod(TinkersOvergeared.MOD_ID)
public final class TinkersOvergeared {
    public static final String MOD_ID = "tinkers_overgeared";

    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, MOD_ID);

    static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<MappedPartRecipe>> MAPPED_PART =
            SERIALIZERS.register("mapped_part", () -> LoadableRecipeSerializer.of(MappedPartRecipe.LOADER));

    public TinkersOvergeared(IEventBus modBus) {
        SERIALIZERS.register(modBus);
    }
}
