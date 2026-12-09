package dev.reenchant.client.kuudra;

import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public final class KuudraRun {
    private enum Phase { WAITING, CHOOSING, SUPPLIES, FINISHED }

    private static final String ELLE = "[NPC] Elle: ";
    static final String PICKUP = "You retrieved some of Elle's supplies from the Lava!";
    private static final Pattern RECOVERED = Pattern.compile(
            "(?:\\[[^]]*]\\s*)?(\\w{1,16}) recovered one of Elle's supplies! \\(\\d+/\\d+\\)");
    private static final Pattern DROPPED = Pattern.compile(
            "(?:\\[[^]]*]\\s*)?(\\w{1,16}) dropped Elle's supplies back into the lava! Oops!");
    private static final Pattern MISSING = Pattern.compile(
            "^Party > (?:\\[[^]]*]\\s*)?\\w{1,16}:\\s*No\\s*(Triangle|Tri|Equals|EQ|Slash|X\\s*Cannon|XC|X|Square|Shop)[!.]?$",
            Pattern.CASE_INSENSITIVE);

    private final KuudraRoutes routes;
    private Phase phase = Phase.WAITING;
    private String preSpot;
    private String missing;
    private final Set<String> collected = new HashSet<>();
    private final Set<String> filledPads = new HashSet<>();
    private String carriedSpot;
    private int surveyTicks;

    public KuudraRun(KuudraRoutes routes) {
        this.routes = routes;
    }

    public void enter() {
        if (phase == Phase.WAITING) phase = Phase.CHOOSING;
    }

    public void reset() {
        phase = Phase.WAITING;
        preSpot = null;
        missing = null;
        collected.clear();
        filledPads.clear();
        carriedSpot = null;
        surveyTicks = 0;
    }

    public void updatePosition(Vec3 player) {
        if (phase != Phase.CHOOSING) return;
        String nearest = routes.nearest(player, routes.preSpots());
        if (routes.spots().get(nearest).horizontalDistanceSquared(player) <= 144) preSpot = nearest;
    }

    public void message(String text, String playerName, Vec3 player, String nearbyCrate) {
        if (text.startsWith(ELLE)) {
            elle(text.substring(ELLE.length()), player);
            return;
        }
        if (phase != Phase.SUPPLIES) return;
        var report = MISSING.matcher(text);
        if (report.matches()) {
            missing = switch (report.group(1).toLowerCase(Locale.ROOT).replaceAll("\\s+", "")) {
                case "triangle" -> "tri";
                case "eq" -> "equals";
                case "xcannon", "xc" -> "x_cannon";
                default -> report.group(1).toLowerCase(Locale.ROOT);
            };
        } else if (text.equals(PICKUP) && carriedSpot == null) {
            var available = remainingSpots();
            if (!available.isEmpty()) {
                carriedSpot = nearbyCrate != null && available.contains(nearbyCrate)
                        ? nearbyCrate : routes.nearest(player, available);
                collected.add(carriedSpot);
            }
        } else if (carriedSpot != null && fromPlayer(RECOVERED, text, playerName)) {
            String placed = routes.nearestDropOff(player, routes.dropOffs().keySet());
            if (placed == null || routes.dropOffs().get(placed).horizontalDistanceSquared(player) > 25) {
                placed = deliveryPad(player);
            }
            if (placed != null) filledPads.add(placed);
            carriedSpot = null;
        } else if (carriedSpot != null && (fromPlayer(DROPPED, text, playerName)
                || text.equals("You moved and the Chest slipped out of your hands!"))) {
            collected.remove(carriedSpot);
            carriedSpot = null;
        }
    }

    private static boolean fromPlayer(Pattern pattern, String text, String playerName) {
        var match = pattern.matcher(text);
        return match.matches() && match.group(1).equalsIgnoreCase(playerName);
    }

    private void elle(String text, Vec3 player) {
        if (text.startsWith("OMG! Great work collecting my supplies!")
                || text.startsWith("It's time to build the Ballista")
                || text.startsWith("Phew! The Ballista is finally ready!")) {
            phase = Phase.FINISHED;
        } else if (phase == Phase.CHOOSING && (text.equals("Not again!") || text.equals("Uh oh.")
                || text.startsWith("ARGH! All of the supplies fell into the lava!")
                || text.startsWith("Use your Lava Fishing Rods to pull them closer"))) {
            updatePosition(player);
            if (preSpot == null) preSpot = routes.nearest(player, routes.preSpots());
            phase = Phase.SUPPLIES;
            surveyTicks = 100;
        }
    }

    public boolean shouldSurvey() {
        return suppliesActive() && collected.isEmpty()
                && missing == null && surveyTicks > 0 && --surveyTicks % 5 == 0;
    }

    public String observeCrates(Set<String> seen) {
        // A partial view of the arena cannot identify the absent spawn.
        if (!suppliesActive() || missing != null || !collected.isEmpty()
                || seen.size() != routes.spots().size() - 1 || !routes.spots().keySet().containsAll(seen)) return null;
        for (String spot : routes.spots().keySet()) {
            if (!seen.contains(spot)) {
                missing = spot;
                return switch (spot) {
                    case "tri" -> "No Triangle!";
                    case "equals" -> "No Equals!";
                    case "slash" -> "No Slash!";
                    case "x" -> "No X!";
                    case "shop" -> "No Shop!";
                    case "square" -> "No Square!";
                    case "x_cannon" -> "No X Cannon!";
                    default -> null;
                };
            }
        }
        return null;
    }

    public boolean suppliesActive() {
        return phase == Phase.SUPPLIES;
    }

    public void observeDropOff(Vec3 position) {
        var pad = routes.nearestDropOff(position, routes.dropOffs().keySet());
        if (pad != null && routes.dropOffs().get(pad).horizontalDistanceSquared(position) <= 2.25) {
            filledPads.add(pad);
        }
    }

    public String deliveryPad(Vec3 from) {
        if (!suppliesActive() || carriedSpot == null) return null;
        if (openPad(carriedSpot)) return carriedSpot;
        if (openPad(missing)) return missing;
        var open = routes.dropOffs().keySet().stream().filter(this::openPad).toList();
        return routes.nearestDropOff(from, open);
    }

    private boolean openPad(String id) {
        return id != null && routes.dropOffs().containsKey(id) && !filledPads.contains(id);
    }

    public boolean choosing() {
        return phase == Phase.CHOOSING;
    }

    public String focusedSpot() {
        if (choosing()) return preSpot;
        if (!guidingPickup()) return null;
        if (collected.isEmpty() && !preSpot.equals(missing)) return preSpot;
        return routes.second(preSpot, missing);
    }

    public boolean guidingPickup() {
        return suppliesActive() && carriedSpot == null && collected.size() < 2;
    }

    public boolean seekingSecondCrate() {
        return guidingPickup() && collected.size() == 1;
    }

    public List<String> visibleSpots(Vec3 player) {
        if (choosing()) return routes.preSpots();
        if (!suppliesActive() || carriedSpot != null) return List.of();
        var remaining = remainingSpots();
        if (collected.size() >= 2 || remaining.isEmpty()) return remaining;
        var focus = focusedSpot();
        return List.of(focus != null && remaining.contains(focus) ? focus : routes.nearest(player, remaining));
    }

    private List<String> remainingSpots() {
        return routes.spots().keySet().stream()
                .filter(id -> !collected.contains(id) && !id.equals(missing)).toList();
    }
}
