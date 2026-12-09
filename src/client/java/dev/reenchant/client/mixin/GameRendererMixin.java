package dev.reenchant.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.reenchant.client.waypoint.WaypointWorldEffect;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Unique
    private final WaypointWorldEffect reenchant$waypointEffect = new WaypointWorldEffect();

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/LevelRenderer;render(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;"
                    + "Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;"
                    + "Lorg/joml/Matrix4fc;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V",
            shift = At.Shift.AFTER))
    private void reenchant$renderWaypointWorld(DeltaTracker ticks, CallbackInfo ci, @Local Matrix4f projection) {
        GameRenderer renderer = (GameRenderer) (Object) this;
        reenchant$waypointEffect.render(renderer, renderer.gameRenderState().levelRenderState, projection);
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void reenchant$closeWaypointEffect(CallbackInfo ci) {
        reenchant$waypointEffect.close();
    }
}
