package dev.etrnlnight1.tinkersovergeared.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import javax.imageio.ImageIO;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/** Generic client-side texture loading and transformation. Does not register atlas sprites. */
public final class HeatedTextureService {
    private static final long DEFAULT_CACHE_BYTES = 32L * 1024 * 1024;
    private static final AtomicLong RESOURCE_GENERATION = new AtomicLong();
    private static final Map<CacheKey, Result> CACHE = new LinkedHashMap<>(16, 0.75f, true);
    private static long cacheBytes;

    private HeatedTextureService() {}

    /** Resource allocation limits. Encoded byte caps do not apply to in-memory inputs. */
    public record Limits(long maxSourceBytes, long maxMetadataBytes, long maxPixels, long maxCacheBytes) {
        public Limits {
            if (maxSourceBytes <= 0 || maxMetadataBytes <= 0 || maxPixels <= 0 || maxCacheBytes <= 0) {
                throw new IllegalArgumentException("Texture safety limits must be positive");
            }
        }

        public static Limits defaults() {
            return new Limits(16L * 1024 * 1024, 1024L * 1024, 4_194_304L, DEFAULT_CACHE_BYTES);
        }
    }

    /** The palette and normalization parameters form part of the cache key. */
    public record HeatSettings(IngotHeatMapper.HeatParameters parameters) {
        public HeatSettings {
            Objects.requireNonNull(parameters, "parameters");
        }

        public static HeatSettings defaults() {
            return new HeatSettings(IngotHeatMapper.HeatParameters.defaults());
        }
    }

    public enum Status { READY, MISSING, UNSUPPORTED, INVALID_INPUT, TOO_LARGE, IO_ERROR }

    /** Pixel storage is private. Read-only views avoid another full image copy for uploaders. */
    public static final class Result {
        private final Status status;
        private final int width;
        private final int height;
        private final int[] argb;
        private final String message;

        private Result(Status status, int width, int height, int[] argb, String message) {
            this.status = status;
            this.width = width;
            this.height = height;
            this.argb = argb;
            this.message = message;
        }

        public Status status() { return status; }
        public int width() { return width; }
        public int height() { return height; }
        public String message() { return message; }

        /** Read-only, position-zero view. It cannot mutate the cached pixels. */
        public Optional<IntBuffer> readOnlyArgb() {
            return argb == null ? Optional.empty() : Optional.of(IntBuffer.wrap(argb).asReadOnlyBuffer());
        }

        /** Creates an independent image when a renderer requires BufferedImage. */
        public Optional<BufferedImage> imageCopy() {
            if (argb == null) return Optional.empty();
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            image.setRGB(0, 0, width, height, argb, 0, width);
            return Optional.of(image);
        }

        private long cacheWeight() {
            return argb == null ? 64 : (long) argb.length * Integer.BYTES;
        }
    }

    /** Heat an in-memory image. The input image is never modified. */
    public static Result heatImage(BufferedImage source, HeatSettings settings) {
        return heatImage(source, settings, Limits.defaults());
    }

