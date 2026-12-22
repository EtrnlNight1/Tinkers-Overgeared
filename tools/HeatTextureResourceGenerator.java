package dev.etrnlnight1.tinkersovergeared.tools;

import dev.etrnlnight1.tinkersovergeared.client.IngotHeatMapper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipFile;

/** Generates heated ingot items and heated Tinkers material-part sprites. */
public final class HeatTextureResourceGenerator {
    private static final int MAX_TEXTURE_METADATA_BYTES = 1024 * 1024;

    private HeatTextureResourceGenerator() {}

    public static void main(String[] args) throws IOException {
        if (args.length < 2) {
            throw new IllegalArgumentException("Usage: generateHeatedResources <neotinkers.jar> <output-dir> [material ...]");
        }
        Path neoTinkersPath = Path.of(args[0]);
        Path output = Path.of(args[1]);
        Files.createDirectories(output);
        List<String> allNames = java.util.Arrays.asList(args).subList(2, args.length);

        java.util.Set<String> seen = new java.util.HashSet<>();
        List<String> heatedIds = new ArrayList<>();
        try (ZipFile neoTinkers = new ZipFile(neoTinkersPath.toFile())) {
            for (String name : allNames) {
                String materialPath = registryMaterialPath(name);
                if (!seen.add(materialPath)) continue;
                String itemPath = "heated_" + materialPath + "_ingot";
                heatedIds.add("tinkers_overgeared:" + itemPath);
                Path modelPath = output.resolve("assets/tinkers_overgeared/models/item/" + itemPath + ".json");
                String textureEntry = findTinkerTexture(neoTinkers, materialPath);
                if (textureEntry == null) {
                    write(modelPath, "{\n  \"parent\": \"overgeared:item/heated_iron_ingot\"\n}\n");
                } else {
                    String texturePath = "assets/tinkers_overgeared/textures/item/heated_ingots/" + materialPath + ".png";
                    Path textureOutput = output.resolve(texturePath);
                    textureOutput.getParent().toFile().mkdirs();
                    try (InputStream input = neoTinkers.getInputStream(neoTinkers.getEntry(textureEntry))) {
                        BufferedImage source = ImageIO.read(input);
                        if (source == null) throw new IOException("Unsupported source texture " + textureEntry);
                        int width = source.getWidth();
                        int height = source.getHeight();
                        int[] pixels = source.getRGB(0, 0, width, height, null, 0, width);
                        int[] heated = IngotHeatMapper.heatArgb(pixels);
                        BufferedImage outputImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                        outputImage.setRGB(0, 0, width, height, heated, 0, width);
                        if (!ImageIO.write(outputImage, "png", textureOutput.toFile())) {
                            throw new IOException("No PNG writer for " + textureOutput);
                        }
                    }
                    copyTextureMetadata(neoTinkers, textureEntry, textureOutput);
                    write(modelPath, "{\n  \"parent\": \"minecraft:item/generated\",\n  \"textures\": {\n    \"layer0\": \"tinkers_overgeared:item/heated_ingots/" + materialPath + "\"\n  }\n}\n");
                }
            }
            List<String> materialPaths = allNames.stream().map(HeatTextureResourceGenerator::registryMaterialPath)
                    .distinct().sorted((a, b) -> Integer.compare(b.length(), a.length())).toList();
            List<String> heatedSprites = new ArrayList<>();
            var entries = neoTinkers.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                String name = entry.getName();
                String prefix = "assets/tconstruct/textures/item/tool/";
                if (entry.isDirectory() || !name.startsWith(prefix) || !name.endsWith(".png")) continue;
                String material = matchingMaterial(name.substring(prefix.length(), name.length() - 4), materialPaths);
                if (material == null) continue;
                Path outputTexture = output.resolve(name.substring(0, name.length() - 4) + "_heated.png");
                Files.createDirectories(outputTexture.getParent());
                try (InputStream input = neoTinkers.getInputStream(entry)) {
                    BufferedImage source = ImageIO.read(input);
                    if (source == null) throw new IOException("Unsupported part texture " + name);
                    int width = source.getWidth();
                    int height = source.getHeight();
                    int[] pixels = source.getRGB(0, 0, width, height, null, 0, width);
                    int[] heated = IngotHeatMapper.heatArgb(pixels);
                    BufferedImage outputImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                    outputImage.setRGB(0, 0, width, height, heated, 0, width);
                    if (!ImageIO.write(outputImage, "png", outputTexture.toFile())) {
                        throw new IOException("No PNG writer for " + outputTexture);
                    }
                }
                copyTextureMetadata(neoTinkers, name, outputTexture);
                String texturePath = name.substring("assets/tconstruct/textures/".length(), name.length() - 4)
                        + "_heated";
                heatedSprites.add("tconstruct:" + texturePath);
            }
            writeAtlasSources(neoTinkers, output, heatedSprites);
        }

