package dev.reenchant.client.kuudra;

import dev.reenchant.client.settings.ReEnchantSettings;
import dev.reenchant.client.ui.MenuTheme;
import dev.reenchant.client.waypoint.WaypointOverlay;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.monster.Giant;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class KuudraHelper {
    private static final int SECONDARY = 0xFFAE91C5;
    private static final Component CHOOSE = Component.translatable("hud.reenchant.kuudra.pickup");

    private record NearbyCrate(String spot, long tick) {}

    private final KuudraRoutes routes = KuudraRoutes.load();
    private final KuudraRun run = new KuudraRun(routes);
    private ClientLevel level;
    private boolean inKuudra;
    private List<Vec3> tentacles = List.of();
    private final Map<UUID, String> crateOrigins = new HashMap<>();
    private NearbyCrate nearbyCrate;

    public static void register() {
        var helper = new KuudraHelper();
        ClientTickEvents.END_CLIENT_TICK.register(helper::tick);
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) helper.message(message.getString());
        });
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, parameters, time) ->
                helper.message(message.getString()));
        WaypointOverlay.register(Identifier.fromNamespaceAndPath("reenchant", "kuudra_waypoints"), helper::frame);
    }

    private void tick(Minecraft client) {
        if (level != client.level || client.player == null) {
            level = client.level;
            inKuudra = false;
            run.reset();
            crateOrigins.clear();
            nearbyCrate = null;
            tentacles = List.of();
        }
        if (level == null || client.player == null || client.getConnection() == null) return;

        if (!inKuudra) {
            inKuudra = client.getConnection().getOnlinePlayers().stream().anyMatch(player -> {
                var display = player.getTabListDisplayName();
                if (display == null) return false;
                String text = display.getString().strip().toLowerCase(Locale.ROOT);
                return text.startsWith("area:") && text.contains("kuudra");
            });
        }
        if (!inKuudra) return;
        run.enter();
        run.updatePosition(client.player.position());
        if (ReEnchantSettings.kuudraHelperEnabled() && (run.choosing() || run.suppliesActive())) {
            scanArena(client);
        }
    }

    private void scanArena(Minecraft client) {
        Vec3 player = client.player.position();
        var seen = new HashSet<String>();
        var anchors = new ArrayList<Vec3>();
        double closestCrate = 36;
        for (var entity : level.entitiesForRendering()) {
            if (entity instanceof Giant giant && giant.getMainHandItem().getHoverName().getString().endsWith("Head")) {
                var id = crateOrigins.computeIfAbsent(giant.getUUID(), uuid -> {
                    String nearest = routes.nearest(giant.position(), routes.spots().keySet());
                    return routes.pickupDistanceSquared(nearest, giant.position()) < 18 * 18 ? nearest : null;
                });
                if (id == null) continue;
                seen.add(id);
                double dx = giant.getX() - player.x;
                double dz = giant.getZ() - player.z;
                double distance = dx * dx + dz * dz;
                if (distance < closestCrate) {
                    closestCrate = distance;
                    nearbyCrate = new NearbyCrate(id, level.getGameTime());
                }
            } else if (entity instanceof ArmorStand && entity.getName().getString().equals("✓ SUPPLIES RECEIVED ✓")) {
                run.observeDropOff(entity.position());
            } else if (entity instanceof AbstractCubeMob cube && cube.isInvisible() && cube.getSize() != 30
                    && !cube.hasCustomName() && !isBridgeAnimation(cube.position())) {
                anchors.add(cube.position());
            }
        }
        tentacles = List.copyOf(anchors);
        if (run.shouldSurvey()) {
            String alert = run.observeCrates(seen);
            if (alert != null && ReEnchantSettings.kuudraPartyAlertsEnabled()) {
                client.getConnection().sendCommand("pc " + alert);
            }
        }
    }

    private static boolean isBridgeAnimation(Vec3 position) {
        if (position.x < -93 || position.x > -83) return false;
        return (position.z >= -143 && position.z <= -140) || (position.z >= -160 && position.z <= -157);
    }

    private void message(String text) {
        var client = Minecraft.getInstance();
        if (inKuudra && level == client.level && client.player != null) {
            var crate = nearbyCrate != null && level.getGameTime() - nearbyCrate.tick() <= 10 ? nearbyCrate.spot() : null;
            run.message(text.strip(), client.player.getGameProfile().name(), client.player.position(), crate);
        }
    }

    private WaypointOverlay.Frame frame() {
        var client = Minecraft.getInstance();
        if (!inKuudra || level != client.level || client.player == null || !ReEnchantSettings.kuudraHelperEnabled()) {
            return WaypointOverlay.Frame.EMPTY;
        }
        Vec3 player = client.player.position();
        String padId = run.deliveryPad(player);
        var focused = run.focusedSpot();
        var markers = new ArrayList<WaypointOverlay.Marker>();
        if (padId != null) {
            var pad = routes.dropOffs().get(padId);
            markers.add(new WaypointOverlay.Marker(pad.position(),
                    Component.translatable("hud.reenchant.kuudra.place", pad.label()), true,
                    pad.colorOr(MenuTheme.ACCENT), false));
        }
        var pickups = run.visibleSpots(player);
        boolean saturated = run.guidingPickup();
        for (String id : pickups) {
            var spot = routes.pickupMarker(id, tentacles);
            boolean primary = pickups.size() == 1 || id.equals(focused);
            var label = run.seekingSecondCrate()
                    ? Component.translatable("hud.reenchant.kuudra.next_crate", spot.label())
                    : Component.literal(spot.label());
            markers.add(new WaypointOverlay.Marker(spot.position(), label, primary,
                    spot.colorOr(primary ? MenuTheme.ACCENT : SECONDARY), saturated));
        }
        return new WaypointOverlay.Frame(markers, run.choosing() ? CHOOSE : null);
    }
}
