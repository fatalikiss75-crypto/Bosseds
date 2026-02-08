package com.example.tushpHwEvent.listeners;

import com.example.tushpHwEvent.TushpHwEvent;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;

public class EventProtectionListener implements Listener {
    
    private final TushpHwEvent plugin;
    
    public EventProtectionListener(TushpHwEvent plugin) {
        this.plugin = plugin;
    }
    
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (!plugin.getHellShipEvent().isRunning()) {
            return;
        }
        
        if (!plugin.getConfigManager().isHellShipBlockBreakProtected()) {
            return;
        }
        
        Location shipLoc = plugin.getHellShipEvent().getShipLocation();
        if (shipLoc == null) {
            return;
        }
        
        Location blockLoc = event.getBlock().getLocation();
        
        if (!shipLoc.getWorld().equals(blockLoc.getWorld())) {
            return;
        }
        
        double distance = shipLoc.distance(blockLoc);
        int protectionRadius = plugin.getHellShipEvent().getProtectionRadius();
        
        if (distance <= protectionRadius) {
            Player player = event.getPlayer();
            
            if (!player.hasPermission("tushpevent.admin")) {
                event.setCancelled(true);
                player.sendMessage(plugin.getMessageUtil().colorize(
                    "&cНельзя ломать блоки в зоне ивента!"));
            }
        }
    }
    
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!plugin.getHellShipEvent().isRunning()) {
            return;
        }
        
        if (!plugin.getConfigManager().isHellShipBlockPlaceProtected()) {
            return;
        }
        
        Location shipLoc = plugin.getHellShipEvent().getShipLocation();
        if (shipLoc == null) {
            return;
        }
        
        Location blockLoc = event.getBlock().getLocation();
        
        if (!shipLoc.getWorld().equals(blockLoc.getWorld())) {
            return;
        }
        
        double distance = shipLoc.distance(blockLoc);
        int protectionRadius = plugin.getHellShipEvent().getProtectionRadius();
        
        if (distance <= protectionRadius) {
            Player player = event.getPlayer();
            
            if (!player.hasPermission("tushpevent.admin")) {
                event.setCancelled(true);
                player.sendMessage(plugin.getMessageUtil().colorize(
                    "&cНельзя ставить блоки в зоне ивента!"));
            }
        }
    }
    
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (!plugin.getHellShipEvent().isRunning()) {
            return;
        }
        
        if (!plugin.getConfigManager().isHellShipExplosionsProtected()) {
            return;
        }
        
        Location shipLoc = plugin.getHellShipEvent().getShipLocation();
        if (shipLoc == null) {
            return;
        }
        
        Location explodeLoc = event.getLocation();
        
        if (!shipLoc.getWorld().equals(explodeLoc.getWorld())) {
            return;
        }
        
        double distance = shipLoc.distance(explodeLoc);
        int protectionRadius = plugin.getHellShipEvent().getProtectionRadius();
        
        if (distance <= protectionRadius) {
            event.blockList().clear();
        }
    }
    
    @EventHandler
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!plugin.getHellShipEvent().isRunning()) {
            return;
        }
        
        // Добавляем игрока как участника, если он атакует моба ивента
        if (event.getDamager() instanceof Player) {
            Player player = (Player) event.getDamager();
            
            Location shipLoc = plugin.getHellShipEvent().getShipLocation();
            if (shipLoc == null) {
                return;
            }
            
            Location entityLoc = event.getEntity().getLocation();
            
            if (!shipLoc.getWorld().equals(entityLoc.getWorld())) {
                return;
            }
            
            double distance = shipLoc.distance(entityLoc);
            int protectionRadius = plugin.getHellShipEvent().getProtectionRadius();
            
            if (distance <= protectionRadius) {
                plugin.getHellShipEvent().addParticipant(player);
            }
        }
    }
    
    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        // Можно добавить дополнительные дропы с мобов ивента
        if (!plugin.getHellShipEvent().isRunning()) {
            return;
        }
        
        Location shipLoc = plugin.getHellShipEvent().getShipLocation();
        if (shipLoc == null) {
            return;
        }
        
        Location entityLoc = event.getEntity().getLocation();
        
        if (!shipLoc.getWorld().equals(entityLoc.getWorld())) {
            return;
        }
        
        double distance = shipLoc.distance(entityLoc);
        int protectionRadius = plugin.getHellShipEvent().getProtectionRadius();
        
        if (distance <= protectionRadius) {
            // Моб из ивента - можно добавить дополнительные дропы
            // event.getDrops().add(new ItemStack(Material.DIAMOND));
        }
    }
}
