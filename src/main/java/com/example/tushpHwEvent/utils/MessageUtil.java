package com.example.tushpHwEvent.utils;

import com.example.tushpHwEvent.TushpHwEvent;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class MessageUtil {
    
    private final TushpHwEvent plugin;
    private FileConfiguration messages;
    
    public MessageUtil(TushpHwEvent plugin) {
        this.plugin = plugin;
        loadMessages();
    }
    
    public void reload() {
        loadMessages();
    }
    
    private void loadMessages() {
        String language = plugin.getConfig().getString("settings.language", "ru");
        File messagesFile = new File(plugin.getDataFolder(), "messages_" + language + ".yml");
        
        if (!messagesFile.exists()) {
            plugin.saveResource("messages_" + language + ".yml", false);
        }
        
        messages = YamlConfiguration.loadConfiguration(messagesFile);
        
        // Загрузка дефолтных сообщений
        InputStreamReader defaultStream = new InputStreamReader(
                plugin.getResource("messages_" + language + ".yml"),
                StandardCharsets.UTF_8
        );
        YamlConfiguration defaultMessages = YamlConfiguration.loadConfiguration(defaultStream);
        messages.setDefaults(defaultMessages);
    }
    
    public String getMessage(String path) {
        String message = messages.getString(path);
        if (message == null) {
            return ChatColor.RED + "Message not found: " + path;
        }
        return colorize(message);
    }
    
    public String getMessage(String path, Map<String, String> placeholders) {
        String message = getMessage(path);
        
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            message = message.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        
        return message;
    }
    
    public void sendMessage(CommandSender sender, String path) {
        sender.sendMessage(getPrefix() + getMessage(path));
    }
    
    public void sendMessage(CommandSender sender, String path, Map<String, String> placeholders) {
        sender.sendMessage(getPrefix() + getMessage(path, placeholders));
    }
    
    public void sendRawMessage(CommandSender sender, String message) {
        sender.sendMessage(colorize(message));
    }
    
    public void broadcast(String message) {
        plugin.getServer().broadcastMessage(colorize(message));
    }
    
    public String getPrefix() {
        return colorize(messages.getString("general.prefix", "&8[&cTushpEvent&8] &7"));
    }
    
    public String colorize(String message) {
        return ChatColor.translateAlternateColorCodes('&', message);
    }
    
    public static Map<String, String> createPlaceholders(String... keyValuePairs) {
        Map<String, String> placeholders = new HashMap<>();
        
        for (int i = 0; i < keyValuePairs.length; i += 2) {
            if (i + 1 < keyValuePairs.length) {
                placeholders.put(keyValuePairs[i], keyValuePairs[i + 1]);
            }
        }
        
        return placeholders;
    }
}
