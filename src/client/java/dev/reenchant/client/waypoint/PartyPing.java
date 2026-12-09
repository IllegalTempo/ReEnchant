package dev.reenchant.client.waypoint;

import dev.reenchant.client.ui.MenuTheme;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class PartyPing {
    private static final int RANGE = 128;
    private static final int LIFETIME_TICKS = 30 * 20;
    private static final int MAX_PINGS_PER_PLAYER = 3;
    private static final Pattern PARTY_MESSAGE = Pattern.compile(
            "^Party > (?:\\[[^\\]\\r\\n]+\\] )*(?<player>[A-Za-z0-9_]{1,16}): "
                    + "\\k<player> points to (?<x>-?\\d+) (?<y>-?\\d+) (?<z>-?\\d+)$");

    private record Ping(WaypointOverlay.Marker marker, long expiresAt) {}

    private final Map<String, Deque<Ping>> pings = new LinkedHashMap<>();
    private ClientLevel level;

    public static void register() {
        var pings = new PartyPing();
        ClientTickEvents.END_CLIENT_TICK.register(pings::tick);
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) pings.receive(Minecraft.getInstance(), message.getString());
        });
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, parameters, time) ->
                pings.receive(Minecraft.getInstance(), message.getString()));
        WaypointOverlay.registerHud(Identifier.fromNamespaceAndPath("reenchant", "party_pings"),
                () -> pings.frame(Minecraft.getInstance()));
    }

    public static void send(Minecraft client, ClientPacketListener connection) {
        if (client.player.pick(RANGE, 1.0f, false) instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK) {
            var pos = hit.getBlockPos();
            connection.sendCommand("pc " + client.player.getGameProfile().name() + " points to "
                    + pos.getX() + " " + pos.getY() + " " + pos.getZ());
        }
    }

    private void receive(Minecraft client, String text) {
        if (client.level == null || client.player == null) return;
        var match = PARTY_MESSAGE.matcher(ChatFormatting.stripFormatting(text).strip());
        if (!match.matches()) return;

        BlockPos pos;
        try {
            pos = new BlockPos(Integer.parseInt(match.group("x")), Integer.parseInt(match.group("y")),
                    Integer.parseInt(match.group("z")));
        } catch (NumberFormatException ignored) {
            return;
        }
        if (!client.level.isInWorldBounds(pos)) return;

        tick(client);
        String player = match.group("player");
        var label = Component.translatable("hud.reenchant.party_ping", player);
        var marker = new WaypointOverlay.Marker(pos, label, true, MenuTheme.ACCENT, false);
        var playerPings = pings.computeIfAbsent(player.toLowerCase(Locale.ROOT), ignored -> new ArrayDeque<>());
        playerPings.removeIf(ping -> ping.marker().position().equals(pos));
        if (playerPings.size() == MAX_PINGS_PER_PLAYER) playerPings.removeFirst();
        playerPings.addLast(new Ping(marker, level.getGameTime() + LIFETIME_TICKS));
    }

    private void tick(Minecraft client) {
        if (level != client.level || client.player == null) {
            pings.clear();
            level = client.level;
        }
        if (level != null) {
            long now = level.getGameTime();
            pings.values().removeIf(playerPings -> {
                playerPings.removeIf(ping -> ping.expiresAt() <= now);
                return playerPings.isEmpty();
            });
        }
    }

    private WaypointOverlay.Frame frame(Minecraft client) {
        if (pings.isEmpty() || level != client.level || client.player == null) return WaypointOverlay.Frame.EMPTY;
        var markers = pings.values().stream().flatMap(Collection::stream).map(Ping::marker).toList();
        return new WaypointOverlay.Frame(markers, null);
    }
}
