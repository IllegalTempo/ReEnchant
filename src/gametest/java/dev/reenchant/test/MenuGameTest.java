package dev.reenchant.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.reenchant.client.inspect.ItemInspect;
import dev.reenchant.client.keybind.CommandKeybinds;
import dev.reenchant.client.settings.ReEnchantSettings;
import dev.reenchant.client.settings.SettingsPage;
import dev.reenchant.client.settings.widget.InputField;
import dev.reenchant.client.settings.widget.KeybindButton;
import dev.reenchant.client.settings.widget.SettingsButton;
import dev.reenchant.client.ui.HomePage;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

public final class MenuGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            command(context, "/reenchant");
            context.waitForScreen(HomePage.class);
            context.takeScreenshot("reenchant-home");
            context.clickScreenButton("Settings");
            context.waitForScreen(SettingsPage.class);
            context.takeScreenshot("reenchant-settings");

            context.runOnClient(client -> {
                var page = client.gui.screen();
                var inspect = button(page, "screen.reenchant.inspect");
                check(inspect.visible, "Weapon Animations should be shown first");
                press(page, "screen.reenchant.category.kuudra");
                check(!inspect.visible, "Kuudra should hide the weapon control");
                press(page, "screen.reenchant.category.misc");
                check(!inspect.visible, "Misc should hide the weapon control");
                press(page, "screen.reenchant.category.weapons");
                check(inspect.visible, "Returning to Weapon Animations should show the inspect toggle");
                if (ReEnchantSettings.inspectEnabled()) {
                    press(page, "screen.reenchant.inspect");
                }
                check(!ReEnchantSettings.inspectEnabled(), "The toggle should disable inspect");
                press(page, "gui.back");
                check(client.gui.screen() instanceof HomePage, "Back should return to the home page");
                client.gui.screen().onClose();
                client.player.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
            });
            context.waitTicks(12);
            context.getInput().pressKey(GLFW.GLFW_KEY_F);
            context.waitTicks(3);
            checkPose(context, false);

            command(context, "/reenchant settings");
            context.waitForScreen(SettingsPage.class);
            context.runOnClient(client -> {
                press(client.gui.screen(), "screen.reenchant.inspect");
                check(ReEnchantSettings.inspectEnabled(), "The toggle should re-enable inspect");
                client.gui.screen().onClose();
                client.gui.screen().onClose();
                client.player.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
            });
            context.waitTicks(8);
            context.getInput().pressKey(GLFW.GLFW_KEY_F);
            context.waitTicks(4);
            checkPose(context, true);
            checkBindings(context);
            SvenSolverChecks.run(context, world);
            KuudraHelperChecks.run(context, world);
            try {
                var config = FabricLoader.getInstance().getConfigDir().resolve("reenchant.properties");
                var saved = Files.readString(config);
                check(saved.contains("inspectEnabled=true"), "Inspect preference should be saved");
                check(saved.contains("commandBindings=") && saved.contains("/time query day"),
                        "Custom command bindings should be saved");
                check(saved.contains("\"partyPing\"\\:\"key.keyboard.r\""), "Party Ping binding should be saved");
            } catch (IOException error) {
                throw new AssertionError(error);
            }
        }
    }

    private static void checkBindings(ClientGameTestContext context) {
        var sent = new ArrayList<String>();
        ClientSendMessageEvents.ALLOW_COMMAND.register(text -> {
            if (text.startsWith("getfromsacks ") || text.equals("time query day")) {
                sent.add(text);
                return false;
            }
            return true;
        });
        command(context, "/reenchant settings");
        context.waitForScreen(SettingsPage.class);
        context.runOnClient(client -> {
            var page = client.gui.screen();
            press(page, "screen.reenchant.category.keybinds");
            check(keyButtons(page).size() == 4, "KeyBinds should list inspect, party ping and both presets");
            beginCapture(keyButtons(page).getFirst());
        });
        context.takeScreenshot("reenchant-listen-for-key");
        context.getInput().pressKey(GLFW.GLFW_KEY_I);
        context.runOnClient(client -> {
            var page = client.gui.screen();
            check(ItemInspect.boundKey().getValue() == GLFW.GLFW_KEY_I, "Inspect should be rebound");
            beginCapture(keyButtons(page).get(1));
        });
        context.getInput().pressKey(GLFW.GLFW_KEY_R);
        context.runOnClient(client -> {
            check(CommandKeybinds.partyPingKey().getValue() == GLFW.GLFW_KEY_R, "Party Ping should be rebound");
            beginCapture(keyButtons(client.gui.screen()).get(2));
        });
        context.getInput().pressKey(GLFW.GLFW_KEY_J);
        context.runOnClient(client -> {
            var page = client.gui.screen();
            press(page, "screen.reenchant.category.kuudra");
            check(keyButtons(page).size() == 1
                            && keyButtons(page).getFirst().getMessage().equals(
                                    InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_J).getDisplayName()),
                    "Kuudra should show the Toxic Arrow Poison binding from KeyBinds");
            check(commandFields(page).getFirst().getValue().equals("/getfromsacks TOXIC_ARROW_POISON"),
                    "Kuudra should contain the Toxic Arrow Poison command");
        });
        context.takeScreenshot("reenchant-kuudra");
        context.runOnClient(client -> {
            var page = client.gui.screen();
            press(page, "screen.reenchant.category.misc");
            check(commandFields(page).stream().noneMatch(field -> field.getValue().contains("TOXIC_ARROW_POISON")),
                    "Misc should not show the Toxic Arrow Poison preset");
            check(commandFields(page).getFirst().getValue().equals("/getfromsacks ENDER_PEARL"),
                    "Misc should contain the Ender Pearl command");
            beginCapture(keyButtons(page).getFirst());
        });
        context.getInput().pressKey(GLFW.GLFW_KEY_K);
        context.runOnClient(client -> {
            var page = client.gui.screen();
            var add = page.children().stream().filter(SettingsButton.class::isInstance).map(SettingsButton.class::cast)
                    .filter(widget -> widget.getMessage().getString().equals("+")).findFirst().orElseThrow();
            add.onPress(new KeyEvent(GLFW.GLFW_KEY_SPACE, 0, 0));
            var field = commandFields(page).getLast();
            field.setValue("/time query day");
            beginCapture(keyButtons(page).getLast());
        });
        context.getInput().pressKey(GLFW.GLFW_KEY_L);
        context.runOnClient(client -> {
            var page = client.gui.screen();
            beginCapture(keyButtons(page).getLast());
        });
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        context.runOnClient(client -> {
            check(client.gui.screen() instanceof SettingsPage, "Escape should dismiss capture only");
            check(CommandKeybinds.entries().getLast().key().getValue() == GLFW.GLFW_KEY_L,
                    "Cancelling capture should retain the binding");
            client.gui.screen().onClose();
            client.gui.screen().onClose();
        });
        context.getInput().pressKey(GLFW.GLFW_KEY_J);
        context.getInput().pressKey(GLFW.GLFW_KEY_K);
        context.getInput().pressKey(GLFW.GLFW_KEY_L);
        context.runOnClient(client -> {
            CommandKeybinds.handleKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_L), true);
            check(sent.equals(List.of("getfromsacks TOXIC_ARROW_POISON", "getfromsacks ENDER_PEARL", "time query day")),
                    "Each key should dispatch its command once, after closing the menu: " + sent);
        });
    }

    private static List<KeybindButton> keyButtons(Screen screen) {
        return screen.children().stream().filter(KeybindButton.class::isInstance).map(KeybindButton.class::cast).toList();
    }

    private static List<InputField> commandFields(Screen screen) {
        return screen.children().stream().filter(InputField.class::isInstance).map(InputField.class::cast).toList();
    }

    private static void beginCapture(KeybindButton button) {
        button.onPress(new KeyEvent(GLFW.GLFW_KEY_SPACE, 0, 0));
    }

    private static void command(ClientGameTestContext context, String text) {
        context.getInput().pressKey(GLFW.GLFW_KEY_T);
        context.waitTick();
        context.getInput().typeChars(text);
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
    }

    private static void checkPose(ClientGameTestContext context, boolean animated) {
        context.runOnClient(client -> {
            var pose = new PoseStack();
            ItemInspect.apply(pose, client.player.getMainHandItem());
            check(animated != pose.last().pose().equals(new Matrix4f(), 0.0001f),
                    "Expected animated inspect pose: " + animated);
        });
    }

    private static void press(Screen page, String key) {
        button(page, key).onPress(new KeyEvent(GLFW.GLFW_KEY_SPACE, 0, 0));
    }

    private static SettingsButton button(Screen page, String key) {
        return page.children().stream().filter(SettingsButton.class::isInstance).map(SettingsButton.class::cast)
                .filter(button -> button.getMessage().equals(Component.translatable(key)))
                .findFirst().orElseThrow(() -> new AssertionError("Missing button " + key));
    }

    private static void check(boolean success, String message) {
        if (!success) throw new AssertionError(message);
    }
}
