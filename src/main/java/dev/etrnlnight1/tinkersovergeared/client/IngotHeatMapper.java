package dev.etrnlnight1.tinkersovergeared.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure, dependency-free palette transform for one item texture. It knows nothing
 * about item IDs, registries, resource packs, caches, or Minecraft's atlas.
 *
 * Pixels use straight 0xAARRGGBB, as returned by BufferedImage.getRGB. The input
 * array is never modified, transparent pixels are preserved, and output alpha is
 * identical to input alpha.
 */
public final class IngotHeatMapper {
    private IngotHeatMapper() {}

    /** Original and heated RGB values plus how often that source color appears. */
    public record ColorSample(int originalRgb, int heatedRgb, int weight) {
        public ColorSample {
            originalRgb &= 0xFFFFFF;
            heatedRgb &= 0xFFFFFF;
            if (weight <= 0) throw new IllegalArgumentException("Sample weight must be positive");
        }
    }

    /** A preprocessed reference palette that can be reused across many sprites. */
    public static final class ReferencePalette {
        private final Map<Integer, Integer> exactColors;
        private final Set<Integer> sourceColors;
        private final double[] positions;
        private final double[][] heatedColors;
        private final int[] populatedLuminances;

        public ReferencePalette(List<ColorSample> samples) {
            if (samples.isEmpty()) throw new IllegalArgumentException("Reference palette is empty");
            Map<Integer, Integer> exact = new HashMap<>();
            long[] histogram = new long[256];
            double[][] sums = new double[256][3];
            for (ColorSample sample : samples) {
                int original = sample.originalRgb();
                Integer prior = exact.putIfAbsent(original, sample.heatedRgb());
                if (prior != null && prior != sample.heatedRgb()) {
                    throw new IllegalArgumentException("Conflicting heated values for one source color");
                }
                int luminance = luminance(original);
                histogram[luminance] += sample.weight();
                for (int channel = 0; channel < 3; channel++) {
                    sums[luminance][channel] += (double) sample.weight()
                            * channel(sample.heatedRgb(), channel);
                }
            }
            exactColors = Map.copyOf(exact);
            sourceColors = Set.copyOf(exact.keySet());
            positions = rankPositions(histogram);
            heatedColors = new double[256][3];
            int populated = 0;
            for (int luminance = 0; luminance < 256; luminance++) {
                if (histogram[luminance] == 0) continue;
                populated++;
                for (int channel = 0; channel < 3; channel++) {
                    heatedColors[luminance][channel] = sums[luminance][channel] / histogram[luminance];
                }
            }
            populatedLuminances = new int[populated];
            for (int luminance = 0, index = 0; luminance < 256; luminance++) {
                if (histogram[luminance] != 0) populatedLuminances[index++] = luminance;
            }
        }

        private void sample(double rank, double[] output) {
            int low = 0;
            int high = populatedLuminances.length;
            while (low < high) {
                int middle = (low + high) >>> 1;
                if (positions[populatedLuminances[middle]] < rank) low = middle + 1;
                else high = middle;
            }
            int right = populatedLuminances[Math.min(low, populatedLuminances.length - 1)];
            if (low == 0 || positions[right] == rank) {
                System.arraycopy(heatedColors[right], 0, output, 0, 3);
                return;
            }
            int left = populatedLuminances[low - 1];
            double span = positions[right] - positions[left];
            double blend = span <= 0 ? 0 : (rank - positions[left]) / span;
            for (int channel = 0; channel < 3; channel++) {
                output[channel] = heatedColors[left][channel] * (1 - blend)
                        + heatedColors[right][channel] * blend;
            }
        }
    }

    /** Representative reference palettes derived from the pinned iron, copper, steel, and gold sprites. */
    public static final List<ReferencePalette> DEFAULT_REFERENCES = List.of(
            palette(new int[][] {
                    {0x171C1F, 0xC12900, 12}, {0x333539, 0xFC3600, 7}, {0x41464B, 0xFF4F00, 20},
                    {0x545B5E, 0xFF7100, 24}, {0x6E7678, 0xFF9B02, 23}, {0x757E7F, 0xFFA802, 2},
                    {0x868D8E, 0xFFD512, 14}, {0x909798, 0xFFEA1D, 7}, {0xADBABB, 0xFFFF69, 7},
                    {0xB5C2C3, 0xFFFF8D, 12}, {0xC8D5D6, 0xFFFFE0, 7}
            }),
            palette(new int[][] {
                    {0x353535, 0xE43900, 13}, {0x585858, 0xEB6400, 1}, {0x5E5E5E, 0xFA560A, 20},
                    {0x727272, 0xF27619, 17}, {0x828282, 0xFA7F20, 12}, {0xA8A8A8, 0xFFAC2B, 23},
                    {0xD8D8D8, 0xFFE236, 36}, {0xFFFFFF, 0xFFFFA4, 13}
            }),
            palette(new int[][] {
                    {0x6D3421, 0xB83202, 13}, {0x8A4129, 0xFA4E04, 8}, {0x9C4529, 0xFF5604, 20},
                    {0x9C4E31, 0xFF6E08, 26}, {0xC15A36, 0xFF8809, 30}, {0xE77C56, 0xFFD416, 23},
                    {0xFC9982, 0xFFFF28, 14}, {0xFBC3B6, 0xFFFF77, 1}
            }),
            palette(new int[][] {
                    {0x752802, 0xCB1D00, 15}, {0xB26411, 0xFF6500, 22}, {0xDC9613, 0xFF8D00, 14},
                    {0xE9B115, 0xFFA800, 13}, {0xFAD64A, 0xFFBE0A, 17}, {0xFDF55F, 0xFFF32C, 41},
                    {0xFFFDE0, 0xFFFFFD, 12}, {0xFFFFFF, 0xFFFFFF, 1}
            })
    );

