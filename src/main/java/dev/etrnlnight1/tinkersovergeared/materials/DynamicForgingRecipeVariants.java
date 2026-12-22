package dev.etrnlnight1.tinkersovergeared.materials;

import dev.etrnlnight1.tinkersovergeared.TinkersOvergeared;
import dev.etrnlnight1.tinkersovergeared.api.CompatibilityProviders;
import dev.etrnlnight1.tinkersovergeared.api.RecipeFamilyContext;
import dev.etrnlnight1.tinkersovergeared.api.RecipeFamilyVariant;
import dev.etrnlnight1.tinkersovergeared.diagnostics.CompatibilityDiagnostics;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.stirdrem.overgeared.recipe.ForgingRecipe;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.tools.part.IToolPart;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Viewer-neutral data-backed expansion of dynamic forging recipes into concrete result variants. */
public final class DynamicForgingRecipeVariants {
    private static final String BLUEPRINT_TAG_PREFIX = "reforge_blueprints/";

    private DynamicForgingRecipeVariants() {}

    /** Returns copies only; this method never replaces or mutates server recipe instances. */
    public static List<RecipeHolder<ForgingRecipe>> create(List<RecipeHolder<ForgingRecipe>> recipes) {
        List<RecipeHolder<ForgingRecipe>> dynamicRecipes = recipes.stream()
                .filter(holder -> ForgeMaterialResolver.isDynamicPart(holder.value().getResultItem(null)))
                .toList();
        return create(dynamicRecipes, recipes);
    }

    /** Expands selected dynamic recipes while consulting the full recipe set for runtime hit-count lookups. */
    public static List<RecipeHolder<ForgingRecipe>> create(List<RecipeHolder<ForgingRecipe>> dynamicRecipes,
                                                            List<RecipeHolder<ForgingRecipe>> allRecipes) {
        List<RecipeHolder<ForgingRecipe>> builtInVariants = new ArrayList<>();
        List<SourceMaterial> sources = findAvailableSourceMaterials();
        for (RecipeHolder<ForgingRecipe> holder : dynamicRecipes) {
            ItemStack template = holder.value().getResultItem(null);
            if (!ForgeMaterialResolver.isDynamicPart(template)) continue;
            if (ForgeMaterialResolver.isDynamicReforge(template)) {
                builtInVariants.addAll(reforgeVariants(holder, allRecipes));
            } else {
                builtInVariants.addAll(forgingVariants(holder, sources));
            }
        }
        RecipeFamilyContext context = new RecipeFamilyContext(dynamicRecipes, allRecipes);
        Set<ResourceLocation> dynamicIds = new HashSet<>();
        for (RecipeHolder<ForgingRecipe> dynamicRecipe : dynamicRecipes) dynamicIds.add(dynamicRecipe.id());
        Set<ResourceLocation> synchronizedIds = new HashSet<>();
        for (RecipeHolder<ForgingRecipe> recipe : allRecipes) synchronizedIds.add(recipe.id());
        Map<ResourceLocation, RecipeHolder<ForgingRecipe>> variants = new LinkedHashMap<>();
        for (RecipeHolder<ForgingRecipe> builtIn : builtInVariants) {
            if (builtIn != null) variants.putIfAbsent(builtIn.id(), builtIn);
        }
        if (CompatibilityProviders.isFrozen()) {
            for (CompatibilityProviders.RegisteredRecipeFamilyProvider registration :
                    CompatibilityProviders.snapshot().recipeFamilyProviders()) {
                final List<RecipeFamilyVariant> provided;
                try {
                    provided = registration.provider().createVariants(context);
                } catch (RuntimeException exception) {
                    CompatibilityDiagnostics.providerFailure("recipe family", registration.id(), null, null, exception);
                    continue;
                }
                if (provided == null) {
                    CompatibilityDiagnostics.invalidResourceDefinition(registration.id(),
                            "recipe family provider returned null instead of a variant list");
                    continue;
                }
                for (RecipeFamilyVariant familyVariant : provided) {
                    if (familyVariant == null || !dynamicIds.contains(familyVariant.baseRecipeId())) {
                        CompatibilityDiagnostics.invalidResourceDefinition(registration.id(),
                                "variant refers to a recipe that is not in the synchronized dynamic recipe set");
                        continue;
                    }
                    RecipeHolder<ForgingRecipe> variant = familyVariant.displayVariant();
                    if (variant.value() == null) {
                        CompatibilityDiagnostics.invalidResourceDefinition(registration.id(),
                                "recipe family provider returned a variant without a recipe value");
                        continue;
                    }
                    if (synchronizedIds.contains(variant.id())) {
                        CompatibilityDiagnostics.invalidResourceDefinition(registration.id(),
                                "variant ID collides with a synchronized recipe: " + variant.id());
                        continue;
                    }
                    try {
                        if (variant.value().getResultItem(null).isEmpty()) {
                            CompatibilityDiagnostics.invalidResourceDefinition(registration.id(),
                                    "recipe family provider returned a variant with an empty output");
                            continue;
                        }
                    } catch (RuntimeException exception) {
                        CompatibilityDiagnostics.providerFailure("recipe family", registration.id(), null, null,
                                exception);
                        continue;
                    }
                    if (variants.putIfAbsent(variant.id(), variant) != null) {
                        CompatibilityDiagnostics.invalidResourceDefinition(registration.id(),
                                "variant ID collides with another built-in or provider recipe: " + variant.id());
                    }
                }
            }
        }
        return List.copyOf(variants.values());
    }

