package dev.etrnlnight1.tinkersovergeared.mixin;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/** Keeps optional client integrations from resolving classes supplied only by optional mods. */
public final class TinkersOvergearedMixinPlugin implements IMixinConfigPlugin {
    private static final String EMI_MIXIN = "dev.etrnlnight1.tinkersovergeared.mixin.DynamicForgingEmiPluginMixin";
    private static final String EMI_OUTPUT_MIXIN = "dev.etrnlnight1.tinkersovergeared.mixin.OvergearedForgingEmiOutputMixin";
    private static final String JEI_MIXIN = "dev.etrnlnight1.tinkersovergeared.mixin.DynamicForgingJeiPluginMixin";

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (EMI_MIXIN.equals(mixinClassName) || EMI_OUTPUT_MIXIN.equals(mixinClassName)) {
            return isClassPresent("dev.emi.emi.api.EmiRegistry");
        }
        if (JEI_MIXIN.equals(mixinClassName)) return isClassPresent("mezz.jei.api.registration.IRecipeRegistration");
        return true;
    }

    /** Mixin preparation happens before NeoForge initializes ModList, so check the launch classpath directly. */
    private static boolean isClassPresent(String className) {
        ClassLoader loader = TinkersOvergearedMixinPlugin.class.getClassLoader();
        return loader != null && loader.getResource(className.replace('.', '/') + ".class") != null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName,
                         IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName,
                          IMixinInfo mixinInfo) {}
}
