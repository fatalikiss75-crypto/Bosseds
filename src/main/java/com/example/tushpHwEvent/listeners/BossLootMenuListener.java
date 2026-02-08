package com.example.tushpHwEvent.listeners;

import com.example.tushpHwEvent.TushpHwEvent;
import com.example.tushpHwEvent.commands.BossCommands;
import com.example.tushpHwEvent.events.boss.BossEvent;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class BossLootMenuListener implements Listener {
    
    private final TushpHwEvent plugin;
    private final BossCommands bossCommands;
    
    public BossLootMenuListener(TushpHwEvent plugin, BossCommands bossCommands) {
        this.plugin = plugin;
        this.bossCommands = bossCommands;
    }
    
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        
        Player player = (Player) event.getWhoClicked();
        String title = event.getView().getTitle();
        
        // Меню выбора босса
        if (title.equals(ChatColor.RED + "" + ChatColor.BOLD + "Выбор босса для настройки лута")) {
            event.setCancelled(true);
            
            ItemStack clicked = event.getCurrentItem();
            if (clicked == null || clicked.getType() == Material.AIR) {
                return;
            }
            
            // Определяем, какого босса выбрал игрок
            BossEvent.BossType selectedType = null;
            
            String displayName = ChatColor.stripColor(clicked.getItemMeta().getDisplayName());
            
            for (BossEvent.BossType type : BossEvent.BossType.values()) {
                if (type.getDisplayName().equals(displayName)) {
                    selectedType = type;
                    break;
                }
            }
            
            if (selectedType != null) {
                player.closeInventory();
                bossCommands.openBossLootEditor(player, selectedType);
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.0f);
            }
            
            return;
        }
        
        // Меню редактирования лута
        if (title.startsWith(ChatColor.DARK_RED + "Лут: ")) {
            // Проверяем, не нажал ли игрок на кнопки
            int slot = event.getRawSlot();
            
            // Кнопка сохранения
            if (slot == 45) {
                event.setCancelled(true);
                saveBossLoot(player, event.getInventory());
                player.closeInventory();
                return;
            }
            
            // Кнопка отмены
            if (slot == 53) {
                event.setCancelled(true);
                player.closeInventory();
                player.sendMessage(plugin.getMessageUtil().colorize("&cНастройка лута отменена."));
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                
                // Удаляем метаданные
                if (player.hasMetadata("editing_boss_loot")) {
                    player.removeMetadata("editing_boss_loot", plugin);
                }
                return;
            }
            
            // Информационная панель
            if (slot == 49) {
                event.setCancelled(true);
                return;
            }
            
            // Нижний ряд (слоты 45-53) - запрещаем взаимодействие
            if (slot >= 45 && slot <= 53) {
                event.setCancelled(true);
                return;
            }
        }
    }
    
    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) {
            return;
        }
        
        Player player = (Player) event.getPlayer();
        
        // Очищаем метаданные при закрытии
        if (player.hasMetadata("editing_boss_loot")) {
            player.removeMetadata("editing_boss_loot", plugin);
        }
    }
    
    private void saveBossLoot(Player player, Inventory inventory) {
        if (!player.hasMetadata("editing_boss_loot")) {
            return;
        }
        
        int bossId = player.getMetadata("editing_boss_loot").get(0).asInt();
        BossEvent.BossType type = BossEvent.BossType.getById(bossId);
        
        if (type == null) {
            player.sendMessage(plugin.getMessageUtil().colorize("&cОшибка: босс не найден!"));
            return;
        }
        
        // Собираем предметы (пропускаем нижний ряд с кнопками)
        List<ItemStack> items = new ArrayList<>();
        
        for (int i = 0; i < 45; i++) {
            ItemStack item = inventory.getItem(i);
            if (item != null && item.getType() != Material.AIR) {
                items.add(item.clone());
            }
        }
        
        // Сохраняем лут
        plugin.getBossEvent().saveBossLoot(type, items.toArray(new ItemStack[0]));
        
        player.sendMessage(plugin.getMessageUtil().colorize(
            "&aЛут для босса &e" + type.getDisplayName() + " &aуспешно сохранен!"));
        player.sendMessage(plugin.getMessageUtil().colorize(
            "&7Сохранено предметов: &e" + items.size()));
        
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        
        // Удаляем метаданные
        player.removeMetadata("editing_boss_loot", plugin);
    }
}