    private static List<RecipeHolder<ForgingRecipe>> forgingVariants(RecipeHolder<ForgingRecipe> holder,
                                                                      List<SourceMaterial> sources) {
        ItemStack template = holder.value().getResultItem(null);
        if (!(template.getItem() instanceof IToolPart part)) return List.of();
        Map<HeatedMaterial, MaterialForgeVariant> variants = new LinkedHashMap<>();
        for (SourceMaterial source : sources) {
            Item heated = source.heatedItem();
            if (heated == null || !recipeAcceptsHeatedInput(holder.value(), heated)) continue;
            MaterialId material = ForgeMaterialResolver.resolveMaterial(source.sourceStack(), part);
            if (material == null) continue;
            ItemStack output = template.copy();
            part.setMaterial(output, material);
            output = ForgeMaterialResolver.clearDynamicMarkers(output);
            variants.putIfAbsent(new HeatedMaterial(heated, material),
                    new MaterialForgeVariant(heated, material, output));
        }
        List<RecipeHolder<ForgingRecipe>> result = new ArrayList<>();
        variants.values().stream().sorted(Comparator
                        .comparing((MaterialForgeVariant variant) -> BuiltInRegistries.ITEM
                                .getKey(variant.heatedItem()).toString())
                        .thenComparing(variant -> variant.material().toString()))
                .forEach(variant -> result.add(copyRecipe(holder, variant.output(),
                        holder.value().getHammeringRequired(), holder.value().getBlueprintTypes(),
                        suffix(BuiltInRegistries.ITEM.getKey(variant.heatedItem()) + "/"
                                + variant.material()),
                        narrowHeatedIngredients(holder.value(), variant.heatedItem()))));
        return result;
    }

    private static List<RecipeHolder<ForgingRecipe>> reforgeVariants(RecipeHolder<ForgingRecipe> holder,
                                                                      List<RecipeHolder<ForgingRecipe>> recipes) {
        Map<PartMaterial, ItemStack> parts = new LinkedHashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (!(item instanceof IToolPart part)) continue;
            for (IMaterial material : MaterialRegistry.getInstance().getAllMaterials()) {
                MaterialId materialId = material.getIdentifier();
                if (!part.canUseMaterial(materialId)) continue;
                ItemStack stack = new ItemStack(item);
                part.setMaterial(stack, materialId);
                if (MetalIngotDetector.findMetalPart(stack) == null) continue;
                parts.putIfAbsent(new PartMaterial(item, materialId), stack);
            }
        }

