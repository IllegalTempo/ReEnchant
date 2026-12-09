package dev.reenchant.client.settings;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class ReEnchantSettings {
    private static final Logger LOGGER = LoggerFactory.getLogger("ReEnchant");
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("reenchant.properties");
    private static final Properties PREFERENCES = new Properties();

    static {
        if (Files.isRegularFile(CONFIG)) {
            try (var input = Files.newInputStream(CONFIG)) {
                PREFERENCES.load(input);
            } catch (IOException | IllegalArgumentException error) {
                LOGGER.warn("Could not read ReEnchant preferences", error);
            }
        }
    }

    private ReEnchantSettings() {}

    public static boolean inspectEnabled() {
        return Boolean.parseBoolean(PREFERENCES.getProperty("inspectEnabled", "true"));
    }

    public static void setInspectEnabled(boolean enabled) {
        setPreference("inspectEnabled", Boolean.toString(enabled));
    }

    public static boolean kuudraHelperEnabled() {
        return Boolean.parseBoolean(PREFERENCES.getProperty("kuudraHelperEnabled", "false"));
    }

    public static void setKuudraHelperEnabled(boolean enabled) {
        setPreference("kuudraHelperEnabled", Boolean.toString(enabled));
    }

    public static boolean kuudraPartyAlertsEnabled() {
        return Boolean.parseBoolean(PREFERENCES.getProperty("kuudraPartyAlertsEnabled", "false"));
    }

    public static void setKuudraPartyAlertsEnabled(boolean enabled) {
        setPreference("kuudraPartyAlertsEnabled", Boolean.toString(enabled));
    }

    public static boolean svenSolverEnabled() {
        return Boolean.parseBoolean(PREFERENCES.getProperty("svenSolverEnabled", "false"));
    }

    public static void setSvenSolverEnabled(boolean enabled) {
        setPreference("svenSolverEnabled", Boolean.toString(enabled));
    }

    public static boolean svenTracerEnabled() {
        return Boolean.parseBoolean(PREFERENCES.getProperty("svenTracerEnabled", "true"));
    }

    public static void setSvenTracerEnabled(boolean enabled) {
        setPreference("svenTracerEnabled", Boolean.toString(enabled));
    }

    public static boolean inspectKeyMigrated() {
        return Boolean.parseBoolean(PREFERENCES.getProperty("inspectKeyMigrated", "false"));
    }

    public static void markInspectKeyMigrated() {
        setPreference("inspectKeyMigrated", "true");
    }

    public static String commandBindings() {
        return PREFERENCES.getProperty("commandBindings", "");
    }

    public static void setCommandBindings(String bindings) {
        setPreference("commandBindings", bindings);
    }

    private static void setPreference(String key, String value) {
        PREFERENCES.setProperty(key, value);
        try {
            Files.createDirectories(CONFIG.getParent());
            try (var output = Files.newOutputStream(CONFIG)) {
                PREFERENCES.store(output, "ReEnchant visual preferences");
            }
        } catch (IOException error) {
            LOGGER.warn("Could not save ReEnchant preferences; change lasts for this session", error);
        }
    }
}
