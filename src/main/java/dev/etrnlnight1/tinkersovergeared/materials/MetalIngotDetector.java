package dev.etrnlnight1.tinkersovergeared.materials;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.annotations.SerializedName;
import dev.etrnlnight1.tinkersovergeared.api.CompatibilityProviders;
import dev.etrnlnight1.tinkersovergeared.api.MaterialEvidence;
import dev.etrnlnight1.tinkersovergeared.diagnostics.CompatibilityDiagnostics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.recipe.casting.material.MaterialCastingLookup;
import slimeknights.tconstruct.library.recipe.casting.material.MaterialFluidRecipe;
import slimeknights.tconstruct.library.recipe.melting.MeltingRecipeLookup;
import slimeknights.tconstruct.library.tools.part.IToolPart;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Finds metal ingots and material-bearing metal tool parts from active mod data and conservative fallbacks. */
public final class MetalIngotDetector {
    private static final String RULES_RESOURCE = "/tinkers_overgeared/metal_ingot_rules.json";
    private static final Rules RULES = loadRules();
    private static final TagKey<Item> DATAPACK_COMPAT_INGOTS = TagKey.create(
            net.minecraft.core.registries.Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("tinkers_overgeared", "casting_heat_ingots"));

    private MetalIngotDetector() {}

    public enum MaterialGroup {
        PERIODIC_TABLE_METAL,
        VANILLA_OR_COMMON,
        MODDED_OR_EXTRA
    }

    public record Match(MaterialGroup group, String material, MaterialId materialId,
                        ResourceLocation evidenceTag, boolean explicitItem) {}

    /** Evidence for a metal material carried by a Tinkers tool part. */
    public record PartMatch(MaterialId materialId, MaterialGroup group, ResourceLocation evidenceTag,
                            boolean explicitMaterialTag, boolean hasTinkersCastRoute) {}

    /** Human-readable, single-stack diagnostic output. This method does not alter detector decisions. */
    public record Inspection(ResourceLocation itemId, List<String> ingotDetails, List<String> partDetails) {}

