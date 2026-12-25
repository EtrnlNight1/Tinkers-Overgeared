package dev.etrnlnight1.tinkersovergeared.heat;

/** Dimensionless multipliers. Round only when saving the final duration on a stack. */
final class CoolingMath {
    private CoolingMath() {}

    static double temperature(int heat, int meltingPoint, double minimum, double bonusPerHundred,
                              int threshold, int scale) {
        if (heat <= 0 || meltingPoint <= 0) return 1;
        double excess = Math.max(0, heat - meltingPoint);
        if (excess > threshold) {
            double extra = excess - threshold;
            excess = threshold + scale * extra / (scale + extra);
        }
        return minimum + bonusPerHundred * (excess / 100.0);
    }

    static double quantity(int cost, double bonusPerDoubling) {
        return cost <= 1 ? 1 : 1 + bonusPerDoubling * (Math.log(cost) / Math.log(2));
    }

    static int ticks(double duration) {
        return Math.clamp(Math.round(duration), 1, Integer.MAX_VALUE);
    }

    static long remaining(int duration, Long start, long now) {
        long elapsed = start == null ? 0 : Math.max(0L, now - start);
        return Math.max(0L, duration - elapsed);
    }
}
