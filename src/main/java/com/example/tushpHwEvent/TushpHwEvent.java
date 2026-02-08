package com.example.tushpHwEvent;

import com.example.tushpHwEvent.commands.BossCommands;
import com.example.tushpHwEvent.commands.MainCommand;
import com.example.tushpHwEvent.commands.PositionCommands;
import com.example.tushpHwEvent.events.boss.BossEvent;
import com.example.tushpHwEvent.events.hellship.HellShipEvent;
import com.example.tushpHwEvent.events.headtrophy.HeadTrophyEvent;
import com.example.tushpHwEvent.listeners.BossEventListener;
import com.example.tushpHwEvent.listeners.BossLootMenuListener;
import com.example.tushpHwEvent.listeners.EventProtectionListener;
import com.example.tushpHwEvent.listeners.HeadTrophyListener;
import com.example.tushpHwEvent.managers.ConfigManager;
import com.example.tushpHwEvent.managers.EventManager;
import com.example.tushpHwEvent.managers.SchematicManager;
import com.example.tushpHwEvent.utils.MessageUtil;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

public final class TushpHwEvent extends JavaPlugin {

    private static TushpHwEvent instance;
    private Economy economy;
    
    private ConfigManager configManager;
    private EventManager eventManager;
    private SchematicManager schematicManager;
    private MessageUtil messageUtil;
    private BossCommands bossCommands;
    
    private HellShipEvent hellShipEvent;
    private HeadTrophyEvent headTrophyEvent;
    private BossEvent bossEvent;

    @Override
    public void onEnable() {
        instance = this;
        
        // Проверка Vault
        if (!setupEconomy()) {
            getLogger().severe("Vault не найден! Плагин отключен.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        
        // Инициализация менеджеров
        configManager = new ConfigManager(this);
        messageUtil = new MessageUtil(this);
        schematicManager = new SchematicManager(this);
        eventManager = new EventManager(this);
        
        // Инициализация ивентов
        hellShipEvent = new HellShipEvent(this);
        headTrophyEvent = new HeadTrophyEvent(this);
        bossEvent = new BossEvent(this);
        
        // Инициализация команд
        bossCommands = new BossCommands(this);
        
        // Регистрация команд
        registerCommands();
        
        // Регистрация слушателей
        registerListeners();
        
        // Запуск менеджера ивентов
        eventManager.start();
        
        getLogger().info("TushpHwEvent успешно загружен!");
        getLogger().info("Автор: tushp");
        getLogger().info("Добавлен новый ивент: Boss Event с 5 боссами!");
    }

    @Override
    public void onDisable() {
        if (eventManager != null) {
            eventManager.shutdown();
        }
        
        if (hellShipEvent != null) {
            hellShipEvent.stop();
        }
        
        if (headTrophyEvent != null) {
            headTrophyEvent.stop();
        }
        
        if (bossEvent != null) {
            bossEvent.stop();
        }
        
        getLogger().info("TushpHwEvent выгружен!");
    }
    
    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            return false;
        }
        
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager()
                .getRegistration(Economy.class);
        
        if (rsp == null) {
            return false;
        }
        
        economy = rsp.getProvider();
        return economy != null;
    }
    
    private void registerCommands() {
        MainCommand mainCommand = new MainCommand(this);
        getCommand("tushpevent").setExecutor(mainCommand);
        getCommand("tushpevent").setTabCompleter(mainCommand);
        
        PositionCommands posCommands = new PositionCommands(this);
        getCommand("tushppos1").setExecutor(posCommands);
        getCommand("tushppos2").setExecutor(posCommands);
        getCommand("tushpcopy").setExecutor(posCommands);
        getCommand("tushpadskiysave").setExecutor(posCommands);
    }
    
    private void registerListeners() {
        getServer().getPluginManager().registerEvents(new EventProtectionListener(this), this);
        getServer().getPluginManager().registerEvents(new HeadTrophyListener(this), this);
        getServer().getPluginManager().registerEvents(new BossEventListener(this), this);
        getServer().getPluginManager().registerEvents(new BossLootMenuListener(this, bossCommands), this);
    }
    
    public void reload() {
        configManager.reload();
        messageUtil.reload();
        
        eventManager.shutdown();
        eventManager = new EventManager(this);
        eventManager.start();
    }
    
    // Getters
    public static TushpHwEvent getInstance() {
        return instance;
    }
    
    public Economy getEconomy() {
        return economy;
    }
    
    public ConfigManager getConfigManager() {
        return configManager;
    }
    
    public EventManager getEventManager() {
        return eventManager;
    }
    
    public SchematicManager getSchematicManager() {
        return schematicManager;
    }
    
    public MessageUtil getMessageUtil() {
        return messageUtil;
    }
    
    public HellShipEvent getHellShipEvent() {
        return hellShipEvent;
    }
    
    public HeadTrophyEvent getHeadTrophyEvent() {
        return headTrophyEvent;
    }
    
    public BossEvent getBossEvent() {
        return bossEvent;
    }
    
    public BossCommands getBossCommands() {
        return bossCommands;
    }
}
