package dev.etrnlnight1.tinkersovergeared.client;

import java.util.Arrays;
import java.util.Objects;

/** Pure palette transform for straight 0xAARRGGBB pixels. */
public final class IngotHeatMapper {
    private static final double[][] HEAT_PALETTE = {
            {0.00, 75, 0, 0},
            {0.20, 155, 5, 0},
            {0.45, 235, 35, 0},
            {0.70, 255, 125, 0},
            {1.00, 255, 238, 160}
    };

    private IngotHeatMapper() {}

    /** Parameters that control source luminance normalization and source-color blending. */
    public record HeatParameters(double lowPercentile, double highPercentile,
                                 double heatPositionFloor, double heatPositionExponent,
                                 double sourceBlend) {
        public HeatParameters {
            if (!Double.isFinite(lowPercentile) || lowPercentile < 0 || lowPercentile > 1) {
                throw new IllegalArgumentException("lowPercentile must be between 0 and 1");
            }
            if (!Double.isFinite(highPercentile) || highPercentile < 0 || highPercentile > 1
                    || highPercentile <= lowPercentile) {
                throw new IllegalArgumentException("highPercentile must be greater than lowPercentile and at most 1");
            }
            if (!Double.isFinite(heatPositionFloor) || heatPositionFloor < 0 || heatPositionFloor > 1) {
                throw new IllegalArgumentException("heatPositionFloor must be between 0 and 1");
            }
            if (!Double.isFinite(heatPositionExponent) || heatPositionExponent <= 0) {
                throw new IllegalArgumentException("heatPositionExponent must be positive");
            }
            if (!Double.isFinite(sourceBlend) || sourceBlend < 0 || sourceBlend > 1) {
                throw new IllegalArgumentException("sourceBlend must be between 0 and 1");
            }
        }

        public static HeatParameters defaults() {
            return new HeatParameters(0.05, 0.95, 0.12, 0.8, 0.20);
        }
    }

    /** Transform an ARGB pixel buffer with the default heat parameters. */
    public static int[] heatArgb(int[] argb) {
        return heatArgb(argb, HeatParameters.defaults());
    }

    /**
     * Transforms an arbitrary-size ARGB pixel buffer without mutating the input.
     * Fully transparent pixels and source alpha values are preserved exactly.
     */
    public static int[] heatArgb(int[] argb, HeatParameters parameters) {
        Objects.requireNonNull(argb, "argb");
        Objects.requireNonNull(parameters, "parameters");
        int visible = 0;
        for (int pixel : argb) if ((pixel >>> 24) != 0) visible++;
        int[] result = argb.clone();
        if (visible == 0) return result;

        double[] luminances = new double[visible];
        int luminanceIndex = 0;
        for (int pixel : argb) {
            if ((pixel >>> 24) != 0) luminances[luminanceIndex++] = luminance(pixel);
        }
        Arrays.sort(luminances);
        double low = percentile(luminances, parameters.lowPercentile());
        double high = percentile(luminances, parameters.highPercentile());
        double sourceWeight = parameters.sourceBlend();
        double heatWeight = 1.0 - sourceWeight;
        for (int i = 0; i < argb.length; i++) {
            int pixel = argb[i];
            int alpha = pixel >>> 24;
            if (alpha == 0) continue;

            double normalized = high == low ? 0.5 : clamp01((luminance(pixel) - low) / (high - low));
            double heatPosition = parameters.heatPositionFloor()
                    + (1.0 - parameters.heatPositionFloor()) * Math.pow(normalized, parameters.heatPositionExponent());
            int heatRgb = paletteColor(heatPosition);
            int red = blend((pixel >>> 16) & 255, (heatRgb >>> 16) & 255, sourceWeight, heatWeight);
            int green = blend((pixel >>> 8) & 255, (heatRgb >>> 8) & 255, sourceWeight, heatWeight);
            int blue = blend(pixel & 255, heatRgb & 255, sourceWeight, heatWeight);
            result[i] = (alpha << 24) | (red << 16) | (green << 8) | blue;
        }
        return result;
    }

    /** Converts a GPU-style 0xAABBGGRR buffer to and from the ARGB mapper convention. */
    public static int[] heatAbgr(int[] abgr) {
        Objects.requireNonNull(abgr, "abgr");
        int[] argb = new int[abgr.length];
        for (int i = 0; i < abgr.length; i++) argb[i] = swapRedBlue(abgr[i]);
        int[] heated = heatArgb(argb);
        for (int i = 0; i < heated.length; i++) heated[i] = swapRedBlue(heated[i]);
        return heated;
    }

    private static double percentile(double[] sorted, double percentile) {
        int index = Math.max(0, (int) Math.ceil(percentile * sorted.length) - 1);
        return sorted[Math.min(index, sorted.length - 1)];
    }

    private static int paletteColor(double position) {
        for (int i = 1; i < HEAT_PALETTE.length; i++) {
            double[] right = HEAT_PALETTE[i];
            if (position <= right[0]) {
                double[] left = HEAT_PALETTE[i - 1];
                double blend = (position - left[0]) / (right[0] - left[0]);
                int red = interpolate(left[1], right[1], blend);
                int green = interpolate(left[2], right[2], blend);
                int blue = interpolate(left[3], right[3], blend);
                return (red << 16) | (green << 8) | blue;
            }
        }
        double[] last = HEAT_PALETTE[HEAT_PALETTE.length - 1];
        return (int) last[1] << 16 | (int) last[2] << 8 | (int) last[3];
    }

    private static int interpolate(double left, double right, double amount) {
        return (int) Math.round(left + (right - left) * amount);
    }

    private static int blend(int source, int heat, double sourceWeight, double heatWeight) {
        return (int) Math.round(source * sourceWeight + heat * heatWeight);
    }

    private static double luminance(int argb) {
        int red = (argb >>> 16) & 255;
        int green = (argb >>> 8) & 255;
        int blue = argb & 255;
        return 0.2126 * red + 0.7152 * green + 0.0722 * blue;
    }

    private static double clamp01(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    private static int swapRedBlue(int pixel) {
        return (pixel & 0xFF00FF00) | ((pixel & 0xFF) << 16) | ((pixel >>> 16) & 0xFF);
    }
}
