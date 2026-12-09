package dev.reenchant.client.mixin;

import dev.reenchant.client.sven.SvenSolver;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
    @Inject(method = "handleSetEntityData", at = @At("TAIL"))
    private void reenchant$observeSvenNametags(ClientboundSetEntityDataPacket packet, CallbackInfo callback) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(packet.id()) instanceof ArmorStand stand) {
            SvenSolver.onArmorStandUpdate(stand);
        }
    }

    @Inject(method = "handleParticleEvent", at = @At("RETURN"))
    private void reenchant$observeSvenParticles(ClientboundLevelParticlesPacket packet, CallbackInfo callback) {
        SvenSolver.onParticles(packet);
    }
}
