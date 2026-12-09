package dev.reenchant.client.mixin;

import dev.reenchant.client.sven.SvenSolver;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
    @Inject(method = "extractEntity", at = @At("RETURN"))
    private void reenchant$outlineSvenTarget(Entity entity, float partialTick,
                                             CallbackInfoReturnable<EntityRenderState> callback) {
        if (SvenSolver.isTarget(entity)) {
            callback.getReturnValue().outlineColor = SvenSolver.TARGET_COLOR;
        }
    }
}
