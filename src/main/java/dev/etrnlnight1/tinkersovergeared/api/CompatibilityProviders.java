package dev.etrnlnight1.tinkersovergeared.api;

import net.minecraft.resources.ResourceLocation;
import dev.etrnlnight1.tinkersovergeared.diagnostics.CompatibilityDiagnostics;

import java.util.List;
import java.util.Objects;
import java.util.TreeMap;

/** Registration point for compatibility providers. This API is common-side and has no client classes. */
public final class CompatibilityProviders {
    /** Increment when a public provider contract changes incompatibly. */
    public static final int API_VERSION = 1;

    private static final Object LOCK = new Object();
    private static final TreeMap<ResourceLocation, RegisteredSourceMaterialProvider> SOURCE_PROVIDERS = new TreeMap<>();
    private static final TreeMap<ResourceLocation, RegisteredPartMaterialAdapter> PART_ADAPTERS = new TreeMap<>();
    private static final TreeMap<ResourceLocation, RegisteredRecipeFamilyProvider> RECIPE_FAMILY_PROVIDERS = new TreeMap<>();
    private static boolean frozen;

    private CompatibilityProviders() {}

    /** Registers a source item-to-material provider during mod construction, before common setup freezes providers. */
    public static void registerSourceMaterialProvider(SourceMaterialProvider provider) {
        Objects.requireNonNull(provider, "provider");
        ResourceLocation id = providerId(provider);
        synchronized (LOCK) {
            try {
                ensureMutable();
                requireUniqueId(SOURCE_PROVIDERS, id, "source material provider");
            } catch (RuntimeException exception) {
                CompatibilityDiagnostics.providerRegistrationRejected("source material", id,
                        exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage());
                throw exception;
            }
            SOURCE_PROVIDERS.put(id, new RegisteredSourceMaterialProvider(id, provider));
            CompatibilityDiagnostics.providerRegistered("source material", id);
        }
    }

    /** Registers an adapter for reading, validating, or applying material on a part stack. */
    public static void registerPartMaterialAdapter(PartMaterialAdapter adapter) {
        Objects.requireNonNull(adapter, "adapter");
        ResourceLocation id = providerId(adapter);
        synchronized (LOCK) {
            try {
                ensureMutable();
                requireUniqueId(PART_ADAPTERS, id, "part material adapter");
            } catch (RuntimeException exception) {
                CompatibilityDiagnostics.providerRegistrationRejected("part material", id,
                        exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage());
                throw exception;
            }
            PART_ADAPTERS.put(id, new RegisteredPartMaterialAdapter(id, adapter));
            CompatibilityDiagnostics.providerRegistered("part material", id);
        }
    }

    /** Registers an add-on that expands synchronized Overgeared recipes for recipe viewers. */
    public static void registerRecipeFamilyProvider(RecipeFamilyProvider provider) {
        Objects.requireNonNull(provider, "provider");
        ResourceLocation id = providerId(provider);
        synchronized (LOCK) {
            try {
                ensureMutable();
                requireUniqueId(RECIPE_FAMILY_PROVIDERS, id, "recipe family provider");
            } catch (RuntimeException exception) {
                CompatibilityDiagnostics.providerRegistrationRejected("recipe family", id,
                        exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage());
                throw exception;
            }
            RECIPE_FAMILY_PROVIDERS.put(id, new RegisteredRecipeFamilyProvider(id, provider));
            CompatibilityDiagnostics.providerRegistered("recipe family", id);
        }
    }

    /**
     * Freezes registration and returns a stable, sorted snapshot. Call once from common setup
     * after all mod constructors have had a chance to register providers.
     */
    public static Snapshot freeze() {
        synchronized (LOCK) {
            frozen = true;
            return snapshotLocked();
        }
    }

    /** Returns the registered providers in stable ID order. The returned lists cannot be modified. */
    public static Snapshot snapshot() {
        synchronized (LOCK) {
            return snapshotLocked();
        }
    }

    public static boolean isFrozen() {
        synchronized (LOCK) {
            return frozen;
        }
    }

    private static Snapshot snapshotLocked() {
        return new Snapshot(API_VERSION, frozen, List.copyOf(SOURCE_PROVIDERS.values()),
                List.copyOf(PART_ADAPTERS.values()), List.copyOf(RECIPE_FAMILY_PROVIDERS.values()));
    }

    private static void ensureMutable() {
        if (frozen) {
            throw new IllegalStateException("Compatibility providers are frozen; register providers during mod construction.");
        }
    }

    private static ResourceLocation providerId(CompatibilityProvider provider) {
        try {
            return Objects.requireNonNull(provider.id(), "provider id");
        } catch (RuntimeException exception) {
            CompatibilityDiagnostics.providerRegistrationRejected("unknown", null,
                    exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage());
            throw exception;
        }
    }

    private static void requireUniqueId(TreeMap<ResourceLocation, ?> providers,
                                        ResourceLocation id, String kind) {
        if (providers.containsKey(id)) {
            throw new IllegalArgumentException("Duplicate " + kind + " ID: " + id);
        }
    }

    /** Immutable registry view. Multiple providers may still answer a lookup; callers must detect ambiguity. */
    public record RegisteredSourceMaterialProvider(ResourceLocation id, SourceMaterialProvider provider) {}
    public record RegisteredPartMaterialAdapter(ResourceLocation id, PartMaterialAdapter adapter) {}
    public record RegisteredRecipeFamilyProvider(ResourceLocation id, RecipeFamilyProvider provider) {}

    public record Snapshot(int apiVersion, boolean frozen,
                           List<RegisteredSourceMaterialProvider> sourceProviders,
                           List<RegisteredPartMaterialAdapter> partAdapters,
                           List<RegisteredRecipeFamilyProvider> recipeFamilyProviders) {
        public Snapshot {
            sourceProviders = List.copyOf(sourceProviders);
            partAdapters = List.copyOf(partAdapters);
            recipeFamilyProviders = List.copyOf(recipeFamilyProviders);
        }
    }
}
