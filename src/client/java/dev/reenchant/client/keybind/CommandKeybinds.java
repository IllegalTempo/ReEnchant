package dev.reenchant.client.keybind;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.mojang.blaze3d.platform.InputConstants;
import dev.reenchant.client.inspect.ItemInspect;
import dev.reenchant.client.settings.ReEnchantSettings;
import dev.reenchant.client.waypoint.PartyPing;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class CommandKeybinds {
    private record SavedBinding(String command, String key) {}
    private record SavedBindings(String toxic, String pearl, String partyPing, List<SavedBinding> custom) {}

    private static final Gson GSON = new Gson();
    private static final SavedBindings SAVED = load();
    private static final List<CommandKeybind> BINDINGS = loadCommands(SAVED);
    private static InputConstants.Key partyPingKey = readKey(SAVED == null ? null : SAVED.partyPing());

    private CommandKeybinds() {}

    public static List<CommandKeybind> entries() {
        return Collections.unmodifiableList(BINDINGS);
    }

    public static CommandKeybind toxicArrowPoison() {
        return BINDINGS.getFirst();
    }

    public static List<CommandKeybind> miscEntries() {
        return entries().subList(1, BINDINGS.size());
    }

    public static void add() {
        BINDINGS.add(new CommandKeybind(null, "", InputConstants.UNKNOWN));
        save();
    }

    public static void edit(CommandKeybind binding, String command) {
        if (!binding.editable()) return;
        binding.setCommand(command);
        save();
    }

    public static void bind(CommandKeybind binding, InputConstants.Key key) {
        clearInspectKey(key);
        clearKey(key);
        binding.setKey(key);
        save();
    }

    public static void bindInspect(InputConstants.Key key) {
        if (clearKey(key)) save();
        ItemInspect.setBoundKey(key);
    }

    public static InputConstants.Key partyPingKey() {
        return partyPingKey;
    }

    public static void bindPartyPing(InputConstants.Key key) {
        clearInspectKey(key);
        clearKey(key);
        partyPingKey = key;
        save();
    }

    private static void clearInspectKey(InputConstants.Key key) {
        if (!key.equals(InputConstants.UNKNOWN) && key.equals(ItemInspect.boundKey())) {
            ItemInspect.setBoundKey(InputConstants.UNKNOWN);
        }
    }

    public static boolean handleKey(InputConstants.Key key, boolean repeat) {
        var client = Minecraft.getInstance();
        var connection = client.getConnection();
        if (client.player == null || connection == null || client.gui.screen() != null
                || key.equals(InputConstants.UNKNOWN)) return false;
        if (key.equals(partyPingKey)) {
            if (!repeat) PartyPing.send(client, connection);
            return true;
        }
        for (var binding : BINDINGS) {
            if (key.equals(binding.key()) && binding.run(connection, repeat)) return true;
        }
        return false;
    }

    private static boolean clearKey(InputConstants.Key key) {
        if (key.equals(InputConstants.UNKNOWN)) return false;
        boolean changed = key.equals(partyPingKey);
        if (changed) partyPingKey = InputConstants.UNKNOWN;
        for (var binding : BINDINGS) {
            if (key.equals(binding.key())) {
                binding.setKey(InputConstants.UNKNOWN);
                changed = true;
            }
        }
        return changed;
    }

    private static SavedBindings load() {
        try {
            return GSON.fromJson(ReEnchantSettings.commandBindings(), SavedBindings.class);
        } catch (JsonParseException error) {
            LoggerFactory.getLogger("ReEnchant").warn("Could not read command keybinds", error);
            return null;
        }
    }

    private static List<CommandKeybind> loadCommands(SavedBindings data) {
        var bindings = new ArrayList<CommandKeybind>();
        bindings.add(new CommandKeybind(Component.translatable("screen.reenchant.bindings.toxic"),
                "/getfromsacks TOXIC_ARROW_POISON", readKey(data == null ? null : data.toxic())));
        bindings.add(new CommandKeybind(Component.translatable("screen.reenchant.bindings.pearl"),
                "/getfromsacks ENDER_PEARL", readKey(data == null ? null : data.pearl())));
        if (data != null && data.custom() != null) {
            for (var entry : data.custom()) {
                if (entry != null && entry.command() != null) {
                    bindings.add(new CommandKeybind(null, entry.command(), readKey(entry.key())));
                }
            }
        }
        return bindings;
    }

    private static InputConstants.Key readKey(String name) {
        if (name != null) {
            try {
                return InputConstants.getKey(name);
            } catch (IllegalArgumentException ignored) {
                // Invalid stored names fall back to an unbound shortcut.
            }
        }
        return InputConstants.UNKNOWN;
    }

    private static void save() {
        var custom = BINDINGS.stream().filter(CommandKeybind::editable)
                .map(binding -> new SavedBinding(binding.command(), binding.key().getName())).toList();
        ReEnchantSettings.setCommandBindings(GSON.toJson(new SavedBindings(
                BINDINGS.get(0).key().getName(), BINDINGS.get(1).key().getName(), partyPingKey.getName(), custom)));
    }
}
