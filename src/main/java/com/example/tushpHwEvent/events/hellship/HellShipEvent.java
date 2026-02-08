package com.example.tushpHwEvent.events.hellship;

import com.example.tushpHwEvent.TushpHwEvent;
import com.example.tushpHwEvent.utils.MessageUtil;
import com.example.tushpHwEvent.utils.Schematic;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Barrel;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class HellShipEvent {

    private final TushpHwEvent plugin;
    private boolean running;

    private Location shipLocation;
    private Schematic shipSchematic;
    private int currentWave;
    private int totalWaves;
    private static final int NOTIFICATION_RADIUS = 100;

    private final Set<UUID> participants;
    private final List<LivingEntity> activeMobs;
    private final List<Location> barrelLocations;
    private final Map<String, Location> lootMarkers; // l1, l2, l3...

    private BukkitTask mainTask;
    private BukkitTask waveTask;

    private Map<Integer, List<ItemStack[]>> waveLoot;

    public HellShipEvent(TushpHwEvent plugin) {
        this.plugin = plugin;
        this.running = false;
        this.participants = new HashSet<>();
        this.activeMobs = new ArrayList<>();
        this.barrelLocations = new ArrayList<>();
        this.lootMarkers = new HashMap<>();
        this.waveLoot = new HashMap<>();

        loadShipLocation();
        loadWaveLoot();
    }

    public void start() {
        if (running) {
            return;
        }

        if (shipSchematic == null) {
            plugin.getLogger().warning("Корабль не установлен! Используйте /tushpadskiysave");
            return;
        }

        running = true;
        currentWave = 0;
        totalWaves = plugin.getConfigManager().getHellShipWaves();
        participants.clear();
        activeMobs.clear();
        barrelLocations.clear();
        lootMarkers.clear();

        // Находим случайную локацию для спавна
        findSpawnLocation();

        // Спавним корабль
        spawnShip();

        // ВАЖНО: Сканируем маркеры ПОСЛЕ того как блоки точно загрузились
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            plugin.getLogger().info("=== НАЧАЛО СКАНИРОВАНИЯ МАРКЕРОВ ===");
            scanLootMarkers();
            plugin.getLogger().info("=== СКАНИРОВАНИЕ ЗАВЕРШЕНО. НАЙДЕНО МАРКЕРОВ: " + lootMarkers.size() + " ===");
        }, 10L); // Увеличил задержку до 10 тиков

        // Объявление
        announceEvent();

        // Запуск через время подготовки
        int prepTime = plugin.getConfigManager().getHellShipPreparationTime();

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (running) {
                startWave(1);
            }
        }, prepTime * 20L);

        // Таймер завершения
        int duration = plugin.getConfigManager().getHellShipDuration();
        mainTask = Bukkit.getScheduler().runTaskLater(plugin, this::timeout, duration * 20L);
    }

    public void stop() {
        if (!running) {
            return;
        }

        running = false;

        if (mainTask != null) {
            mainTask.cancel();
            mainTask = null;
        }

        if (waveTask != null) {
            waveTask.cancel();
            waveTask = null;
        }

        // Убираем мобов
        for (LivingEntity mob : activeMobs) {
            if (mob != null && mob.isValid()) {
                mob.remove();
            }
        }
        activeMobs.clear();

        // Убираем бочки
        for (Location loc : barrelLocations) {
            if (loc.getBlock().getType() == Material.BARREL ||
                    loc.getBlock().getType() == Material.CHEST) {
                loc.getBlock().setType(Material.AIR);
            }
        }
        barrelLocations.clear();

        // Убираем корабль
        if (shipLocation != null && shipSchematic != null) {
            plugin.getSchematicManager().remove(shipLocation,
                    shipSchematic.getSizeX(),
                    shipSchematic.getSizeY(),
                    shipSchematic.getSizeZ());
        }

        lootMarkers.clear();
        participants.clear();
    }

    private void findSpawnLocation() {
        // Получаем настройки спавна из конфига
        String worldName = plugin.getConfig().getString("hell-ship.spawn.world", "world");
        World world = Bukkit.getWorld(worldName);

        if (world == null) {
            world = Bukkit.getWorlds().get(0);
        }

        Random random = new Random();
        int minX = plugin.getConfig().getInt("hell-ship.spawn.min-x", -5000);
        int maxX = plugin.getConfig().getInt("hell-ship.spawn.max-x", 5000);
        int minZ = plugin.getConfig().getInt("hell-ship.spawn.min-z", -5000);
        int maxZ = plugin.getConfig().getInt("hell-ship.spawn.max-z", 5000);
        int fixedY = plugin.getConfig().getInt("hell-ship.spawn.y", -1);

        int x = random.nextInt(maxX - minX) + minX;
        int z = random.nextInt(maxZ - minZ) + minZ;
        int y = fixedY > 0 ? fixedY : world.getHighestBlockYAt(x, z) + 5;

        shipLocation = new Location(world, x, y, z);
    }

    private void spawnShip() {
        if (shipLocation == null || shipSchematic == null) {
            return;
        }

        // Вставляем блоки
        plugin.getSchematicManager().paste(shipSchematic, shipLocation);

        // НОВОЕ: Восстанавливаем текст табличек
        Map<String, String[]> signTexts = shipSchematic.getSignTexts();
        if (!signTexts.isEmpty()) {
            plugin.getLogger().info("Восстановление текста табличек: " + signTexts.size());

            for (Map.Entry<String, String[]> entry : signTexts.entrySet()) {
                String[] coords = entry.getKey().split(",");
                int x = Integer.parseInt(coords[0]);
                int y = Integer.parseInt(coords[1]);
                int z = Integer.parseInt(coords[2]);

                Location signLoc = shipLocation.clone().add(x, y, z);
                Block block = signLoc.getBlock();

                if (block.getState() instanceof Sign) {
                    Sign sign = (Sign) block.getState();
                    SignSide frontSide = sign.getSide(Side.FRONT);

                    String[] lines = entry.getValue();
                    frontSide.setLine(0, lines[0]);
                    frontSide.setLine(1, lines[1]);
                    frontSide.setLine(2, lines[2]);
                    frontSide.setLine(3, lines[3]);

                    sign.update();

                    plugin.getLogger().info("  Восстановлен текст на " + x + "," + y + "," + z + ": [" + lines[0] + "] [" + lines[1] + "]");
                }
            }
        }

        // Эффекты
        shipLocation.getWorld().playSound(shipLocation, Sound.ENTITY_WITHER_SPAWN, 2.0f, 0.5f);
        shipLocation.getWorld().spawnParticle(Particle.FLAME, shipLocation, 100, 5, 5, 5, 0.1);
    }

    /**
     * ИСПРАВЛЕНО: Корректная работа с табличками в Minecraft 1.20+
     * Используем новый API с Side.FRONT
     */
    private void scanLootMarkers() {
        if (shipLocation == null || shipSchematic == null) {
            plugin.getLogger().warning("shipLocation или shipSchematic = null!");
            return;
        }

        plugin.getLogger().info("Сканирование маркеров лута...");
        plugin.getLogger().info("Размер схемы: " + shipSchematic.getSizeX() + "x" + shipSchematic.getSizeY() + "x" + shipSchematic.getSizeZ());
        plugin.getLogger().info("Локация корабля: " + shipLocation);

        int scanned = 0;
        int signsFound = 0;

        for (int x = 0; x < shipSchematic.getSizeX(); x++) {
            for (int y = 0; y < shipSchematic.getSizeY(); y++) {
                for (int z = 0; z < shipSchematic.getSizeZ(); z++) {
                    Location loc = shipLocation.clone().add(x, y, z);
                    Block block = loc.getBlock();

                    scanned++;

                    // Проверяем все типы табличек
                    if (block.getState() instanceof Sign) {
                        signsFound++;
                        Sign sign = (Sign) block.getState();

                        // ИСПРАВЛЕНИЕ: Используем новый API для 1.20+
                        SignSide frontSide = sign.getSide(Side.FRONT);

                        String line1 = frontSide.getLine(0).trim();
                        String line2 = frontSide.getLine(1).trim();

                        plugin.getLogger().info("  Табличка #" + signsFound + " на " + loc.getBlockX() + "," + loc.getBlockY() + "," + loc.getBlockZ() + ": [" + line1 + "] [" + line2 + "]");

                        // Формат: первая строка "[loot]", вторая строка "l1" или "l2" и т.д.
                        // Проверяем с разными вариантами (без учета регистра и пробелов)
                        String line1Clean = line1.toLowerCase().replaceAll("\\s+", "");
                        String line2Clean = line2.toLowerCase().trim();

                        if (line1Clean.equals("[loot]") && line2Clean.startsWith("l")) {
                            String marker = line2Clean;
                            lootMarkers.put(marker, loc.clone());

                            plugin.getLogger().info("    ✓ ЭТО МАРКЕР ЛУТА: " + marker);
                        }
                    }
                }
            }
        }

        plugin.getLogger().info("Сканирование завершено:");
        plugin.getLogger().info("  - Проверено блоков: " + scanned);
        plugin.getLogger().info("  - Найдено табличек: " + signsFound);
        plugin.getLogger().info("  - Найдено маркеров лута: " + lootMarkers.size());

        if (!lootMarkers.isEmpty()) {
            plugin.getLogger().info("Список маркеров:");
            for (Map.Entry<String, Location> entry : lootMarkers.entrySet()) {
                plugin.getLogger().info("  " + entry.getKey() + " -> " + entry.getValue());
            }
        }
    }

    private void announceEvent() {
        if (shipLocation == null) {
            return;
        }

        boolean useTitle = plugin.getConfig().getBoolean("hell-ship.messages.use-title", true);
        String message = plugin.getConfig().getString("hell-ship.messages.announcement");
        int prepTime = plugin.getConfigManager().getHellShipPreparationTime();

        Map<String, String> placeholders = MessageUtil.createPlaceholders(
                "world", shipLocation.getWorld().getName(),
                "x", String.valueOf(shipLocation.getBlockX()),
                "y", String.valueOf(shipLocation.getBlockY()),
                "z", String.valueOf(shipLocation.getBlockZ()),
                "time", String.valueOf(prepTime)
        );

        message = plugin.getMessageUtil().colorize(message);

        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            message = message.replace("{" + entry.getKey() + "}", entry.getValue());
        }

        if (useTitle) {
            String[] lines = message.split("\n");
            String title = lines.length > 0 ? lines[0] : "";
            String subtitle = lines.length > 1 ? lines[1] : "";

            for (Player player : Bukkit.getOnlinePlayers()) {
                player.sendTitle(title, subtitle, 10, 70, 20);
                player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1.0f, 1.0f);
            }
        }

        plugin.getMessageUtil().broadcast(message);
    }

    /**
     * Отправляет сообщение только игрокам в радиусе NOTIFICATION_RADIUS от корабля
     */
    private void broadcastNearShip(String message) {
        if (shipLocation == null) {
            return;
        }

        String coloredMessage = translateHexColors(message);

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.getWorld().equals(shipLocation.getWorld())) {
                continue;
            }

            double distance = player.getLocation().distance(shipLocation);

            if (distance <= NOTIFICATION_RADIUS) {
                player.sendMessage(coloredMessage);
            }
        }
    }

    /**
     * Отправляет Title только игрокам в радиусе корабля
     */
    private void sendTitleNearShip(String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        if (shipLocation == null) {
            return;
        }

        String coloredTitle = translateHexColors(title);
        String coloredSubtitle = translateHexColors(subtitle);

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.getWorld().equals(shipLocation.getWorld())) {
                continue;
            }

            double distance = player.getLocation().distance(shipLocation);

            if (distance <= NOTIFICATION_RADIUS) {
                player.sendTitle(coloredTitle, coloredSubtitle, fadeIn, stay, fadeOut);
                player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1.0f, 1.0f);
            }
        }
    }

    /**
     * Создает красивое сообщение о начале волны с hex-градиентом
     * От красного к темно-красному
     */
    private String getWaveStartMessage(int wave, int total) {
        String waveText;

        switch (wave) {
            case 1:
                waveText = "&#FF0000В&#FB0000о&#F70001л&#F30001н&#EF0001а &#EC01011&#E80102/&#E401026 &#E00102н&#DC0102а&#D80103ч&#D40103а&#D00103л&#CC0104а&#C90204с&#C50204ь";
                break;
            case 2:
                waveText = "&#FF0000В&#FB0000о&#F70001л&#F30001н&#EF0001а &#EC01012&#E80102/&#E401026 &#E00102н&#DC0102а&#D80103ч&#D40103а&#D00103л&#CC0104а&#C90204с&#C50204ь";
                break;
            case 3:
                waveText = "&#FF0000В&#FB0000о&#F70001л&#F30001н&#EF0001а &#EC01013&#E80102/&#E401026 &#E00102н&#DC0102а&#D80103ч&#D40103а&#D00103л&#CC0104а&#C90204с&#C50204ь";
                break;
            case 4:
                waveText = "&#FF0000В&#FB0000о&#F70001л&#F30001н&#EF0001а &#EC01014&#E80102/&#E401026 &#E00102н&#DC0102а&#D80103ч&#D40103а&#D00103л&#CC0104а&#C90204с&#C50204ь";
                break;
            case 5:
                waveText = "&#FF0000В&#FB0000о&#F70001л&#F30001н&#EF0001а &#EC01015&#E80102/&#E401026 &#E00102н&#DC0102а&#D80103ч&#D40103а&#D00103л&#CC0104а&#C90204с&#C50204ь";
                break;
            case 6:
                waveText = "&#FF0000В&#FB0000о&#F70001л&#F30001н&#EF0001а &#EC01016&#E80102/&#E401026 &#E00102н&#DC0102а&#D80103ч&#D40103а&#D00103л&#CC0104а&#C90204с&#C50204ь";
                break;
            default:
                waveText = "&#FF0000Волна " + wave + "/" + total + " началась";
                break;
        }

        return waveText;
    }

    /**
     * Создает красивое сообщение о завершении волны с hex-градиентом
     * От темно-красного к зеленому
     */
    private String getWaveCompleteMessage(int wave, int total) {
        String waveText;

        switch (wave) {
            case 1:
                waveText = "&#C10204В&#BD0205о&#B50205л&#B10205н&#AD0206а &#A902061&#A60306/&#9E03076 &#9A0307з&#960307а&#8E0308в&#8A0308е&#860308р&#820309ш&#7F0409е&#7B0409н&#77040Aа&#73040A!";
                break;
            case 2:
                waveText = "&#C10204В&#BD0205о&#B50205л&#B10205н&#AD0206а &#A902062&#A60306/&#9E03076 &#9A0307з&#960307а&#8E0308в&#8A0308е&#860308р&#820309ш&#7F0409е&#7B0409н&#77040Aа&#73040A!";
                break;
            case 3:
                waveText = "&#C10204В&#BD0205о&#B50205л&#B10205н&#AD0206а &#A902063&#A60306/&#9E03076 &#9A0307з&#960307а&#8E0308в&#8A0308е&#860308р&#820309ш&#7F0409е&#7B0409н&#77040Aа&#73040A!";
                break;
            case 4:
                waveText = "&#C10204В&#BD0205о&#B50205л&#B10205н&#AD0206а &#A902064&#A60306/&#9E03076 &#9A0307з&#960307а&#8E0308в&#8A0308е&#860308р&#820309ш&#7F0409е&#7B0409н&#77040Aа&#73040A!";
                break;
            case 5:
                waveText = "&#C10204В&#BD0205о&#B50205л&#B10205н&#AD0206а &#A902065&#A60306/&#9E03076 &#9A0307з&#960307а&#8E0308в&#8A0308е&#860308р&#820309ш&#7F0409е&#7B0409н&#77040Aа&#73040A!";
                break;
            case 6:
                waveText = "&#C10204В&#BD0205о&#B50205л&#B10205н&#AD0206а &#A902066&#A60306/&#9E03076 &#9A0307з&#960307а&#8E0308в&#8A0308е&#860308р&#820309ш&#7F0409е&#7B0409н&#77040Aа&#73040A!";
                break;
            default:
                waveText = "&#6B040AВолна " + wave + "/" + total + " завершена!";
                break;
        }

        return waveText;
    }

    /**
     * Создает красивое сообщение о появлении контейнеров с hex-градиентом
     * Золотой градиент
     */
    private String getContainerSpawnMessage() {
        return "&#FFD700✦ &#FFC700П&#FFB700о&#FFA700я&#FF9700в&#FF8700и&#FF7700л&#FF6700и&#FF5700с&#FF4700ь &#FF3700к&#FF2700о&#FF1700н&#FF0700т&#FFA500е&#FFAA00й&#FFB000н&#FFB500е&#FFBB00р&#FFC000ы &#FFC600с &#FFCC00н&#FFD100а&#FFD700г&#FFDD00р&#FFE200а&#FFE800д&#FFEE00а&#FFF300м&#FFF900и &#FFFF00✦";
    }

    private void startWave(int wave) {
        if (!running) {
            return;
        }

        currentWave = wave;

        // Сообщение о НАЧАЛЕ волны
        String waveStartText = getWaveStartMessage(wave, totalWaves);

        // Title
        sendTitleNearShip(
                "&#FF0000⚔ &#FB0000В&#F70001О&#F30001Л&#EF0001Н&#EC0101А &#E80102" + wave + " &#E40102⚔",
                waveStartText,
                10, 40, 10
        );

        // Компактная рамка в чате
        broadcastNearShip("&#FF1111╔════════════════════════╗");
        broadcastNearShip(" " + waveStartText);
        broadcastNearShip("&#FF1111╚════════════════════════╝");

        // Спавним мобов
        spawnWaveMobs(wave);

        // Задача проверки завершения волны
        waveTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            checkWaveCompletion(wave);
        }, 20L, 20L);
    }


    private void spawnWaveMobs(int wave) {
        if (shipLocation == null) {
            return;
        }

        String waveKey = "wave-" + wave;
        String configPath = "hell-ship.mobs." + waveKey;

        plugin.getLogger().info("=== СПАВН МОБОВ ВОЛНЫ " + wave + " ===");
        plugin.getLogger().info("Путь в конфиге: " + configPath);

        // Получаем список мобов для этой волны
        var mobsList = plugin.getConfig().getList(configPath);

        if (mobsList == null || mobsList.isEmpty()) {
            plugin.getLogger().warning("Мобы для волны " + wave + " не настроены!");
            return;
        }

        plugin.getLogger().info("Найдено конфигов мобов: " + mobsList.size());

        int spawnedCount = 0;
        for (Object mobObj : mobsList) {
            if (!(mobObj instanceof Map)) {
                continue;
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> mobData = (Map<String, Object>) mobObj;

            String typeStr = (String) mobData.get("type");
            int amount = mobData.containsKey("amount") ? ((Number) mobData.get("amount")).intValue() : 1;
            double health = mobData.containsKey("health") ? ((Number) mobData.get("health")).doubleValue() : 20.0;
            double damage = mobData.containsKey("damage") ? ((Number) mobData.get("damage")).doubleValue() : 1.0;

            plugin.getLogger().info("  Спавн: " + typeStr + " x" + amount + " (HP:" + health + " DMG:" + damage + ")");

            EntityType type;
            try {
                type = EntityType.valueOf(typeStr.toUpperCase());
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Неверный тип моба: " + typeStr);
                continue;
            }

            for (int i = 0; i < amount; i++) {
                spawnEventMob(type, health, damage);
                spawnedCount++;
            }
        }

        plugin.getLogger().info("=== СПАВН ЗАВЕРШЕН: " + spawnedCount + " мобов ===");
    }

    private void spawnEventMob(EntityType type, double health, double damage) {
        if (shipLocation == null) {
            return;
        }

        Random random = new Random();

        // Спавним моба на корабле
        int offsetX = random.nextInt(shipSchematic.getSizeX());
        int offsetY = random.nextInt(Math.min(5, shipSchematic.getSizeY()));
        int offsetZ = random.nextInt(shipSchematic.getSizeZ());

        Location spawnLoc = shipLocation.clone().add(offsetX, offsetY, offsetZ);

        // Ищем безопасную локацию
        while (!spawnLoc.getBlock().getType().isAir() && spawnLoc.getY() < 256) {
            spawnLoc.add(0, 1, 0);
        }

        Entity entity = spawnLoc.getWorld().spawnEntity(spawnLoc, type);

        if (entity instanceof LivingEntity) {
            LivingEntity mob = (LivingEntity) entity;

            // Устанавливаем здоровье
            mob.getAttribute(Attribute.MAX_HEALTH).setBaseValue(health);
            mob.setHealth(health);

            // Устанавливаем урон (если есть атрибут)
            if (mob.getAttribute(Attribute.ATTACK_DAMAGE) != null) {
                mob.getAttribute(Attribute.ATTACK_DAMAGE).setBaseValue(damage);
            }

            // Устанавливаем имя с hex-градиентом
            mob.setCustomName(getHexMobName(type));
            mob.setCustomNameVisible(true);

            // Запрещаем деспавн
            mob.setRemoveWhenFarAway(false);

            activeMobs.add(mob);

            if (plugin.getConfigManager().isDebugMode()) {
                plugin.getLogger().info("    Моб заспавнен: " + type + " на " + spawnLoc);
            }
        }
    }

    /**
     * Возвращает красивое имя моба с hex-градиентом
     */
    private String getHexMobName(EntityType type) {
        String name;

        switch (type) {
            case ZOMBIE:
                name = translateHexColors("&#820B0BА&#890B0Bд&#8F0C0Cс&#960C0Cк&#9D0D0Dи&#A30D0Dй &#AA0E0Eз&#B10E0Eо&#B70E0Eм&#BE0F0Fб&#C50F0Fи");
                break;
            case SKELETON:
                name = translateHexColors("&#820B0BА&#890B0Bд&#8F0C0Cс&#960C0Cк&#9D0D0Dи&#A30D0Dй &#B10E0Eс&#B70E0Eк&#BE0F0Fе&#C50F0Fл&#CB1010е&#D21010т");
                break;
            case SPIDER:
                name = translateHexColors("&#820B0BА&#890B0Bд&#8F0C0Cс&#960C0Cк&#9D0D0Dи&#A30D0Dй &#AA0E0Eп&#B10E0Eа&#B70E0Eу&#BE0F0Fк");
                break;
            case CAVE_SPIDER:
                name = translateHexColors("&#820B0BА&#890B0Bд&#8F0C0Cс&#960C0Cк&#9D0D0Dи&#A30D0Dй &#AA0E0Eп&#B10E0Eе&#B70E0Eщ&#BE0F0Fе&#C50F0Fр&#CB1010н&#D21010ы&#D81111й &#DF1111п&#E51212а&#EC1212у&#F21313к");
                break;
            case CREEPER:
                name = translateHexColors("&#820B0BА&#890B0Bд&#8F0C0Cс&#960C0Cк&#9D0D0Dи&#A30D0Dй &#AA0E0Eк&#B10E0Eр&#B70E0Eи&#BE0F0Fп&#C50F0Fе&#CB1010р");
                break;
            case WITHER_SKELETON:
                name = translateHexColors("&#5A0A0AА&#670A0Aд&#730B0Bс&#800B0Bк&#8C0C0Cи&#990C0Cй &#A60D0Dи&#B20D0Dс&#BF0E0Eс&#CB0E0Eу&#D80F0Fш&#E40F0Fе&#F11010н&#FD1010н&#FF1212ы&#FF1515й &#FF1919с&#FF1C1Cк&#FF2020е&#FF2323л&#FF2727е&#FF2A2Aт");
                break;
            case BLAZE:
                name = translateHexColors("&#D94A00А&#DF5200д&#E65900с&#EC6100к&#F26800и&#F97000й &#FF7700п&#FF7E00л&#FF8500а&#FF8D00м&#FF9400е&#FF9C00н&#FFA300ь");
                break;
            case PIGLIN_BRUTE:
                name = translateHexColors("&#820B0BА&#8A0C0Cд&#920C0Cс&#9A0D0Dк&#A20D0Dи&#AA0E0Eй &#B20E0Eп&#BA0F0Fи&#C20F0Fг&#CA1010л&#D21010и&#DA1111н-&#E21111г&#EA1212л&#F21212а&#FA1313в&#FF1414о&#FF1616р&#FF1919е&#FF1C1Cз");
                break;
            case RAVAGER:
                name = translateHexColors("&#4D0000А&#5C0000д&#6B0101с&#7A0101к&#890202и&#980202й &#A70303р&#B60303а&#C50404з&#D40404о&#E30505р&#F20505и&#FF0606т&#FF0909е&#FF0D0Dл&#FF1111ь");
                break;
            default:
                name = org.bukkit.ChatColor.DARK_RED + "Адский " + type.name().toLowerCase().replace("_", " ");
                break;
        }

        return name;
    }

    /**
     * Конвертирует &#RRGGBB в правильный hex-цвет
     */
    private String translateHexColors(String message) {
        Pattern hexPattern = Pattern.compile("&#([A-Fa-f0-9]{6})");
        Matcher matcher = hexPattern.matcher(message);
        StringBuilder buffer = new StringBuilder(message.length() + 4 * 8);

        while (matcher.find()) {
            String group = matcher.group(1);
            matcher.appendReplacement(buffer, ChatColor.of("#" + group).toString());
        }

        return matcher.appendTail(buffer).toString();
    }

    private void checkWaveCompletion(int wave) {
        // Удаляем мертвых мобов из списка
        activeMobs.removeIf(mob -> !mob.isValid() || mob.isDead());

        // Если все мобы убиты - волна завершена
        if (activeMobs.isEmpty()) {
            completeWave(wave);
        }
    }

    private void completeWave(int wave) {
        if (waveTask != null) {
            waveTask.cancel();
            waveTask = null;
        }

        // Сообщение о ЗАВЕРШЕНИИ волны
        String waveCompleteText = getWaveCompleteMessage(wave, totalWaves);
        String containerText = getContainerSpawnMessage();

        // Title
        sendTitleNearShip(
                "&#00FF00✔ &#00EE00З&#00DD00А&#00CC00В&#00BB00Е&#00AA00Р&#009900Ш&#008800Е&#007700Н&#006600О &#00FF00✔",
                containerText,
                10, 50, 10
        );

        // Компактная рамка в чате
        broadcastNearShip("&#00FF00╔════════════════════════╗");
        broadcastNearShip(" " + waveCompleteText);
        broadcastNearShip(" " + containerText);
        broadcastNearShip("&#00FF00╚════════════════════════╝");

        // Спавним лут
        spawnLoot(wave);

        // Если это последняя волна - завершаем ивент
        if (wave >= totalWaves) {
            Bukkit.getScheduler().runTaskLater(plugin, this::completeEvent, 100L);
            return;
        }

        // Следующая волна через delay
        int waveDelay = plugin.getConfigManager().getHellShipWaveDelay();

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (running) {
                startWave(wave + 1);
            }
        }, waveDelay * 20L);
    }

    private void spawnLoot(int wave) {
        String spawnMode = plugin.getConfig().getString("hell-ship.loot.spawn-mode", "around");

        plugin.getLogger().info("=== СПАВН ЛУТА ВОЛНЫ " + wave + " ===");
        plugin.getLogger().info("Режим: " + spawnMode);
        plugin.getLogger().info("Маркеров доступно: " + lootMarkers.size());

        if (spawnMode.equalsIgnoreCase("markers") || spawnMode.equalsIgnoreCase("schematic")) {
            if (!lootMarkers.isEmpty()) {
                spawnLootOnMarkers(wave);
            } else {
                plugin.getLogger().warning("Маркеры лута не найдены! Используется режим around.");
                spawnBarrelsAround(wave);
            }
        } else {
            spawnBarrelsAround(wave);
        }
    }

    /**
     * Спавн лута на маркерах (таблички l1, l2, l3...)
     */
    private void spawnLootOnMarkers(int wave) {
        Random random = new Random();
        Material containerType = plugin.getConfig().getString("hell-ship.loot.container-type", "BARREL")
                .equalsIgnoreCase("CHEST") ? Material.CHEST : Material.BARREL;

        int barrelsPerWave = plugin.getConfigManager().getHellShipBarrelsPerWave();

        plugin.getLogger().info("Спавн " + barrelsPerWave + " контейнеров на маркерах...");
        plugin.getLogger().info("Тип контейнера: " + containerType);

        // Получаем список доступных маркеров
        List<String> availableMarkers = new ArrayList<>(lootMarkers.keySet());

        if (availableMarkers.isEmpty()) {
            plugin.getLogger().warning("Список маркеров пуст!");
            return;
        }

        plugin.getLogger().info("Доступные маркеры: " + availableMarkers);

        // Перемешиваем
        Collections.shuffle(availableMarkers);

        // Спавним контейнеры на случайных маркерах
        int spawned = 0;
        for (int i = 0; i < Math.min(barrelsPerWave, availableMarkers.size()); i++) {
            String markerName = availableMarkers.get(i);
            Location markerLoc = lootMarkers.get(markerName);

            if (markerLoc == null) {
                plugin.getLogger().warning("Локация для маркера " + markerName + " = null!");
                continue;
            }

            plugin.getLogger().info("  Обработка маркера: " + markerName + " на " + markerLoc);

            // ИСПРАВЛЕНИЕ: Ставим контейнер на место таблички!
            Block block = markerLoc.getBlock();
            plugin.getLogger().info("    Текущий блок: " + block.getType());

            block.setType(containerType);
            plugin.getLogger().info("    Установлен контейнер: " + containerType);

            // Ждем тик для обновления блока
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Block updatedBlock = markerLoc.getBlock();

                if (updatedBlock.getState() instanceof Barrel) {
                    Barrel barrel = (Barrel) updatedBlock.getState();
                    fillContainer(barrel.getInventory(), wave, random);
                    barrel.update();
                    barrelLocations.add(markerLoc);

                    plugin.getLogger().info("    ✓ БОЧКА ЗАПОЛНЕНА ЛУТОМ!");

                } else if (updatedBlock.getState() instanceof Chest) {
                    Chest chest = (Chest) updatedBlock.getState();
                    fillContainer(chest.getInventory(), wave, random);
                    chest.update();
                    barrelLocations.add(markerLoc);

                    plugin.getLogger().info("    ✓ СУНДУК ЗАПОЛНЕН ЛУТОМ!");
                } else {
                    plugin.getLogger().warning("    ✗ Блок не стал контейнером: " + updatedBlock.getType());
                }

                // Эффекты
                markerLoc.getWorld().playSound(markerLoc, Sound.ENTITY_PLAYER_LEVELUP, 1.5f, 1.0f);
                markerLoc.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, markerLoc.clone().add(0.5, 0.5, 0.5), 30, 0.3, 0.3, 0.3, 0.1);
                markerLoc.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, markerLoc.clone().add(0.5, 0.5, 0.5), 20);
                markerLoc.getWorld().spawnParticle(Particle.END_ROD, markerLoc.clone().add(0.5, 1.0, 0.5), 15, 0.2, 0.5, 0.2, 0.05);

                // Показываем сообщение игрокам рядом с контейнером
                final Location finalLoc = markerLoc.clone();
                for (Player nearPlayer : Bukkit.getOnlinePlayers()) {
                    if (nearPlayer.getWorld().equals(finalLoc.getWorld())) {
                        double dist = nearPlayer.getLocation().distance(finalLoc);
                        if (dist <= 30) {
                            nearPlayer.sendMessage(translateHexColors(
                                    "  &#FFD700⟡ &#FFC700К&#FFB700о&#FFA700н&#FF9700т&#FF8700е&#FF7700й&#FF6700н&#FF5700е&#FF4700р &#FF3700с &#FF2700н&#FF1700а&#FF0700г&#FFA500р&#FFAA00а&#FFB000д&#FFB500а&#FFBB00м&#FFC000и &#FFC600п&#FFCC00о&#FFD100я&#FFD700в&#FFDD00и&#FFE200л&#FFE800с&#FFEE00я &#FFF300р&#FFF900я&#FFFF00д&#FFFF00о&#FFFF00м &#FFFF00⟡"
                            ));
                        }
                    }
                }
            }, 1L);

            spawned++;
        }

        plugin.getLogger().info("=== ЗАПЛАНИРОВАНО КОНТЕЙНЕРОВ: " + spawned + " ===");
    }

    /**
     * Спавн бочек вокруг корабля (старый режим)
     */
    private void spawnBarrelsAround(int wave) {
        int barrelCount = plugin.getConfigManager().getHellShipBarrelsPerWave();
        int radius = plugin.getConfigManager().getHellShipBarrelRadius();

        Random random = new Random();

        plugin.getLogger().info("Спавн " + barrelCount + " контейнеров вокруг корабля...");

        for (int i = 0; i < barrelCount; i++) {
            int offsetX = random.nextInt(radius * 2) - radius;
            int offsetZ = random.nextInt(radius * 2) - radius;

            Location barrelLoc = shipLocation.clone().add(offsetX, 0, offsetZ);
            int y = barrelLoc.getWorld().getHighestBlockYAt(barrelLoc);
            barrelLoc.setY(y + 1);

            Block block = barrelLoc.getBlock();

            Material containerType = plugin.getConfig().getString("hell-ship.loot.container-type", "BARREL")
                    .equalsIgnoreCase("CHEST") ? Material.CHEST : Material.BARREL;

            block.setType(containerType);

            if (block.getState() instanceof Barrel) {
                Barrel barrel = (Barrel) block.getState();
                fillContainer(barrel.getInventory(), wave, random);
                barrel.update();
                barrelLocations.add(barrelLoc);

            } else if (block.getState() instanceof Chest) {
                Chest chest = (Chest) block.getState();
                fillContainer(chest.getInventory(), wave, random);
                chest.update();
                barrelLocations.add(barrelLoc);
            }

            // Эффект
            barrelLoc.getWorld().playSound(barrelLoc, Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
            barrelLoc.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, barrelLoc, 20);
        }

        plugin.getLogger().info("Контейнеры вокруг корабля созданы: " + barrelCount);
    }

    /**
     * Заполняет контейнер лутом
     */
    private void fillContainer(Inventory inv, int wave, Random random) {
        plugin.getLogger().info("fillContainer вызван для волны " + wave);

        // Проверяем есть ли лут для этой волны
        if (!waveLoot.containsKey(wave)) {
            plugin.getLogger().warning("Лут для волны " + wave + " не найден в памяти!");
            plugin.getLogger().warning("Доступные волны: " + waveLoot.keySet());
            plugin.getLogger().warning("Используйте /tushpevent adskiy " + wave + " add");
            return;
        }

        List<ItemStack[]> lootList = waveLoot.get(wave);
        if (lootList.isEmpty()) {
            plugin.getLogger().warning("Список лута для волны " + wave + " пуст!");
            return;
        }

        plugin.getLogger().info("Найдено вариантов лута: " + lootList.size());

        // Выбираем случайный набор лута
        ItemStack[] loot = lootList.get(random.nextInt(lootList.size()));

        if (loot == null) {
            plugin.getLogger().warning("Выбранный набор лута = null!");
            return;
        }

        plugin.getLogger().info("Длина массива лута: " + loot.length);

        // Считаем реальные предметы
        int realItems = 0;
        for (ItemStack item : loot) {
            if (item != null && item.getType() != Material.AIR) {
                realItems++;
            }
        }

        plugin.getLogger().info("Реальных предметов в массиве: " + realItems);

        // Заполняем инвентарь
        inv.setContents(loot);

        plugin.getLogger().info("Инвентарь заполнен! Размер инвентаря: " + inv.getSize());
    }

    private void completeEvent() {
        // Красивое сообщение о ПОЛНОЙ победе
        String finalMessage = "&#00FF00★ &#11EE00А&#22DD00Д&#33CC00С&#44BB00К&#55AA00И&#669900Й &#778800К&#887700О&#996600Р&#AA5500А&#BB4400Б&#CC3300Л&#DD2200Ь &#EE1100П&#FF0000О&#FF1100Б&#FF2200Е&#FF3300Ж&#FF4400Д&#FF5500Е&#FF6600Н&#FF7700!";
        String finalMessage2 = "&#FFAA00И&#FFBB00В&#FFCC00Е&#FFDD00Н&#FFEE00Т &#FFFF00З&#EEFF00А&#DDFF00В&#CCFF00Е&#BBFF00Р&#AAFF00Ш&#99FF00Е&#88FF00Н &#77FF00★";

        // Title
        sendTitleNearShip(
                "&#FFD700★ &#FFCC00П&#FFC100О&#FFB600Б&#FFAB00Е&#FFA000Д&#FF9500А &#FF8A00★",
                finalMessage,
                10, 60, 20
        );

        // Компактная рамка
        broadcastNearShip("&#FFD700╔═════════════════════════════╗");
        broadcastNearShip(" " + finalMessage);
        broadcastNearShip(" " + finalMessage2);
        broadcastNearShip("&#FFD700╚═════════════════════════════╝");

        // Награды участникам
        giveParticipantRewards();

        // Останавливаем ивент через 30 секунд
        int cleanupDelay = plugin.getConfig().getInt("hell-ship.cleanup-delay", 30);
        Bukkit.getScheduler().runTaskLater(plugin, this::stop, cleanupDelay * 20L);
    }


    private void timeout() {
        String message = plugin.getConfig().getString("hell-ship.messages.event-failed");
        plugin.getMessageUtil().broadcast(plugin.getMessageUtil().colorize(message));

        stop();
    }

    private void giveParticipantRewards() {
        int rewardAmount = plugin.getConfig().getInt("hell-ship.rewards.participation", 1000);

        if (rewardAmount <= 0) {
            return;
        }

        for (UUID uuid : participants) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                plugin.getEconomy().depositPlayer(player, rewardAmount);

                Map<String, String> placeholders = MessageUtil.createPlaceholders(
                        "amount", String.valueOf(rewardAmount)
                );

                String message = plugin.getConfig().getString("hell-ship.messages.participant-reward");
                message = plugin.getMessageUtil().colorize(message);

                for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                    message = message.replace("{" + entry.getKey() + "}", entry.getValue());
                }

                player.sendMessage(message);
            }
        }
    }

    private void loadShipLocation() {
        try {
            shipSchematic = plugin.getSchematicManager().load("hellship");
            if (shipSchematic != null) {
                plugin.getLogger().info("Схема корабля загружена успешно!");
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Не удалось загрузить схему корабля: " + e.getMessage());
        }
    }

    private void loadWaveLoot() {
        var dataSection = plugin.getConfig().getConfigurationSection("data.hell-ship-waves");
        if (dataSection == null) {
            plugin.getLogger().info("Лут для волн не настроен. Используйте /tushpevent adskiy <wave> add");
            return;
        }

        for (String waveKey : dataSection.getKeys(false)) {
            try {
                int wave = Integer.parseInt(waveKey);

                // Загружаем список вариантов лута
                var variantsSection = dataSection.getConfigurationSection(waveKey);
                if (variantsSection == null) {
                    continue;
                }

                List<ItemStack[]> lootVariants = new ArrayList<>();

                for (String variantKey : variantsSection.getKeys(false)) {
                    // Каждый вариант - это список ItemStack
                    @SuppressWarnings("unchecked")
                    List<ItemStack> items = (List<ItemStack>) variantsSection.getList(variantKey);

                    if (items != null && !items.isEmpty()) {
                        // Конвертируем в массив размером 27 (размер сундука/бочки)
                        ItemStack[] inventory = new ItemStack[27];
                        for (int i = 0; i < Math.min(items.size(), 27); i++) {
                            inventory[i] = items.get(i);
                        }
                        lootVariants.add(inventory);
                    }
                }

                if (!lootVariants.isEmpty()) {
                    waveLoot.put(wave, lootVariants);
                    plugin.getLogger().info("Загружен лут для волны " + wave + ": " + lootVariants.size() + " вариантов");
                }

            } catch (NumberFormatException e) {
                plugin.getLogger().warning("Неверный номер волны: " + waveKey);
            } catch (Exception e) {
                plugin.getLogger().warning("Ошибка загрузки лута для волны " + waveKey + ": " + e.getMessage());
                e.printStackTrace();
            }
        }

        plugin.getLogger().info("Всего загружено лута для волн: " + waveLoot.size());
    }

    public void saveWaveLoot(int wave, ItemStack[] loot) {
        if (!waveLoot.containsKey(wave)) {
            waveLoot.put(wave, new ArrayList<>());
        }

        waveLoot.get(wave).add(loot);

        // Конвертируем в список для сохранения
        List<ItemStack> lootList = new ArrayList<>();
        for (ItemStack item : loot) {
            if (item != null) {
                lootList.add(item);
            }
        }

        // Сохраняем в конфиг как список вариантов
        int variantIndex = waveLoot.get(wave).size() - 1;
        String path = "data.hell-ship-waves." + wave + ".variant-" + variantIndex;
        plugin.getConfig().set(path, lootList);
        plugin.saveConfig();

        plugin.getLogger().info("Лут для волны " + wave + " сохранен (вариант #" + variantIndex + "). Предметов: " + lootList.size());
    }

    public void addParticipant(Player player) {
        participants.add(player.getUniqueId());
    }

    public boolean isRunning() {
        return running;
    }

    public Location getShipLocation() {
        return shipLocation;
    }

    public int getProtectionRadius() {
        return plugin.getConfigManager().getHellShipProtectionRadius();
    }

    public void setShipSchematic(Schematic schematic) {
        this.shipSchematic = schematic;

        try {
            plugin.getSchematicManager().save(schematic);
            plugin.getLogger().info("Схема корабля сохранена!");
        } catch (Exception e) {
            plugin.getLogger().severe("Не удалось сохранить схему корабля: " + e.getMessage());
        }
    }
}