package io.vasuvo.moongenerator;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.vasuvo.moongenerator.terrain.OreSpec;
import io.vasuvo.moongenerator.terrain.TerrainSettings;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Biome;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Reads config.yml into {@link TerrainSettings}. Missing keys fall back to
 * {@link TerrainSettings#defaults()}; bad entries are logged and skipped rather than stopping the
 * plugin, so a typo never prevents the moon world from loading.
 */
final class SettingsLoader {
    private final Logger logger;

    SettingsLoader(Logger logger) {
        this.logger = logger;
    }

    TerrainSettings terrain(FileConfiguration config) {
        TerrainSettings d = TerrainSettings.defaults();
        ConfigurationSection terrain = section(config, "terrain");
        ConfigurationSection craters = section(config, "craters");
        ConfigurationSection caves = section(config, "caves");
        return new TerrainSettings(
                terrain.getInt("base-height", d.baseHeight()),
                terrain.getInt("highland-rise", d.highlandRise()),
                terrain.getInt("maria-hills", d.mariaHills()),
                terrain.getInt("highland-hills", d.highlandHills()),
                craters.getBoolean("enabled", d.craters()),
                Math.max(16, craters.getInt("cell-size", d.craterCellSize())),
                Math.clamp(craters.getDouble("chance", d.craterChance()), 0.0, 1.0),
                Math.max(1.0, craters.getDouble("min-radius", d.craterMinRadius())),
                Math.max(1.0, craters.getDouble("max-radius", d.craterMaxRadius())),
                caves.getBoolean("enabled", d.caves()),
                caves.getInt("lava-level", d.lavaLevel()),
                config.isList("ores") ? ores(config.getMapList("ores")) : d.ores());
    }

    /** Resolves a biome key such as {@code minecraft:plains}; falls back to plains if unknown. */
    Biome biome(FileConfiguration config) {
        String name = config.getString("biome", "minecraft:plains");
        NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        Biome biome = key == null ? null : RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME).get(key);
        if (biome == null) {
            logger.warning("Unknown biome '" + name + "' in config.yml; using minecraft:plains.");
            return Biome.PLAINS;
        }
        return biome;
    }

    private List<OreSpec> ores(List<Map<?, ?>> entries) {
        List<OreSpec> ores = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            Map<?, ?> entry = entries.get(i);
            try {
                ores.add(new OreSpec(
                        OreSpec.Ore.valueOf(string(entry, "ore").toUpperCase(Locale.ROOT)),
                        integer(entry, "min-y"),
                        integer(entry, "max-y"),
                        integer(entry, "veins"),
                        integer(entry, "size"),
                        entry.containsKey("distribution")
                                ? OreSpec.Distribution.valueOf(string(entry, "distribution").toUpperCase(Locale.ROOT))
                                : OreSpec.Distribution.UNIFORM));
            } catch (IllegalArgumentException | NullPointerException | ClassCastException e) {
                logger.warning("Skipping ores entry #" + (i + 1) + " " + entry + ": " + e.getMessage());
            }
        }
        return ores;
    }

    private static String string(Map<?, ?> map, String key) {
        Object value = map.get(key);
        if (value == null) {
            throw new IllegalArgumentException("missing '" + key + "'");
        }
        return value.toString();
    }

    private static int integer(Map<?, ?> map, String key) {
        Object value = map.get(key);
        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException("'" + key + "' must be a number");
        }
        return number.intValue();
    }

    private static ConfigurationSection section(FileConfiguration config, String path) {
        ConfigurationSection section = config.getConfigurationSection(path);
        return section != null ? section : config.createSection(path);
    }
}
