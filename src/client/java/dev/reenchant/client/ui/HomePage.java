package dev.reenchant.client.ui;

import dev.reenchant.client.settings.SettingsPage;
import dev.reenchant.client.settings.widget.SettingsButton;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public final class HomePage extends Page {
    public HomePage() {
        super(BRAND, null, 296, 154);
    }

    @Override
    protected void buildPage() {
        int buttonWidth = Math.min(148, panelWidth - 32);
        addRenderableWidget(SettingsButton.primary((width - buttonWidth) / 2, top + 101, buttonWidth,
                Component.translatable("screen.reenchant.settings"), () -> open(new SettingsPage(this))));
    }

    @Override
    protected void drawPage(GuiGraphicsExtractor graphics) {
        int center = width / 2;
        for (int y = -13; y <= 13; y++) {
            int half = 13 - Math.abs(y);
            graphics.fill(center - half, top + 38 + y, center + half + 1, top + 39 + y, MenuTheme.ACCENT);
        }
        for (int y = -10; y <= 10; y++) {
            int half = 10 - Math.abs(y);
            graphics.fill(center - half, top + 38 + y, center + half + 1, top + 39 + y, MenuTheme.PANEL);
        }
        graphics.fill(center - 1, top + 35, center + 2, top + 42, MenuTheme.ACCENT);
        graphics.fill(center - 3, top + 37, center + 4, top + 40, MenuTheme.ACCENT);
        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate(center, top + 65);
            graphics.pose().scale(2f, 2f);
            graphics.centeredText(font, title, 0, 0, MenuTheme.TEXT);
        } finally {
            graphics.pose().popMatrix();
        }
    }
}
