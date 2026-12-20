package dev.etrnlnight1.tinkersovergeared.materials;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.annotations.SerializedName;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Finds metal ingot candidates from effective item tags and a data-driven material vocabulary. */
public final class MetalIngotDetector {
    private static final String RULES_RESOURCE = "/tinkers_overgeared/metal_ingot_rules.json";
    private static final Rules RULES = loadRules();

    private MetalIngotDetector() {}

    public enum MaterialGroup {
        PERIODIC_TABLE_METAL,
        VANILLA_OR_COMMON,
        MODDED_OR_EXTRA
    }

    public record Match(MaterialGroup group, String material, ResourceLocation evidenceTag, boolean explicitItem) {}

    /** Unique configured material names used to pre-register heated output items before registry freeze. */
    public static List<String> knownMaterials() {
        return RULES.materials().stream().map(MaterialEntry::name).distinct().toList();
    }

    /** Converts a configured material name to a legal, stable item registry path component. */
    public static String registryMaterialPath(String material) {
        String result = normalize(material).replaceAll("[^a-z0-9/._-]+", "_").replaceAll("_+", "_");
        result = result.replaceAll("^[_./-]+|[_./-]+$", "");
        if (result.isBlank()) throw new IllegalArgumentException("Material has no usable item ID: " + material);
        return result;
    }

    /**
     * Returns a match only when an item is in an effective ingot tag and its item ID or a
     * material-specific ingot tag identifies a configured metal/alloy. Exact includes can
     * explicitly opt an exceptional item in; exclusions always take precedence.
     */
    public static Match find(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;

        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (RULES.excludedIds().contains(itemId)) return null;
        boolean explicitItem = RULES.includedIds().contains(itemId);
        if (!explicitItem && matchesExcludedWord(itemId.getPath())) return null;

        List<TagKey<Item>> matchingTags = matchingIngotTags(stack);
        if (matchingTags.isEmpty() && !explicitItem) return null;

        Match itemMatch = matchMaterial(itemId.getPath());
        if (itemMatch != null) {
            if (matchesExcludedWord(itemId.getPath())) return null;
            return new Match(itemMatch.group(), itemMatch.material(),
                    matchingTags.isEmpty() ? null : matchingTags.get(0).location(), explicitItem);
        }

        for (TagKey<Item> tag : matchingTags) {
            String tagPath = tag.location().getPath();
            if (!tagPath.startsWith("ingots/")) continue;
            String materialPath = tagPath.substring("ingots/".length());
            Match tagMatch = matchMaterial(materialPath);
            if (tagMatch != null && !matchesExcludedWord(materialPath)) {
                return new Match(tagMatch.group(), tagMatch.material(), tag.location(), explicitItem);
            }
        }

        if (explicitItem) return new Match(null, "explicit", null, true);
        return null;
    }

    /** Lists matching effective ingot tags, including material-specific tags and nested tag references. */
    private static List<TagKey<Item>> matchingIngotTags(ItemStack stack) {
        List<TagKey<Item>> matches = new ArrayList<>();
        BuiltInRegistries.ITEM.getTagNames().forEach(tag -> {
            String path = tag.location().getPath();
            if (RULES.ingotTagPaths().stream().anyMatch(prefix ->
                    prefix.endsWith("/") ? path.startsWith(prefix) : path.equals(prefix)) && stack.is(tag)) {
                matches.add(tag);
            }
        });
        return matches;
    }

    private static Match matchMaterial(String rawPath) {
        String normalized = normalize(rawPath);
        List<String> tokens = List.of(normalized.split("_"));
        MaterialEntry best = null;
        for (MaterialEntry entry : RULES.materials()) {
            if (containsPhrase(tokens, entry.tokens()) && (best == null || entry.tokens().size() > best.tokens().size())) {
                best = entry;
            }
        }
        return best == null ? null : new Match(best.group(), best.name(), null, false);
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
            List<String> tagPaths = document.ingotTagPaths == null ? List.of("ingots", "ingots/") : document.ingotTagPaths;
            return new Rules(List.copyOf(materials), List.copyOf(tagPaths), toIds(document.includeIds), toIds(document.excludeIds),
                    document.excludedWords == null ? Set.of() : Set.copyOf(document.excludedWords));
        } catch (IOException | JsonParseException exception) {
            throw new IllegalStateException("Could not load metal ingot rules", exception);
        }
    }

    private static void appendMaterials(List<MaterialEntry> output, MaterialGroup group, List<String> names) {
        if (names == null) return;
        for (String name : names) {
            String normalized = normalize(name);
            if (normalized.isBlank()) continue;
            output.add(new MaterialEntry(name, group, List.of(normalized.split("_"))));
        }
    }

    private static Set<ResourceLocation> toIds(List<String> values) {
        if (values == null) return Set.of();
        Set<ResourceLocation> ids = new LinkedHashSet<>();
        for (String value : values) ids.add(ResourceLocation.parse(value));
        return Set.copyOf(ids);
    }

    private record MaterialEntry(String name, MaterialGroup group, List<String> tokens) {}
    private record Rules(List<MaterialEntry> materials, List<String> ingotTagPaths, Set<ResourceLocation> includedIds,
                         Set<ResourceLocation> excludedIds, Set<String> excludedWords) {}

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
        @SerializedName("excluded_words")
        List<String> excludedWords;
    }
}
