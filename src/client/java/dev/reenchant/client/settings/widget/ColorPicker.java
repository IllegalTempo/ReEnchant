package dev.reenchant.client.settings.widget;

import dev.reenchant.client.ui.MenuTheme;
import dev.reenchant.client.ui.Page;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.HexFormat;
import java.util.function.IntConsumer;
import java.util.regex.Pattern;

public final class ColorPicker extends Page {
    private static final Pattern HEX_COLOR = Pattern.compile("#?[0-9A-Fa-f]{6}");
    private static final HexFormat HEX = HexFormat.of().withUpperCase();

    private final IntConsumer onSelect;
    private int rgb;
    private String hexText;
    private IntSlider red;
    private IntSlider green;
    private IntSlider blue;
    private InputField hex;
    private SettingsButton done;
    private int controlLeft;
    private int controlWidth;

    public ColorPicker(Page parent, Component label, int initial, IntConsumer onSelect) {
        super(label, parent, 278, 203);
        this.onSelect = onSelect;
        rgb = initial;
        hexText = formatHex(initial);
    }

    public static String formatHex(int rgb) {
        return "#" + HEX.toHexDigits(rgb, 6);
    }

    @Override
    protected void buildPage() {
        controlWidth = panelWidth - 28;
        controlLeft = left + 14;
        red = addChannel(top + 54, "red", 16);
        green = addChannel(top + 78, "green", 8);
        blue = addChannel(top + 102, "blue", 0);
        hex = addRenderableWidget(new InputField(font, controlLeft, top + 139, controlWidth, hexLabel(), 32,
                hexText, this::onHexChanged));
        int buttonWidth = (controlWidth - 4) / 2;
        done = addRenderableWidget(new SettingsButton(controlLeft, top + 166, buttonWidth, CommonComponents.GUI_DONE, () -> {
            onSelect.accept(rgb);
            onClose();
        }));
        addRenderableWidget(new SettingsButton(controlLeft + buttonWidth + 4, top + 166, buttonWidth,
                CommonComponents.GUI_CANCEL, this::onClose));
        onHexChanged(hexText);
    }

    private IntSlider addChannel(int y, String channel, int shift) {
        return addRenderableWidget(new IntSlider(controlLeft, y, controlWidth, 0, 255, channelValue(shift),
                value -> Component.translatable("screen.reenchant.color." + channel, value),
                value -> hex.setValue(formatHex((rgb & ~(255 << shift)) | (value << shift)))));
    }

    private int channelValue(int shift) {
        return (rgb >> shift) & 255;
    }

    private void onHexChanged(String text) {
        hexText = text;
        boolean valid = HEX_COLOR.matcher(text).matches();
        done.active = valid;
        hex.setTextColor(valid ? MenuTheme.TEXT : 0xFFFF9D9D);
        if (valid) {
            rgb = HexFormat.fromHexDigits(text, text.length() - 6, text.length());
            red.setIntValue(channelValue(16));
            green.setIntValue(channelValue(8));
            blue.setIntValue(channelValue(0));
        }
    }

    @Override
    protected void drawPage(GuiGraphicsExtractor graphics) {
        graphics.centeredText(font, title, width / 2, top + 15, MenuTheme.TEXT);
        MenuTheme.frame(graphics, controlLeft, top + 30, controlWidth, 20, MenuTheme.BORDER, 0xFF000000 | rgb);
        graphics.text(font, hexLabel(), controlLeft, top + 127, MenuTheme.MUTED, false);
    }

    private static Component hexLabel() {
        return Component.translatable("screen.reenchant.color.hex");
    }
}
