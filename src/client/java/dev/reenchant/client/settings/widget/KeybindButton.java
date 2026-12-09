package dev.reenchant.client.settings.widget;

import com.mojang.blaze3d.platform.InputConstants;
import dev.reenchant.client.ui.Page;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.function.Consumer;
import java.util.function.Supplier;

public final class KeybindButton extends SettingsButton {
    private final Component actionLabel;
    private final Supplier<InputConstants.Key> key;

    public KeybindButton(Page page, int x, int y, int width, Component actionLabel,
                         Supplier<InputConstants.Key> key, Consumer<InputConstants.Key> onChange) {
        super(x, y, width, Component.empty(), () -> page.listenForKey(onChange));
        this.actionLabel = actionLabel;
        this.key = key;
    }

    @Override
    public Component getMessage() {
        var current = key.get();
        return current.equals(InputConstants.UNKNOWN)
                ? Component.translatable("screen.reenchant.bindings.unbound")
                : current.getDisplayName();
    }

    @Override
    protected MutableComponent createNarrationMessage() {
        return CommonComponents.optionNameValue(actionLabel, getMessage());
    }
}