    /** Explains current ingot and Tinkers-part decisions for one stack without scanning inventory contents. */
    public static Inspection inspect(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return new Inspection(null, List.of("No item is held."), List.of());
        }

        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (stack.is(TinkerTags.Items.CASTS)) {
            return new Inspection(itemId, List.of("Rejected: casting mold in #tconstruct:casts."),
                    List.of("Casting molds are not tool parts."));
        }
        List<String> ingot = new ArrayList<>();
        List<TagKey<Item>> tags = matchingIngotTags(stack);
        boolean explicitlyIncluded = RULES.includedIds().contains(itemId);
        ProviderMaterial providerMaterial = RULES.excludedIds().contains(itemId)
                ? ProviderMaterial.NONE : resolveProviderMaterial(stack, itemId);
        if (RULES.excludedIds().contains(itemId)) {
            ingot.add("Rejected: item ID is in exclude_ids.");
            if (explicitlyIncluded) ingot.add("exclude_ids takes precedence over include_ids for this item.");
            ingot.add("Detector result: rejected.");
        } else if (providerMaterial.ambiguous()) {
            ingot.add("Rejected: source providers returned conflicting material IDs; see logs/latest.log.");
            ingot.add("Detector result: rejected.");
        } else if (!explicitlyIncluded && !stack.is(DATAPACK_COMPAT_INGOTS)
                && providerMaterial.material() == null && !hasIngotForm(itemId, tags)) {
            ingot.add("Rejected: excluded item form or missing ingot name and tag.");
            ingot.add("Detector result: rejected.");
        } else {
            boolean datapackRouteOptIn = stack.is(DATAPACK_COMPAT_INGOTS);
            ingot.add(tags.isEmpty() ? "No configured ingot tag matched." :
                    "Matching ingot tags: " + tags.stream().map(tag -> tag.location().toString()).toList());
            if (explicitlyIncluded) ingot.add("Exact item ID matched include_ids.");
            if (datapackRouteOptIn) ingot.add("Datapack opt-in matched tinkers_overgeared:casting_heat_ingots.");
            if (providerMaterial.material() != null) ingot.add("Source provider " + providerMaterial.providerId()
                    + " supplied material " + providerMaterial.material() + " using evidence "
                    + providerMaterial.evidence() + ".");

            MeltingRecipeLookup.MeltingFluid melting = MeltingRecipeLookup.findFluid(stack.getItem());
            Match routeMatch = findByMeltingRoute(stack, tags,
                    explicitlyIncluded || datapackRouteOptIn || providerMaterial.material() != null);
            if (routeMatch != null) {
                if (providerMaterial.material() != null && !providerMaterial.material().equals(routeMatch.materialId())) {
                    ingot.add("Rejected: source provider material " + providerMaterial.material()
                            + " conflicts with Tinkers route material " + routeMatch.materialId() + ".");
                } else {
                    ingot.add("Accepted by Tinkers melting/casting route as material "
                            + routeMatch.materialId() + (routeMatch.evidenceTag() == null ? "" :
                            "; matching tag " + routeMatch.evidenceTag()) + ".");
                }
            } else if (melting.isEmpty()) {
                ingot.add("No Tinkers melting route is registered.");
            } else if (melting.result().isEmpty() || melting.result().get().isEmpty()) {
                ingot.add("Tinkers melting route has no usable fluid output.");
            } else {
                MaterialFluidRecipe route = MaterialCastingLookup.getCastingFluid(melting.result().get().getFluid());
                if (route == MaterialFluidRecipe.EMPTY || route.getOutput().isUnknown()) {
                    List<MaterialFluidRecipe> compositeRoutes = matchingCompositeRoutes(
                            melting.result().get().getFluid());
                    List<MaterialFluidRecipe> eligibleCompositeRoutes = eligibleCompositeRoutes(
                            compositeRoutes, itemId, tags, explicitlyIncluded || datapackRouteOptIn
                                    || providerMaterial.material() != null);
                    if (eligibleCompositeRoutes.size() == 1) {
                        MaterialFluidRecipe composite = eligibleCompositeRoutes.get(0);
                        ingot.add("Melting fluid resolves through Tinkers composite material route "
                                + composite.getId() + " to " + composite.getOutput().getId()
                                + " using input material " + composite.getInput().getId() + ".");
                    } else if (eligibleCompositeRoutes.size() > 1) {
                        ingot.add("Rejected: melting fluid matches multiple eligible Tinkers composite material routes.");
                    } else {
                        ingot.add("Melting fluid has no known eligible Tinkers material-casting or composite route.");
                    }
                } else if (RULES.excludedMaterialIds().contains(route.getOutput().getId())) {
                    ingot.add("Tinkers route resolves to excluded material " + route.getOutput().getId() + ".");
                } else {
                    ingot.add("Tinkers route resolves to " + route.getOutput().getId()
                            + ", but that material is not tagged/configured as a metal or alloy.");
                }
            }

            Match fallback = matchMaterial(itemId.getPath());
            if (fallback != null && (!tags.isEmpty() || explicitlyIncluded)) {
                ingot.add("Accepted by configured item-name material match: " + fallback.material() + ".");
            }
            if (!tags.isEmpty()) {
                for (TagKey<Item> tag : tags) {
                    String path = tag.location().getPath();
                    if (!path.startsWith("ingots/")) continue;
                    String material = path.substring("ingots/".length());
                    Match tagMatch = matchMaterial(material);
                    if (tagMatch != null) {
                        if (matchesExcludedWord(material)) {
                            ingot.add("Configured material-specific tag match " + tag.location()
                                    + " was suppressed by an excluded form word.");
                        } else {
                            ingot.add("Accepted by configured material-specific tag match: "
                                    + tag.location() + " -> " + tagMatch.material() + ".");
                        }
                    }
                }
            }

            Match accepted = find(stack);
            if (accepted != null && accepted.explicitItem() && "explicit".equals(accepted.material())
                    && accepted.materialId() == null) {
                ingot.add("Detector result: item explicitly opted in, but no material was resolved; "
                        + "it is unusable for dynamic forging until a material mapping is added.");
            } else if (accepted != null) {
                ingot.add("Detector result: accepted as " + accepted.material()
                        + (accepted.materialId() == null ? " (material namespace unresolved by ingot detector)" :
                        " (" + accepted.materialId() + ")") + ".");
            } else {
                ingot.add("Detector result: rejected; no eligible metal material matched.");
            }
        }