        List<RecipeHolder<ForgingRecipe>> result = new ArrayList<>();
        Set<String> recipeBlueprintTypes = normalizeTypes(holder.value().getBlueprintTypes());
        for (Map.Entry<PartMaterial, ItemStack> entry : parts.entrySet()) {
            ItemStack partStack = entry.getValue();
            List<String> validTypes = recipeBlueprintTypes.stream()
                    .filter(type -> partStack.is(blueprintTag(type))).sorted().toList();
            ItemStack output = partStack.copy();
            for (String type : validTypes) {
                int hits = reforgeHits(entry.getKey().item(), type, recipes, holder.value().getHammeringRequired());
                result.add(copyRecipe(holder, output, hits, Set.of(type),
                        suffix(BuiltInRegistries.ITEM.getKey(entry.getKey().item()) + "/"
                                + entry.getKey().material() + "/" + type)));
            }
            int noBlueprintHits = reforgeHits(entry.getKey().item(), null, recipes,
                    holder.value().getHammeringRequired());
            result.add(copyRecipe(holder, output, noBlueprintHits, Set.of(),
                    suffix(BuiltInRegistries.ITEM.getKey(entry.getKey().item()) + "/"
                            + entry.getKey().material() + "/no_blueprint")));
        }
        return result;
    }

    private static int reforgeHits(Item part, String blueprintType, List<RecipeHolder<ForgingRecipe>> recipes,
                                   int fallback) {
        int anyBlueprint = 0;
        int noBlueprint = 0;
        int matchingBlueprint = 0;
        for (RecipeHolder<ForgingRecipe> candidate : recipes) {
            ForgingRecipe recipe = candidate.value();
            ItemStack output = recipe.getResultItem(null);
            if (output.isEmpty() || ForgeMaterialResolver.isDynamicReforge(output)
                    || output.getItem() != part) continue;
            int hits = recipe.getHammeringRequired();
            anyBlueprint = Math.max(anyBlueprint, hits);
            Set<String> types = normalizeTypes(recipe.getBlueprintTypes());
            if (types.isEmpty()) noBlueprint = Math.max(noBlueprint, hits);
            else if (blueprintType != null && types.contains(blueprintType)) {
                matchingBlueprint = Math.max(matchingBlueprint, hits);
            }
        }
        if (blueprintType == null) return anyBlueprint > 0 ? anyBlueprint : fallback;
        int matched = Math.max(noBlueprint, matchingBlueprint);
        return matched > 0 ? matched : fallback;
    }

    private static boolean recipeAcceptsHeatedInput(ForgingRecipe recipe, Item heatedItem) {
        boolean foundHeated = false;
        ItemStack heatedStack = new ItemStack(heatedItem);
        for (ForgingRecipe.ForgingIngredient ingredient : recipe.getForgingIngredients()) {
            if (!ingredient.requiresHeated()) continue;
            foundHeated = true;
            if (!ingredient.ingredient().test(heatedStack)) return false;
        }
        return foundHeated;
    }

    /** Keeps viewer variants limited to the exact route-backed heated source they represent. */
    private static NonNullList<ForgingRecipe.ForgingIngredient> narrowHeatedIngredients(ForgingRecipe recipe,
                                                                                        Item heatedItem) {
        NonNullList<ForgingRecipe.ForgingIngredient> narrowed = NonNullList.create();
        for (ForgingRecipe.ForgingIngredient ingredient : recipe.getForgingIngredients()) {
            if (!ingredient.requiresHeated()) {
                narrowed.add(ingredient);
            } else {
                narrowed.add(new ForgingRecipe.ForgingIngredient(
                        Ingredient.of(heatedItem), true, ingredient.transferNBT()));
            }
        }
        return narrowed;
    }

    private static List<SourceMaterial> findAvailableSourceMaterials() {
        Map<ResourceLocation, SourceMaterial> sources = new HashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            MetalIngotDetector.Match match = MetalIngotDetector.find(stack);
            // Viewer variants require an exact material from Tinkers' casting route or an
            // explicitly registered source provider. Name/tag-only fallbacks remain excluded.
            Item heated = match == null ? null : TinkersOvergeared.heatedIngotForSource(stack, match.material());
            if (match == null || match.materialId() == null
                    || heated == null) continue;
            sources.putIfAbsent(BuiltInRegistries.ITEM.getKey(item),
                    new SourceMaterial(stack, match.material(), heated));
        }
        return sources.values().stream()
                .sorted(Comparator.comparing(source -> BuiltInRegistries.ITEM.getKey(source.sourceStack().getItem()).toString()))
                .toList();
    }

    private static RecipeHolder<ForgingRecipe> copyRecipe(RecipeHolder<ForgingRecipe> original,
                                                           ItemStack output, int hits,
                                                           Set<String> blueprintTypes, String variant) {
        return copyRecipe(original, output, hits, blueprintTypes, variant,
                original.value().getForgingIngredients());
    }

    private static RecipeHolder<ForgingRecipe> copyRecipe(RecipeHolder<ForgingRecipe> original,
                                                           ItemStack output, int hits,
                                                           Set<String> blueprintTypes, String variant,
                                                           NonNullList<ForgingRecipe.ForgingIngredient> forgingIngredients) {
        ForgingRecipe source = original.value();
        ForgingRecipe preview = new ForgingRecipe(source.getGroup(), source.showNotification(), blueprintTypes,
                source.getAnvilTier(), source.getPattern(), source.getKey(), forgingIngredients,
                output.copy(), source.getFailedResultItem(null), hits, source.hasQuality(), source.needsMinigame(),
                source.requiresBlueprint(), source.hasPolishing(), source.needQuenching(),
                source.getMinimumQuality(), source.getQualityDifficulty(), source.width, source.height,
                source.getRecipeBookTab());
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("tinkers_overgeared",
                "dynamic/" + suffix(original.id().toString()) + "/" + suffix(variant));
        return new RecipeHolder<>(id, preview);
    }

    private static TagKey<Item> blueprintTag(String type) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("tinkers_overgeared",
                BLUEPRINT_TAG_PREFIX + type));
    }

    private static Set<String> normalizeTypes(Set<String> types) {
        Set<String> normalized = new HashSet<>();
        for (String type : types) normalized.add(type.toLowerCase(Locale.ROOT));
        return Set.copyOf(normalized);
    }

    private static String suffix(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]+", "_");
    }

    private record SourceMaterial(ItemStack sourceStack, String detectedMaterial, Item heatedItem) {}
    private record HeatedMaterial(Item heatedItem, MaterialId material) {}
    private record MaterialForgeVariant(Item heatedItem, MaterialId material, ItemStack output) {}
    private record PartMaterial(Item item, MaterialId material) {}
}
