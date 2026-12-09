package dev.reenchant.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.InputConstants;
import dev.reenchant.client.inspect.ItemInspect;
import dev.reenchant.client.keybind.CommandKeybinds;
import net.minecraft.client.KeyboardHandler;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KeyboardHandler.class)
abstract class KeyboardHandlerMixin {
    // F also defaults to Swap Item With Offhand. Consume the click before it reaches vanilla
    // when inspect handles it, including repeats from a held-down key.
    @WrapWithCondition(method = "keyPress", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/KeyMapping;click(Lcom/mojang/blaze3d/platform/InputConstants$Key;)V"))
    private boolean reenchant$inspectClick(InputConstants.Key key, @Local(argsOnly = true) int action) {
        boolean repeat = action == GLFW.GLFW_REPEAT;
        return !ItemInspect.handleKey(key, repeat) && !CommandKeybinds.handleKey(key, repeat);
    }
}
