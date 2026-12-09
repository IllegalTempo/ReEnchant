package dev.reenchant.test;

import dev.reenchant.client.keybind.CommandKeybinds;
import dev.reenchant.client.kuudra.KuudraRoutes;
import dev.reenchant.client.kuudra.KuudraRun;
import dev.reenchant.client.settings.ReEnchantSettings;
import dev.reenchant.client.settings.SettingsPage;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

final class KuudraHelperChecks {
    private static final String START = "[NPC] Elle: Not again!";
    private static final String PICKUP = "You retrieved some of Elle's supplies from the Lava!";

    private KuudraHelperChecks() {}

    static void run(ClientGameTestContext context, TestSingleplayerContext world) {
        verifyRoutes();
        context.setScreen(() -> new SettingsPage(null));
        context.clickScreenButton("Kuudra");
        context.runOnClient(client -> check(!ReEnchantSettings.kuudraPartyAlertsEnabled(), "Party alerts default off"));
        context.clickScreenButton("Missing Crate Alert");
        context.runOnClient(client -> check(ReEnchantSettings.kuudraPartyAlertsEnabled(), "Party alerts can be enabled"));
        context.clickScreenButton("Missing Crate Alert");
        context.clickScreenButton("Kuudra Helper");
        context.runOnClient(client -> {
            check(ReEnchantSettings.kuudraHelperEnabled(), "Kuudra toggle should persist while enabled");
            client.gui.screen().onClose();
        });
        world.getServer().runOnServer(server -> {
            var level = server.overworld();
            level.getChunk(-5, -9);
            level.getChunk(-5, -8);
            level.getChunk(-4, -8);
            level.getChunk(-6, -7);
            level.getChunk(-5, -7);
            level.setBlockAndUpdate(new BlockPos(-68, 75, -130), Blocks.SMOOTH_STONE.defaultBlockState());
            for (var pos : BlockPos.betweenClosed(-67, 75, -116, -60, 80, -116)) {
                level.setBlockAndUpdate(pos, Blocks.EMERALD_BLOCK.defaultBlockState());
            }
            for (var pos : BlockPos.betweenClosed(-82, 72, -104, -68, 85, -104)) {
                level.setBlockAndUpdate(pos, Blocks.REDSTONE_BLOCK.defaultBlockState());
            }
            server.getPlayerList().getPlayers().getFirst().teleportTo(level, -67.5, 76, -129.5, Set.of(), 0, 0, true);
        });
        world.getConnection().waitForChunksRender();
        context.waitFor(client -> client.player != null && Math.abs(client.player.getY() - 76) < 0.1);
        context.waitFor(client -> client.level.getBlockState(new BlockPos(-67, 77, -116)).is(Blocks.EMERALD_BLOCK)
                && client.level.getBlockState(new BlockPos(-70, 77, -104)).is(Blocks.REDSTONE_BLOCK));
        world.getConnection().waitForChunksRender();
        context.runOnClient(client -> client.getConnection().getPlayerInfo(client.player.getUUID())
                .setTabListDisplayName(Component.literal("Area: Kuudra")));
        context.waitTicks(3);
        context.takeScreenshot("reenchant-kuudra-pickup-spots");
        receive(context, START);
        context.takeScreenshot("reenchant-kuudra-first-crate");
        receive(context, "Party > [MVP+] Teammate: No Equals!");
        receive(context, PICKUP);
        context.takeScreenshot("reenchant-kuudra-drop-off");
        receive(context, "[NPC] Elle: OMG! Great work collecting my supplies!");
        context.setScreen(() -> new SettingsPage(null));
        context.clickScreenButton("Kuudra");
        context.clickScreenButton("Kuudra Helper");
        context.runOnClient(client -> check(!ReEnchantSettings.kuudraHelperEnabled(), "Kuudra toggle should turn off"));
        context.runOnClient(client -> client.gui.screen().onClose());
        verifyPartyPing(context, world);
    }

    private static void verifyPartyPing(ClientGameTestContext context, TestSingleplayerContext world) {
        var target = new BlockPos(-68, 77, -126);
        world.getServer().runOnServer(server ->
                server.overworld().setBlockAndUpdate(target, Blocks.OBSIDIAN.defaultBlockState()));
        context.waitFor(client -> client.level.getBlockState(target).is(Blocks.OBSIDIAN));
        var sent = new ArrayList<String>();
        ClientSendMessageEvents.ALLOW_COMMAND.register(text -> {
            if (!text.startsWith("pc ")) return true;
            sent.add(text);
            return false;
        });
        context.getInput().pressKey(GLFW.GLFW_KEY_R);
        context.runOnClient(client -> {
            CommandKeybinds.handleKey(CommandKeybinds.partyPingKey(), true);
            String sender = client.player.getGameProfile().name();
            check(sent.equals(List.of("pc " + sender + " points to -68 77 -126")),
                    "Party Ping should send the aimed-at block once: " + sent);
        });
        receive(context, "Party > [MVP+] Teammate: Teammate points to -68 77 -120");
        context.takeScreenshot("reenchant-party-ping-through-wall");
        receive(context, "Party > [MVP+] Teammate: Teammate points to -75 77 -111");
        receive(context, "Party > Friend: Friend points to -68 71 -111");
        receive(context, "Party > [MVP+] Teammate: Teammate points to -68 83 -111");
        receive(context, "Party > [MVP+] Teammate: Teammate points to -61 77 -111");
        receive(context, "Party > [MVP+] Teammate: Teammate points to -68 83 -111");
        context.takeScreenshot("reenchant-party-ping-player-limit");
    }

