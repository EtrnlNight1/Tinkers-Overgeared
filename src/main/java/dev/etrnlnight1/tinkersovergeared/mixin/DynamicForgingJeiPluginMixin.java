package dev.etrnlnight1.tinkersovergeared.mixin;

import dev.etrnlnight1.tinkersovergeared.materials.DynamicForgingRecipeVariants;
import dev.etrnlnight1.tinkersovergeared.materials.ForgeMaterialResolver;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.stirdrem.overgeared.recipe.ForgingRecipe;
import net.stirdrem.overgeared.recipe.ModRecipeTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/** Replaces Overgeared's static dynamic placeholders in the JEI forging recipe list. */
@Pseudo
@Mixin(targets = "net.stirdrem.overgeared.compat.jei.JEIOvergearedModPlugin", remap = false)
abstract class DynamicForgingJeiPluginMixin {
    @Redirect(method = {"registerCategories", "registerRecipes", "registerGuiHandlers",
            "registerItemSubtypes", "registerRecipeTransferHandlers", "registerRecipeCatalysts"},
            at = @At(value = "FIELD",
                    target = "Lnet/stirdrem/overgeared/compat/jei/JEIOvergearedModPlugin;EMI_LOADED:Z",
                    opcode = org.objectweb.asm.Opcodes.GETSTATIC, remap = false),
            remap = false, require = 0)
    private boolean tinkersOvergeared$preferJeiWhenEmiIsPresent() {
        return false;
    }

    @ModifyArg(method = "registerRecipes", at = @At(value = "INVOKE",
            target = "Lmezz/jei/api/registration/IRecipeRegistration;addRecipes(Lmezz/jei/api/recipe/RecipeType;Ljava/util/List;)V",
            ordinal = 0, remap = false), index = 1, remap = false, require = 0)
    private List<ForgingRecipe> tinkersOvergeared$replaceDynamicRecipes(List<ForgingRecipe> registered) {
        var level = Minecraft.getInstance().level;
        if (level == null) return registered;

        Set<ForgingRecipe> dynamic = Collections.newSetFromMap(new IdentityHashMap<>());
        for (ForgingRecipe recipe : registered) {
            ItemStack result = recipe.getResultItem(level.registryAccess());
            if (ForgeMaterialResolver.isDynamicPart(result)) dynamic.add(recipe);
        }
        if (dynamic.isEmpty()) return registered;

        List<RecipeHolder<ForgingRecipe>> holders = level.getRecipeManager()
                .getAllRecipesFor(ModRecipeTypes.FORGING.get()).stream()
                .filter(holder -> dynamic.contains(holder.value())).toList();
        List<RecipeHolder<ForgingRecipe>> allRecipes = level.getRecipeManager()
                .getAllRecipesFor(ModRecipeTypes.FORGING.get());
        List<ForgingRecipe> variants = DynamicForgingRecipeVariants.create(holders, allRecipes).stream()
                .map(RecipeHolder::value).toList();

        List<ForgingRecipe> result = new ArrayList<>(registered.size() + variants.size());
        for (ForgingRecipe recipe : registered) {
            if (!dynamic.contains(recipe)) result.add(recipe);
        }
        result.addAll(variants);
        return List.copyOf(result);
    }
}
