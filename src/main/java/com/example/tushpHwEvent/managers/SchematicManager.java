package com.example.tushpHwEvent.managers;

import com.example.tushpHwEvent.TushpHwEvent;
import com.example.tushpHwEvent.utils.Schematic;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class SchematicManager {

    private final TushpHwEvent plugin;
    private final Map<UUID, Location> pos1Map;
    private final Map<UUID, Location> pos2Map;
    private final Map<String, Schematic> schematics;
    private final File schematicsFolder;

    public SchematicManager(TushpHwEvent plugin) {
        this.plugin = plugin;
        this.pos1Map = new HashMap<>();
        this.pos2Map = new HashMap<>();
        this.schematics = new HashMap<>();
        this.schematicsFolder = new File(plugin.getDataFolder(), "schematics");

        if (!schematicsFolder.exists()) {
            schematicsFolder.mkdirs();
        }
    }

    public void setPos1(Player player, Location location) {
        pos1Map.put(player.getUniqueId(), location);
    }

    public void setPos2(Player player, Location location) {
        pos2Map.put(player.getUniqueId(), location);
    }

    public Location getPos1(Player player) {
        return pos1Map.get(player.getUniqueId());
    }

    public Location getPos2(Player player) {
        return pos2Map.get(player.getUniqueId());
    }

    public boolean hasSelection(Player player) {
        return pos1Map.containsKey(player.getUniqueId()) &&
                pos2Map.containsKey(player.getUniqueId());
    }

    public Schematic copy(Player player, String name) {
        if (!hasSelection(player)) {
            return null;
        }

        Location pos1 = getPos1(player);
        Location pos2 = getPos2(player);

        if (!pos1.getWorld().equals(pos2.getWorld())) {
            return null;
        }

        int minX = Math.min(pos1.getBlockX(), pos2.getBlockX());
        int minY = Math.min(pos1.getBlockY(), pos2.getBlockY());
        int minZ = Math.min(pos1.getBlockZ(), pos2.getBlockZ());

        int maxX = Math.max(pos1.getBlockX(), pos2.getBlockX());
        int maxY = Math.max(pos1.getBlockY(), pos2.getBlockY());
        int maxZ = Math.max(pos1.getBlockZ(), pos2.getBlockZ());

        int sizeX = maxX - minX + 1;
        int sizeY = maxY - minY + 1;
        int sizeZ = maxZ - minZ + 1;

        Schematic schematic = new Schematic(name, sizeX, sizeY, sizeZ);

        for (int x = 0; x < sizeX; x++) {
            for (int y = 0; y < sizeY; y++) {
                for (int z = 0; z < sizeZ; z++) {
                    Block block = pos1.getWorld().getBlockAt(minX + x, minY + y, minZ + z);
                    schematic.setBlock(x, y, z, block.getBlockData());
                }
            }
        }

        schematics.put(name, schematic);
        return schematic;
    }

    public void paste(Schematic schematic, Location location) {
        if (schematic == null || location == null) {
            return;
        }

        int startX = location.getBlockX();
        int startY = location.getBlockY();
        int startZ = location.getBlockZ();

        for (int x = 0; x < schematic.getSizeX(); x++) {
            for (int y = 0; y < schematic.getSizeY(); y++) {
                for (int z = 0; z < schematic.getSizeZ(); z++) {
                    Block block = location.getWorld().getBlockAt(startX + x, startY + y, startZ + z);
                    block.setBlockData(schematic.getBlock(x, y, z), false);
                }
            }
        }
    }

    /**
     * ИСПРАВЛЕНО: Сохраняет схему ВМЕСТЕ С ТЕКСТОМ ТАБЛИЧЕК
     */
    public void save(Schematic schematic) throws IOException {
        File file = new File(schematicsFolder, schematic.getName() + ".yml");
        FileConfiguration config = new YamlConfiguration();

        config.set("name", schematic.getName());
        config.set("sizeX", schematic.getSizeX());
        config.set("sizeY", schematic.getSizeY());
        config.set("sizeZ", schematic.getSizeZ());

        // Сохраняем блоки
        for (int x = 0; x < schematic.getSizeX(); x++) {
            for (int y = 0; y < schematic.getSizeY(); y++) {
                for (int z = 0; z < schematic.getSizeZ(); z++) {
                    String path = "blocks." + x + "," + y + "," + z;
                    config.set(path, schematic.getBlock(x, y, z).getAsString());
                }
            }
        }

        // НОВОЕ: Сохраняем текст табличек отдельно
        Map<String, String[]> signTexts = schematic.getSignTexts();
        if (!signTexts.isEmpty()) {
            for (Map.Entry<String, String[]> entry : signTexts.entrySet()) {
                String coords = entry.getKey();
                String[] lines = entry.getValue();

                config.set("signs." + coords + ".line0", lines[0]);
                config.set("signs." + coords + ".line1", lines[1]);
                config.set("signs." + coords + ".line2", lines[2]);
                config.set("signs." + coords + ".line3", lines[3]);
            }

            plugin.getLogger().info("Сохранено табличек с текстом: " + signTexts.size());
        }

        config.save(file);
    }

    /**
     * ИСПРАВЛЕНО: Загружает схему ВМЕСТЕ С ТЕКСТОМ ТАБЛИЧЕК
     */
    public Schematic load(String name) throws IOException {
        File file = new File(schematicsFolder, name + ".yml");

        if (!file.exists()) {
            return null;
        }

        FileConfiguration config = YamlConfiguration.loadConfiguration(file);

        int sizeX = config.getInt("sizeX");
        int sizeY = config.getInt("sizeY");
        int sizeZ = config.getInt("sizeZ");

        Schematic schematic = new Schematic(name, sizeX, sizeY, sizeZ);

        // Загружаем блоки
        for (int x = 0; x < sizeX; x++) {
            for (int y = 0; y < sizeY; y++) {
                for (int z = 0; z < sizeZ; z++) {
                    String path = "blocks." + x + "," + y + "," + z;
                    String blockData = config.getString(path);

                    if (blockData != null) {
                        try {
                            schematic.setBlock(x, y, z,
                                    org.bukkit.Bukkit.createBlockData(blockData));
                        } catch (IllegalArgumentException e) {
                            plugin.getLogger().warning("Invalid block data: " + blockData);
                        }
                    }
                }
            }
        }

        // НОВОЕ: Загружаем текст табличек
        var signsSection = config.getConfigurationSection("signs");
        if (signsSection != null) {
            for (String coords : signsSection.getKeys(false)) {
                String line0 = config.getString("signs." + coords + ".line0", "");
                String line1 = config.getString("signs." + coords + ".line1", "");
                String line2 = config.getString("signs." + coords + ".line2", "");
                String line3 = config.getString("signs." + coords + ".line3", "");

                schematic.setSignText(coords, new String[]{line0, line1, line2, line3});
            }

            plugin.getLogger().info("Загружено табличек с текстом: " + signsSection.getKeys(false).size());
        }

        schematics.put(name, schematic);
        return schematic;
    }

    public Schematic getSchematic(String name) {
        return schematics.get(name);
    }

    public void remove(Location location, int sizeX, int sizeY, int sizeZ) {
        int startX = location.getBlockX();
        int startY = location.getBlockY();
        int startZ = location.getBlockZ();

        for (int x = 0; x < sizeX; x++) {
            for (int y = 0; y < sizeY; y++) {
                for (int z = 0; z < sizeZ; z++) {
                    Block block = location.getWorld().getBlockAt(startX + x, startY + y, startZ + z);
                    block.setType(Material.AIR);
                }
            }
        }
    }
}