package dev.reenchant.client.settings;

import com.mojang.blaze3d.platform.InputConstants;
import dev.reenchant.client.inspect.ItemInspect;
import dev.reenchant.client.keybind.CommandKeybind;
import dev.reenchant.client.keybind.CommandKeybinds;
import dev.reenchant.client.settings.widget.InputField;
import dev.reenchant.client.settings.widget.KeybindButton;
import dev.reenchant.client.settings.widget.PagedList;
import dev.reenchant.client.settings.widget.SettingsButton;
import dev.reenchant.client.ui.MenuTheme;
import dev.reenchant.client.ui.Page;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class SettingsPage extends Page {
    private static final Component INSPECT = Component.translatable("screen.reenchant.inspect");
    private static final Component PARTY_PING = Component.translatable("screen.reenchant.bindings.party_ping");
    private static final Component DESCRIPTION = Component.translatable("screen.reenchant.inspect.description");
    private static final Component CONTROLS = Component.translatable("screen.reenchant.inspect.controls");

    private enum Category {
        KUUDRA("kuudra"),
        SLAYERS("slayers"),
        MISC("misc"),
        WEAPON_ANIMATIONS("weapons"),
        KEYBINDS("keybinds");

        private final Component label;

        Category(String id) {
            label = Component.translatable("screen.reenchant.category." + id);
        }
    }

    private record BindingRow(Component label, Supplier<InputConstants.Key> key, Consumer<InputConstants.Key> bind) {}

    private final PagedList miscPages = new PagedList(2);
    private final PagedList keyPages = new PagedList(4);
    private final List<AbstractWidget> categoryWidgets = new ArrayList<>();
    private Category category = Category.WEAPON_ANIMATIONS;
    private List<CommandKeybind> visibleCommands = List.of();
    private List<BindingRow> visibleKeys = List.of();
    private SettingsButton inspect;
    private int contentLeft;
    private int contentWidth;

    public SettingsPage(Page parent) {
        super(Component.translatable("screen.reenchant.settings"), parent, 408, 228);
    }

    @Override
    protected void buildPage() {
        categoryWidgets.clear();
        int sidebarWidth = 111;
        contentLeft = left + sidebarWidth + 28;
        contentWidth = left + panelWidth - 15 - contentLeft;
        addRenderableWidget(new SettingsButton(left + 15, top + 14, 52, CommonComponents.GUI_BACK, this::onClose));
        int y = top + 58;
        for (Category item : Category.values()) {
            addRenderableWidget(SettingsButton.navigation(left + 13, y, sidebarWidth, item.label,
                    () -> category == item, () -> select(item)));
            y += 30;
        }
        inspect = addRenderableWidget(SettingsButton.toggle(contentLeft, top + 84, contentWidth, INSPECT,
                ReEnchantSettings::inspectEnabled,
                () -> ReEnchantSettings.setInspectEnabled(!ReEnchantSettings.inspectEnabled())));
        select(category);
    }

    private void select(Category selection) {
        category = selection;
        inspect.visible = category == Category.WEAPON_ANIMATIONS;
        inspect.active = inspect.visible;
        refreshCategory();
    }

    private void refreshCategory() {
        if (categoryWidgets.contains(getFocused())) clearFocus();
        categoryWidgets.forEach(this::removeWidget);
        categoryWidgets.clear();
        switch (category) {
            case KUUDRA -> {
                addCategoryWidget(SettingsButton.toggle(contentLeft, top + 82, contentWidth,
                        Component.translatable("screen.reenchant.kuudra.helper"), ReEnchantSettings::kuudraHelperEnabled,
                        () -> ReEnchantSettings.setKuudraHelperEnabled(!ReEnchantSettings.kuudraHelperEnabled())));
                var partyAlert = SettingsButton.toggle(contentLeft, top + 116, contentWidth,
                        Component.translatable("screen.reenchant.kuudra.party_alert"), ReEnchantSettings::kuudraPartyAlertsEnabled,
                        () -> ReEnchantSettings.setKuudraPartyAlertsEnabled(!ReEnchantSettings.kuudraPartyAlertsEnabled()));
                partyAlert.setTooltip(Tooltip.create(Component.translatable("screen.reenchant.kuudra.party_alert.tooltip")));
                addCategoryWidget(partyAlert);
                buildCommands(List.of(CommandKeybinds.toxicArrowPoison()));
            }
            case SLAYERS -> {
                var solver = SettingsButton.toggle(contentLeft, top + 82, contentWidth,
                        Component.translatable("screen.reenchant.sven.solver"), ReEnchantSettings::svenSolverEnabled,
                        () -> ReEnchantSettings.setSvenSolverEnabled(!ReEnchantSettings.svenSolverEnabled()));
                solver.setTooltip(Tooltip.create(Component.translatable("screen.reenchant.sven.solver.tooltip")));
                addCategoryWidget(solver);
                addCategoryWidget(SettingsButton.toggle(contentLeft, top + 116, contentWidth,
                        Component.translatable("screen.reenchant.sven.tracer"), ReEnchantSettings::svenTracerEnabled,
                        () -> ReEnchantSettings.setSvenTracerEnabled(!ReEnchantSettings.svenTracerEnabled())));
            }
            case MISC -> buildMiscCommands();
            case KEYBINDS -> buildKeyList();
            default -> { }
        }
    }

    private void buildMiscCommands() {
        var add = new SettingsButton(contentLeft + contentWidth - 24, top + 54, 24, Component.literal("+"), () -> {
            CommandKeybinds.add();
            miscPages.showLast(CommandKeybinds.miscEntries().size());
            refreshCategory();
        });
        add.setTooltip(Tooltip.create(Component.translatable("screen.reenchant.bindings.add")));
        addCategoryWidget(add);
        var bindings = CommandKeybinds.miscEntries();
        buildCommands(miscPages.visible(bindings));
        miscPages.addNavigation(contentLeft, footerY(), contentWidth, bindings.size(),
                this::refreshCategory, this::addCategoryWidget);
    }

    private void buildCommands(List<CommandKeybind> bindings) {
        int keyWidth = keyWidth();
        int commandWidth = contentWidth - keyWidth - 6;
        visibleCommands = List.copyOf(bindings);
        int y = commandLabelY() + 12;
        for (var binding : visibleCommands) {
            var input = new InputField(font, contentLeft, y + 1, commandWidth,
                    Component.translatable("screen.reenchant.bindings.command"), 256, binding.command(),
                    command -> CommandKeybinds.edit(binding, command));
            input.setHint(Component.translatable("screen.reenchant.bindings.placeholder"));
            input.setEditable(binding.editable());
            if (!binding.editable()) {
                input.moveCursorToStart(false);
                input.setTooltip(Tooltip.create(Component.literal(binding.command())));
            }
            addCategoryWidget(input);
            addCategoryWidget(new KeybindButton(this, contentLeft + commandWidth + 6, y, keyWidth,
                    binding.label(), binding::key, key -> CommandKeybinds.bind(binding, key)));
            y += 40;
        }
    }

    private void buildKeyList() {
        var bindings = new ArrayList<BindingRow>();
        bindings.add(new BindingRow(INSPECT, ItemInspect::boundKey, CommandKeybinds::bindInspect));
        bindings.add(new BindingRow(PARTY_PING, CommandKeybinds::partyPingKey, CommandKeybinds::bindPartyPing));
        for (var binding : CommandKeybinds.entries()) {
            bindings.add(new BindingRow(binding.label(), binding::key, key -> CommandKeybinds.bind(binding, key)));
        }
        visibleKeys = List.copyOf(keyPages.visible(bindings));
        int keyWidth = keyWidth();
        int y = top + 80;
        for (var entry : visibleKeys) {
            addCategoryWidget(new KeybindButton(this, contentLeft + contentWidth - keyWidth, y,
                    keyWidth, entry.label(), entry.key(), entry.bind()));
            y += 28;
        }
        keyPages.addNavigation(contentLeft, footerY(), contentWidth, bindings.size(),
                this::refreshCategory, this::addCategoryWidget);
    }

    private int keyWidth() {
        return Math.min(80, Math.max(48, contentWidth / 3));
    }

    private void addCategoryWidget(AbstractWidget widget) {
        categoryWidgets.add(addRenderableWidget(widget));
    }

    @Override
    protected void drawPage(GuiGraphicsExtractor graphics) {
        graphics.text(font, title, left + 80, top + 20, MenuTheme.TEXT, false);
        graphics.fill(left + 13, top + 47, left + panelWidth - 13, top + 48, MenuTheme.BORDER);
        graphics.fill(contentLeft - 8, top + 57, contentLeft - 7, top + panelHeight - 14, MenuTheme.BORDER);
        Component heading = category == Category.MISC
                ? Component.translatable("screen.reenchant.bindings.commands") : category.label;
        graphics.text(font, heading, contentLeft, top + 63, MenuTheme.ACCENT, false);
        switch (category) {
            case WEAPON_ANIMATIONS -> {
                graphics.textWithWordWrap(font, DESCRIPTION, contentLeft, top + 120, contentWidth, MenuTheme.TEXT);
                graphics.textWithWordWrap(font, CONTROLS, contentLeft, top + 150, contentWidth, MenuTheme.MUTED);
            }
            case KUUDRA, MISC -> {
                int y = commandLabelY();
                for (var binding : visibleCommands) {
                    var label = binding.editable()
                            ? Component.translatable("screen.reenchant.bindings.custom") : binding.label();
                    drawRowLabel(graphics, label, y, contentWidth);
                    y += 40;
                }
                if (category == Category.MISC) {
                    drawPageNumber(graphics, miscPages.pageLabel(CommandKeybinds.miscEntries().size()));
                }
            }
            case KEYBINDS -> {
                int y = top + 87;
                for (var entry : visibleKeys) {
                    drawRowLabel(graphics, entry.label(), y, contentWidth - keyWidth() - 8);
                    y += 28;
                }
                drawPageNumber(graphics, keyPages.pageLabel(CommandKeybinds.entries().size() + 2));
            }
        }
    }

    private void drawRowLabel(GuiGraphicsExtractor graphics, Component label, int y, int available) {
        String text = label.getString();
        if (font.width(text) > available) {
            text = font.plainSubstrByWidth(text, Math.max(0, available - font.width("…"))) + "…";
        }
        graphics.text(font, text, contentLeft, y, MenuTheme.TEXT, false);
    }

    private void drawPageNumber(GuiGraphicsExtractor graphics, Component label) {
        graphics.centeredText(font, label, contentLeft + contentWidth / 2, footerY() + 7, MenuTheme.MUTED);
    }

    private int footerY() {
        return top + panelHeight - 32;
    }

    private int commandLabelY() {
        return top + (category == Category.KUUDRA ? 156 : 84);
    }
}
