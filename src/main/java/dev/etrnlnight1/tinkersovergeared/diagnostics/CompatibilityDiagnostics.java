package dev.etrnlnight1.tinkersovergeared.diagnostics;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

import java.time.Duration;
import java.util.Set;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Structured compatibility diagnostics written through NeoForge's normal game logger.
 * Entries appear in {@code logs/latest.log}; this class does not create a second appender.
 * Callers should log summaries at INFO, invalid data at WARN, and per-candidate evidence at DEBUG.
 */
public final class CompatibilityDiagnostics {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAX_REPORTED_KEYS = 4096;
    private static final Set<String> REPORTED_KEYS = ConcurrentHashMap.newKeySet();
    private static final AtomicBoolean SATURATION_REPORTED = new AtomicBoolean();

    private CompatibilityDiagnostics() {}

    /** Logs the provider registry state once after provider registration has been frozen. */
    public static void startupSummary(int apiVersion, int materialProviders, int partAdapters,
                                      int recipeFamilyProviders) {
        LOGGER.info("Compatibility API v{} ready: {} add-on material provider(s), {} part adapter(s), {} recipe-family provider(s)",
                apiVersion, materialProviders, partAdapters, recipeFamilyProviders);
    }

    /** Logs a registered extension once during setup; callers should not use this for per-item matches. */
    public static void providerRegistered(String kind, ResourceLocation providerId) {
        LOGGER.info("Registered compatibility {} provider {}", requireText(kind, "kind"), providerId(providerId));
    }

    /** Logs a duplicate or otherwise rejected registration with the ID that caused it. */
    public static void providerRegistrationRejected(String kind, ResourceLocation providerId, String reason) {
        LOGGER.warn("Rejected compatibility {} provider {}: {}", requireText(kind, "kind"),
                providerId(providerId), requireText(reason, "reason"));
    }

    /** Summarizes cache invalidation performed after a resource reload. */
    public static void cachesInvalidated(String source, Duration elapsed, int cachesCleared) {
        LOGGER.info("Compatibility caches invalidated after {} reload in {} ms; cleared {} cache(s)",
                requireText(source, "source"), Math.max(0L, Objects.requireNonNull(elapsed, "elapsed").toMillis()),
                Math.max(0, cachesCleared));
    }

    /** Logs one invalid resource definition with its source ID and validation explanation. */
    public static void invalidResourceDefinition(ResourceLocation resourceId, String reason) {
        String id = providerId(resourceId).toString();
        String message = requireText(reason, "reason");
        if (first("invalid-resource/" + id + "/" + message)) {
            LOGGER.warn("Invalid compatibility definition {}: {}", id, message);
        }
    }

    /**
     * Logs a rejected candidate at DEBUG level. Keep this call behind a failed resolution branch;
     * successful per-item matches should not be logged in normal operation.
     */
    public static void candidateRejected(ResourceLocation providerId, ResourceLocation itemId,
                                         ResourceLocation materialId, String reason) {
        ResourceLocation safeProvider = providerId(providerId);
        ResourceLocation safeItem = providerId(itemId);
        ResourceLocation safeMaterial = providerId(materialId);
        String detail = requireText(reason, "reason");
        if (first("candidate/" + safeProvider + "/" + safeItem + "/" + safeMaterial + "/" + detail)) {
            LOGGER.debug("Compatibility provider {} rejected item {} for material {}: {}",
                    safeProvider, safeItem, safeMaterial, detail);
        }
    }

    /** Logs an unexpected provider failure with its identifying context and full exception. */
    public static void providerFailure(String kind, ResourceLocation providerId, ResourceLocation itemId,
                                       ResourceLocation materialId, Throwable cause) {
        String safeKind = requireText(kind, "kind");
        ResourceLocation safeProvider = providerId(providerId);
        ResourceLocation safeItem = providerId(itemId);
        ResourceLocation safeMaterial = providerId(materialId);
        Throwable failure = Objects.requireNonNull(cause, "cause");
        String key = "provider-failure/" + safeKind + "/" + safeProvider + "/" + failure.getClass().getName();
        if (first(key)) {
            LOGGER.error("Compatibility {} provider {} failed for item {} and material {}",
                    safeKind, safeProvider, safeItem, safeMaterial, failure);
        }
    }

    /** Logs a resolver-level failure that is not attributable to one provider. */
    public static void resolutionFailure(String operation, ResourceLocation itemId,
                                         ResourceLocation materialId, Throwable cause) {
        String safeOperation = requireText(operation, "operation");
        ResourceLocation safeItem = providerId(itemId);
        ResourceLocation safeMaterial = providerId(materialId);
        Throwable failure = Objects.requireNonNull(cause, "cause");
        String key = "resolution-failure/" + safeOperation + "/" + failure.getClass().getName();
        if (first(key)) {
            LOGGER.error("Compatibility operation {} failed for item {} and material {}",
                    safeOperation, safeItem, safeMaterial, failure);
        }
    }

    /** Reports conflicting exact provider answers and keeps repeated viewer scans quiet. */
    public static void ambiguousMaterialResolution(ResourceLocation itemId, String providerAnswers) {
        ResourceLocation safeItem = providerId(itemId);
        String answers = requireText(providerAnswers, "providerAnswers");
        if (first("ambiguous-material/" + safeItem + "/" + answers)) {
            LOGGER.warn("Ambiguous compatibility material for item {}: {}; refusing the match", safeItem, answers);
        }
    }

    private static boolean first(String key) {
        if (!REPORTED_KEYS.add(key)) return false;
        if (REPORTED_KEYS.size() <= MAX_REPORTED_KEYS) return true;
        REPORTED_KEYS.remove(key);
        if (SATURATION_REPORTED.compareAndSet(false, true)) {
            LOGGER.warn("Compatibility diagnostic de-duplication reached its {}-entry limit; repeated diagnostics are now suppressed",
                    MAX_REPORTED_KEYS);
        }
        return false;
    }

    private static ResourceLocation providerId(ResourceLocation id) {
        return id == null ? ResourceLocation.withDefaultNamespace("unknown") : id;
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
