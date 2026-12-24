import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** One-time authoring tool. The resulting native tiles ship with the mod. */
public class ImportTankArt {
    static BufferedImage read(Path path) throws IOException {
        BufferedImage image = ImageIO.read(path.toFile());
        if (image == null || image.getWidth() != 16 || image.getHeight() != 16)
            throw new IOException("Expected a 16x16 sprite at " + path);
        return image;
    }

    public static void main(String[] args) throws IOException {
        Path lids = Path.of(args[0], "tiles");
        Path seared = Path.of(args[1], "Smeltery - Seared");
        Path scorched = Path.of(args[1], "Foundry - Scorched");
        for (String kind : new String[]{"seared", "scorched"}) {
            boolean hot = kind.equals("scorched");
            Path dest = Path.of("src/main/resources/assets/tinkers_overgeared/textures/block/tank", kind);
            Files.createDirectories(dest);
            Path tiles = lids.resolve(hot ? "scorched" : "seared_classic");
            for (int w = 1; w <= 3; w++) for (int d = 1; d <= 3; d++) {
                String size = w + "x" + d;
                for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
                    BufferedImage image = read(tiles.resolve("tank_top_" + size + "/x" + x + "_y" + z + ".png"));
                    ImageIO.write(image, "png", dest.resolve("lid_" + size + "_" + x + "_" + z + ".png").toFile());
                }
            }
            // Four edge bits in left, right, bottom, top order. Reuse the hand-drawn
            // window masks for both materials. Export at the game's cutout threshold.
            var original = read((hot ? scorched : seared).resolve("fuel_tank.png"));
            String[] sources = {null, "big_left", "big_rigth", "middle", "big_bottom",
                    "big_bottom_left", "big_bottom_rigth", "bottom", "big_top", "big_top_left",
                    "big_top_right", "top"};
            BufferedImage[] masks = new BufferedImage[12];
            for (int m = 1; m < masks.length; m++)
                masks[m] = read(seared.resolve("fuel_tank_" + sources[m] + ".png"));
            for (int m = 1; m <= 15; m++) {
                var side = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                    int row = m < 12 ? m : (m & 3) | (y < 8 ? 8 : 4);
                    int pixel = masks[row].getRGB(x, y);
                    if ((pixel >>> 24) >= 128) side.setRGB(x, y, hot ? original.getRGB(x, y) : pixel);
                }
                ImageIO.write(side, "png", dest.resolve("side_" + m + ".png").toFile());
            }
        }
    }
}
