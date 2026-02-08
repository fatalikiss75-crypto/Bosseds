package com.example.tushpHwEvent.listeners;

import com.example.tushpHwEvent.TushpHwEvent;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;

public class BossEventListener implements Listener {
    
    private final TushpHwEvent plugin;
    
    public BossEventListener(TushpHwEvent plugin) {
        this.plugin = plugin;
    }
    
    @EventHandler(priority = EventPriority.MONITOR)
    public void onBossDeath(EntityDeathEvent event) {
        if (!plugin.getBossEvent().isRunning()) {
            return;
        }
        
        LivingEntity entity = event.getEntity();
        LivingEntity currentBoss = plugin.getBossEvent().getCurrentBoss();
        
        if (currentBoss == null || !entity.equals(currentBoss)) {
            return;
        }
        
        // Очистка дропа - мы сами его спавним
        event.getDrops().clear();
        event.setDroppedExp(0);
        
        // Получение убийцы
        Player killer = entity.getKiller();
        
        if (killer == null) {
            // Если босс умер не от игрока - завершаем ивент без наград
            plugin.getBossEvent().stop();
            return;
        }
        
        // Обработка убийства босса
        plugin.getBossEvent().onBossKilled(killer);
    }
    
    @EventHandler
    public void onBossDamage(EntityDamageByEntityEvent event) {
        if (!plugin.getBossEvent().isRunning()) {
            return;
        }
        
        LivingEntity currentBoss = plugin.getBossEvent().getCurrentBoss();
        
        if (currentBoss == null) {
            return;
        }
        
        // Если босса атакует игрок - добавляем его в участники
        if (event.getDamager() instanceof Player && event.getEntity().equals(currentBoss)) {
            Player player = (Player) event.getDamager();
            plugin.getBossEvent().addParticipant(player);
        }
    }
}
