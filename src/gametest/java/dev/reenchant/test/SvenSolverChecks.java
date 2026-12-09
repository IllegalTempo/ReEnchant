package dev.reenchant.test;

import dev.reenchant.client.settings.ReEnchantSettings;
import dev.reenchant.client.settings.SettingsPage;
import dev.reenchant.client.sven.SvenSolver;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

final class SvenSolverChecks {
    private SvenSolverChecks() {}

    static void run(ClientGameTestContext context, TestSingleplayerContext world) {
        context.setScreen(() -> new SettingsPage(null));
        context.clickScreenButton("Slayers");
        context.clickScreenButton("Sven T5 Solver");
        context.clickScreenButton("Draw Line to Target");
        context.runOnClient(client -> {
            check(ReEnchantSettings.svenSolverEnabled(), "The Sven solver should be enabled");
            check(!ReEnchantSettings.svenTracerEnabled(), "The tracer should toggle independently");
            client.gui.screen().onClose();
        });

        var fixture = new Fight();
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var level = (ServerLevel) player.level();
            var scoreboard = level.getScoreboard();
            fixture.sidebar = scoreboard.addObjective("sven_test", ObjectiveCriteria.DUMMY,
                    Component.literal("SKYBLOCK"), ObjectiveCriteria.RenderType.INTEGER, false, null);
            var tierTeam = scoreboard.addPlayerTeam("sven_tier");
            tierTeam.setPlayerPrefix(Component.literal("Packmaster "));
            tierTeam.setPlayerSuffix(Component.literal("Soul V"));
            scoreboard.addPlayerToTeam("tier_line", tierTeam);
            scoreboard.getOrCreatePlayerScore(ScoreHolder.forNameOnly("tier_line"), fixture.sidebar).set(2);
            scoreboard.setDisplayObjective(DisplaySlot.SIDEBAR, fixture.sidebar);

            String owner = "[VIP] " + player.getGameProfile().name() + "'s SLAYER BOSS";
            Vec3 origin = player.position();
            var bossPosition = origin.add(0, 0, 5);
            var warriorPosition = origin.add(3, 0, 5);
            var rangerPosition = origin.add(-3, 0, 5);
            var howlingPosition = origin.add(0, 0, 8);
            var explosivePosition = origin.add(0, 0, 2);
            fixture.bossPosition = bossPosition;
            fixture.boss = wolf(level, bossPosition);
            fixture.warrior = wolf(level, warriorPosition);
            fixture.ranger = wolf(level, rangerPosition);
            fixture.howling = wolf(level, howlingPosition);
            fixture.howling.setGlowingTag(true);
            fixture.explosive = wolf(level, explosivePosition);
            fixture.bossTag = stand(level, bossPosition.add(0, 1, 0), "Packmaster Soul 30M");
            stand(level, bossPosition.add(0, 1.3, 0), owner);
            stand(level, warriorPosition.add(0, 1, 0), "Warrior Wolf 8M");
            stand(level, warriorPosition.add(0, 1.3, 0), owner);
            stand(level, rangerPosition.add(0, 1, 0), "Ranger Wolf 8M");
            stand(level, rangerPosition.add(0, 1.3, 0), owner);
            stand(level, howlingPosition.add(0, 1, 0), "Howling Wolf 8M");
            stand(level, explosivePosition.add(0.42, 1.9, 0), "Explosive Wolf 8M");
            stand(level, explosivePosition.add(0.42, 2.3, 0), "§6" + owner);
        });

        context.waitFor(client -> SvenSolver.isTarget(client.level.getEntity(fixture.boss.getId())));
        context.runOnClient(client -> {
            var target = client.level.getEntity(fixture.boss.getId());
            var renderState = client.levelRenderer.entityRenderDispatcher().extractEntity(target, 1);
            check(renderState.outlineColor == SvenSolver.TARGET_COLOR, "The Sven target should have an outline");
        });

        world.getServer().runOnServer(server -> {
            fixture.boss.setInvisible(true);
            fixture.bossTag.teleportTo(fixture.warrior.getX(), fixture.bossTag.getY(), fixture.warrior.getZ());
        });
        context.waitFor(client -> SvenSolver.isTarget(client.level.getEntity(fixture.warrior.getId())));

        world.getServer().runOnServer(server -> {
            fixture.warrior.setHealth(1);
            Wolf ranger = fixture.ranger;
            server.getPlayerList().getPlayers().getFirst().connection.send(new ClientboundLevelParticlesPacket(
                    ParticleTypes.SOUL, false, false, ranger.getX(), ranger.getY() + 0.5, ranger.getZ(), 0, 0, 0, 0, 2));
        });
        context.waitFor(client -> SvenSolver.isTarget(client.level.getEntity(fixture.ranger.getId())));
        context.waitTicks(12);
        context.runOnClient(client -> check(SvenSolver.isTarget(client.level.getEntity(fixture.ranger.getId())),
                "A confirmed chief should stay marked between possession cues"));

        world.getServer().runOnServer(server -> {
            fixture.ranger.setHealth(1);
            fixture.boss.discard();
            moveBossTag(fixture, fixture.howling.position());
        });
        context.waitFor(client -> SvenSolver.isTarget(client.level.getEntity(fixture.howling.getId())));

        world.getServer().runOnServer(server -> {
            fixture.howling.setHealth(1);
            moveBossTag(fixture, fixture.explosive.position());
        });
        context.waitFor(client -> SvenSolver.isTarget(client.level.getEntity(fixture.explosive.getId())));

        world.getServer().runOnServer(server -> {
            fixture.boss = wolf(server.overworld(), fixture.bossPosition);
            moveBossTag(fixture, fixture.bossPosition);
        });
        context.waitFor(client -> SvenSolver.isTarget(client.level.getEntity(fixture.boss.getId())));
        world.getServer().runOnServer(server ->
                server.overworld().getScoreboard().setDisplayObjective(DisplaySlot.SIDEBAR, null));
        context.waitTicks(5);
        context.runOnClient(client -> {
            check(SvenSolver.isTarget(client.level.getEntity(fixture.boss.getId())),
                    "A temporary sidebar refresh should not clear an active fight");
            ClientReceiveMessageEvents.GAME.invoker().onReceiveGameMessage(
                    Component.literal("NICE! SLAYER BOSS SLAIN!"), false);
        });
        context.waitFor(client -> !SvenSolver.isTarget(client.level.getEntity(fixture.boss.getId())));
        context.runOnClient(client -> {
            ReEnchantSettings.setSvenSolverEnabled(false);
            ReEnchantSettings.setSvenTracerEnabled(true);
        });
    }

    private static void moveBossTag(Fight fixture, Vec3 position) {
        fixture.bossTag.teleportTo(position.x, fixture.bossTag.getY(), position.z);
    }

    private static Wolf wolf(ServerLevel level, Vec3 position) {
        var wolf = EntityTypes.WOLF.create(level, EntitySpawnReason.COMMAND);
        wolf.setPos(position);
        wolf.setNoAi(true);
        wolf.setNoGravity(true);
        level.addFreshEntity(wolf);
        return wolf;
    }

    private static ArmorStand stand(ServerLevel level, Vec3 position, String name) {
        var stand = new ArmorStand(level, position.x, position.y, position.z);
        stand.setInvisible(true);
        stand.setNoGravity(true);
        stand.setCustomName(Component.literal(name));
        level.addFreshEntity(stand);
        return stand;
    }

    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }

    private static final class Fight {
        private Objective sidebar;
        private Wolf boss;
        private Wolf warrior;
        private Wolf ranger;
        private Wolf howling;
        private Wolf explosive;
        private Vec3 bossPosition;
        private ArmorStand bossTag;
    }
}
