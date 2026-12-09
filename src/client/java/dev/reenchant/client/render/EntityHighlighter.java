package dev.reenchant.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

public final class EntityHighlighter {
    private static final double TIP_CLEARANCE = 0.35;
    // Arrow dimensions are in blocks, with the origin at the tip.
    private static final float HEAD_HEIGHT = 0.35f;
    private static final float HEAD_HALF_WIDTH = 0.29f;
    private static final float SHAFT_HEIGHT = 0.84f;
    private static final float SHAFT_HALF_WIDTH = 0.105f;
    private static final int[] CORNER_X = {-1, 1, 1, -1};
    private static final int[] CORNER_Z = {-1, -1, 1, 1};
    private static final float[] FACE_BRIGHTNESS = {0.78f, 0.62f, 0.95f, 0.86f};

    private EntityHighlighter() {}

    /** Draws a world-space arrow above the supplied entity and an optional crosshair tracer. */
    public static void register(Identifier id, Supplier<? extends Entity> target, int color, BooleanSupplier showLine) {
        RenderStateDataKey<Vec3> arrow = RenderStateDataKey.create();
        LevelExtractionEvents.END_EXTRACTION.register(context -> {
            Entity entity = target.get();
            if (entity != null && entity.isAlive() && entity.level() == context.level()) {
                context.levelState().setData(arrow, arrowTip(entity, context.deltaTracker()));
            }
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            Vec3 tip = context.levelState().getData(arrow);
            if (tip == null) return;

            Vec3 relative = tip.subtract(context.levelState().cameraRenderState.pos);
            var pose = context.poseStack();
            pose.pushPose();
            pose.translate(relative.x, relative.y, relative.z);
            pose.mulPose(Axis.YP.rotationDegrees(22.5f));
            context.submitNodeCollector().submitCustomGeometry(pose, RenderTypes.debugQuads(),
                    (arrowPose, vertices) -> drawArrow(arrowPose, vertices, color));
            pose.popPose();
        });
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, id, (graphics, ticks) -> {
            if (showLine.getAsBoolean()) drawTracer(graphics, ticks, target.get(), color);
        });
    }

    private static Vec3 arrowTip(Entity entity, DeltaTracker ticks) {
        return entity.getPosition(ticks.getGameTimeDeltaPartialTick(false))
                .add(0, entity.getBbHeight() + TIP_CLEARANCE, 0);
    }

    private static void drawArrow(PoseStack.Pose pose, VertexConsumer vertices, int color) {
        for (int face = 0; face < 4; face++) {
            int next = (face + 1) % 4;
            int shade = ARGB.scaleRGB(color, FACE_BRIGHTNESS[face]);

            // The head uses one triangle per face, with a repeated tip for the quad index buffer.
            vertices.addVertex(pose, 0, 0, 0).setColor(shade);
            corner(pose, vertices, face, HEAD_HEIGHT, HEAD_HALF_WIDTH, shade);
            corner(pose, vertices, next, HEAD_HEIGHT, HEAD_HALF_WIDTH, shade);
            vertices.addVertex(pose, 0, 0, 0).setColor(shade);

            corner(pose, vertices, face, HEAD_HEIGHT, SHAFT_HALF_WIDTH, shade);
            corner(pose, vertices, face, SHAFT_HEIGHT, SHAFT_HALF_WIDTH, shade);
            corner(pose, vertices, next, SHAFT_HEIGHT, SHAFT_HALF_WIDTH, shade);
            corner(pose, vertices, next, HEAD_HEIGHT, SHAFT_HALF_WIDTH, shade);
        }
        for (int index = 3; index >= 0; index--) {
            corner(pose, vertices, index, SHAFT_HEIGHT, SHAFT_HALF_WIDTH, color);
        }
        for (int index = 3; index >= 0; index--) {
            corner(pose, vertices, index, HEAD_HEIGHT, HEAD_HALF_WIDTH, color);
        }
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer vertices, int index,
                               float height, float radius, int color) {
        vertices.addVertex(pose, CORNER_X[index] * radius, height, CORNER_Z[index] * radius).setColor(color);
    }

    private static void drawTracer(GuiGraphicsExtractor graphics, DeltaTracker ticks, Entity entity, int color) {
        if (entity == null || !entity.isAlive()) return;
        var client = Minecraft.getInstance();
        if (client.level != entity.level() || client.gui.screen() != null) return;

        var camera = client.gameRenderer.mainCamera();
        if (!camera.isInitialized()) return;

        Vec3 relative = arrowTip(entity, ticks).subtract(camera.position());
        var clip = camera.getViewRotationProjectionMatrix(new Matrix4f())
                .transform(new Vector4f((float) relative.x, (float) relative.y, (float) relative.z, 1));
        int centerX = graphics.guiWidth() / 2;
        int centerY = graphics.guiHeight() / 2;
        float depth = Math.max(0.001f, Math.abs(clip.w));
        float dx = clip.x / depth * centerX;
        float dy = -clip.y / depth * centerY;
        int limitX = Math.max(1, centerX - 13);
        int limitY = Math.max(1, centerY - 13);
        if (clip.w <= 0.001 || Math.abs(dx) > limitX || Math.abs(dy) > limitY) {
            if (Math.abs(dx) + Math.abs(dy) < 0.01) dx = 1;
            float edge = Math.max(Math.abs(dx) / limitX, Math.abs(dy) / limitY);
            dx /= edge;
            dy /= edge;
        }
        int length = (int) Math.hypot(dx, dy);
        if (length <= 8) return;

        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(centerX, centerY);
        pose.rotate((float) Math.atan2(dy, dx));
        graphics.fill(8, -1, length, 1, color);
        pose.popMatrix();
    }
}
