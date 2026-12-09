package dev.reenchant.client.inspect;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.AnimationProcessor;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.LoopType;
import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.constant.DataTickets;
import com.geckolib.model.DefaultedItemGeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.util.GeckoLibUtil;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.reenchant.client.settings.ReEnchantSettings;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;

import java.util.Optional;

public final class ItemInspect {
    private static final String ITEM_BONE = "held_item";
    private static final RawAnimation INSPECT_ANIMATION =
            RawAnimation.begin().then("animation.reenchant.inspect", LoopType.PLAY_ONCE);
    private static final DefaultedItemGeoModel<Playback> RIG =
            new DefaultedItemGeoModel<>(Identifier.fromNamespaceAndPath("reenchant", "inspect"));

    private static Playback playback;
    private static KeyMapping inspectKey;

    private ItemInspect() {}

    public static void register() {
        var category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("reenchant", "controls"));
        inspectKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.reenchant.inspect", GLFW.GLFW_KEY_F, category));
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            if (ReEnchantSettings.inspectKeyMigrated()) return;

            if (inspectKey.matches(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_V))) {
                inspectKey.setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_F));
                KeyMapping.resetMapping();
                client.options.save();
            }
            ReEnchantSettings.markInspectKeyMigrated();
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (playback != null && !isPlaying(client, client.player)) {
                playback = null;
            }
        });
    }

    public static boolean handleKey(InputConstants.Key key, boolean repeat) {
        if (inspectKey == null || !inspectKey.matches(key)) return false;

        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (!canInspect(client, player)) return false;
        if (repeat) return true;

        playback = new Playback(player);
        return true;
    }

    public static InputConstants.Key boundKey() {
        return KeyMappingHelper.getBoundKeyOf(inspectKey);
    }

    public static void setBoundKey(InputConstants.Key key) {
        inspectKey.setKey(key);
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
    }

    public static void apply(PoseStack pose, ItemStack renderedItem) {
        if (playback == null) return;
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (!isPlaying(client, player) || !ItemStack.isSameItemSameComponents(renderedItem, playback.item)) {
            return;
        }

        GeoRenderState state = playback.renderState;
        var bone = RIG.getBakedModel(RIG.getModelResource(state)).getBone(ITEM_BONE);
        if (bone.isEmpty()) {
            playback = null;
            return;
        }

        float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        state.addGeckolibData(DataTickets.PARTIAL_TICK, partialTick);
        state.addGeckolibData(DataTickets.TICK, player.tickCount + (double) partialTick);
        AnimationProcessor.extractControllerStates(playback, state, RIG);
        var states = state.getGeckolibData(DataTickets.ANIMATION_CONTROLLER_STATES);
        var controller = playback.controller;
        if (states.length == 0 || controller.getCurrentTimelineTime() >= controller.getTimeline().lastAnimationEndTime()) {
            playback = null;
            return;
        }

        BoneSnapshot snapshot = BoneSnapshot.create(bone.get());
        Optional<BoneSnapshot> itemSnapshot = Optional.of(snapshot);
        AnimationProcessor.createBoneSnapshots(states[0], name -> ITEM_BONE.equals(name) ? itemSnapshot : Optional.empty());
        applyPose(pose, snapshot, player.getMainArm() == HumanoidArm.LEFT);
    }

    private static void applyPose(PoseStack pose, BoneSnapshot snapshot, boolean leftHanded) {
        // Convert the animated bone from GeckoLib model space to the held item's pose.
        float sign = leftHanded ? -1 : 1;
        pose.translate(-sign * snapshot.getTranslateX() / 16f,
                snapshot.getTranslateY() / 16f, snapshot.getTranslateZ() / 16f);
        pose.mulPose(new Quaternionf().rotationZYX(
                sign * snapshot.getRotZ(), sign * snapshot.getRotY(), snapshot.getRotX()));
        snapshot.scale(pose);
    }

    private static boolean isPlaying(Minecraft client, LocalPlayer player) {
        return playback.player == player && canInspect(client, player)
                && player.getInventory().getSelectedSlot() == playback.slot
                && ItemStack.isSameItemSameComponents(player.getMainHandItem(), playback.item)
                && !playback.controller.hasAnimationFinished();
    }

    private static boolean canInspect(Minecraft client, LocalPlayer player) {
        return ReEnchantSettings.inspectEnabled() && player != null && player.isAlive()
                && !player.isSpectator() && client.gui.screen() == null
                && client.options.getCameraType().isFirstPerson()
                && !player.isUsingItem() && !player.swinging && !player.getMainHandItem().isEmpty();
    }

    private static final class Playback implements GeoAnimatable {
        private final LocalPlayer player;
        private final int slot;
        private final ItemStack item;
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private final GeoRenderState renderState = new GeoRenderState.Impl();
        private final AnimationController<Playback> controller =
                new AnimationController<>("inspect", 0, test -> test.setAndContinue(INSPECT_ANIMATION));

        private Playback(LocalPlayer player) {
            this.player = player;
            this.slot = player.getInventory().getSelectedSlot();
            this.item = player.getMainHandItem().copy();
            this.renderState.addGeckolibData(DataTickets.ANIMATABLE_MANAGER, cache.getManagerForId(0));
        }

        @Override
        public void registerControllers(ControllerRegistrar controllers) {
            controllers.add(controller);
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }
    }
}
