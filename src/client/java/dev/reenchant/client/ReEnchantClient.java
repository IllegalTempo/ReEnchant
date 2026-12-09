package dev.reenchant.client;

import net.fabricmc.api.ClientModInitializer;
import dev.reenchant.client.inspect.ItemInspect;
import dev.reenchant.client.kuudra.KuudraHelper;
import dev.reenchant.client.sven.SvenSolver;
import dev.reenchant.client.ui.MenuCommands;
import dev.reenchant.client.waypoint.PartyPing;

public final class ReEnchantClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MenuCommands.register();
        ItemInspect.register();
        KuudraHelper.register();
        PartyPing.register();
        SvenSolver.register();
    }
}