    private static void receive(ClientGameTestContext context, String message) {
        context.runOnClient(client -> ClientReceiveMessageEvents.GAME.invoker()
                .onReceiveGameMessage(Component.literal(message), false));
        context.waitTick();
    }

    private static void verifyRoutes() {
        var routes = KuudraRoutes.load();
        String[][] cases = {
                {"tri", "shop", "square", "square", "x_cannon"},
                {"equals", "square", "shop", "square", "x_cannon"},
                {"slash", "square", "square", "shop", "x_cannon"},
                {"x", "x_cannon", "square", "square", "shop"},
                {"x_cannon", "shop", "shop", "square", "square"},
                {"square", "shop", "shop", "x_cannon", "x_cannon"},
                {"shop", "x_cannon", "square", "square", "x_cannon"}
        };
        for (var row : cases) {
            for (int col = 0; col < routes.preSpots().size(); col++) {
                check(routes.second(routes.preSpots().get(col), row[0]).equals(row[col + 1]), "Route mismatch for " + row[0]);
            }
        }
        var player = new Vec3(-68, 76, -124);
        check(routes.pickupMarker("x_cannon", List.of()).position().equals(new BlockPos(-131, 78, -115)),
                "No tentacles should keep the primary X Cannon position");
        check(routes.pickupMarker("x_cannon", List.of(new Vec3(-131, 82, -115))).position()
                .equals(new BlockPos(-134, 78, -129)), "Select the alternate furthest horizontally from the tentacle");
        check(routes.pickupMarker("x_cannon", List.of(new Vec3(-131, 82, -115), new Vec3(-134, 82, -129))).position()
                .equals(new BlockPos(-136, 78, -123)), "Use clearance from the nearest tentacle at each candidate");
        var run = new KuudraRun(routes);
        run.enter();
        run.updatePosition(player);
        check(run.visibleSpots(player).equals(List.of("tri", "equals", "slash", "x")),
                "All four pre-spots should appear before the fight");
        check(!run.guidingPickup(), "Pre-fight markers should not preserve saturation");
        run.message(START, "Player", player, null);
        check(run.visibleSpots(player).equals(List.of("tri")), "Starting should show only the chosen pre-spot");
        check(run.guidingPickup(), "The first pickup should preserve saturation");
        check(run.observeCrates(Set.of("tri")) == null, "A partial scan cannot announce a missing crate");
        var noEquals = Set.of("tri", "slash", "x", "x_cannon", "square", "shop");
        check("No Equals!".equals(run.observeCrates(noEquals)), "A local detection produces a party callout");
        check(run.observeCrates(noEquals) == null, "A repeat scan must not produce a second callout");
        check(!run.visibleSpots(player).contains("equals"), "A confirmed absent spot should be hidden");
        run.message(PICKUP, "Player", player, "tri");
        check(run.visibleSpots(player).isEmpty() && "tri".equals(run.deliveryPad(player)),
                "Carrying the first crate should show only its matching pad");
        check(!run.guidingPickup(), "A placement pad should not preserve saturation");
        run.message(PICKUP, "Player", player, "slash");
        check("tri".equals(run.deliveryPad(player)), "Duplicate pickup should not replace the carried crate");
        run.message("Teammate recovered one of Elle's supplies! (1/6)", "Player", player, null);
        check("tri".equals(run.deliveryPad(player)), "Teammate placement should not clear the carried crate");
        run.message("You moved and the Chest slipped out of your hands!", "Player", player, null);
        check(run.visibleSpots(player).equals(List.of("tri")) && run.deliveryPad(player) == null,
                "A dropped crate should restore its marker");
        run.message(PICKUP, "Player", player, "tri");
        run.message("Player recovered one of Elle's supplies! (2/6)", "Player", new Vec3(-94, 78, -106), null);
        check(run.visibleSpots(player).equals(List.of("square")) && run.seekingSecondCrate()
                        && run.deliveryPad(player) == null,
                "After the first delivery, show only the routed second pickup");
        check(run.guidingPickup(), "The second pickup should preserve saturation");
        run.message(PICKUP, "Player", player, "square");
        check(run.visibleSpots(player).isEmpty() && "equals".equals(run.deliveryPad(player)),
                "Carrying the second crate should show only its pad");
        run.message("Player recovered one of Elle's supplies! (3/6)", "Player", new Vec3(-98, 78, -99), null);
        check(Set.copyOf(run.visibleSpots(player)).equals(Set.of("slash", "x", "shop", "x_cannon")),
                "After the second delivery, show all remaining pickups");
        check(!run.guidingPickup(), "Remaining pickups should not preserve saturation");
        run.message("[NPC] Elle: OMG! Great work collecting my supplies!", "Player", player, null);
        check(run.visibleSpots(player).isEmpty(), "The end of supplies should clear the markers");
        run.reset();
        run.enter();
        run.message(START, "Player", player, null);
        run.message("Party > Teammate: No Equals!", "Player", player, null);
        check(run.observeCrates(noEquals) == null, "Do not repeat a teammate's party callout");
    }

    private static void check(boolean success, String message) {
        if (!success) throw new AssertionError(message);
    }
}
