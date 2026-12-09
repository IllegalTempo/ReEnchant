package dev.reenchant.client.settings.widget;

import dev.reenchant.client.ui.MenuTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.function.BooleanSupplier;

public class SettingsButton extends Button {
    private enum Style { SECONDARY, PRIMARY, NAVIGATION, TOGGLE }

    private final Style style;
    private final BooleanSupplier selected;

    public SettingsButton(int x, int y, int width, Component label, Runnable action) {
        this(x, y, width, 22, label, action, Style.SECONDARY, () -> false);
    }

    public static SettingsButton primary(int x, int y, int width, Component label, Runnable action) {
        return new SettingsButton(x, y, width, 28, label, action, Style.PRIMARY, () -> false);
    }

    public static SettingsButton navigation(int x, int y, int width, Component label,
                                            BooleanSupplier selected, Runnable action) {
        return new SettingsButton(x, y, width, 24, label, action, Style.NAVIGATION, selected);
    }

    public static SettingsButton toggle(int x, int y, int width, Component label,
                                        BooleanSupplier enabled, Runnable action) {
        return new SettingsButton(x, y, width, 28, label, action, Style.TOGGLE, enabled);
    }

    private SettingsButton(int x, int y, int width, int height, Component label, Runnable action,
                           Style style, BooleanSupplier selected) {
        super(x, y, width, height, label, button -> action.run(), DEFAULT_NARRATION);
        this.style = style;
        this.selected = selected;
    }

    @Override
    protected MutableComponent createNarrationMessage() {
        if (style == Style.TOGGLE) {
            return CommonComponents.optionStatus(getMessage(), selected.getAsBoolean());
        }
        return super.createNarrationMessage();
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        var font = Minecraft.getInstance().font;
        int x = getX();
        int y = getY();
        int textY = y + (getHeight() - 8) / 2;
        boolean highlighted = isActive() && isHoveredOrFocused();
        boolean primary = style == Style.PRIMARY;
        boolean current = style == Style.NAVIGATION && selected.getAsBoolean();
        int border = isFocused() ? MenuTheme.TEXT : highlighted || current ? MenuTheme.ACCENT : MenuTheme.BORDER;
        int background = primary ? (highlighted ? 0xFFFFDEA9 : MenuTheme.ACCENT)
                : highlighted || current ? 0xFF453352 : 0xFF2B2035;
        int labelColor = !isActive() ? 0xFFAA9CB4 : primary ? MenuTheme.INK : MenuTheme.TEXT;
        MenuTheme.frame(graphics, x, y, getWidth(), getHeight(), border, background);
        if (current) {
            graphics.fill(x + 1, y + 1, x + 3, y + getHeight() - 1, MenuTheme.ACCENT);
        }
        if (style == Style.TOGGLE) {
            boolean on = selected.getAsBoolean();
            int statusX = x + getWidth() - 33;
            graphics.fill(statusX, y + 6, x + getWidth() - 6, y + getHeight() - 6,
                    on ? MenuTheme.ACCENT : MenuTheme.FIELD);
            graphics.centeredText(font, on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF,
                    statusX + 13, textY, on ? MenuTheme.INK : MenuTheme.MUTED);
            graphics.text(font, getMessage(), x + 8, textY, labelColor, false);
        } else if (style == Style.NAVIGATION) {
            graphics.text(font, getMessage(), x + 8, textY, labelColor, false);
        } else {
            String text = getMessage().getString();
            if (font.width(text) > getWidth() - 8) {
                text = font.plainSubstrByWidth(text, Math.max(0, getWidth() - 14)) + "…";
            }
            int textX = x + (getWidth() - font.width(text)) / 2;
            graphics.text(font, text, textX, textY, labelColor, false);
        }
    }
}
