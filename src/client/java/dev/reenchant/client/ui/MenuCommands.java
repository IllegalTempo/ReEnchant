package dev.reenchant.client.ui;

import dev.reenchant.client.settings.SettingsPage;
import dev.reenchant.client.sven.SvenSolver;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import java.util.function.Supplier;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

public final class MenuCommands {
    private static Supplier<Page> pendingPage;

    private MenuCommands() {}

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(
                literal("reenchant")
                        .executes(command -> queue(HomePage::new))
                        .then(literal("settings").executes(command -> queue(() -> new SettingsPage(new HomePage()))))
                        .then(literal("sven").then(literal("status").executes(command -> {
                            command.getSource().sendFeedback(SvenSolver.status());
                            return 1;
                        })))));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (pendingPage != null) {
                var page = pendingPage;
                pendingPage = null;
                client.gui.setScreen(page.get());
            }
        });
    }

    private static int queue(Supplier<Page> page) {
        pendingPage = page;
        return 1;
    }
}
