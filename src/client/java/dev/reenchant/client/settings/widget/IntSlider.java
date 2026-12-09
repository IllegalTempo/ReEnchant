package dev.reenchant.client.settings.widget;

import dev.reenchant.client.ui.MenuTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

public final class IntSlider extends AbstractSliderButton {
    private final int min;
    private final int max;
    private final IntFunction<Component> label;
    private final IntConsumer onChange;
    private int displayedValue;

    public IntSlider(int x, int y, int width, int min, int max, int initial,
                     IntFunction<Component> label, IntConsumer onChange) {
        super(x, y, width, DEFAULT_HEIGHT, Component.empty(), normalize(initial, min, max));
        this.min = min;
        this.max = max;
        this.label = label;
        this.onChange = onChange;
        setIntValue(initial);
    }

    public void setIntValue(int value) {
        this.value = normalize(value, min, max);
        displayedValue = intValue();
        updateMessage();
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        int right = x + getWidth();
        int thumb = x + 5 + (int) Math.round(value * (getWidth() - 10));
        MenuTheme.frame(graphics, x, y, getWidth(), getHeight(),
                isHoveredOrFocused() ? MenuTheme.ACCENT : MenuTheme.BORDER, MenuTheme.FIELD);
        graphics.text(Minecraft.getInstance().font, getMessage(), x + 6, y + 3, MenuTheme.TEXT, false);
        graphics.fill(x + 5, y + 15, right - 5, y + 16, MenuTheme.BORDER);
        graphics.fill(x + 5, y + 15, thumb + 1, y + 16, MenuTheme.ACCENT);
        graphics.fill(thumb - 2, y + 13, thumb + 3, y + 18, MenuTheme.ACCENT);
    }

    @Override
    protected void updateMessage() {
        setMessage(label.apply(intValue()));
    }

    @Override
    protected void applyValue() {
        int next = intValue();
        if (displayedValue != next) {
            displayedValue = next;
            onChange.accept(next);
        }
    }

    private int intValue() {
        return (int) Math.round(min + value * (max - (double) min));
    }

    private static double normalize(int value, int min, int max) {
        if (min >= max) {
            throw new IllegalArgumentException("Slider maximum must be greater than minimum");
        }
        return (Math.clamp(value, min, max) - (double) min) / (max - (double) min);
    }
}
