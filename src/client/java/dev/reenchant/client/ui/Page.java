package dev.reenchant.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

public abstract class Page extends Screen {
    protected static final Component BRAND = Component.translatable("screen.reenchant.title");

    private final Page parent;
    private final int preferredWidth;
    private Consumer<InputConstants.Key> keyCapture;
    protected final int panelHeight;
    protected int panelWidth;
    protected int left;
    protected int top;

    protected Page(Component title, Page parent, int preferredWidth, int panelHeight) {
        super(title);
        this.parent = parent;
        this.preferredWidth = preferredWidth;
        this.panelHeight = panelHeight;
    }

    @Override
    protected final void init() {
        panelWidth = Math.min(preferredWidth, width - 16);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        buildPage();
    }

    protected abstract void buildPage();

    protected abstract void drawPage(GuiGraphicsExtractor graphics);

    protected final void open(Page page) {
        minecraft.gui.setScreen(page);
    }

    public final void listenForKey(Consumer<InputConstants.Key> onKey) {
        keyCapture = onKey;
        minecraft.getNarrator().saySystemNow(Component.translatable("screen.reenchant.bindings.listen"));
    }

    @Override
    public final boolean keyPressed(KeyEvent event) {
        if (keyCapture == null) return super.keyPressed(event);
        if (event.isEscape()) {
            finishCapture(null);
        } else {
            var key = event.key() == GLFW.GLFW_KEY_BACKSPACE || event.key() == GLFW.GLFW_KEY_DELETE
                    ? InputConstants.UNKNOWN : InputConstants.getKey(event);
            finishCapture(key);
        }
        return true;
    }

    @Override
    public final boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (keyCapture == null) return super.mouseClicked(event, doubleClick);
        finishCapture(InputConstants.Type.MOUSE.getOrCreate(event.button()));
        return true;
    }

    @Override
    public final boolean charTyped(CharacterEvent event) {
        return keyCapture != null || super.charTyped(event);
    }

    private void finishCapture(InputConstants.Key key) {
        var onKey = keyCapture;
        keyCapture = null;
        clearFocus();
        if (key != null) onKey.accept(key);
    }

    @Override
    public final void onClose() {
        open(parent);
    }

    @Override
    public final boolean isPauseScreen() {
        return false;
    }

    @Override
    public final void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fillGradient(0, 0, width, height, 0xC5100919, 0xEB100B16);
    }

    @Override
    public final void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(left + 3, top + 5, left + panelWidth + 3, top + panelHeight + 5, 0x8008040C);
        MenuTheme.frame(graphics, left, top, panelWidth, panelHeight, MenuTheme.BORDER, MenuTheme.PANEL);
        graphics.fill(left + 1, top + 1, left + panelWidth - 1, top + 3, 0xFF8A668F);
        drawPage(graphics);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        if (keyCapture != null) {
            graphics.nextStratum();
            graphics.fill(0, 0, width, height, 0xDB09060E);
            int cardWidth = Math.min(214, width - 16);
            int centerY = height / 2;
            MenuTheme.frame(graphics, (width - cardWidth) / 2, centerY - 25, cardWidth, 50,
                    MenuTheme.ACCENT, MenuTheme.PANEL);
            graphics.centeredText(font, Component.translatable("screen.reenchant.bindings.listen"),
                    width / 2, centerY - 11, MenuTheme.ACCENT);
            graphics.centeredText(font, Component.translatable("screen.reenchant.bindings.listen_hint"),
                    width / 2, centerY + 7, MenuTheme.MUTED);
        }
    }
}
