package dev.etrnlnight1.tinkersovergeared.client;

import java.util.function.Supplier;

/** Marks the synchronous Tinkers material-model bake as requesting heated sprites. */
public final class HeatedMaterialSpriteContext {
    private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);

    private HeatedMaterialSpriteContext() {}

    public static boolean isHeatedBake() {
        return DEPTH.get() > 0;
    }

    public static <T> T duringHeatedBake(Supplier<T> bake) {
        DEPTH.set(DEPTH.get() + 1);
        try {
            return bake.get();
        } finally {
            int depth = DEPTH.get() - 1;
            if (depth == 0) DEPTH.remove();
            else DEPTH.set(depth);
        }
    }
}
