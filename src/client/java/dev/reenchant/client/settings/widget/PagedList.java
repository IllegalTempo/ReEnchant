package dev.reenchant.client.settings.widget;

import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

public final class PagedList {
    private final int pageSize;
    private int page;

    public PagedList(int pageSize) {
        this.pageSize = pageSize;
    }

    public void showLast(int count) {
        page = (count - 1) / pageSize;
    }

    public <T> List<T> visible(List<T> entries) {
        int start = page * pageSize;
        return entries.subList(start, Math.min(entries.size(), start + pageSize));
    }

    public void addNavigation(int x, int y, int width, int count, Runnable refresh,
                              Consumer<SettingsButton> add) {
        int pages = Math.max(1, (count + pageSize - 1) / pageSize);
        if (pages == 1) return;
        var previous = new SettingsButton(x, y, 28, Component.literal("‹"), () -> {
            page--;
            refresh.run();
        });
        var next = new SettingsButton(x + width - 28, y, 28, Component.literal("›"), () -> {
            page++;
            refresh.run();
        });
        previous.setTooltip(Tooltip.create(
                Component.translatable("screen.reenchant.bindings.previous")));
        next.setTooltip(Tooltip.create(
                Component.translatable("screen.reenchant.bindings.next")));
        previous.active = page > 0;
        next.active = page + 1 < pages;
        add.accept(previous);
        add.accept(next);
    }

    public Component pageLabel(int count) {
        int pages = Math.max(1, (count + pageSize - 1) / pageSize);
        return pages == 1 ? Component.empty()
                : Component.translatable("screen.reenchant.bindings.page", page + 1, pages);
    }
}
