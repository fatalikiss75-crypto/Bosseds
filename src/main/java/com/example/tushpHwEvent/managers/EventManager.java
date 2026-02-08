package com.example.tushpHwEvent.managers;

import com.example.tushpHwEvent.TushpHwEvent;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

import java.util.Random;

public class EventManager {
    
    private final TushpHwEvent plugin;
    private final Random random;
    
    private BukkitTask checkTask;
    private long nextHellShipTime;
    private long nextHeadTrophyTime;
    
    public EventManager(TushpHwEvent plugin) {
        this.plugin = plugin;
        this.random = new Random();
        
        calculateNextEventTimes();
    }
    
    public void start() {
        checkTask = Bukkit.getScheduler().runTaskTimer(plugin, this::checkEvents, 20L, 20L);
        
        if (plugin.getConfigManager().isDebugMode()) {
            plugin.getLogger().info("EventManager запущен");
            plugin.getLogger().info("Следующий HellShip через: " + getTimeUntilHellShip() + " сек");
            plugin.getLogger().info("Следующий HeadTrophy через: " + getTimeUntilHeadTrophy() + " сек");
        }
    }
    
    public void shutdown() {
        if (checkTask != null) {
            checkTask.cancel();
        }
    }
    
    private void checkEvents() {
        long currentTime = System.currentTimeMillis() / 1000;
        
        // Проверка адского корабля
        if (plugin.getConfigManager().isHellShipEnabled() && 
            currentTime >= nextHellShipTime &&
            !plugin.getHellShipEvent().isRunning() &&
            !plugin.getHeadTrophyEvent().isRunning()) {
            
            if (hasEnoughPlayers()) {
                plugin.getHellShipEvent().start();
                scheduleNextHellShip();
            }
        }
        
        // Проверка награды за поимку
        if (plugin.getConfigManager().isHeadTrophyEnabled() && 
            currentTime >= nextHeadTrophyTime &&
            !plugin.getHeadTrophyEvent().isRunning() &&
            !plugin.getHellShipEvent().isRunning()) {
            
            if (hasEnoughPlayers()) {
                plugin.getHeadTrophyEvent().start();
                scheduleNextHeadTrophy();
            }
        }
    }
    
    private boolean hasEnoughPlayers() {
        int onlinePlayers = Bukkit.getOnlinePlayers().size();
        int minPlayers = plugin.getConfigManager().getMinPlayers();
        return onlinePlayers >= minPlayers;
    }
    
    private void calculateNextEventTimes() {
        long currentTime = System.currentTimeMillis() / 1000;
        
        // Адский корабль
        long lastHellShip = plugin.getConfigManager().getLastHellShipTime();
        if (lastHellShip == 0) {
            lastHellShip = currentTime;
        }
        
        int hellShipInterval = plugin.getConfigManager().getHellShipInterval();
        int hellShipOffset = plugin.getConfigManager().getHellShipRandomOffset();
        int randomHellShip = random.nextInt(hellShipOffset * 2 + 1) - hellShipOffset;
        
        nextHellShipTime = lastHellShip + hellShipInterval + randomHellShip;
        
        // Награда за поимку
        long lastHeadTrophy = plugin.getConfigManager().getLastHeadTrophyTime();
        if (lastHeadTrophy == 0) {
            lastHeadTrophy = currentTime;
        }
        
        int headTrophyInterval = plugin.getConfigManager().getHeadTrophyInterval();
        int headTrophyOffset = plugin.getConfigManager().getHeadTrophyRandomOffset();
        int randomHeadTrophy = random.nextInt(headTrophyOffset * 2 + 1) - headTrophyOffset;
        
        nextHeadTrophyTime = lastHeadTrophy + headTrophyInterval + randomHeadTrophy;
    }
    
    public void scheduleNextHellShip() {
        long currentTime = System.currentTimeMillis() / 1000;
        
        int interval = plugin.getConfigManager().getHellShipInterval();
        int offset = plugin.getConfigManager().getHellShipRandomOffset();
        int random = this.random.nextInt(offset * 2 + 1) - offset;
        
        nextHellShipTime = currentTime + interval + random;
        plugin.getConfigManager().setLastHellShipTime(currentTime);
        
        if (plugin.getConfigManager().isDebugMode()) {
            plugin.getLogger().info("Следующий HellShip запланирован через: " + (interval + random) + " сек");
        }
    }
    
    public void scheduleNextHeadTrophy() {
        long currentTime = System.currentTimeMillis() / 1000;
        
        int interval = plugin.getConfigManager().getHeadTrophyInterval();
        int offset = plugin.getConfigManager().getHeadTrophyRandomOffset();
        int random = this.random.nextInt(offset * 2 + 1) - offset;
        
        nextHeadTrophyTime = currentTime + interval + random;
        plugin.getConfigManager().setLastHeadTrophyTime(currentTime);
        
        if (plugin.getConfigManager().isDebugMode()) {
            plugin.getLogger().info("Следующий HeadTrophy запланирован через: " + (interval + random) + " сек");
        }
    }
    
    public long getTimeUntilHellShip() {
        long currentTime = System.currentTimeMillis() / 1000;
        long timeLeft = nextHellShipTime - currentTime;
        return Math.max(0, timeLeft);
    }
    
    public long getTimeUntilHeadTrophy() {
        long currentTime = System.currentTimeMillis() / 1000;
        long timeLeft = nextHeadTrophyTime - currentTime;
        return Math.max(0, timeLeft);
    }
    
    public String formatTime(long seconds) {
        if (seconds < 60) {
            return seconds + " сек";
        } else if (seconds < 3600) {
            return (seconds / 60) + " мин " + (seconds % 60) + " сек";
        } else {
            long hours = seconds / 3600;
            long minutes = (seconds % 3600) / 60;
            return hours + " ч " + minutes + " мин";
        }
    }
}
