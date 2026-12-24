package dev.etrnlnight1.tinkersovergeared.commands;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import dev.etrnlnight1.tinkersovergeared.materials.MetalIngotDetector;

/** Server-side, single-held-stack compatibility diagnostic. */
public final class CompatInspectCommand {
    private CompatInspectCommand() {}

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("tinkers_overgeared")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("diagnostics").executes(context -> {
                    var source = context.getSource();
                    String report = dev.etrnlnight1.tinkersovergeared.diagnostics.CompatibilityDiagnostics.report(
                            source.getServer(), "command");
                    source.sendSuccess(() -> Component.literal(report), false);
                    return 1;
                }))
                .then(Commands.literal("compat")
                        .then(Commands.literal("inspect").executes(context -> inspect(context.getSource())))));
    }

    private static int inspect(CommandSourceStack source) {
        final ServerPlayer player;
        try {
            player = source.getPlayerOrException();
        } catch (Exception exception) {
            source.sendFailure(Component.literal("Hold an item as a player to inspect compatibility."));
            return 0;
        }

        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) {
            source.sendFailure(Component.literal("Hold the item in your main hand first."));
            return 0;
        }

        MetalIngotDetector.Inspection inspection = MetalIngotDetector.inspect(stack);
        source.sendSuccess(() -> Component.literal("Compatibility inspection: " + inspection.itemId()), false);
        for (String detail : inspection.ingotDetails()) {
            source.sendSuccess(() -> Component.literal("Ingot: " + detail), false);
        }
        for (String detail : inspection.partDetails()) {
            source.sendSuccess(() -> Component.literal("Part: " + detail), false);
        }
        return 1;
    }
}
