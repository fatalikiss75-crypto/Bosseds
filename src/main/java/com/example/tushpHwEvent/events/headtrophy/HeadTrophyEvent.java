package com.example.tushpHwEvent.events.headtrophy;

import com.example.tushpHwEvent.TushpHwEvent;
import com.example.tushpHwEvent.utils.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public class HeadTrophyEvent {

    private final TushpHwEvent plugin;
    private boolean running;

    private Player target;
    private ItemStack trophyHead;
    private long startTime;
    private int currentReward;
    private int timeRemaining;

    private BukkitTask mainTask;
    private BukkitTask rewardTask;
    private BukkitTask effectTask;

    private NamespacedKey trophyKey;

    public HeadTrophyEvent(TushpHwEvent plugin) {
        this.plugin = plugin;
        this.running = false;
        this.trophyKey = new NamespacedKey(plugin, "trophy_head");

        loadTrophyHead();
    }

    public void start() {
        if (running) {
            return;
        }

        if (trophyHead == null) {
            plugin.getLogger().warning("Трофейная голова не установлена! Используйте /tushpevent headtrophyset");
            return;
        }

        // Выбираем случайного игрока
        target = selectRandomPlayer();

        if (target == null) {
            plugin.getLogger().warning("Не удалось найти подходящего игрока для ивента");
            return;
        }

        running = true;
        startTime = System.currentTimeMillis();
        timeRemaining = plugin.getConfigManager().getHeadTrophyDuration();
        currentReward = plugin.getConfigManager().getHeadTrophyMinReward();

        // Надеваем голову
        target.getInventory().setHelmet(createTrophyHead());

        // Объявление
        announceEvent();

        // Применяем эффекты
        applyEffects();

        // Запуск таймера наград
        startRewardTimer();

        // Запуск главного таймера
        int duration = plugin.getConfigManager().getHeadTrophyDuration();
        mainTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);

        // Автозавершение через duration
        Bukkit.getScheduler().runTaskLater(plugin, this::completeEvent, duration * 20L);
    }

    public void stop() {
        if (!running) {
            return;
        }

        running = false;

        if (mainTask != null) {
            mainTask.cancel();
        }

        if (rewardTask != null) {
            rewardTask.cancel();
        }

        if (effectTask != null) {
            effectTask.cancel();
        }

        // Убираем эффекты
        if (target != null && target.isOnline()) {
            removeEffects();

            // Убираем голову
            ItemStack helmet = target.getInventory().getHelmet();
            if (helmet != null && isTrophyHead(helmet)) {
                target.getInventory().setHelmet(null);
                target.updateInventory();
            }
        }

        target = null;
    }

    private Player selectRandomPlayer() {
        List<Player> eligiblePlayers = new ArrayList<>();

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.hasPermission("tushpevent.bypass") && !player.isDead()) {
                eligiblePlayers.add(player);
            }
        }

        if (eligiblePlayers.isEmpty()) {
            return null;
        }

        Random random = new Random();
        return eligiblePlayers.get(random.nextInt(eligiblePlayers.size()));
    }

    /**
     * Создает трофейную голову с защитой и метаданными
     */
    private ItemStack createTrophyHead() {
        ItemStack head = trophyHead.clone();
        ItemMeta meta = head.getItemMeta();

        if (meta != null) {
            // Название
            meta.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "Трофей Победы");

            // Описание
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.RED + "" + ChatColor.ITALIC + "Не отдай его никому");
            lore.add("");
            lore.add(ChatColor.GRAY + "Этот трофей делает вас целью");
            lore.add(ChatColor.GRAY + "но также приносит богатство!");
            lore.add("");
            lore.add(ChatColor.YELLOW + "Текущая награда: " + ChatColor.GREEN + currentReward);
            lore.add(ChatColor.YELLOW + "Время: " + ChatColor.GREEN + timeRemaining + "с");

            meta.setLore(lore);

            // Флаги
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);

            // Неразрушимость
            meta.setUnbreakable(true);

            // Метка трофея (для проверки)
            meta.getPersistentDataContainer().set(trophyKey, PersistentDataType.BYTE, (byte) 1);

            head.setItemMeta(meta);
        }

        return head;
    }

    /**
     * Проверяет, является ли предмет трофейной головой
     */
    public boolean isTrophyHead(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) {
            return false;
        }

        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }

        return meta.getPersistentDataContainer().has(trophyKey, PersistentDataType.BYTE);
    }

    /**
     * Обновляет описание головы с актуальной информацией
     */
    private void updateTrophyHeadLore() {
        if (target == null || !target.isOnline()) {
            return;
        }

        ItemStack helmet = target.getInventory().getHelmet();
        if (helmet == null || !isTrophyHead(helmet)) {
            return;
        }

        ItemMeta meta = helmet.getItemMeta();
        if (meta != null) {
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.RED + "" + ChatColor.ITALIC + "Не отдай его никому");
            lore.add("");
            lore.add(ChatColor.GRAY + "Этот трофей делает вас целью");
            lore.add(ChatColor.GRAY + "но также приносит богатство!");
            lore.add("");
            lore.add(ChatColor.YELLOW + "Текущая награда: " + ChatColor.GREEN + currentReward);
            lore.add(ChatColor.YELLOW + "Время: " + ChatColor.GREEN + timeRemaining + "с");

            meta.setLore(lore);
            helmet.setItemMeta(meta);
            target.updateInventory();
        }
    }

    private void announceEvent() {
        int maxReward = plugin.getConfigManager().getHeadTrophyMaxReward();

        Map<String, String> placeholders = MessageUtil.createPlaceholders(
                "player", target.getName(),
                "reward", String.valueOf(maxReward),
                "time", String.valueOf(timeRemaining)
        );

        String message = plugin.getConfig().getString("head-trophy.messages.announcement");
        message = plugin.getMessageUtil().colorize(message);

        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            message = message.replace("{" + entry.getKey() + "}", entry.getValue());
        }

        plugin.getMessageUtil().broadcast(message);

        // Сообщение цели
        Map<String, String> targetPlaceholders = MessageUtil.createPlaceholders(
                "time", String.valueOf(timeRemaining),
                "reward", String.valueOf(currentReward)
        );

        String targetMessage = plugin.getConfig().getString("head-trophy.messages.target-selected");
        targetMessage = plugin.getMessageUtil().colorize(targetMessage);

        for (Map.Entry<String, String> entry : targetPlaceholders.entrySet()) {
            targetMessage = targetMessage.replace("{" + entry.getKey() + "}", entry.getValue());
        }

        target.sendMessage(targetMessage);

        // Title для цели
        target.sendTitle(
                ChatColor.RED + "" + ChatColor.BOLD + "ВЫ - ЦЕЛЬ!",
                ChatColor.GOLD + "Выживите и получите награду!",
                10, 70, 20
        );

        // Звук всем
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playSound(player.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1.0f, 1.0f);
        }
    }

    private void applyEffects() {
        if (target == null || !target.isOnline()) {
            return;
        }

        // Свечение
        if (plugin.getConfigManager().isHeadTrophyGlowingEnabled()) {
            target.setGlowing(true);
        }

        // Скорость
        if (plugin.getConfigManager().isHeadTrophySpeedEnabled()) {
            int level = plugin.getConfigManager().getHeadTrophySpeedLevel();
            target.addPotionEffect(new PotionEffect(
                    PotionEffectType.SPEED,
                    Integer.MAX_VALUE,
                    level - 1,
                    false,
                    false,
                    true
            ));
        }

        // Сопротивление
        if (plugin.getConfigManager().isHeadTrophyResistanceEnabled()) {
            int level = plugin.getConfigManager().getHeadTrophyResistanceLevel();
            target.addPotionEffect(new PotionEffect(
                    PotionEffectType.RESISTANCE,
                    Integer.MAX_VALUE,
                    level - 1,
                    false,
                    false,
                    true
            ));
        }

        // Дополнительные эффекты из конфига
        if (plugin.getConfig().getBoolean("head-trophy.effects.regeneration.enabled", false)) {
            int level = plugin.getConfig().getInt("head-trophy.effects.regeneration.level", 1);
            target.addPotionEffect(new PotionEffect(
                    PotionEffectType.REGENERATION,
                    Integer.MAX_VALUE,
                    level - 1,
                    false,
                    false,
                    true
            ));
        }

        if (plugin.getConfig().getBoolean("head-trophy.effects.strength.enabled", false)) {
            int level = plugin.getConfig().getInt("head-trophy.effects.strength.level", 1);
            target.addPotionEffect(new PotionEffect(
                    PotionEffectType.STRENGTH,
                    Integer.MAX_VALUE,
                    level - 1,
                    false,
                    false,
                    true
            ));
        }

        // Периодическое обновление эффектов
        effectTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (target != null && target.isOnline() && running) {
                applyEffects();
            }
        }, 100L, 100L);
    }

    private void removeEffects() {
        if (target == null || !target.isOnline()) {
            return;
        }

        target.setGlowing(false);
        target.removePotionEffect(PotionEffectType.SPEED);
        target.removePotionEffect(PotionEffectType.RESISTANCE);
        target.removePotionEffect(PotionEffectType.REGENERATION);
        target.removePotionEffect(PotionEffectType.STRENGTH);
    }

    private void startRewardTimer() {
        int perSecond = plugin.getConfigManager().getHeadTrophyPerSecondReward();
        int maxReward = plugin.getConfigManager().getHeadTrophyMaxReward();

        rewardTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!running) {
                return;
            }

            currentReward += perSecond;

            if (currentReward > maxReward) {
                currentReward = maxReward;
            }

            // Выдаем деньги цели каждую секунду
            if (target != null && target.isOnline()) {
                plugin.getEconomy().depositPlayer(target, perSecond);

                // Обновляем лор головы
                updateTrophyHeadLore();

                // Показываем action bar с текущей наградой
                if (plugin.getConfig().getBoolean("head-trophy.messages.show-actionbar", true)) {
                    target.sendActionBar(ChatColor.GOLD + "Награда: " + ChatColor.GREEN + currentReward +
                            ChatColor.GRAY + " | " + ChatColor.YELLOW + "Время: " + ChatColor.GREEN + timeRemaining + "с");
                }
            }

        }, 20L, 20L);
    }

    private void tick() {
        if (!running) {
            return;
        }

        timeRemaining--;

        // Проверяем, жива ли цель
        if (target == null || !target.isOnline() || target.isDead()) {
            // Выбираем новую цель
            Player newTarget = selectRandomPlayer();

            if (newTarget == null) {
                stop();
                return;
            }

            // Сообщение о смене цели
            Map<String, String> placeholders = MessageUtil.createPlaceholders(
                    "player", newTarget.getName()
            );

            String message = plugin.getConfig().getString("head-trophy.messages.new-target");
            message = plugin.getMessageUtil().colorize(message);

            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                message = message.replace("{" + entry.getKey() + "}", entry.getValue());
            }

            plugin.getMessageUtil().broadcast(message);

            // Убираем эффекты со старой цели
            removeEffects();

            // Устанавливаем новую цель
            target = newTarget;
            target.getInventory().setHelmet(createTrophyHead());
            target.updateInventory();
            applyEffects();
        }

        // Проверяем, не сняли ли голову
        ItemStack helmet = target.getInventory().getHelmet();
        if (helmet == null || !isTrophyHead(helmet)) {
            // Возвращаем голову обратно
            target.getInventory().setHelmet(createTrophyHead());
            target.updateInventory();

            target.sendMessage(ChatColor.RED + "" + ChatColor.BOLD + "Трофей Победы нельзя снять с головы!");
            target.playSound(target.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
        }
    }

    public void onTargetKilled(Player killer) {
        if (!running || target == null) {
            return;
        }

        // Награда убийце
        int killerBonus = plugin.getConfigManager().getHeadTrophyKillerBonus();
        int totalReward = currentReward + killerBonus;

        plugin.getEconomy().depositPlayer(killer, totalReward);

        Map<String, String> placeholders = MessageUtil.createPlaceholders(
                "reward", String.valueOf(totalReward)
        );

        String message = plugin.getConfig().getString("head-trophy.messages.killer-reward");
        message = plugin.getMessageUtil().colorize(message);

        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            message = message.replace("{" + entry.getKey() + "}", entry.getValue());
        }

        killer.sendMessage(message);

        // Title убийце
        killer.sendTitle(
                ChatColor.GOLD + "" + ChatColor.BOLD + "ЦЕЛЬ УБИТА!",
                ChatColor.GREEN + "+" + totalReward + " монет",
                10, 50, 20
        );

        // Сообщение всем
        Map<String, String> broadcastPlaceholders = MessageUtil.createPlaceholders(
                "target", target.getName(),
                "killer", killer.getName()
        );

        String broadcastMessage = plugin.getConfig().getString("head-trophy.messages.target-killed");
        broadcastMessage = plugin.getMessageUtil().colorize(broadcastMessage);

        for (Map.Entry<String, String> entry : broadcastPlaceholders.entrySet()) {
            broadcastMessage = broadcastMessage.replace("{" + entry.getKey() + "}", entry.getValue());
        }

        plugin.getMessageUtil().broadcast(broadcastMessage);

        // Передаем голову убийце
        killer.getInventory().setHelmet(createTrophyHead());
        killer.updateInventory();

        // Убираем эффекты со старой цели
        removeEffects();

        // Новая цель - убийца
        target = killer;
        currentReward = plugin.getConfigManager().getHeadTrophyMinReward();
        applyEffects();
    }

    private void completeEvent() {
        if (!running) {
            return;
        }

        // Награда выжившей цели
        if (target != null && target.isOnline()) {
            Map<String, String> placeholders = MessageUtil.createPlaceholders(
                    "reward", String.valueOf(currentReward)
            );

            String message = plugin.getConfig().getString("head-trophy.messages.target-reward");
            message = plugin.getMessageUtil().colorize(message);

            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                message = message.replace("{" + entry.getKey() + "}", entry.getValue());
            }

            target.sendMessage(message);

            // Title победителю
            target.sendTitle(
                    ChatColor.GOLD + "" + ChatColor.BOLD + "ПОБЕДА!",
                    ChatColor.GREEN + "Вы выжили! +" + currentReward + " монет",
                    10, 70, 20
            );
        }

        // Сообщение о завершении
        String endMessage = plugin.getConfig().getString("head-trophy.messages.event-ended");
        plugin.getMessageUtil().broadcast(plugin.getMessageUtil().colorize(endMessage));

        stop();
    }

    private void loadTrophyHead() {
        // Загружаем из конфига, если есть
        ItemStack head = plugin.getConfig().getItemStack("data.head-trophy-head");
        if (head != null) {
            this.trophyHead = head;
        }
    }

    public void setTrophyHead(ItemStack head) {
        this.trophyHead = head.clone();

        // Сохраняем в конфиг
        plugin.getConfig().set("data.head-trophy-head", trophyHead);
        plugin.saveConfig();
    }

    public boolean isRunning() {
        return running;
    }

    public Player getTarget() {
        return target;
    }

    public boolean isTarget(Player player) {
        return target != null && target.equals(player);
    }
}