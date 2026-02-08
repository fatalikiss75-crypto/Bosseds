package com.example.tushpHwEvent.commands;

import com.example.tushpHwEvent.TushpHwEvent;
import com.example.tushpHwEvent.utils.MessageUtil;
import com.example.tushpHwEvent.utils.Schematic;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;

public class PositionCommands implements CommandExecutor {

    private final TushpHwEvent plugin;

    public PositionCommands(TushpHwEvent plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            plugin.getMessageUtil().sendMessage(sender, "general.player-only");
            return true;
        }

        if (!sender.hasPermission("tushpevent.admin")) {
            plugin.getMessageUtil().sendMessage(sender, "general.no-permission");
            return true;
        }

        Player player = (Player) sender;

        switch (command.getName().toLowerCase()) {
            case "tushppos1":
                handlePos1(player);
                break;

            case "tushppos2":
                handlePos2(player);
                break;

            case "tushpcopy":
                handleCopy(player, args);
                break;

            case "tushpadskiysave":
                handleAdskiySave(player);
                break;
        }

        return true;
    }

    private void handlePos1(Player player) {
        Location location = player.getLocation();
        plugin.getSchematicManager().setPos1(player, location);

        Map<String, String> placeholders = MessageUtil.createPlaceholders(
                "x", String.valueOf(location.getBlockX()),
                "y", String.valueOf(location.getBlockY()),
                "z", String.valueOf(location.getBlockZ())
        );

        plugin.getMessageUtil().sendMessage(player, "positions.pos1-set", placeholders);
    }

    private void handlePos2(Player player) {
        Location location = player.getLocation();
        plugin.getSchematicManager().setPos2(player, location);

        Map<String, String> placeholders = MessageUtil.createPlaceholders(
                "x", String.valueOf(location.getBlockX()),
                "y", String.valueOf(location.getBlockY()),
                "z", String.valueOf(location.getBlockZ())
        );

        plugin.getMessageUtil().sendMessage(player, "positions.pos2-set", placeholders);
    }

    /**
     * ИСПРАВЛЕНО: Теперь сохраняет текст табличек при копировании
     */
    private void handleCopy(Player player, String[] args) {
        if (!plugin.getSchematicManager().hasSelection(player)) {
            plugin.getMessageUtil().sendMessage(player, "positions.select-positions");
            return;
        }

        String name = "temp";
        if (args.length > 0) {
            name = args[0];
        }

        Schematic schematic = plugin.getSchematicManager().copy(player, name);

        if (schematic == null) {
            player.sendMessage(plugin.getMessageUtil().colorize("&cОшибка при копировании региона!"));
            return;
        }

        // НОВОЕ: Сохраняем текст табличек
        Location pos1 = plugin.getSchematicManager().getPos1(player);
        Location pos2 = plugin.getSchematicManager().getPos2(player);

        int minX = Math.min(pos1.getBlockX(), pos2.getBlockX());
        int minY = Math.min(pos1.getBlockY(), pos2.getBlockY());
        int minZ = Math.min(pos1.getBlockZ(), pos2.getBlockZ());

        int sizeX = schematic.getSizeX();
        int sizeY = schematic.getSizeY();
        int sizeZ = schematic.getSizeZ();

        int signCount = 0;

        for (int x = 0; x < sizeX; x++) {
            for (int y = 0; y < sizeY; y++) {
                for (int z = 0; z < sizeZ; z++) {
                    Block block = pos1.getWorld().getBlockAt(minX + x, minY + y, minZ + z);

                    // Если это табличка - сохраняем текст
                    if (block.getState() instanceof Sign) {
                        Sign sign = (Sign) block.getState();
                        SignSide frontSide = sign.getSide(Side.FRONT);

                        String[] lines = new String[4];
                        lines[0] = frontSide.getLine(0);
                        lines[1] = frontSide.getLine(1);
                        lines[2] = frontSide.getLine(2);
                        lines[3] = frontSide.getLine(3);

                        String coords = x + "," + y + "," + z;
                        schematic.setSignText(coords, lines);

                        signCount++;

                        plugin.getLogger().info("Сохранен текст таблички на " + coords + ": [" + lines[0] + "] [" + lines[1] + "]");
                    }
                }
            }
        }

        if (signCount > 0) {
            player.sendMessage(plugin.getMessageUtil().colorize("&aСохранено табличек с текстом: &e" + signCount));
        }

        Map<String, String> placeholders = MessageUtil.createPlaceholders(
                "id", name
        );

        plugin.getMessageUtil().sendMessage(player, "positions.copy-success", placeholders);
    }

    private void handleAdskiySave(Player player) {
        Schematic schematic = plugin.getSchematicManager().getSchematic("temp");

        if (schematic == null) {
            plugin.getMessageUtil().sendMessage(player, "positions.no-schematic");
            return;
        }

        // Сохраняем схему с именем hellship
        Schematic hellship = new Schematic("hellship",
                schematic.getSizeX(),
                schematic.getSizeY(),
                schematic.getSizeZ());

        // Копируем блоки
        for (int x = 0; x < schematic.getSizeX(); x++) {
            for (int y = 0; y < schematic.getSizeY(); y++) {
                for (int z = 0; z < schematic.getSizeZ(); z++) {
                    hellship.setBlock(x, y, z, schematic.getBlock(x, y, z));
                }
            }
        }

        // НОВОЕ: Копируем текст табличек
        Map<String, String[]> signTexts = schematic.getSignTexts();
        for (Map.Entry<String, String[]> entry : signTexts.entrySet()) {
            hellship.setSignText(entry.getKey(), entry.getValue());
        }

        plugin.getHellShipEvent().setShipSchematic(hellship);
        plugin.getMessageUtil().sendMessage(player, "positions.save-success");

        if (!signTexts.isEmpty()) {
            player.sendMessage(plugin.getMessageUtil().colorize("&aТабличек с текстом: &e" + signTexts.size()));
        }
    }
}