    private static ReferencePalette palette(int[][] rows) {
        List<ColorSample> samples = new ArrayList<>(rows.length);
        for (int[] row : rows) samples.add(new ColorSample(row[0], row[1], row[2]));
        return new ReferencePalette(samples);
    }

    /** Maps using the built-in heat references. */
    public static int[] heatArgb(int[] argb) {
        return heatArgb(argb, DEFAULT_REFERENCES);
    }

    /** Maps using caller-provided references, without changing the source array. */
    public static int[] heatArgb(int[] argb, List<ReferencePalette> references) {
        if (references.isEmpty()) throw new IllegalArgumentException("No heat reference palettes");
        int[] result = argb.clone();
        long[] histogram = new long[256];
        Set<Integer> sourceColors = new HashSet<>();
        for (int pixel : argb) {
            int alpha = pixel >>> 24;
            if (alpha == 0) continue;
            sourceColors.add(pixel & 0xFFFFFF);
            histogram[luminance(pixel)] += alpha;
        }
        if (sourceColors.isEmpty()) return result;

        ReferencePalette exact = null;
        for (ReferencePalette reference : references) {
            if (reference.sourceColors.equals(sourceColors)) {
                exact = reference;
                break;
            }
        }

        int[] byLuminance = null;
        Map<Integer, Integer> exactMap = exact == null ? null : exact.exactColors;
        if (exactMap == null) {
            byLuminance = buildLuminanceMap(histogram, references);
        }
        for (int i = 0; i < argb.length; i++) {
            int pixel = argb[i];
            if ((pixel >>> 24) == 0) continue;
            int heatedRgb = exactMap == null ? byLuminance[luminance(pixel)] : exactMap.get(pixel & 0xFFFFFF);
            result[i] = (pixel & 0xFF000000) | heatedRgb;
        }
        return result;
    }

    /** Converts a GPU-style 0xAABBGGRR buffer to and from the ARGB mapper convention. */
    public static int[] heatAbgr(int[] abgr) {
        int[] argb = new int[abgr.length];
        for (int i = 0; i < abgr.length; i++) argb[i] = swapRedBlue(abgr[i]);
        int[] heated = heatArgb(argb);
        for (int i = 0; i < heated.length; i++) heated[i] = swapRedBlue(heated[i]);
        return heated;
    }

    private static int[] buildLuminanceMap(long[] histogram, List<ReferencePalette> references) {
        double[] ranks = rankPositions(histogram);
        int[] map = new int[256];
        for (int luminance = 0; luminance < 256; luminance++) {
            if (histogram[luminance] == 0) continue;
            double[] sum = new double[3];
            for (ReferencePalette reference : references) {
                double[] sample = new double[3];
                reference.sample(ranks[luminance], sample);
                for (int channel = 0; channel < 3; channel++) sum[channel] += sample[channel];
            }
            int rgb = 0;
            for (int channel = 0; channel < 3; channel++) {
                int value = (int) Math.round(sum[channel] / references.size());
                rgb |= Math.max(0, Math.min(255, value)) << (16 - channel * 8);
            }
            map[luminance] = rgb;
        }
        return map;
    }

    /** Blend normalized brightness with cumulative frequency to preserve contrast on flat textures. */
    private static double[] rankPositions(long[] histogram) {
        double[] ranks = new double[256];
        Arrays.fill(ranks, Double.NaN);
        long total = 0;
        int low = 256;
        int high = -1;
        for (int i = 0; i < histogram.length; i++) {
            if (histogram[i] == 0) continue;
            total += histogram[i];
            low = Math.min(low, i);
            high = Math.max(high, i);
        }
        if (total == 0) return ranks;
        long below = 0;
        for (int i = low; i <= high; i++) {
            if (histogram[i] == 0) continue;
            double range = low == high ? 0.5 : (i - low) / (double) (high - low);
            double percentile = (below + histogram[i] * 0.5) / total;
            ranks[i] = 0.5 * (range + percentile);
            below += histogram[i];
        }
        return ranks;
    }

    private static int luminance(int rgb) {
        return (2126 * ((rgb >>> 16) & 255) + 7152 * ((rgb >>> 8) & 255)
                + 722 * (rgb & 255) + 5000) / 10000;
    }

    private static int channel(int rgb, int channel) {
        return (rgb >>> (16 - channel * 8)) & 255;
    }

    private static int swapRedBlue(int pixel) {
        return (pixel & 0xFF00FF00) | ((pixel & 0xFF) << 16) | ((pixel >>> 16) & 0xFF);
    }
}
