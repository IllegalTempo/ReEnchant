package dev.reenchant.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.reenchant.client.inspect.ItemInspect;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
    @Shadow private ItemStack mainHandItem;

    @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;"
                    + "Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;"
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"))
    private void reenchant$inspectItem(AbstractClientPlayer player, float partialTick, float pitch,
            InteractionHand hand, float swingProgress, ItemStack item, float equipProgress,
            PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        if (hand == InteractionHand.MAIN_HAND) {
            ItemInspect.apply(pose, item);
        }
    }

    // Filled maps use a separate renderer that submits the map and hands individually.
    @Inject(method = "renderMap", at = @At("HEAD"))
    private void reenchant$inspectMap(PoseStack pose, SubmitNodeCollector collector, int light,
            ItemStack item, CallbackInfo ci) {
        if (item == mainHandItem) {
            ItemInspect.apply(pose, item);
        }
    }
}
