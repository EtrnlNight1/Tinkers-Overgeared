package dev.etrnlnight1.tinkersovergeared.tools;

import dev.etrnlnight1.tinkersovergeared.client.IngotHeatMapper;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import javax.imageio.ImageIO;
import javax.imageio.stream.ImageInputStream;

/** Build-time preview tool: source PNG -> heated PNG, with no item-ID assumptions. */
public final class HeatTextureCli {
    private static final long MAX_PIXELS = 4_194_304L;
    private static final long MAX_SOURCE_BYTES = 16L * 1024 * 1024;
    private static final long MAX_METADATA_BYTES = 1024L * 1024;

    private HeatTextureCli() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Usage: heatTexture <source.png> <output.png>");
        }
        Path source = Path.of(args[0]);
        Path output = Path.of(args[1]);
        if (Files.size(source) > MAX_SOURCE_BYTES) throw new IOException("Source texture exceeds 16 MiB");
        Path metadata = Path.of(source.toString() + ".mcmeta");
        if (Files.isRegularFile(metadata)) {
            if (Files.size(metadata) > MAX_METADATA_BYTES) {
                throw new IOException("Texture metadata exceeds 1 MiB: " + metadata);
            }
            String metadataText = Files.readString(metadata);
            if (metadataText.matches("(?s).*\"animation\"\\s*:\\s*\\{.*")) {
                throw new IOException("Animated Minecraft texture detected in " + metadata
                        + ". This standalone tool transforms one still PNG and does not rewrite animation frames/metadata.");
            }
        }

        BufferedImage image;
        try (ImageInputStream stream = ImageIO.createImageInputStream(source.toFile())) {
            if (stream == null) throw new IOException("Cannot open source texture: " + source);
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw new IOException("Unsupported image format: " + source);
            var reader = readers.next();
            try {
                reader.setInput(stream, false, true);
                int imageCount = reader.getNumImages(true);
                if (imageCount > 1) {
                    throw new IOException("Animated or multi-image source detected. The standalone tool transforms one still PNG.");
                }
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if ((long) width * height > MAX_PIXELS) throw new IOException("Source texture exceeds pixel limit");
                image = reader.read(0);
            } finally {
                reader.dispose();
            }
        }

        int width = image.getWidth();
        int height = image.getHeight();
        int[] sourcePixels = image.getRGB(0, 0, width, height, null, 0, width);
        int[] heatedPixels = IngotHeatMapper.heatArgb(sourcePixels);
        BufferedImage heated = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        heated.setRGB(0, 0, width, height, heatedPixels, 0, width);

        Path absoluteOutput = output.toAbsolutePath();
        Path parent = absoluteOutput.getParent();
        if (parent != null) Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, "heated-texture-", ".png.tmp");
        try {
            if (!ImageIO.write(heated, "png", temporary.toFile())) throw new IOException("No PNG writer available");
            try {
                Files.move(temporary, absoluteOutput, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, absoluteOutput, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
        System.out.println("Generated " + width + "x" + height + " heated preview at " + absoluteOutput);
    }
}