    /** Heat an in-memory image under caller-provided pixel and cache limits. */
    public static Result heatImage(BufferedImage source, HeatSettings settings, Limits limits) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(limits, "limits");
        int width = source.getWidth();
        int height = source.getHeight();
        if (width <= 0 || height <= 0 || (long) width * height > limits.maxPixels()) {
            return failed(Status.TOO_LARGE, "Image exceeds pixel limit of " + limits.maxPixels());
        }
        int[] pixels = source.getRGB(0, 0, width, height, null, 0, width);
        return transform(pixels, width, height, settings);
    }

    /** Heat caller-owned ARGB pixels without depending on Minecraft or resource IDs. */
    public static Result heatArgb(int[] sourceArgb, int width, int height, HeatSettings settings) {
        return heatArgb(sourceArgb, width, height, settings, Limits.defaults());
    }

    /** Heat caller-owned ARGB pixels under caller-provided limits. Input remains unchanged. */
    public static Result heatArgb(int[] sourceArgb, int width, int height, HeatSettings settings, Limits limits) {
        Objects.requireNonNull(sourceArgb, "sourceArgb");
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(limits, "limits");
        if (width <= 0 || height <= 0 || (long) width * height != sourceArgb.length) {
            return failed(Status.INVALID_INPUT, "Pixel array dimensions must be positive and match the array length");
        }
        if ((long) width * height > limits.maxPixels()) {
            return failed(Status.TOO_LARGE, "Pixel array exceeds pixel limit of " + limits.maxPixels());
        }
        return transform(sourceArgb, width, height, settings);
    }

    /** Load a namespaced PNG from the active ResourceManager and transform it. */
    public static Result resolve(ResourceManager resources, ResourceLocation sourceId, HeatSettings settings) {
        return resolve(resources, sourceId, settings, Limits.defaults());
    }

    /** Resource lookup is generic across namespaces. The caller handles renderer/atlas registration. */
    public static Result resolve(ResourceManager resources, ResourceLocation sourceId,
                                 HeatSettings settings, Limits limits) {
        Objects.requireNonNull(resources, "resources");
        Objects.requireNonNull(sourceId, "sourceId");
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(limits, "limits");
        while (true) {
            long generation = RESOURCE_GENERATION.get();
            CacheKey key = new CacheKey(sourceId, settings, limits, generation);
            synchronized (CACHE) {
                Result cached = CACHE.get(key);
                if (cached != null) return cached;
            }
            Result loaded = loadAndHeat(resources, sourceId, settings, limits);
            synchronized (CACHE) {
                if (generation != RESOURCE_GENERATION.get()) continue;
                Result raced = CACHE.get(key);
                if (raced != null) return raced;
                cachePut(key, loaded, limits.maxCacheBytes());
                return loaded;
            }
        }
    }

    /** Clear cached resource results after client resource reload. */
    public static void invalidate() {
        RESOURCE_GENERATION.incrementAndGet();
        synchronized (CACHE) {
            CACHE.clear();
            cacheBytes = 0;
        }
    }

    private static Result transform(int[] source, int width, int height, HeatSettings settings) {
        int[] output = IngotHeatMapper.heatArgb(source, settings.parameters());
        return new Result(Status.READY, width, height, output, "Heated image");
    }

    private static Result loadAndHeat(ResourceManager resources, ResourceLocation sourceId,
                                      HeatSettings settings, Limits limits) {
        ResourceLocation pngId = sourceId.withSuffix(".png");
        ResourceLocation metadataId = sourceId.withSuffix(".png.mcmeta");
        Optional<Resource> metadata = resources.getResource(metadataId);
        if (metadata.isPresent()) {
            try (InputStream input = metadata.get().open()) {
                String text = new String(readBounded(input, limits.maxMetadataBytes(), "Texture metadata"), StandardCharsets.UTF_8);
                JsonElement parsed = JsonParser.parseString(text);
                if (parsed.isJsonObject() && parsed.getAsJsonObject().has("animation")) {
                    return failed(Status.UNSUPPORTED, "Animated textures are unsupported: " + metadataId);
                }
            } catch (TooLargeException e) {
                return failed(Status.TOO_LARGE, e.getMessage());
            } catch (IOException | RuntimeException e) {
                return failed(Status.UNSUPPORTED, "Could not inspect texture metadata " + metadataId + ": " + e.getMessage());
            }
        }
        Optional<Resource> found = resources.getResource(pngId);
        if (found.isEmpty()) return failed(Status.MISSING, "Missing texture resource " + pngId);
        try (InputStream input = found.get().open()) {
            byte[] encoded = readBounded(input, limits.maxSourceBytes(), "Texture resource");
            try (ImageInputStream imageInput = ImageIO.createImageInputStream(new ByteArrayInputStream(encoded))) {
                if (imageInput == null) return failed(Status.UNSUPPORTED, "Unsupported image resource " + pngId);
                var readers = ImageIO.getImageReaders(imageInput);
                if (!readers.hasNext()) return failed(Status.UNSUPPORTED, "Unsupported image resource " + pngId);
                var reader = readers.next();
                try {
                    reader.setInput(imageInput, false, true);
                    int imageCount = reader.getNumImages(true);
                    if (imageCount > 1) {
                        return failed(Status.UNSUPPORTED, "Multi-image textures are unsupported: " + pngId);
                    }
                    int width = reader.getWidth(0);
                    int height = reader.getHeight(0);
                    if (width <= 0 || height <= 0 || (long) width * height > limits.maxPixels()) {
                        return failed(Status.TOO_LARGE, "Texture exceeds pixel limit of " + limits.maxPixels() + ": " + pngId);
                    }
                    BufferedImage image = reader.read(0);
                    int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
                    return transform(pixels, width, height, settings);
                } finally {
                    reader.dispose();
                }
            }
        } catch (TooLargeException e) {
            return failed(Status.TOO_LARGE, e.getMessage());
        } catch (IOException | RuntimeException e) {
            return failed(Status.IO_ERROR, "Could not heat texture " + pngId + ": " + e.getMessage());
        }
    }

    private static void cachePut(CacheKey key, Result result, long budget) {
        Result previous = CACHE.put(key, result);
        if (previous != null) cacheBytes -= previous.cacheWeight();
        cacheBytes += result.cacheWeight();
        while (cacheBytes > budget && !CACHE.isEmpty()) {
            Map.Entry<CacheKey, Result> oldest = CACHE.entrySet().iterator().next();
            cacheBytes -= oldest.getValue().cacheWeight();
            CACHE.remove(oldest.getKey());
        }
    }

    private static Result failed(Status status, String message) {
        return new Result(status, 0, 0, null, message);
    }

    private static byte[] readBounded(InputStream input, long limit, String what) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        long total = 0;
        for (int count; (count = input.read(buffer)) != -1;) {
            total += count;
            if (total > limit) throw new TooLargeException(what + " exceeds " + limit + " byte limit");
            output.write(buffer, 0, count);
        }
        return output.toByteArray();
    }

    private record CacheKey(ResourceLocation source, HeatSettings settings, Limits limits, long generation) {}

    private static final class TooLargeException extends IOException {
        private TooLargeException(String message) { super(message); }
    }
}
