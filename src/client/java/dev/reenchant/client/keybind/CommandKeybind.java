package dev.reenchant.client.keybind;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;

public final class CommandKeybind {
    private final Component name;
    private String command;
    private InputConstants.Key key;

    CommandKeybind(Component name, String command, InputConstants.Key key) {
        this.name = name;
        this.command = command;
        this.key = key;
    }

    public Component label() {
        if (name != null) return name;
        return command.isBlank()
                ? Component.translatable("screen.reenchant.bindings.custom")
                : Component.literal(command);
    }

    public boolean editable() { return name == null; }

    public String command() { return command; }

    public InputConstants.Key key() { return key; }

    void setKey(InputConstants.Key key) { this.key = key; }

    void setCommand(String command) { this.command = command; }

    boolean run(ClientPacketListener connection, boolean repeat) {
        String text = command.strip();
        if (text.startsWith("/")) text = text.substring(1).stripLeading();
        if (text.isEmpty()) return false;
        if (!repeat) connection.sendCommand(text);
        return true;
    }
}
