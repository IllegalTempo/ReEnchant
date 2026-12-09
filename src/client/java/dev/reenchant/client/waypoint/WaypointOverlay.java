package dev.reenchant.client.waypoint;

import dev.reenchant.client.ui.MenuTheme;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.List;
import java.util.function.Supplier;

public final class WaypointOverlay {
    public record Marker(BlockPos position, Component label, boolean primary, int color, boolean saturated) {}

    public record Frame(List<Marker> markers, Component prompt) {
        public static final Frame EMPTY = new Frame(List.of(), null);
    }

    record WorldFrame(List<Marker> markers, float tick, float time) {}

    static final RenderStateDataKey<WorldFrame> WORLD_FRAME = RenderStateDataKey.create();

    private WaypointOverlay() {}

    public static void register(Identifier hudId, Supplier<Frame> source) {
        LevelExtractionEvents.END_EXTRACTION.register(context -> {
            var markers = source.get().markers();
            if (!markers.isEmpty()) {
                context.levelState().setData(WORLD_FRAME, new WorldFrame(markers,
                        context.deltaTracker().getGameTimeDeltaPartialTick(false), context.level().getGameTime() % 40L));
            }
        });
        registerHud(hudId, source);
    }

    static void registerHud(Identifier hudId, Supplier<Frame> source) {
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, hudId,
                (graphics, ticks) -> drawHud(graphics, source.get()));
    }

    private static void drawHud(GuiGraphicsExtractor graphics, Frame frame) {
        if (frame.markers().isEmpty()) return;
        var client = Minecraft.getInstance();
        if (client.level == null || client.player == null || client.gui.screen() != null) return;
        if (frame.prompt() != null) {
            caption(graphics, frame.prompt(), graphics.guiWidth() / 2, 10, MenuTheme.ACCENT);
        }
        var camera = client.gameRenderer.mainCamera();
        if (!camera.isInitialized()) return;
        var projection = camera.getViewRotationProjectionMatrix(new Matrix4f());
        for (var marker : frame.markers()) {
            Vec3 anchor = Vec3.atBottomCenterOf(marker.position()).add(0, 1.1, 0);
            Vec3 relative = anchor.subtract(camera.position());
            var clip = projection.transform(new Vector4f((float) relative.x, (float) relative.y, (float) relative.z, 1));
            drawMarker(graphics, client, marker, anchor, clip);
        }
    }

    private static void drawMarker(GuiGraphicsExtractor graphics, Minecraft client, Marker marker, Vec3 anchor,
                                   Vector4f clip) {
        int centerX = graphics.guiWidth() / 2;
        int centerY = graphics.guiHeight() / 2;
        double divisor = Math.max(0.001, Math.abs(clip.w));
        double x = clip.x / divisor * centerX;
        double y = -clip.y / divisor * centerY;
        int color = marker.color();
        int distance = (int) Math.round(client.player.position().distanceTo(anchor));
        int limitX = Math.max(10, centerX - 30);
        int limitY = Math.max(10, centerY - 30);
        if (clip.w <= 0 || Math.abs(x) > limitX || Math.abs(y) > limitY) {
            if (Math.abs(x) + Math.abs(y) < 0.01) y = 1;
            double scale = Math.max(Math.abs(x) / limitX, Math.abs(y) / limitY);
            int edgeX = centerX + (int) Math.round(x / scale);
            int edgeY = centerY + (int) Math.round(y / scale);
            arrow(graphics, edgeX, edgeY, (float) Math.atan2(y, x), color);
            if (marker.primary()) {
                double elevation = anchor.y - client.player.getY();
                String vertical = elevation > 3 ? "↑ " : elevation < -3 ? "↓ " : "";
                caption(graphics, marker.label().copy().append(" · " + vertical + distance + " m"),
                        edgeX, edgeY + 8, MenuTheme.TEXT);
            }
            return;
        }

        int screenX = centerX + (int) Math.round(x);
        int screenY = centerY + (int) Math.round(y);
        var camera = client.gameRenderer.mainCamera();
        boolean occluded = client.level.clip(new ClipContext(camera.position(), anchor, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, camera.entity())).getType() == HitResult.Type.BLOCK;
        diamond(graphics, screenX, screenY, marker.primary() ? 5 : 3, occluded ? MenuTheme.MUTED : color);
        if (marker.primary() || x * x + y * y < 900) {
            Component label = distance <= 5 ? marker.label()
                    : marker.label().copy().append(" · " + distance + " m");
            caption(graphics, label, screenX, screenY + 9, MenuTheme.TEXT);
        }
    }

    private static void diamond(GuiGraphicsExtractor graphics, int x, int y, int radius, int color) {
        for (int row = -radius; row <= radius; row++) {
            int edge = radius - Math.abs(row);
            graphics.fill(x - edge, y + row, x - edge + 1, y + row + 1, color);
            graphics.fill(x + edge, y + row, x + edge + 1, y + row + 1, color);
        }
    }

    private static void arrow(GuiGraphicsExtractor graphics, int x, int y, float angle, int color) {
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.rotate(angle);
        for (int col = -3; col <= 4; col++) {
            int half = (4 - col) / 2;
            graphics.fill(col, -half, col + 1, half + 1, color);
        }
        pose.popMatrix();
    }

    private static void caption(GuiGraphicsExtractor graphics, Component text, int x, int y, int color) {
        var font = Minecraft.getInstance().font;
        int width = font.width(text);
        int left = Math.clamp(x - width / 2, 3, Math.max(3, graphics.guiWidth() - width - 3));
        graphics.fill(left - 2, y - 1, left + width + 2, y + 9, 0xBB16101D);
        graphics.text(font, text, left, y, color, false);
    }
}
