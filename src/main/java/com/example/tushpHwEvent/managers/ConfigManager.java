package com.example.tushpHwEvent.managers;

import com.example.tushpHwEvent.TushpHwEvent;
import org.bukkit.configuration.file.FileConfiguration;

public class ConfigManager {
    
    private final TushpHwEvent plugin;
    private FileConfiguration config;
    
    public ConfigManager(TushpHwEvent plugin) {
        this.plugin = plugin;
        plugin.saveDefaultConfig();
        this.config = plugin.getConfig();
    }
    
    public void reload() {
        plugin.reloadConfig();
        this.config = plugin.getConfig();
    }
    
    public FileConfiguration getConfig() {
        return config;
    }
    
    // Основные настройки
    public String getPrefix() {
        return config.getString("settings.prefix", "&8[&cTushpEvent&8] &7");
    }
    
    public int getMinPlayers() {
        return config.getInt("settings.min-players", 3);
    }
    
    public boolean isDebugMode() {
        return config.getBoolean("settings.debug", false);
    }
    
    // Адский корабль
    public boolean isHellShipEnabled() {
        return config.getBoolean("hell-ship.enabled", true);
    }
    
    public int getHellShipInterval() {
        return config.getInt("hell-ship.interval", 3600);
    }
    
    public int getHellShipRandomOffset() {
        return config.getInt("hell-ship.random-offset", 600);
    }
    
    public int getHellShipDuration() {
        return config.getInt("hell-ship.duration", 1800);
    }
    
    public int getHellShipPreparationTime() {
        return config.getInt("hell-ship.preparation-time", 30);
    }
    
    public int getHellShipWaves() {
        return config.getInt("hell-ship.waves", 6);
    }
    
    public int getHellShipWaveDelay() {
        return config.getInt("hell-ship.wave-delay", 60);
    }
    
    public int getHellShipBarrelsPerWave() {
        return config.getInt("hell-ship.barrels-per-wave", 5);
    }
    
    public int getHellShipBarrelRadius() {
        return config.getInt("hell-ship.barrel-spawn-radius", 50);
    }
    
    public boolean isHellShipBlockBreakProtected() {
        return config.getBoolean("hell-ship.protection.block-break", true);
    }
    
    public boolean isHellShipBlockPlaceProtected() {
        return config.getBoolean("hell-ship.protection.block-place", true);
    }
    
    public boolean isHellShipExplosionsProtected() {
        return config.getBoolean("hell-ship.protection.explosions", true);
    }
    
    public boolean isHellShipFireProtected() {
        return config.getBoolean("hell-ship.protection.fire", true);
    }
    
    public int getHellShipProtectionRadius() {
        return config.getInt("hell-ship.protection.radius", 100);
    }
    
    // Награда за поимку
    public boolean isHeadTrophyEnabled() {
        return config.getBoolean("head-trophy.enabled", true);
    }
    
    public int getHeadTrophyInterval() {
        return config.getInt("head-trophy.interval", 7200);
    }
    
    public int getHeadTrophyRandomOffset() {
        return config.getInt("head-trophy.random-offset", 1200);
    }
    
    public int getHeadTrophyDuration() {
        return config.getInt("head-trophy.duration", 600);
    }
    
    public int getHeadTrophyMinReward() {
        return config.getInt("head-trophy.reward.min", 500000);
    }
    
    public int getHeadTrophyMaxReward() {
        return config.getInt("head-trophy.reward.max", 4000000);
    }
    
    public int getHeadTrophyPerSecondReward() {
        return config.getInt("head-trophy.reward.per-second", 10000);
    }
    
    public int getHeadTrophyKillerBonus() {
        return config.getInt("head-trophy.reward.killer-bonus", 100000);
    }
    
    public boolean isHeadTrophyTeleportDisabled() {
        return config.getBoolean("head-trophy.protection.disable-teleport", true);
    }
    
    public boolean isHeadTrophyFlyDisabled() {
        return config.getBoolean("head-trophy.protection.disable-fly", true);
    }
    
    public boolean isHeadTrophyGlowingEnabled() {
        return config.getBoolean("head-trophy.effects.glowing", true);
    }
    
    public boolean isHeadTrophySpeedEnabled() {
        return config.getBoolean("head-trophy.effects.speed.enabled", true);
    }
    
    public int getHeadTrophySpeedLevel() {
        return config.getInt("head-trophy.effects.speed.level", 1);
    }
    
    public boolean isHeadTrophyResistanceEnabled() {
        return config.getBoolean("head-trophy.effects.resistance.enabled", true);
    }
    
    public int getHeadTrophyResistanceLevel() {
        return config.getInt("head-trophy.effects.resistance.level", 1);
    }
    
    // Данные
    public void setLastHellShipTime(long time) {
        config.set("data.last-hell-ship", time);
        plugin.saveConfig();
    }
    
    public long getLastHellShipTime() {
        return config.getLong("data.last-hell-ship", 0);
    }
    
    public void setLastHeadTrophyTime(long time) {
        config.set("data.last-head-trophy", time);
        plugin.saveConfig();
    }
    
    public long getLastHeadTrophyTime() {
        return config.getLong("data.last-head-trophy", 0);
    }
}
