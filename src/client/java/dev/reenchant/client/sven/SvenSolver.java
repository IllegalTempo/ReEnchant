package dev.reenchant.client.sven;

import dev.reenchant.client.render.EntityHighlighter;
import dev.reenchant.client.settings.ReEnchantSettings;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.PlayerTeam;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class SvenSolver {
    public static final int TARGET_COLOR = 0xFF43F56B;

    private static final SvenSolver SOLVER = new SvenSolver();
    private static final Pattern FORMATTING = Pattern.compile("(?i)\u00A7[0-9A-FK-OR]");
    private static final Pattern SLAYER_TIER = Pattern.compile(
            "^(Sven Packmaster|Packmaster Soul|Revenant Horror|Atoned Horror|Tarantula Broodfather|"
                    + "Voidgloom Seraph|Inferno Demonlord|Riftstalker Bloodfiend)\\s+(I|II|III|IV|V)$");
    private static final double MIN_EVIDENCE = 3;
    private static final double SWITCH_MARGIN = 2;

    private final Set<ArmorStand> updatedTags = new LinkedHashSet<>();
    private final Map<ChiefType, Chief> chiefs = new EnumMap<>(ChiefType.class);
    private final List<Vec3> soulParticles = new ArrayList<>();
    private ClientLevel level;
    private ArmorStand bossTag;
    private Wolf boss;
    private Mob target;
    private Chief possessed;
    private boolean tierFive;
    private boolean bossSlain;
    private boolean possessing;
    private int nextScan;

    private SvenSolver() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(SOLVER::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> SOLVER.changeLevel(null));
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) SOLVER.updateQuest(cleanName(message.getString()));
        });
        EntityHighlighter.register(Identifier.fromNamespaceAndPath("reenchant", "sven_target"),
                () -> isTarget(SOLVER.target) ? SOLVER.target : null, TARGET_COLOR, ReEnchantSettings::svenTracerEnabled);
    }

    public static boolean isTarget(Entity entity) {
        return entity != null && entity == SOLVER.target && entity.isAlive()
                && entity.level() == Minecraft.getInstance().level && ReEnchantSettings.svenSolverEnabled();
    }

    public static void onArmorStandUpdate(ArmorStand stand) {
        if (ReEnchantSettings.svenSolverEnabled() && stand.hasCustomName()) {
            SOLVER.updatedTags.add(stand);
        }
    }

    public static void onParticles(ClientboundLevelParticlesPacket packet) {
        if (SOLVER.tierFive && packet.getParticle().getType() == ParticleTypes.SOUL && packet.getCount() == 2) {
            SOLVER.soulParticles.add(new Vec3(packet.getX(), packet.getY(), packet.getZ()));
        }
    }

    public static Component status() {
        String bossState = SOLVER.boss == null ? SOLVER.bossTag == null ? "not found" : "nametag only"
                : SOLVER.boss.isInvisible() ? "invisible" : "visible";
        String targetName = SOLVER.possessed != null ? SOLVER.possessed.nameTag().getName().getString()
                : SOLVER.target != null ? "Packmaster" : "none";
        return Component.literal("Sven T5 | Enabled: " + ReEnchantSettings.svenSolverEnabled()
                + " | Quest: " + (SOLVER.tierFive ? "Tier V" : "not detected")
                + " | Boss: " + bossState + " | Chiefs: " + SOLVER.chiefs.size() + "/4 | Target: " + targetName);
    }

    private void tick(Minecraft client) {
        if (client.level != level) changeLevel(client.level);
        if (!ReEnchantSettings.svenSolverEnabled() || level == null || client.player == null) {
            clearFight();
            return;
        }

        updateSidebar();
        if (!tierFive || bossSlain) {
            clearFight();
            return;
        }

        if (boss != null && !boss.isAlive()) boss = null;
        if (bossTag != null && bossTag.isRemoved()) bossTag = null;
        chiefs.values().removeIf(chief -> !chief.body.isAlive() || chief.nameTag().isRemoved());

        // Metadata identifies freshly named stands. A periodic scan also handles enable-mid-fight and packet ordering.
        if (--nextScan <= 0) {
            nextScan = 10;
            updatedTags.addAll(level.getEntitiesOfClass(ArmorStand.class,
                    client.player.getBoundingBox().inflate(48), ArmorStand::hasCustomName));
        }
        String owner = client.player.getGameProfile().name();
        if (boss == null) {
            for (ArmorStand tag : updatedTags) {
                if (isCurrentTag(tag) && isBossName(tag.getName().getString()) && ownedTag(tag, owner)) {
                    bossTag = tag;
                    break;
                }
            }
            if (bossTag != null) boss = findBoss(bossTag);
        }
        for (ArmorStand tag : updatedTags) {
            if (!isCurrentTag(tag)) continue;
            ChiefType type = ChiefType.fromName(tag.getName().getString());
            if (type == null || chiefs.containsKey(type)) continue;
            boolean owned = ownedTag(tag, owner);
            Mob body = findChief(tag, owned);
            if (body != null) chiefs.put(type, new Chief(tag, body));
        }
        updatedTags.clear();

        // A tracked invisible wolf is CaribouStonks' possession signal. Keep its nametag if the body unloads.
        boolean hidden = boss != null ? boss.isInvisible() : bossTag != null;
        if (hidden != possessing) {
            possessing = hidden;
            possessed = null;
            chiefs.values().forEach(chief -> chief.evidence = 0);
        }
        if (!possessing) {
            target = boss;
            soulParticles.clear();
            return;
        }

        chiefs.values().forEach(chief -> chief.evidence *= 0.9);
        Vec3 anchor = bossTag != null ? bossTag.position() : boss.position();
        creditNearest(anchor, 1.5, 1.5, true);
        for (Vec3 particle : soulParticles) {
            creditNearest(particle, 2, 4, false);
        }
        soulParticles.clear();

        if (possessed != null && (!possessed.isEligible() || !chiefs.containsValue(possessed))) possessed = null;
        var best = chiefs.values().stream()
                .filter(chief -> chief.isEligible() && chief.evidence > MIN_EVIDENCE)
                .max(Comparator.comparingDouble(chief -> chief.evidence)).orElse(null);
        if (best != null && (possessed == null || best.evidence >= possessed.evidence + SWITCH_MARGIN)) possessed = best;
        target = possessed != null ? possessed.body : null;
    }

    private void updateSidebar() {
        var scoreboard = level.getScoreboard();
        var objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (objective == null) return;
        if (!cleanName(objective.getDisplayName().getString()).contains("SKYBLOCK")) {
            tierFive = false;
            return;
        }
        for (var entry : scoreboard.listPlayerScores(objective)) {
            var team = scoreboard.getPlayersTeam(entry.owner());
            // Hypixel can split a line across the team prefix and suffix with a dummy score holder between them.
            if (team != null && readTier(team.getPlayerPrefix().getString() + team.getPlayerSuffix().getString())) return;
            if (readTier(PlayerTeam.formatNameForTeam(team, entry.ownerName()).getString())) return;
        }
    }

    private boolean readTier(String line) {
        var match = SLAYER_TIER.matcher(cleanName(line));
        if (!match.matches()) return false;
        tierFive = isBossName(match.group(1)) && match.group(2).equals("V");
        return true;
    }

    private void updateQuest(String message) {
        switch (message) {
            case "SLAYER QUEST STARTED!" -> {
                bossSlain = false;
                clearFight();
            }
            case "NICE! SLAYER BOSS SLAIN!", "SLAYER QUEST FAILED!", "Your Slayer Quest has been cancelled!",
                 "SLAYER QUEST COMPLETE!" -> {
                bossSlain = true;
                tierFive = false;
                clearFight();
            }
        }
    }

    private boolean isCurrentTag(ArmorStand tag) {
        return tag.level() == level && !tag.isRemoved() && tag.hasCustomName();
    }

    private boolean ownedTag(ArmorStand tag, String owner) {
        if (containsUsername(tag.getName().getString(), owner)) return true;
        return !level.getEntitiesOfClass(ArmorStand.class, tag.getBoundingBox().inflate(0.1, 1.5, 0.1),
                stand -> stand != tag && stand.hasCustomName() && containsUsername(stand.getName().getString(), owner))
                .isEmpty();
    }

    private static boolean containsUsername(String rawName, String owner) {
        String name = cleanName(rawName);
        int start = name.indexOf(owner);
        while (start >= 0) {
            int end = start + owner.length();
            if ((start == 0 || !usernameCharacter(name.charAt(start - 1)))
                    && (end == name.length() || !usernameCharacter(name.charAt(end)))) return true;
            start = name.indexOf(owner, end);
        }
        return false;
    }

    private static boolean usernameCharacter(char c) {
        return c == '_' || Character.isLetterOrDigit(c);
    }

    private Wolf findBoss(ArmorStand tag) {
        return level.getEntitiesOfClass(Wolf.class, tag.getBoundingBox().inflate(0.2, 1.75, 0.2),
                        wolf -> wolf.isAlive() && !wolf.isBaby()
                                && chiefs.values().stream().noneMatch(chief -> chief.body == wolf))
                .stream().min(Comparator.<Wolf>comparingInt(wolf -> Math.abs(wolf.tickCount - tag.tickCount))
                        .thenComparingDouble(tag::distanceToSqr)).orElse(null);
    }

    private Mob findChief(ArmorStand tag, boolean owned) {
        return level.getEntitiesOfClass(Mob.class, tag.getBoundingBox().inflate(0.25, 2, 0.25),
                        body -> body != boss && body.isAlive()
                                && (owned || body instanceof Wolf && body.isCurrentlyGlowing())
                                && chiefs.values().stream().noneMatch(chief -> chief.body == body))
                .stream().min(Comparator.comparingDouble(tag::distanceToSqr)).orElse(null);
    }

    private void creditNearest(Vec3 cue, double radius, double weight, boolean horizontal) {
        double bestDistance = radius * radius;
        Chief nearest = null;
        for (Chief chief : chiefs.values()) {
            if (!chief.isEligible()) continue;
            Vec3 position = chief.body.position();
            double dx = cue.x - position.x;
            double dz = cue.z - position.z;
            double dy = horizontal ? 0 : cue.y - position.y - 0.5;
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance <= bestDistance) {
                bestDistance = distance;
                nearest = chief;
            }
        }
        if (nearest != null) nearest.evidence += weight;
    }

    private void changeLevel(ClientLevel currentLevel) {
        level = currentLevel;
        tierFive = false;
        bossSlain = false;
        clearFight();
    }

    private void clearFight() {
        bossTag = null;
        boss = null;
        target = null;
        possessed = null;
        possessing = false;
        nextScan = 0;
        updatedTags.clear();
        chiefs.clear();
        soulParticles.clear();
    }

    private static boolean isBossName(String name) {
        return name.contains("Sven Packmaster") || name.contains("Packmaster Soul");
    }

    private static String cleanName(String name) {
        return FORMATTING.matcher(name).replaceAll("").replace('\u00A0', ' ').strip();
    }

    private enum ChiefType {
        WARRIOR("Warrior Wolf"), RANGER("Ranger Wolf"), HOWLING("Howling Wolf"), EXPLOSIVE("Explosive Wolf");

        private static final ChiefType[] TYPES = values();
        private final String name;

        ChiefType(String name) {
            this.name = name;
        }

        private static ChiefType fromName(String name) {
            for (ChiefType type : TYPES) {
                if (name.contains(type.name)) return type;
            }
            return null;
        }
    }

    private static final class Chief {
        private final ArmorStand tag;
        private final Mob body;
        private double evidence;

        private Chief(ArmorStand tag, Mob body) {
            this.tag = tag;
            this.body = body;
        }

        private ArmorStand nameTag() {
            return tag;
        }

        private boolean isEligible() {
            return body.isAlive() && body.getHealth() > 1;
        }
    }
}
