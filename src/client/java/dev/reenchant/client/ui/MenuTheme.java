package dev.reenchant.client.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class MenuTheme {
    public static final int TEXT = 0xFFF6EDF9;
    public static final int MUTED = 0xFFC4B5CE;
    public static final int BORDER = 0xFF54445D;
    public static final int PANEL = 0xFF20182A;
    public static final int FIELD = 0xFF16101D;
    public static final int ACCENT = 0xFFF4C98A;
    public static final int INK = 0xFF2B1B10;

    private MenuTheme() {}

    public static void frame(GuiGraphicsExtractor graphics, int x, int y, int width, int height,
                             int border, int background) {
        graphics.fill(x, y, x + width, y + height, border);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, background);
    }
}
