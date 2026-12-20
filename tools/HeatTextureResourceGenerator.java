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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipFile;

/** Generates heated item models, textures, and the Overgeared input tag from the material rules. */
public final class HeatTextureResourceGenerator {
    private HeatTextureResourceGenerator() {}

    public static void main(String[] args) throws IOException {
        if (args.length < 2) {
            throw new IllegalArgumentException("Usage: generateHeatedResources <neotinkers.jar> <output-dir> [material ...]");
        }
        Path neoTinkersPath = Path.of(args[0]);
        Path output = Path.of(args[1]);
        Files.createDirectories(output);
        List<String> allNames = java.util.Arrays.asList(args).subList(2, args.length);

        Set<String> seen = new LinkedHashSet<>();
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
                    write(modelPath, "{\n  \"parent\": \"minecraft:item/generated\",\n  \"textures\": {\n    \"layer0\": \"tinkers_overgeared:item/heated_ingots/" + materialPath + "\"\n  }\n}\n");
                }
            }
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
        if (result.isBlank()) throw new IllegalArgumentException("Material has no usable item path: " + material);
        return result;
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
