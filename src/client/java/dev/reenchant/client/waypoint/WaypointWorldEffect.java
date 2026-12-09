package dev.reenchant.client.waypoint;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.lwjgl.system.MemoryStack;

import java.util.Optional;

public final class WaypointWorldEffect implements AutoCloseable {
    private static final int MAX_WAYPOINTS = 32;
    private static final int UNIFORM_BYTES = 80 + 16 * MAX_WAYPOINTS;
    private static final Identifier SHADER = Identifier.fromNamespaceAndPath("reenchant", "core/waypoint_color");
    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withLocation(SHADER)
            .withVertexShader("core/screenquad")
            .withFragmentShader(SHADER)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .withBindGroupLayout(BindGroupLayout.builder()
                    .withSampler("SceneColor")
                    .withSampler("SceneDepth")
                    .withUniform("WaypointFocus", UniformType.UNIFORM_BUFFER)
                    .build())
            .build();

    private final SubmitNodeStorage beamSubmits = new SubmitNodeStorage();
    private TextureTarget colorCopy;
    private GpuBuffer uniforms;

    public void render(GameRenderer renderer, LevelRenderState level, Matrix4fc projection) {
        var frame = level.getData(WaypointOverlay.WORLD_FRAME);
        if (frame == null) return;
        var camera = level.cameraRenderState;
        var target = renderer.mainRenderTarget();
        if (target.getDepthTextureView() != null) {
            var unproject = new Matrix4f(projection).mul(camera.viewRotationMatrix).invert();
            apply(target, frame, camera.pos, unproject);
        }
        drawBeams(renderer, frame, camera.pos, camera.viewRotationMatrix);
    }

    private void apply(RenderTarget target, WaypointOverlay.WorldFrame frame, Vec3 camera, Matrix4fc unproject) {
        var device = RenderSystem.getDevice();
        if (colorCopy == null) {
            colorCopy = new TextureTarget("ReEnchant world color copy", target.width, target.height,
                    false, target.getColorTexture().getFormat());
            uniforms = device.createBuffer(() -> "ReEnchant waypoint focus",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, UNIFORM_BYTES);
        } else if (colorCopy.width != target.width || colorCopy.height != target.height) {
            colorCopy.resize(target.width, target.height);
        }

        var encoder = device.createCommandEncoder();
        encoder.copyTextureToTexture(target.getColorTexture(), colorCopy.getColorTexture(),
                0, 0, 0, 0, 0, target.width, target.height);
        var saturated = frame.markers().stream()
                .filter(WaypointOverlay.Marker::saturated).limit(MAX_WAYPOINTS).toList();
        int count = saturated.size();
        try (var stack = MemoryStack.stackPush()) {
            var data = Std140Builder.onStack(stack, UNIFORM_BYTES).putMat4f(unproject)
                    .putIVec4(count, device.getDeviceInfo().isZZeroToOne() ? 1 : 0, 0, 0);
            for (var marker : saturated) {
                var pos = Vec3.atBottomCenterOf(marker.position()).subtract(camera);
                data.putVec4((float) pos.x, (float) pos.y, (float) pos.z, 0);
            }
            encoder.writeToBuffer(uniforms.slice(0, 80 + 16L * count), data.get());
        }

        var sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        try (var pass = encoder.createRenderPass(() -> "ReEnchant waypoint color", target.getColorTextureView(), Optional.empty())) {
            pass.setPipeline(PIPELINE);
            pass.bindTexture("SceneColor", colorCopy.getColorTextureView(), sampler);
            pass.bindTexture("SceneDepth", target.getDepthTextureView(), sampler);
            pass.setUniform("WaypointFocus", uniforms);
            pass.draw(3, 1, 0, 0);
        }
    }

    private void drawBeams(GameRenderer renderer, WaypointOverlay.WorldFrame frame, Vec3 camera, Matrix4fc view) {
        var pose = new PoseStack();
        for (var marker : frame.markers()) {
            var pos = marker.position();
            pose.pushPose();
            pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
            BeaconRenderer.submitBeaconBeam(pose, beamSubmits, BeaconRenderer.BEAM_LOCATION,
                    frame.tick(), frame.time(), 0, 96, marker.color(),
                    marker.primary() ? 0.16f : 0.10f, marker.primary() ? 0.22f : 0.15f);
            pose.popPose();
        }

        var modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        try {
            modelView.mul(view);
            renderer.featureRenderDispatcher().renderAllFeatures(beamSubmits);
        } finally {
            modelView.popMatrix();
        }
    }

    @Override
    public void close() {
        if (colorCopy != null) colorCopy.destroyBuffers();
        if (uniforms != null) uniforms.close();
    }
}