        write(output.resolve("data/overgeared/tags/item/heated_metals.json"), prettyTag(heatedIds));
        write(output.resolve("data/tinkers_overgeared/tags/item/heated_ingots.json"), prettyTag(heatedIds));
    }

    private static String findTinkerTexture(ZipFile jar, String material) {
        List<String> names = List.of(material, material.replace("_", ""));
        for (String name : names) {
            String path = "assets/tconstruct/textures/item/materials/" + name + "_ingot.png";
            if (jar.getEntry(path) != null) return path;
        }
        return null;
    }

    private static String registryMaterialPath(String material) {
        String result = material.toLowerCase(Locale.ROOT).replace('-', '_').replace('.', '_')
                .replaceAll("[^a-z0-9/._-]+", "_").replaceAll("_+", "_")
                .replaceAll("^[_./-]+|[_./-]+$", "");
        result = switch (result) {
            case "aluminium" -> "aluminum";
            case "caesium" -> "cesium";
            default -> result;
        };
        if (result.isBlank()) throw new IllegalArgumentException("Material has no usable item path: " + material);
        return result;
    }

    private static String matchingMaterial(String textureName, List<String> materialPaths) {
        for (String material : materialPaths) {
            if (textureName.endsWith("_" + material)
                    || textureName.endsWith("_tconstruct_" + material)
                    || textureName.endsWith("_minecraft_" + material)) return material;
        }
        return null;
    }

    /** Copies animation metadata for stacked frames and removes stale metadata when the source is static. */
    private static void copyTextureMetadata(ZipFile jar, String textureEntryName, Path textureOutput) throws IOException {
        var metadataEntry = jar.getEntry(textureEntryName + ".mcmeta");
        Path metadataOutput = textureOutput.resolveSibling(textureOutput.getFileName() + ".mcmeta");
        if (metadataEntry == null) {
            Files.deleteIfExists(metadataOutput);
            return;
        }
        if (metadataEntry.getSize() > MAX_TEXTURE_METADATA_BYTES) {
            throw new IOException("Texture metadata exceeds " + MAX_TEXTURE_METADATA_BYTES + " bytes: "
                    + textureEntryName + ".mcmeta");
        }
        try (InputStream input = jar.getInputStream(metadataEntry)) {
            byte[] metadata = input.readNBytes(MAX_TEXTURE_METADATA_BYTES + 1);
            if (metadata.length > MAX_TEXTURE_METADATA_BYTES) {
                throw new IOException("Texture metadata exceeds " + MAX_TEXTURE_METADATA_BYTES + " bytes: "
                        + textureEntryName + ".mcmeta");
            }
            Files.write(metadataOutput, metadata);
        }
    }

    /** Preserve Tinkers' own atlas sources and add generated sprite IDs to its item atlas. */
    private static void writeAtlasSources(ZipFile neoTinkers, Path output, List<String> sprites) throws IOException {
        if (sprites.isEmpty()) return;
        String entryName = "assets/minecraft/atlases/blocks.json";
        var entry = neoTinkers.getEntry(entryName);
        if (entry == null) throw new IOException("Tinkers atlas source is missing: " + entryName);
        String atlas;
        try (InputStream input = neoTinkers.getInputStream(entry)) {
            atlas = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        int end = atlas.lastIndexOf(']');
        if (end < 0) throw new IOException("Invalid Tinkers atlas sources: " + entryName);
        StringBuilder additions = new StringBuilder();
        for (String sprite : sprites.stream().distinct().sorted().toList()) {
            additions.append(", {\"type\":\"minecraft:single\",\"resource\":\"")
                    .append(sprite).append("\"}");
        }
        atlas = atlas.substring(0, end) + additions + atlas.substring(end);
        write(output.resolve(entryName), atlas + "\n");
    }

    private static String prettyTag(List<String> ids) {
        StringBuilder result = new StringBuilder("{\n  \"values\": [\n");
        for (int i = 0; i < ids.size(); i++) {
            result.append("    \"").append(ids.get(i)).append("\"");
            if (i + 1 < ids.size()) result.append(',');
            result.append('\n');
        }
        return result.append("  ]\n}\n").toString();
    }

    private static void write(Path path, String text) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
    }

}
