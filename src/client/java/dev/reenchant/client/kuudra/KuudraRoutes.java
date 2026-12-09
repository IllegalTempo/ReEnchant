package dev.reenchant.client.kuudra;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record KuudraRoutes(Map<String, Spot> spots, List<String> preSpots,
                           Map<String, Map<String, String>> secondSupply,
                           Map<String, List<Spot>> alternatePickups, Map<String, Spot> dropOffs) {
    public record Spot(String label, int x, int y, int z, String color) {
        public BlockPos position() {
            return new BlockPos(x, y, z);
        }

        public int colorOr(int fallback) {
            return color == null ? fallback : 0xFF000000 | Integer.parseInt(color.substring(1), 16);
        }

        public Spot {
            if (color != null && !color.matches("#[0-9a-fA-F]{6}")) {
                throw new IllegalArgumentException("Use #RRGGBB for Kuudra waypoint colors");
            }
        }

        public double horizontalDistanceSquared(Vec3 player) {
            double dx = player.x - (x + 0.5);
            double dz = player.z - (z + 0.5);
            return dx * dx + dz * dz;
        }
    }

    private static final String RESOURCE = "/assets/reenchant/kuudra/routes.json";

    public KuudraRoutes {
        spots = Collections.unmodifiableMap(new LinkedHashMap<>(spots));
        preSpots = List.copyOf(preSpots);
        secondSupply = Map.copyOf(secondSupply);
        alternatePickups = Map.copyOf(alternatePickups);
        dropOffs = Map.copyOf(dropOffs);
        if (preSpots.isEmpty() || !spots.keySet().containsAll(preSpots)
                || !spots.keySet().containsAll(alternatePickups.keySet())
                || !spots.keySet().containsAll(dropOffs.keySet()) || dropOffs.isEmpty()
                || !secondSupply.containsKey("default") || !secondSupply.keySet().containsAll(spots.keySet())) {
            throw new IllegalArgumentException("Missing Kuudra waypoint or route row");
        }
        for (var row : secondSupply.values()) {
            if (!row.keySet().containsAll(preSpots) || !spots.keySet().containsAll(row.values())) {
                throw new IllegalArgumentException("Invalid Kuudra supply destination");
            }
        }
    }

    public static KuudraRoutes load() {
        JsonObject defaults;
        try (var reader = new InputStreamReader(
                Objects.requireNonNull(KuudraRoutes.class.getResourceAsStream(RESOURCE)), StandardCharsets.UTF_8)) {
            defaults = JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException error) {
            throw new IllegalStateException("Could not read bundled Kuudra routes", error);
        }
        var override = FabricLoader.getInstance().getConfigDir().resolve("reenchant-kuudra-routes.json");
        if (Files.isRegularFile(override)) {
            try (var reader = Files.newBufferedReader(override)) {
                var merged = defaults.deepCopy();
                JsonParser.parseReader(reader).getAsJsonObject().entrySet()
                        .forEach(entry -> merged.add(entry.getKey(), entry.getValue()));
                return new Gson().fromJson(merged, KuudraRoutes.class);
            } catch (IOException | RuntimeException error) {
                LoggerFactory.getLogger("ReEnchant").warn("Invalid Kuudra routes in {}, using bundled routes", override, error);
            }
        }
        return new Gson().fromJson(defaults, KuudraRoutes.class);
    }

    public String nearest(Vec3 player, Collection<String> candidates) {
        return candidates.stream()
                .min(Comparator.comparingDouble(id -> pickupDistanceSquared(id, player))).orElseThrow();
    }

    public double pickupDistanceSquared(String id, Vec3 player) {
        double distance = spots.get(id).horizontalDistanceSquared(player);
        for (var alternate : alternatePickups.getOrDefault(id, List.of())) {
            distance = Math.min(distance, alternate.horizontalDistanceSquared(player));
        }
        return distance;
    }

    public Spot pickupMarker(String id, List<Vec3> tentacles) {
        Spot safest = spots.get(id);
        double clearance = nearestTentacle(safest, tentacles);
        for (var alternate : alternatePickups.getOrDefault(id, List.of())) {
            double candidateClearance = nearestTentacle(alternate, tentacles);
            if (candidateClearance > clearance) {
                safest = alternate;
                clearance = candidateClearance;
            }
        }
        return safest;
    }

    private static double nearestTentacle(Spot spot, List<Vec3> tentacles) {
        return tentacles.stream().mapToDouble(spot::horizontalDistanceSquared).min().orElse(Double.POSITIVE_INFINITY);
    }

    public String nearestDropOff(Vec3 player, Collection<String> candidates) {
        return candidates.stream()
                .min(Comparator.comparingDouble(id -> dropOffs.get(id).horizontalDistanceSquared(player))).orElse(null);
    }

    public String second(String preSpot, String missing) {
        return secondSupply.getOrDefault(missing == null ? "default" : missing, secondSupply.get("default")).get(preSpot);
    }
}
