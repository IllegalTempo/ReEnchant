package dev.reenchant.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.platform.InputConstants;
import dev.reenchant.client.inspect.ItemInspect;
import dev.reenchant.client.keybind.CommandKeybinds;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @WrapWithCondition(method = "onButton", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/KeyMapping;click(Lcom/mojang/blaze3d/platform/InputConstants$Key;)V"))
    private boolean reenchant$inspectClick(InputConstants.Key key) {
        return !ItemInspect.handleKey(key, false) && !CommandKeybinds.handleKey(key, false);
    }
}
