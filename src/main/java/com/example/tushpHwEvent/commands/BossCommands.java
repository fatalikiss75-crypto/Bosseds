package com.example.tushpHwEvent.commands;

import com.example.tushpHwEvent.TushpHwEvent;
import com.example.tushpHwEvent.events.boss.BossEvent;
import com.example.tushpHwEvent.utils.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class BossCommands {

    private final TushpHwEvent plugin;

    public BossCommands(TushpHwEvent plugin) {
        this.plugin = plugin;
    }

    public boolean handleBossCommand(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendBossUsage(sender);
            return true;
        }

        String subCommand = args[1].toLowerCase();

        switch (subCommand) {
            case "start":
                handleBossStart(sender);
                break;

            case "stop":
                handleBossStop(sender);
                break;

            case "setspawn":
                handleBossSetSpawn(sender);
                break;

            case "loot":
                handleBossLootMenu(sender);
                break;

            default:
                sendBossUsage(sender);
                break;
        }

        return true;
    }

    private void handleBossStart(CommandSender sender) {
        if (plugin.getBossEvent().isRunning()) {
            sender.sendMessage(plugin.getMessageUtil().colorize("&cÐ˜Ð²ÐµÐ½Ñ‚ Ð±Ð¾ÑÑÐ° ÑƒÐ¶Ðµ Ð·Ð°Ð¿ÑƒÑ‰ÐµÐ½!"));
            return;
        }

        if (plugin.getBossEvent().getSpawnLocation() == null) {
            sender.sendMessage(plugin.getMessageUtil().colorize("&cÐ¡Ð½Ð°Ñ‡Ð°Ð»Ð° ÑƒÑÑ‚Ð°Ð½Ð¾Ð²Ð¸Ñ‚Ðµ Ñ‚Ð¾Ñ‡ÐºÑƒ ÑÐ¿Ð°Ð²Ð½Ð° Ð±Ð¾ÑÑÐ° Ñ Ð¿Ð¾Ð¼Ð¾Ñ‰ÑŒÑŽ &e/tushpevent boss setspawn"));
            return;
        }

        plugin.getBossEvent().start();
        sender.sendMessage(plugin.getMessageUtil().colorize("&aÐ˜Ð²ÐµÐ½Ñ‚ Ð±Ð¾ÑÑÐ° ÑƒÑÐ¿ÐµÑˆÐ½Ð¾ Ð·Ð°Ð¿ÑƒÑ‰ÐµÐ½!"));
    }

    private void handleBossStop(CommandSender sender) {
        if (!plugin.getBossEvent().isRunning()) {
            sender.sendMessage(plugin.getMessageUtil().colorize("&cÐ˜Ð²ÐµÐ½Ñ‚ Ð±Ð¾ÑÑÐ° Ð½Ðµ Ð·Ð°Ð¿ÑƒÑ‰ÐµÐ½!"));
            return;
        }

        plugin.getBossEvent().stop();
        sender.sendMessage(plugin.getMessageUtil().colorize("&cÐ˜Ð²ÐµÐ½Ñ‚ Ð±Ð¾ÑÑÐ° Ð¾ÑÑ‚Ð°Ð½Ð¾Ð²Ð»ÐµÐ½!"));
    }

    private void handleBossSetSpawn(CommandSender sender) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(plugin.getMessageUtil().colorize("&cÐÑ‚Ð° ÐºÐ¾Ð¼Ð°Ð½Ð´Ð° Ð´Ð¾ÑÑ‚ÑƒÐ¿Ð½Ð° Ñ‚Ð¾Ð»ÑŒÐºÐ¾ Ð¸Ð³Ñ€Ð¾ÐºÐ°Ð¼!"));
            return;
        }

        Player player = (Player) sender;

        plugin.getBossEvent().setSpawnLocation(player.getLocation());

        Map<String, String> placeholders = MessageUtil.createPlaceholders(
                "x", String.valueOf(player.getLocation().getBlockX()),
                "y", String.valueOf(player.getLocation().getBlockY()),
                "z", String.valueOf(player.getLocation().getBlockZ())
        );

        sender.sendMessage(plugin.getMessageUtil().colorize(
                "&aÐ¢Ð¾Ñ‡ÐºÐ° ÑÐ¿Ð°Ð²Ð½Ð° Ð±Ð¾ÑÑÐ° ÑƒÑÑ‚Ð°Ð½Ð¾Ð²Ð»ÐµÐ½Ð°: &e{x}, {y}, {z}".replace("{x}", placeholders.get("x"))
                        .replace("{y}", placeholders.get("y"))
                        .replace("{z}", placeholders.get("z"))
        ));
    }

    private void handleBossLootMenu(CommandSender sender) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(plugin.getMessageUtil().colorize("&cÐÑ‚Ð° ÐºÐ¾Ð¼Ð°Ð½Ð´Ð° Ð´Ð¾ÑÑ‚ÑƒÐ¿Ð½Ð° Ñ‚Ð¾Ð»ÑŒÐºÐ¾ Ð¸Ð³Ñ€Ð¾ÐºÐ°Ð¼!"));
            return;
        }

        Player player = (Player) sender;

        // Ð¡Ð¾Ð·Ð´Ð°ÐµÐ¼ Ð¼ÐµÐ½ÑŽ Ð²Ñ‹Ð±Ð¾Ñ€Ð° Ð±Ð¾ÑÑÐ°
        Inventory menu = Bukkit.createInventory(null, 9, ChatColor.RED + "" + ChatColor.BOLD + "Ð’Ñ‹Ð±Ð¾Ñ€ Ð±Ð¾ÑÑÐ° Ð´Ð»Ñ Ð½Ð°ÑÑ‚Ñ€Ð¾Ð¹ÐºÐ¸ Ð»ÑƒÑ‚Ð°");

        // Ð”Ð¾Ð±Ð°Ð²Ð»ÑÐµÐ¼ Ð³Ð¾Ð»Ð¾Ð²Ñ‹ Ð±Ð¾ÑÑÐ¾Ð²
        for (BossEvent.BossType type : BossEvent.BossType.values()) {
            ItemStack item = getBossIcon(type);
            menu.addItem(item);
        }

        player.openInventory(menu);
    }

    private ItemStack getBossIcon(BossEvent.BossType type) {
        Material material;

        switch (type) {
            case WITHER_SKELETON:
                material = Material.WITHER_SKELETON_SKULL;
                break;
            case WARDEN:
                material = Material.SCULK;
                break;
            case BREEZE:
                material = Material.NETHER_STAR;
                break;
            case SNIFFER:
                material = Material.SNIFFER_EGG;
                break;
            case ILLUSIONER:
                material = Material.ENCHANTED_BOOK;
                break;
            default:
                material = Material.BARRIER;
        }

        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(ChatColor.YELLOW + "" + ChatColor.BOLD + type.getDisplayName());

        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "HP: " + ChatColor.WHITE + (int) type.getDefaultHealth());
        lore.add(ChatColor.GRAY + "Ð£Ñ€Ð¾Ð½: " + ChatColor.WHITE + (int) type.getDefaultDamage());
        lore.add(ChatColor.GRAY + "ÐÐ°Ð³Ñ€Ð°Ð´Ð°: " + ChatColor.GOLD + type.getRewardRubies() + " Ñ€ÑƒÐ±Ð¸Ð½Ð¾Ð²");
        lore.add("");
        lore.add(ChatColor.GREEN + "â–¶ ÐÐ°Ð¶Ð¼Ð¸Ñ‚Ðµ, Ñ‡Ñ‚Ð¾Ð±Ñ‹ Ð½Ð°ÑÑ‚Ñ€Ð¾Ð¸Ñ‚ÑŒ Ð»ÑƒÑ‚");

        meta.setLore(lore);
        item.setItemMeta(meta);

        return item;
    }

    public void openBossLootEditor(Player player, BossEvent.BossType type) {
        // Ð¡Ð¾Ð·Ð´Ð°ÐµÐ¼ Ð¸Ð½Ð²ÐµÐ½Ñ‚Ð°Ñ€ÑŒ Ð´Ð»Ñ Ñ€ÐµÐ´Ð°ÐºÑ‚Ð¸Ñ€Ð¾Ð²Ð°Ð½Ð¸Ñ Ð»ÑƒÑ‚Ð°
        Inventory lootMenu = Bukkit.createInventory(null, 54,
                ChatColor.DARK_RED + "Ð›ÑƒÑ‚: " + type.getDisplayName());

        // ÐšÐ½Ð¾Ð¿ÐºÐ° ÑÐ¾Ñ…Ñ€Ð°Ð½ÐµÐ½Ð¸Ñ (Ð·ÐµÐ»ÐµÐ½Ð¾Ðµ ÑÑ‚ÐµÐºÐ»Ð¾)
        ItemStack saveButton = new ItemStack(Material.LIME_STAINED_GLASS_PANE);
        ItemMeta saveMeta = saveButton.getItemMeta();
        saveMeta.setDisplayName(ChatColor.GREEN + "" + ChatColor.BOLD + "âœ” Ð¡ÐžÐ¥Ð ÐÐÐ˜Ð¢Ð¬");
        List<String> saveLore = new ArrayList<>();
        saveLore.add(ChatColor.GRAY + "Ð¡Ð¾Ñ…Ñ€Ð°Ð½Ð¸Ñ‚ÑŒ Ñ‚ÐµÐºÑƒÑ‰Ð¸Ð¹ Ð»ÑƒÑ‚");
        saveMeta.setLore(saveLore);
        saveButton.setItemMeta(saveMeta);

        // ÐšÐ½Ð¾Ð¿ÐºÐ° Ð¾Ñ‚Ð¼ÐµÐ½Ñ‹ (ÐºÑ€Ð°ÑÐ½Ð¾Ðµ ÑÑ‚ÐµÐºÐ»Ð¾)
        ItemStack cancelButton = new ItemStack(Material.RED_STAINED_GLASS_PANE);
        ItemMeta cancelMeta = cancelButton.getItemMeta();
        cancelMeta.setDisplayName(ChatColor.RED + "" + ChatColor.BOLD + "âœ– ÐžÐ¢ÐœÐ•ÐÐ˜Ð¢Ð¬");
        List<String> cancelLore = new ArrayList<>();
        cancelLore.add(ChatColor.GRAY + "Ð—Ð°ÐºÑ€Ñ‹Ñ‚ÑŒ Ð±ÐµÐ· ÑÐ¾Ñ…Ñ€Ð°Ð½ÐµÐ½Ð¸Ñ");
        cancelMeta.setLore(cancelLore);
        cancelButton.setItemMeta(cancelMeta);

        // Ð Ð°Ð·Ð¼ÐµÑ‰Ð°ÐµÐ¼ ÐºÐ½Ð¾Ð¿ÐºÐ¸
        lootMenu.setItem(45, saveButton);
        lootMenu.setItem(53, cancelButton);

        // Ð˜Ð½Ñ„Ð¾Ñ€Ð¼Ð°Ñ†Ð¸Ð¾Ð½Ð½Ð°Ñ Ð¿Ð°Ð½ÐµÐ»ÑŒ
        ItemStack info = new ItemStack(Material.PAPER);
        ItemMeta infoMeta = info.getItemMeta();
        infoMeta.setDisplayName(ChatColor.YELLOW + "" + ChatColor.BOLD + "â„¹ Ð˜Ð½Ñ„Ð¾Ñ€Ð¼Ð°Ñ†Ð¸Ñ");
        List<String> infoLore = new ArrayList<>();
        infoLore.add(ChatColor.GRAY + "ÐŸÐ¾Ð»Ð¾Ð¶Ð¸Ñ‚Ðµ Ð¿Ñ€ÐµÐ´Ð¼ÐµÑ‚Ñ‹ Ð² Ð¸Ð½Ð²ÐµÐ½Ñ‚Ð°Ñ€ÑŒ");
        infoLore.add(ChatColor.GRAY + "ÐžÐ½Ð¸ Ð±ÑƒÐ´ÑƒÑ‚ Ð²Ñ‹Ð¿Ð°Ð´Ð°Ñ‚ÑŒ Ð¿Ð¾ÑÐ»Ðµ");
        infoLore.add(ChatColor.GRAY + "ÑƒÐ±Ð¸Ð¹ÑÑ‚Ð²Ð° Ð±Ð¾ÑÑÐ°");
        infoLore.add("");
        infoLore.add(ChatColor.GREEN + "Ð¡Ð¾Ñ…Ñ€Ð°Ð½Ð¸Ñ‚ÑŒ: " + ChatColor.WHITE + "ÐÐ°Ð¶Ð¼Ð¸Ñ‚Ðµ Ð·ÐµÐ»ÐµÐ½ÑƒÑŽ Ð¿Ð°Ð½ÐµÐ»ÑŒ");
        infoLore.add(ChatColor.RED + "ÐžÑ‚Ð¼ÐµÐ½Ð¸Ñ‚ÑŒ: " + ChatColor.WHITE + "ÐÐ°Ð¶Ð¼Ð¸Ñ‚Ðµ ÐºÑ€Ð°ÑÐ½ÑƒÑŽ Ð¿Ð°Ð½ÐµÐ»ÑŒ");
        infoMeta.setLore(infoLore);
        info.setItemMeta(infoMeta);

        lootMenu.setItem(49, info);

        // ÐžÑ‚ÐºÑ€Ñ‹Ð²Ð°ÐµÐ¼ Ð¼ÐµÐ½ÑŽ
        player.openInventory(lootMenu);

        // Ð¡Ð¾Ñ…Ñ€Ð°Ð½ÑÐµÐ¼ Ð² Ð¼ÐµÑ‚Ð°Ð´Ð°Ð½Ð½Ñ‹Ðµ Ð¸Ð³Ñ€Ð¾ÐºÐ°, ÐºÐ°ÐºÐ¾Ð³Ð¾ Ð±Ð¾ÑÑÐ° Ñ€ÐµÐ´Ð°ÐºÑ‚Ð¸Ñ€ÑƒÐµÐ¼
        player.setMetadata("editing_boss_loot", new org.bukkit.metadata.FixedMetadataValue(plugin, type.getId()));
    }

    private void sendBossUsage(CommandSender sender) {
        sender.sendMessage(plugin.getMessageUtil().colorize(
                "&8&m          &r &cÐ˜Ð²ÐµÐ½Ñ‚ Ð‘Ð¾ÑÑ - Ð¡Ð¿Ñ€Ð°Ð²ÐºÐ° &8&m          \n" +
                        "&e/tushpevent boss start &7- Ð—Ð°Ð¿ÑƒÑÑ‚Ð¸Ñ‚ÑŒ Ð¸Ð²ÐµÐ½Ñ‚ Ð±Ð¾ÑÑÐ°\n" +
                        "&e/tushpevent boss stop &7- ÐžÑÑ‚Ð°Ð½Ð¾Ð²Ð¸Ñ‚ÑŒ Ð¸Ð²ÐµÐ½Ñ‚ Ð±Ð¾ÑÑÐ°\n" +
                        "&e/tushpevent boss setspawn &7- Ð£ÑÑ‚Ð°Ð½Ð¾Ð²Ð¸Ñ‚ÑŒ Ñ‚Ð¾Ñ‡ÐºÑƒ ÑÐ¿Ð°Ð²Ð½Ð° Ð±Ð¾ÑÑÐ°\n" +
                        "&e/tushpevent boss loot &7- ÐžÑ‚ÐºÑ€Ñ‹Ñ‚ÑŒ Ð¼ÐµÐ½ÑŽ Ð½Ð°ÑÑ‚Ñ€Ð¾Ð¹ÐºÐ¸ Ð»ÑƒÑ‚Ð°\n" +
                        "&8&m                                      "
        ));
    }

    public List<String> getBossTabComplete(String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 2) {
            completions.add("start");
            completions.add("stop");
            completions.add("setspawn");
            completions.add("loot");
        }

        return completions;
    }
}