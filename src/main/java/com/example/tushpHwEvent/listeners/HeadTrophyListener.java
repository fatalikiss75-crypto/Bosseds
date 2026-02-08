package com.example.tushpHwEvent.listeners;

import com.example.tushpHwEvent.TushpHwEvent;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;

public class HeadTrophyListener implements Listener {

    private final TushpHwEvent plugin;

    public HeadTrophyListener(TushpHwEvent plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!plugin.getHeadTrophyEvent().isRunning()) {
            return;
        }

        Player victim = event.getEntity();

        if (!plugin.getHeadTrophyEvent().isTarget(victim)) {
            return;
        }

        Player killer = victim.getKiller();

        if (killer == null) {
            // Цель умерла не от игрока - выбираем новую цель
            return;
        }

        // Обрабатываем убийство цели
        plugin.getHeadTrophyEvent().onTargetKilled(killer);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        if (!plugin.getHeadTrophyEvent().isRunning()) {
            return;
        }

        if (!plugin.getConfigManager().isHeadTrophyTeleportDisabled()) {
            return;
        }

        Player player = event.getPlayer();

        if (!plugin.getHeadTrophyEvent().isTarget(player)) {
            return;
        }

        // Запрещаем телепортацию через команды
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.COMMAND ||
                event.getCause() == PlayerTeleportEvent.TeleportCause.PLUGIN) {

            event.setCancelled(true);
            player.sendMessage(plugin.getMessageUtil().colorize(
                    "&cВо время ивента телепортация запрещена!"));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
        if (!plugin.getHeadTrophyEvent().isRunning()) {
            return;
        }

        Player player = event.getPlayer();

        if (!plugin.getHeadTrophyEvent().isTarget(player)) {
            return;
        }

        String command = event.getMessage().toLowerCase();

        // Список запрещенных команд из конфига
        var blockedCommands = plugin.getConfig().getStringList("head-trophy.protection.blocked-commands");

        if (blockedCommands.isEmpty()) {
            // Дефолтный список
            blockedCommands = java.util.Arrays.asList(
                    "/spawn", "/home", "/warp", "/tp", "/teleport",
                    "/tpa", "/tpaccept", "/back", "/rtp", "/wild",
                    "/fly", "/god", "/vanish", "/gm", "/gamemode"
            );
        }

        for (String blocked : blockedCommands) {
            if (command.startsWith(blocked.toLowerCase())) {
                event.setCancelled(true);
                player.sendMessage(plugin.getMessageUtil().colorize(
                        "&cВо время ивента эта команда запрещена!"));
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        if (!plugin.getHeadTrophyEvent().isRunning()) {
            return;
        }

        Player player = event.getPlayer();

        if (!plugin.getHeadTrophyEvent().isTarget(player)) {
            return;
        }

        // Запрещаем выбрасывать трофейную голову
        if (plugin.getHeadTrophyEvent().isTrophyHead(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "" + ChatColor.BOLD + "Трофей Победы нельзя снять с головы!");
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
        }
    }

    /**
     * Защита от снятия головы через инвентарь
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!plugin.getHeadTrophyEvent().isRunning()) {
            return;
        }

        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getWhoClicked();

        if (!plugin.getHeadTrophyEvent().isTarget(player)) {
            return;
        }

        // Проверяем, пытается ли игрок взаимодействовать с слотом шлема
        if (event.getSlot() == 39) { // Слот шлема
            ItemStack item = event.getCurrentItem();

            // Если пытается снять трофейную голову
            if (plugin.getHeadTrophyEvent().isTrophyHead(item)) {
                event.setCancelled(true);
                player.sendMessage(ChatColor.RED + "" + ChatColor.BOLD + "Трофей Победы нельзя снять с головы!");
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                player.updateInventory();
                return;
            }
        }

        // Проверяем, не пытается ли надеть обычный шлем вместо трофея
        if (event.getSlot() == 39) {
            ItemStack cursor = event.getCursor();

            if (cursor != null && cursor.getType() != Material.AIR) {
                // Пытается надеть что-то на голову вместо трофея
                ItemStack currentHelmet = player.getInventory().getHelmet();

                if (plugin.getHeadTrophyEvent().isTrophyHead(currentHelmet)) {
                    event.setCancelled(true);
                    player.sendMessage(ChatColor.RED + "" + ChatColor.BOLD + "Трофей Победы нельзя снять с головы!");
                    player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                    player.updateInventory();
                }
            }
        }

        // Shift-клик защита
        if (event.isShiftClick()) {
            ItemStack item = event.getCurrentItem();
            if (plugin.getHeadTrophyEvent().isTrophyHead(item)) {
                event.setCancelled(true);
                player.sendMessage(ChatColor.RED + "" + ChatColor.BOLD + "Трофей Победы нельзя снять с головы!");
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                player.updateInventory();
            }
        }
    }

    /**
     * Защита от перемещения головы перетаскиванием
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!plugin.getHeadTrophyEvent().isRunning()) {
            return;
        }

        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getWhoClicked();

        if (!plugin.getHeadTrophyEvent().isTarget(player)) {
            return;
        }

        // Проверяем, затрагивает ли перетаскивание слот шлема
        if (event.getRawSlots().contains(39)) {
            ItemStack helmet = player.getInventory().getHelmet();

            if (plugin.getHeadTrophyEvent().isTrophyHead(helmet)) {
                event.setCancelled(true);
                player.sendMessage(ChatColor.RED + "" + ChatColor.BOLD + "Трофей Победы нельзя снять с головы!");
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                player.updateInventory();
            }
        }
    }

    /**
     * Защита от снятия головы правым кликом
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (!plugin.getHeadTrophyEvent().isRunning()) {
            return;
        }

        Player player = event.getPlayer();

        if (!plugin.getHeadTrophyEvent().isTarget(player)) {
            return;
        }

        // Проверяем, пытается ли игрок надеть что-то на голову
        ItemStack item = event.getItem();
        if (item != null && item.getType() != Material.AIR) {
            // Если это предмет, который можно надеть на голову
            if (isHelmet(item.getType())) {
                ItemStack currentHelmet = player.getInventory().getHelmet();

                if (plugin.getHeadTrophyEvent().isTrophyHead(currentHelmet)) {
                    event.setCancelled(true);
                    player.sendMessage(ChatColor.RED + "" + ChatColor.BOLD + "Трофей Победы нельзя снять с головы!");
                    player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                }
            }
        }
    }

    /**
     * Проверяет, является ли материал шлемом
     */
    private boolean isHelmet(Material material) {
        String name = material.name();
        return name.endsWith("_HELMET") ||
                name.equals("CARVED_PUMPKIN") ||
                name.equals("PLAYER_HEAD") ||
                name.equals("ZOMBIE_HEAD") ||
                name.equals("CREEPER_HEAD") ||
                name.equals("DRAGON_HEAD") ||
                name.equals("SKELETON_SKULL") ||
                name.equals("WITHER_SKELETON_SKULL") ||
                name.equals("PIGLIN_HEAD");
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (!plugin.getHeadTrophyEvent().isRunning()) {
            return;
        }

        Player player = event.getPlayer();

        if (!plugin.getHeadTrophyEvent().isTarget(player)) {
            return;
        }

        // Если цель вышла - выбираем новую цель при следующем тике
        // (обрабатывается в HeadTrophyEvent.tick())
    }
}