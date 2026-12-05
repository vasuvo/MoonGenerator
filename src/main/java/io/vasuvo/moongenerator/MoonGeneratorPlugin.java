package io.vasuvo.moongenerator;

import io.vasuvo.moongenerator.terrain.TerrainSettings;
import org.bukkit.block.Biome;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Registers the moon world generator. Create a world with it through Multiverse:
 * {@code /mv create moon normal -g MoonGenerator}.
 *
 * <p>The plugin loads at STARTUP (before worlds), because Bukkit only hands out a generator from
 * an enabled plugin, and Multiverse loads its worlds while it is being enabled.
 */
public final class MoonGeneratorPlugin extends JavaPlugin {
    private TerrainSettings settings;
    private Biome biome;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        SettingsLoader loader = new SettingsLoader(getLogger());
        settings = loader.terrain(getConfig());
        biome = loader.biome(getConfig());
        getLogger().info("Moon terrain ready: biome " + biome.getKey() + ", craters "
                + (settings.craters() ? "on" : "off") + ", caves " + (settings.caves() ? "on" : "off")
                + ", " + settings.ores().size() + " ore layers.");
    }

    @Override
    public ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
        getLogger().info("Providing moon terrain for world '" + worldName + "'.");
        return new MoonChunkGenerator(settings, new FixedBiomeProvider(biome));
    }
}