        List<String> part = new ArrayList<>();
        PartMatch partMatch = findMetalPart(stack);
        if (partMatch != null) {
            part.add(partMatch.hasTinkersCastRoute()
                    ? "Accepted Tinkers part material " + partMatch.materialId() + "; casting route verified."
                    + (partMatch.evidenceTag() == null ? "" : " Material tag: " + partMatch.evidenceTag())
                    : "Accepted part material " + partMatch.materialId() + " through adapter "
                    + partMatch.evidenceTag() + ".");
        } else if (stack.getItem() instanceof IToolPart toolPart) {
                MaterialVariantId variant = IMaterialItem.getMaterialFromStack(stack);
                if (variant == null || variant.getId().equals(MaterialId.UNKNOWN)) {
                    part.add("Rejected as metal part: stack has no known Tinkers material.");
                } else if (RULES.excludedMaterialIds().contains(variant.getId())) {
                    part.add("Rejected as metal part: material " + variant.getId() + " is explicitly excluded.");
                } else if (!toolPart.canUseMaterial(variant.getId())
                        || MaterialRegistry.getInstance().getMaterialStats(variant.getId(), toolPart.getStatType()).isEmpty()) {
                    part.add("Rejected as metal part: material is unsupported or has no stats for this part type.");
                } else if (!MaterialRegistry.getInstance().isInTag(variant.getId(), TinkerTags.Materials.COMPATABILITY_METALS)
                        && !MaterialRegistry.getInstance().isInTag(variant.getId(), TinkerTags.Materials.COMPATABILITY_ALLOYS)
                        && matchMaterial(variant.getId().getPath()) == null) {
                    part.add("Rejected as metal part: material has no existing metal/alloy tag or configured-name match.");
                } else {
                    part.add("Rejected as metal part: no active Tinkers material casting-fluid route.");
                }
        } else {
            part.add("Not recognized as a Tinkers part or registered material-part adapter item.");
        }
        return new Inspection(itemId, List.copyOf(ingot), List.copyOf(part));
    }

    /** Unique configured material names used to pre-register heated output items before registry freeze. */
    public static List<String> knownMaterials() {
        return RULES.materials().stream().map(MaterialEntry::name).distinct().toList();
    }

    /** Converts a configured material name to a legal, stable item registry path component. */
    public static String registryMaterialPath(String material) {
        String result = normalize(material).replaceAll("[^a-z0-9/._-]+", "_").replaceAll("_+", "_");
        result = result.replaceAll("^[_./-]+|[_./-]+$", "");
        result = switch (result) {
            case "aluminium" -> "aluminum";
            case "caesium" -> "cesium";
            default -> result;
        };
        if (result.isBlank()) throw new IllegalArgumentException("Material has no usable item ID: " + material);
        return result;
    }

    // Melting identifies the metal, not the form. Casts, nuggets and ingots can all melt to gold.
    private static boolean hasIngotForm(ResourceLocation id, List<TagKey<Item>> tags) {
        String path = id.getPath();
        if (tags.isEmpty() && !List.of(normalize(path).split("_")).contains("ingot")) return false;
        return !matchesExcludedWord(path);
    }

    /** Resolve ingot form before consulting the melting route for its material. */
    public static Match find(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.is(TinkerTags.Items.CASTS)) return null;

        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (RULES.excludedIds().contains(itemId)) return null;
        boolean explicitItem = RULES.includedIds().contains(itemId);
        List<TagKey<Item>> matchingTags = matchingIngotTags(stack);
        ProviderMaterial provider = resolveProviderMaterial(stack, itemId);
        if (provider.ambiguous()) return null;
        boolean routeOptIn = explicitItem || stack.is(DATAPACK_COMPAT_INGOTS) || provider.material() != null;
        if (!routeOptIn && !hasIngotForm(itemId, matchingTags)) return null;

        // Tinkers' live melting route is authoritative when it resolves to a known metal/alloy.
        // It can identify valid Tinkers inputs even when another mod omitted an ingot tag.
        // The compatibility-owned casting tag is an explicit datapack opt-in for unusual item
        // IDs. It still needs a real Tinkers melting-fluid -> material-casting route.
        Match recipeMatch = findByMeltingRoute(stack, matchingTags, routeOptIn);
        if (recipeMatch != null) {
            if (provider.material() != null && !provider.material().equals(recipeMatch.materialId())) {
                logSourceConflict(itemId, provider.providerId(), provider.material(), recipeMatch.materialId());
                return null;
            }
            return recipeMatch;
        }
        if (provider.material() != null) {
            return new Match(MaterialGroup.MODDED_OR_EXTRA, provider.material().getPath(), provider.material(),
                    provider.evidence(), true);
        }

        // Keep the conservative name/tag fallback for items without a resolvable Tinkers route.
        if (matchingTags.isEmpty() && !explicitItem) return null;

        Match itemMatch = matchMaterial(itemId.getPath());
        if (itemMatch != null) {
            if (matchesExcludedWord(itemId.getPath())) return null;
            return new Match(itemMatch.group(), itemMatch.material(), null,
                    matchingTags.isEmpty() ? null : matchingTags.get(0).location(), explicitItem);
        }

        for (TagKey<Item> tag : matchingTags) {
            String tagPath = tag.location().getPath();
            if (!tagPath.startsWith("ingots/")) continue;
            String materialPath = tagPath.substring("ingots/".length());
            Match tagMatch = matchMaterial(materialPath);
            if (tagMatch != null && !matchesExcludedWord(materialPath)) {
                return new Match(tagMatch.group(), tagMatch.material(), null, tag.location(), explicitItem);
            }
        }

        if (explicitItem) return new Match(null, "explicit", null, null, true);
        return null;
    }

    /**
     * Detects a metal tool part from Tinkers' own part/material data. The stack must carry a valid
     * material, the part must support it and have its part stats, and the material must be in
     * Tinkers' existing metal/alloy compatibility tags or match the legacy configured vocabulary.
     * A registered material casting-fluid or composite-fluid route is also required.
     */
    public static PartMatch findMetalPart(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.is(TinkerTags.Items.CASTS)) return null;
        if (!(stack.getItem() instanceof IToolPart part)) return findAdaptedMetalPart(stack);
        MaterialVariantId variant = IMaterialItem.getMaterialFromStack(stack);
        if (variant == null || variant.getId().equals(MaterialId.UNKNOWN)) return findAdaptedMetalPart(stack);
        MaterialId material = variant.getId();
        if (RULES.excludedMaterialIds().contains(material)) return null;
        if (!part.canUseMaterial(material)
                || MaterialRegistry.getInstance().getMaterialStats(material, part.getStatType()).isEmpty()) {
            return findAdaptedMetalPart(stack);
        }

        boolean taggedMetal = MaterialRegistry.getInstance().isInTag(material, TinkerTags.Materials.COMPATABILITY_METALS)
                || MaterialRegistry.getInstance().isInTag(material, TinkerTags.Materials.COMPATABILITY_ALLOYS);
        Match configured = matchMaterial(material.getPath());
        if (!taggedMetal && configured == null) return findAdaptedMetalPart(stack);

        boolean hasCastRoute = !MaterialCastingLookup.getCastingFluids(variant).isEmpty()
                || !MaterialCastingLookup.getCompositeFluids(variant).isEmpty();
        if (!hasCastRoute) return findAdaptedMetalPart(stack);
        MaterialGroup group = configured == null ? MaterialGroup.MODDED_OR_EXTRA : configured.group();
        ResourceLocation evidence = MaterialRegistry.getInstance().isInTag(material, TinkerTags.Materials.COMPATABILITY_METALS)
                ? TinkerTags.Materials.COMPATABILITY_METALS.location()
                : taggedMetal ? TinkerTags.Materials.COMPATABILITY_ALLOYS.location() : null;
        PartMatch builtin = new PartMatch(material, group, evidence, taggedMetal, true);
        PartMatch adapted = findAdaptedMetalPart(stack);
        if (adapted != null && !adapted.materialId().equals(material)) {
            logPartConflict(BuiltInRegistries.ITEM.getKey(stack.getItem()), material, adapted.materialId());
            return null;
        }
        return builtin;
    }

    private static ProviderMaterial resolveProviderMaterial(ItemStack stack, ResourceLocation itemId) {
        Map<MaterialId, ProviderMaterial> matches = new LinkedHashMap<>();
        for (CompatibilityProviders.RegisteredSourceMaterialProvider registration
                : CompatibilityProviders.snapshot().sourceProviders()) {
            try {
                java.util.Optional<MaterialEvidence> result = registration.provider().resolve(stack.copy());
                if (result == null) throw new IllegalStateException("Provider returned a null Optional");
                if (result.isEmpty()) continue;
                MaterialEvidence evidence = result.get();
                if (RULES.excludedMaterialIds().contains(evidence.material())) {
                    CompatibilityDiagnostics.candidateRejected(registration.id(), itemId,
                            evidence.material().getId(), "material is explicitly excluded");
                    continue;
                }
                matches.putIfAbsent(evidence.material(),
                        new ProviderMaterial(evidence.material(), registration.id(), evidence.evidence(), false));
            } catch (RuntimeException exception) {
                CompatibilityDiagnostics.providerFailure("source material", registration.id(), itemId, null, exception);
            }
        }
        if (matches.size() > 1) {
            String answers = matches.values().stream()
                    .map(match -> match.providerId() + "=" + match.material())
                    .sorted().toList().toString();
            CompatibilityDiagnostics.ambiguousMaterialResolution(itemId, answers);
            return ProviderMaterial.AMBIGUOUS;
        }
        return matches.values().stream().findFirst().orElse(new ProviderMaterial(null, null, null, false));
    }

    private static PartMatch findAdaptedMetalPart(ItemStack stack) {
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        List<AdaptedPart> matches = new ArrayList<>();
        for (CompatibilityProviders.RegisteredPartMaterialAdapter registration
                : CompatibilityProviders.snapshot().partAdapters()) {
            try {
                java.util.Optional<MaterialId> material = registration.adapter().getMaterial(stack.copy());
                if (material == null) throw new IllegalStateException("Adapter returned a null Optional");
                if (material.isEmpty()) continue;
                MaterialId id = material.get();
                if (RULES.excludedMaterialIds().contains(id)) {
                    CompatibilityDiagnostics.candidateRejected(registration.id(), itemId, id.getId(),
                            "material is explicitly excluded");
                    continue;
                }
                if (!registration.adapter().supports(stack.copy(), id)) continue;
                matches.add(new AdaptedPart(id, registration.id()));
            } catch (RuntimeException exception) {
                CompatibilityDiagnostics.providerFailure("part material", registration.id(), itemId, null, exception);
            }
        }
        if (matches.size() > 1) {
            String answers = matches.stream()
                    .map(match -> match.providerId() + "=" + match.material())
                    .sorted().toList().toString();
            CompatibilityDiagnostics.ambiguousMaterialResolution(itemId, "part adapters " + answers);
            return null;
        }
        if (matches.isEmpty()) return null;
        AdaptedPart match = matches.get(0);
        return new PartMatch(match.material(), MaterialGroup.MODDED_OR_EXTRA, match.providerId(), true, false);
    }

    private static void logSourceConflict(ResourceLocation itemId, ResourceLocation providerId,
                                          MaterialId providerMaterial, MaterialId routeMaterial) {
        CompatibilityDiagnostics.ambiguousMaterialResolution(itemId,
                providerId + "=" + providerMaterial + ", Tinkers route=" + routeMaterial);
    }

    private static void logPartConflict(ResourceLocation itemId, MaterialId builtin, MaterialId adapted) {
        CompatibilityDiagnostics.ambiguousMaterialResolution(itemId,
                "built-in Tinkers material=" + builtin + ", part adapter=" + adapted);
    }

    private record ProviderMaterial(MaterialId material, ResourceLocation providerId,
                                    ResourceLocation evidence, boolean ambiguous) {
        private static final ProviderMaterial NONE = new ProviderMaterial(null, null, null, false);
        private static final ProviderMaterial AMBIGUOUS = new ProviderMaterial(null, null, null, true);
    }

    private record AdaptedPart(MaterialId material, ResourceLocation providerId) {}

    private static Match findByMeltingRoute(ItemStack stack, List<TagKey<Item>> matchingTags,
                                            boolean explicitMaterialRouteAllowed) {
        MeltingRecipeLookup.MeltingFluid melting = MeltingRecipeLookup.findFluid(stack.getItem());
        if (melting.isEmpty()) return null;
        FluidStack fluid = melting.result().get();
        if (fluid.isEmpty()) return null;
        MaterialFluidRecipe materialFluid = MaterialCastingLookup.getCastingFluid(fluid.getFluid());
        if (materialFluid == MaterialFluidRecipe.EMPTY || materialFluid.getOutput().isUnknown()) {
            List<MaterialFluidRecipe> compositeRoutes = eligibleCompositeRoutes(
                    matchingCompositeRoutes(fluid.getFluid()), BuiltInRegistries.ITEM.getKey(stack.getItem()),
                    matchingTags, explicitMaterialRouteAllowed);
            if (compositeRoutes.size() != 1) return null;
            materialFluid = compositeRoutes.get(0);
        }
        MaterialId materialId = materialFluid.getOutput().getId();
        if (RULES.excludedMaterialIds().contains(materialId)) return null;

        boolean taggedMetal = MaterialRegistry.getInstance().isInTag(materialId, TinkerTags.Materials.COMPATABILITY_METALS)
                || MaterialRegistry.getInstance().isInTag(materialId, TinkerTags.Materials.COMPATABILITY_ALLOYS);
        Match configured = matchMaterial(materialId.getPath());
        if (!taggedMetal && configured == null && !explicitMaterialRouteAllowed) return null;
        ResourceLocation evidence = matchingTags.isEmpty() ? null : matchingTags.get(0).location();
        return new Match(configured == null ? MaterialGroup.MODDED_OR_EXTRA : configured.group(),
                materialId.getPath(), materialId, evidence, explicitMaterialRouteAllowed);
    }

    /** Finds composite routes whose fluid matches and whose declared input material makes the route usable. */
    private static List<MaterialFluidRecipe> matchingCompositeRoutes(net.minecraft.world.level.material.Fluid fluid) {
        return MaterialCastingLookup.getAllCompositeFluids().stream()
                .filter(route -> route.getInput() != null
                        && route.matches(fluid, route.getInput().getVariant())
                        && !route.getOutput().isUnknown())
                .toList();
    }

    /** Keeps composite-route detection conservative when one fluid can produce multiple materials. */
    private static List<MaterialFluidRecipe> eligibleCompositeRoutes(List<MaterialFluidRecipe> routes,
                                                                      ResourceLocation itemId,
                                                                      List<TagKey<Item>> matchingTags,
                                                                      boolean explicitMaterialRouteAllowed) {
        Map<MaterialId, MaterialFluidRecipe> uniqueEligible = new LinkedHashMap<>();
        routes.stream()
                .filter(route -> {
                    MaterialId id = route.getOutput().getId();
                    return !RULES.excludedMaterialIds().contains(id)
                            && (MaterialRegistry.getInstance().isInTag(id, TinkerTags.Materials.COMPATABILITY_METALS)
                            || MaterialRegistry.getInstance().isInTag(id, TinkerTags.Materials.COMPATABILITY_ALLOYS)
                            || matchMaterial(id.getPath()) != null || explicitMaterialRouteAllowed);
                })
                .forEach(route -> uniqueEligible.putIfAbsent(route.getOutput().getId(), route));
        List<MaterialFluidRecipe> eligible = List.copyOf(uniqueEligible.values());
        if (eligible.size() <= 1) return eligible;

        Map<MaterialId, MaterialFluidRecipe> uniqueSourceMatches = new LinkedHashMap<>();
        eligible.stream()
                .filter(route -> sourceIdentifiesMaterial(itemId, matchingTags, route.getOutput().getId()))
                .forEach(route -> uniqueSourceMatches.putIfAbsent(route.getOutput().getId(), route));
        return uniqueSourceMatches.size() == 1 ? List.copyOf(uniqueSourceMatches.values()) : List.of();
    }

    private static boolean sourceIdentifiesMaterial(ResourceLocation itemId, List<TagKey<Item>> matchingTags,
                                                     MaterialId materialId) {
        String path = materialId.getPath();
        Match itemMatch = matchMaterial(itemId.getPath());
        if (itemMatch != null && itemMatch.materialId() == null && itemMatch.material().equals(path)) return true;
        for (TagKey<Item> tag : matchingTags) {
            String tagPath = tag.location().getPath();
            if (tagPath.equals("ingots/" + path)) return true;
        }
        return false;
    }

    /** Lists matching effective ingot tags, including material-specific tags and nested tag references. */
    private static List<TagKey<Item>> matchingIngotTags(ItemStack stack) {
        return stack.getTags().filter(tag -> {
            String path = tag.location().getPath();
            return RULES.ingotTagPaths().stream().anyMatch(prefix ->
                    prefix.endsWith("/") ? path.startsWith(prefix) : path.equals(prefix));
        }).toList();
    }

    private static Match matchMaterial(String rawPath) {
        String normalized = normalize(rawPath);
        List<String> tokens = List.of(normalized.split("_"));
        Set<MaterialEntry> candidates = new LinkedHashSet<>();
        for (String token : tokens) {
            candidates.addAll(RULES.materialsByToken().getOrDefault(token, List.of()));
        }
        MaterialEntry best = null;
        for (MaterialEntry entry : candidates) {
            if (containsPhrase(tokens, entry.tokens()) && (best == null
                    || entry.tokens().size() > best.tokens().size()
                    || (entry.tokens().size() == best.tokens().size() && entry.order() < best.order()))) {
                best = entry;
            }
        }
        return best == null ? null : new Match(best.group(), best.name(), null, null, false);
    }

    private static boolean matchesExcludedWord(String rawPath) {
        List<String> tokens = List.of(normalize(rawPath).split("_"));
        for (String excluded : RULES.excludedWords()) {
            if (containsPhrase(tokens, List.of(normalize(excluded).split("_")))) return true;
        }
        return false;
    }

    private static boolean containsPhrase(List<String> text, List<String> phrase) {
        if (phrase.isEmpty() || phrase.size() > text.size()) return false;
        for (int start = 0; start <= text.size() - phrase.size(); start++) {
            boolean found = true;
            for (int offset = 0; offset < phrase.size(); offset++) {
                if (!text.get(start + offset).equals(phrase.get(offset))) {
                    found = false;
                    break;
                }
            }
            if (found) return true;
        }
        return false;
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replace('-', '_').replace('.', '_');
    }

    private static Rules loadRules() {
        try (InputStream stream = MetalIngotDetector.class.getResourceAsStream(RULES_RESOURCE)) {
            if (stream == null) throw new IllegalStateException("Missing metal ingot rules: " + RULES_RESOURCE);
            RuleDocument document = new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), RuleDocument.class);
            if (document == null) throw new IllegalStateException("Empty metal ingot rules: " + RULES_RESOURCE);

            List<MaterialEntry> materials = new ArrayList<>();
            appendMaterials(materials, MaterialGroup.PERIODIC_TABLE_METAL, document.periodicTableMetals);
            appendMaterials(materials, MaterialGroup.VANILLA_OR_COMMON, document.vanillaAndCommonMaterials);
            appendMaterials(materials, MaterialGroup.MODDED_OR_EXTRA, document.moddedAndExtraMaterials);
            Map<String, List<MaterialEntry>> materialsByToken = new HashMap<>();
            for (MaterialEntry material : materials) {
                for (String token : new LinkedHashSet<>(material.tokens())) {
                    materialsByToken.computeIfAbsent(token, ignored -> new ArrayList<>()).add(material);
                }
            }
            Map<String, List<MaterialEntry>> immutableMaterialIndex = new HashMap<>();
            materialsByToken.forEach((token, entries) -> immutableMaterialIndex.put(token, List.copyOf(entries)));
            List<String> tagPaths = document.ingotTagPaths == null ? List.of("ingots", "ingots/") : document.ingotTagPaths;
            return new Rules(List.copyOf(materials), Map.copyOf(immutableMaterialIndex), List.copyOf(tagPaths),
                    toIds(document.includeIds), toIds(document.excludeIds),
                    document.excludedWords == null ? Set.of() : Set.copyOf(document.excludedWords),
                    toMaterialIds(document.excludedMaterialIds));
        } catch (IOException | JsonParseException exception) {
            throw new IllegalStateException("Could not load metal ingot rules", exception);
        }
    }

    private static void appendMaterials(List<MaterialEntry> output, MaterialGroup group, List<String> names) {
        if (names == null) return;
        for (String name : names) {
            String normalized = normalize(name);
            if (normalized.isBlank()) continue;
            output.add(new MaterialEntry(name, group, List.of(normalized.split("_")), output.size()));
        }
    }

    private static Set<ResourceLocation> toIds(List<String> values) {
        if (values == null) return Set.of();
        Set<ResourceLocation> ids = new LinkedHashSet<>();
        for (String value : values) ids.add(ResourceLocation.parse(value));
        return Set.copyOf(ids);
    }

    private static Set<MaterialId> toMaterialIds(List<String> values) {
        if (values == null) return Set.of();
        Set<MaterialId> ids = new LinkedHashSet<>();
        for (String value : values) ids.add(new MaterialId(ResourceLocation.parse(value)));
        return Set.copyOf(ids);
    }

    private record MaterialEntry(String name, MaterialGroup group, List<String> tokens, int order) {}
    private record Rules(List<MaterialEntry> materials, Map<String, List<MaterialEntry>> materialsByToken,
                         List<String> ingotTagPaths, Set<ResourceLocation> includedIds,
                         Set<ResourceLocation> excludedIds, Set<String> excludedWords,
                         Set<MaterialId> excludedMaterialIds) {}

    private static final class RuleDocument {
        @SerializedName("ingot_tag_paths")
        List<String> ingotTagPaths;
        @SerializedName("periodic_table_metals")
        List<String> periodicTableMetals;
        @SerializedName("vanilla_and_common_materials")
        List<String> vanillaAndCommonMaterials;
        @SerializedName("modded_and_extra_materials")
        List<String> moddedAndExtraMaterials;
        @SerializedName("include_ids")
        List<String> includeIds;
        @SerializedName("exclude_ids")
        List<String> excludeIds;
        @SerializedName("exclude_material_ids")
        List<String> excludedMaterialIds;
        @SerializedName("excluded_words")
        List<String> excludedWords;
    }
}
