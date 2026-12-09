package dev.reenchant.client.settings.widget;

import dev.reenchant.client.ui.MenuTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

public final class InputField extends EditBox {
    public InputField(Font font, int x, int y, int width, Component label, int maxLength,
                      String initial, Consumer<String> onChange) {
        super(font, x + 6, y + 6, width - 12, 14, label);
        setBordered(false);
        setTextShadow(false);
        setMaxLength(maxLength);
        setValue(initial);
        setResponder(onChange);
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        MenuTheme.frame(graphics, getX() - 6, getY() - 6, getWidth() + 12, 20,
                isHoveredOrFocused() ? MenuTheme.ACCENT : MenuTheme.BORDER, MenuTheme.FIELD);
        super.extractWidgetRenderState(graphics, mouseX, mouseY, partialTick);
    }
}
