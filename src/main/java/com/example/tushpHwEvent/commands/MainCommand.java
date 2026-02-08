package com.example.tushpHwEvent.commands;

import com.example.tushpHwEvent.TushpHwEvent;
import com.example.tushpHwEvent.utils.MessageUtil;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class MainCommand implements CommandExecutor, TabCompleter {

    private final TushpHwEvent plugin;

    public MainCommand(TushpHwEvent plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("tushpevent.admin")) {
            plugin.getMessageUtil().sendMessage(sender, "general.no-permission");
            return true;
        }

        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "start":
                handleStart(sender, args);
                break;

            case "stop":
                handleStop(sender);
                break;

            case "reload":
                handleReload(sender);
                break;

            case "adskiy":
                handleAdskiy(sender, args);
                break;

            case "headtrophyset":
                handleHeadTrophySet(sender);
                break;

            case "info":
                handleInfo(sender);
                break;

            case "boss":
                return plugin.getBossCommands().handleBossCommand(sender, args);

            default:
                sendUsage(sender);
                break;
        }

        return true;
    }

    private void handleStart(CommandSender sender, String[] args) {
        if (args.length < 2) {
            plugin.getMessageUtil().sendMessage(sender, "commands.start.usage");
            return;
        }

        String eventType = args[1].toLowerCase();

        switch (eventType) {
            case "hellship":
            case "адский":
            case "корабль":
                if (plugin.getHellShipEvent().isRunning()) {
                    plugin.getMessageUtil().sendMessage(sender, "general.event-running");
                    return;
                }

                plugin.getHellShipEvent().start();
                plugin.getMessageUtil().sendMessage(sender, "commands.start.started");
                break;

            case "headtrophy":
            case "голова":
            case "трофей":
                if (plugin.getHeadTrophyEvent().isRunning()) {
                    plugin.getMessageUtil().sendMessage(sender, "general.event-running");
                    return;
                }

                plugin.getHeadTrophyEvent().start();
                plugin.getMessageUtil().sendMessage(sender, "commands.start.started");
                break;

            case "boss":
            case "босс":
                if (plugin.getBossEvent().isRunning()) {
                    sender.sendMessage(plugin.getMessageUtil().colorize("&cИвент босса уже запущен!"));
                    return;
                }

                plugin.getBossEvent().start();
                sender.sendMessage(plugin.getMessageUtil().colorize("&aИвент босса успешно запущен!"));
                break;

            default:
                plugin.getMessageUtil().sendMessage(sender, "commands.start.usage");
                break;
        }
    }

    private void handleStop(CommandSender sender) {
        if (!plugin.getHellShipEvent().isRunning() &&
                !plugin.getHeadTrophyEvent().isRunning() &&
                !plugin.getBossEvent().isRunning()) {
            plugin.getMessageUtil().sendMessage(sender, "general.no-event-running");
            return;
        }

        plugin.getHellShipEvent().stop();
        plugin.getHeadTrophyEvent().stop();
        plugin.getBossEvent().stop();
        plugin.getMessageUtil().sendMessage(sender, "commands.stop.stopped");
    }

    private void handleReload(CommandSender sender) {
        plugin.reload();
        plugin.getMessageUtil().sendMessage(sender, "general.reload");
    }

    private void handleAdskiy(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            plugin.getMessageUtil().sendMessage(sender, "general.player-only");
            return;
        }

        if (args.length < 3) {
            plugin.getMessageUtil().sendMessage(sender, "commands.adskiy.usage");
            return;
        }

        Player player = (Player) sender;

        try {
            int wave = Integer.parseInt(args[1]);

            if (wave < 1 || wave > 6) {
                plugin.getMessageUtil().sendMessage(sender, "commands.adskiy.invalid-wave");
                return;
            }

            if (!args[2].equalsIgnoreCase("add")) {
                plugin.getMessageUtil().sendMessage(sender, "commands.adskiy.usage");
                return;
            }

            // Получаем сундук, на который смотрит игрок
            Block targetBlock = player.getTargetBlock(null, 5);

            if (targetBlock.getType() != Material.CHEST &&
                    targetBlock.getType() != Material.TRAPPED_CHEST &&
                    targetBlock.getType() != Material.BARREL) {
                plugin.getMessageUtil().sendMessage(sender, "commands.adskiy.no-chest");
                return;
            }

            if (targetBlock.getState() instanceof Chest) {
                Chest chest = (Chest) targetBlock.getState();
                ItemStack[] contents = chest.getInventory().getContents();

                plugin.getHellShipEvent().saveWaveLoot(wave, contents);

                Map<String, String> placeholders = MessageUtil.createPlaceholders(
                        "wave", String.valueOf(wave)
                );

                plugin.getMessageUtil().sendMessage(sender, "commands.adskiy.wave-set", placeholders);
            }

        } catch (NumberFormatException e) {
            plugin.getMessageUtil().sendMessage(sender, "general.invalid-number");
        }
    }

    private void handleHeadTrophySet(CommandSender sender) {
        if (!(sender instanceof Player)) {
            plugin.getMessageUtil().sendMessage(sender, "general.player-only");
            return;
        }

        Player player = (Player) sender;
        ItemStack helmet = player.getInventory().getHelmet();

        if (helmet == null || helmet.getType() == Material.AIR) {
            plugin.getMessageUtil().sendMessage(sender, "commands.head.no-helmet");
            return;
        }

        plugin.getHeadTrophyEvent().setTrophyHead(helmet);
        plugin.getMessageUtil().sendMessage(sender, "commands.head.head-set");
    }

    private void handleInfo(CommandSender sender) {
        sender.sendMessage(plugin.getMessageUtil().colorize(
                plugin.getMessageUtil().getMessage("commands.info.header")
        ));

        // HellShip
        String hellshipStatus = plugin.getHellShipEvent().isRunning() ? "Активен" : "Не активен";
        long hellshipTime = plugin.getEventManager().getTimeUntilHellShip();
        String hellshipTimeStr = plugin.getEventManager().formatTime(hellshipTime);

        Map<String, String> hellshipPlaceholders = MessageUtil.createPlaceholders(
                "status", hellshipStatus,
                "time", hellshipTimeStr
        );

        sender.sendMessage(plugin.getMessageUtil().colorize(
                plugin.getMessageUtil().getMessage("commands.info.hellship", hellshipPlaceholders)
        ));

        // HeadTrophy
        String headtrophyStatus = plugin.getHeadTrophyEvent().isRunning() ? "Активен" : "Не активен";
        long headtrophyTime = plugin.getEventManager().getTimeUntilHeadTrophy();
        String headtrophyTimeStr = plugin.getEventManager().formatTime(headtrophyTime);

        Map<String, String> headtrophyPlaceholders = MessageUtil.createPlaceholders(
                "status", headtrophyStatus,
                "time", headtrophyTimeStr
        );

        sender.sendMessage(plugin.getMessageUtil().colorize(
                plugin.getMessageUtil().getMessage("commands.info.headtrophy", headtrophyPlaceholders)
        ));

        // Boss Event
        String bossStatus = plugin.getBossEvent().isRunning() ? "Активен" : "Не активен";
        String bossType = plugin.getBossEvent().getCurrentBossType() != null ?
                plugin.getBossEvent().getCurrentBossType().getDisplayName() : "N/A";

        sender.sendMessage(plugin.getMessageUtil().colorize(
                "&d⚔ Ивент Босс: &a" + bossStatus + " &7| Текущий босс: &e" + bossType
        ));

        sender.sendMessage(plugin.getMessageUtil().colorize(
                plugin.getMessageUtil().getMessage("commands.info.footer")
        ));
    }

    private void sendUsage(CommandSender sender) {
        sender.sendMessage(plugin.getMessageUtil().colorize(
                "&8&m          &r &cТушп Ивенты - Справка &8&m          \n" +
                        "&e/tushpevent start <hellship|headtrophy|boss> &7- Запустить ивент\n" +
                        "&e/tushpevent stop &7- Остановить текущий ивент\n" +
                        "&e/tushpevent reload &7- Перезагрузить конфигурацию\n" +
                        "&e/tushpevent adskiy <wave> add &7- Настроить лут волны\n" +
                        "&e/tushpevent headtrophyset &7- Установить трофейную голову\n" +
                        "&e/tushpevent boss &7- Управление ивентом босса\n" +
                        "&e/tushpevent info &7- Информация об ивентах\n" +
                        "&8&m                                      "
        ));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        if (!sender.hasPermission("tushpevent.admin")) {
            return completions;
        }

        if (args.length == 1) {
            completions.addAll(Arrays.asList("start", "stop", "reload", "adskiy", "headtrophyset", "boss", "info"));
        } else if (args.length == 2) {
            if (args[0].equalsIgnoreCase("start")) {
                completions.addAll(Arrays.asList("hellship", "headtrophy", "boss"));
            } else if (args[0].equalsIgnoreCase("adskiy")) {
                completions.addAll(Arrays.asList("1", "2", "3", "4", "5", "6"));
            } else if (args[0].equalsIgnoreCase("boss")) {
                completions.addAll(plugin.getBossCommands().getBossTabComplete(args));
            }
        } else if (args.length == 3) {
            if (args[0].equalsIgnoreCase("adskiy")) {
                completions.add("add");
            }
        }

        return completions;
    }
}
