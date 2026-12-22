package dev.biosplice.chimera;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Simple JSON configuration stored at {@code config/biosplice_chimera.json}.
 * Auto-generated with defaults on first launch.
 */
public final class ChimeraConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("biosplice_chimera.json");

    private static ChimeraConfig instance = new ChimeraConfig();

    /** If true, active Chimera grafts survive player death (handled in ServerPlayerEvents.COPY_FROM). */
    public boolean persistOnDeath = true;

    /** Unused since the Injection Chimera Vial pass (purity/decay removed). Kept so existing configs still load. */
    public boolean enableGraftDecay = false;

    /** Unused since the Injection Chimera Vial pass (instability is display-only). Kept so existing configs still load. */
    public boolean instabilityDamageEnabled = false;

    public ChimeraConfig() {
    }

    public static ChimeraConfig get() {
        return instance;
    }

    public static Path configPath() {
        return CONFIG_PATH;
    }

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
                ChimeraConfig loaded = GSON.fromJson(reader, ChimeraConfig.class);
                if (loaded != null) {
                    instance = loaded;
                    // Re-save so any newly added config keys are written out cleanly.
                    save();
                    return;
                }
            } catch (Exception e) {
                BioSpliceChimeraMod.LOGGER.warn("Failed to read {}, falling back to defaults: {}", CONFIG_PATH, e.getMessage());
            }
        }
        instance = new ChimeraConfig();
        save();
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
                GSON.toJson(instance, writer);
            }
        } catch (IOException e) {
            BioSpliceChimeraMod.LOGGER.error("Failed to write {}: {}", CONFIG_PATH, e.getMessage());
        }
    }
}
