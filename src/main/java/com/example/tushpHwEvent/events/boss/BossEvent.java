package com.example.tushpHwEvent.events.boss;

import com.example.tushpHwEvent.TushpHwEvent;
import com.example.tushpHwEvent.utils.MessageUtil;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.projectiles.ProjectileSource;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class BossEvent {

    private final TushpHwEvent plugin;
    private boolean running;

    private Location spawnLocation;
    private LivingEntity currentBoss;
    private BossType currentBossType;
    private BukkitTask bossTask;
    private BossBar bossBar;

    private Set<UUID> participants;
    private Map<BossType, ItemStack[]> bossLoot;

    private double lastHealthThreshold = 1.0;

    private long lastFireArrowTime = 0;
    private long lastWorldSlashTime = 0;
    private boolean illusionsCreated = false;

    public enum BossType {
        WITHER_SKELETON(1, "Визер Скелет", EntityType.WITHER_SKELETON, 1024.0, 12.0, 195),
        WARDEN(2, "Хранитель", EntityType.WARDEN, 1024.0, 30.0, 300),
        BREEZE(3, "Вихрь", EntityType.BREEZE, 1024.0, 8.0, 225),
        SNIFFER(4, "Нюхач", EntityType.SNIFFER, 1024.0, 0.0, 195),
        ILLUSIONER(5, "Иллюзионист", EntityType.ILLUSIONER, 1024.0, 20.0, 300);

        private final int id;
        private final String displayName;
        private final EntityType entityType;
        private final double defaultHealth;
        private final double defaultDamage;
        private final int rewardRubies;

        BossType(int id, String displayName, EntityType entityType, double defaultHealth, double defaultDamage, int rewardRubies) {
            this.id = id;
            this.displayName = displayName;
            this.entityType = entityType;
            this.defaultHealth = defaultHealth;
            this.defaultDamage = defaultDamage;
            this.rewardRubies = rewardRubies;
        }

        public int getId() { return id; }
        public String getDisplayName() { return displayName; }
        public EntityType getEntityType() { return entityType; }
        public double getDefaultHealth() { return defaultHealth; }
        public double getDefaultDamage() { return defaultDamage; }
        public int getRewardRubies() { return rewardRubies; }

        public static BossType getById(int id) {
            for (BossType type : values()) {
                if (type.getId() == id) return type;
            }
            return null;
        }

        public static BossType getRandom() {
            BossType[] types = values();
            int randomIndex = new Random().nextInt(types.length);
            BossType selected = types[randomIndex];

            // ДЕБАГ: Логируем выбор
            Bukkit.getLogger().info("[BossEvent DEBUG] Random boss selection:");
            Bukkit.getLogger().info("  Total boss types: " + types.length);
            Bukkit.getLogger().info("  Random index: " + randomIndex);
            Bukkit.getLogger().info("  Selected boss: " + selected.getDisplayName() + " (ID: " + selected.getId() + ")");

            return selected;
        }
    }

    public BossEvent(TushpHwEvent plugin) {
        this.plugin = plugin;
        this.running = false;
        this.participants = new HashSet<>();
        this.bossLoot = new HashMap<>();

        plugin.getLogger().info("[BossEvent] Initializing boss event system...");
        plugin.getLogger().info("[BossEvent] Available bosses:");
        for (BossType type : BossType.values()) {
            plugin.getLogger().info("  - " + type.getDisplayName() + " (ID: " + type.getId() + ", Type: " + type.getEntityType() + ")");
        }

        loadBossLoot();
    }

    public boolean isRunning() {
        return running;
    }

    public void start() {
        if (running) {
            plugin.getLogger().warning("[BossEvent] Cannot start - event already running!");
            return;
        }

        spawnLocation = loadSpawnLocation();
        if (spawnLocation == null) {
            plugin.getLogger().warning("[BossEvent] Boss spawn location is not set!");
            return;
        }

        plugin.getLogger().info("[BossEvent] Starting boss event...");
        plugin.getLogger().info("[BossEvent] Spawn location: " + spawnLocation.getWorld().getName() +
                " (" + spawnLocation.getBlockX() + ", " + spawnLocation.getBlockY() + ", " + spawnLocation.getBlockZ() + ")");

        currentBossType = BossType.getRandom();
        plugin.getLogger().info("[BossEvent] Selected boss type: " + currentBossType.getDisplayName());

        running = true;
        participants.clear();
        lastHealthThreshold = 1.0;
        illusionsCreated = false;
        lastFireArrowTime = 0;
        lastWorldSlashTime = 0;

        announceStart();

        Bukkit.getScheduler().runTaskLater(plugin, this::spawnBoss, 200L);

        startBossTask();
    }

    public void stop() {
        if (!running) {
            return;
        }

        plugin.getLogger().info("[BossEvent] Stopping boss event...");

        running = false;

        if (bossTask != null) {
            bossTask.cancel();
            bossTask = null;
        }

        if (currentBoss != null && !currentBoss.isDead()) {
            currentBoss.remove();
        }

        if (bossBar != null) {
            bossBar.removeAll();
            bossBar = null;
        }

        currentBoss = null;
        currentBossType = null;
        participants.clear();
        illusionsCreated = false;
        lastFireArrowTime = 0;
        lastWorldSlashTime = 0;
    }

    private void spawnBoss() {
        if (!running || spawnLocation == null) {
            plugin.getLogger().warning("[BossEvent] Cannot spawn boss - event not running or spawn location is null!");
            return;
        }

        World world = spawnLocation.getWorld();
        if (world == null) {
            plugin.getLogger().severe("[BossEvent] World is null! Cannot spawn boss!");
            stop();
            return;
        }

        plugin.getLogger().info("[BossEvent] Attempting to spawn boss: " + currentBossType.getDisplayName());
        plugin.getLogger().info("[BossEvent] Entity type: " + currentBossType.getEntityType());

        try {
            switch (currentBossType) {
                case WITHER_SKELETON:
                    plugin.getLogger().info("[BossEvent] Spawning Wither Skeleton...");
                    currentBoss = spawnWitherSkeletonBoss(world);
                    break;
                case WARDEN:
                    plugin.getLogger().info("[BossEvent] Spawning Warden...");
                    currentBoss = spawnWardenBoss(world);
                    break;
                case BREEZE:
                    plugin.getLogger().info("[BossEvent] Spawning Breeze...");
                    currentBoss = spawnBreezeBoss(world);
                    break;
                case SNIFFER:
                    plugin.getLogger().info("[BossEvent] Spawning Sniffer...");
                    currentBoss = spawnSnifferBoss(world);
                    break;
                case ILLUSIONER:
                    plugin.getLogger().info("[BossEvent] Spawning Illusioner...");
                    currentBoss = spawnIllusionerBoss(world);
                    break;
                default:
                    plugin.getLogger().severe("[BossEvent] Unknown boss type: " + currentBossType);
                    stop();
                    return;
            }
        } catch (Exception e) {
            plugin.getLogger().severe("[BossEvent] Error spawning boss " + currentBossType.getDisplayName() + ": " + e.getMessage());
            e.printStackTrace();
            stop();
            return;
        }

        if (currentBoss == null) {
            plugin.getLogger().severe("[BossEvent] Failed to spawn boss! currentBoss is null!");
            stop();
            return;
        }

        plugin.getLogger().info("[BossEvent] Boss entity created successfully: " + currentBoss.getType());

        currentBoss.teleport(spawnLocation);

        createBossBar();

        Map<String, String> placeholders = MessageUtil.createPlaceholders(
                "boss", currentBossType.getDisplayName(),
                "x", String.valueOf(spawnLocation.getBlockX()),
                "y", String.valueOf(spawnLocation.getBlockY()),
                "z", String.valueOf(spawnLocation.getBlockZ())
        );

        String message = plugin.getMessageUtil().getMessage("boss.spawned", placeholders);
        plugin.getMessageUtil().broadcast(message);

        world.playSound(spawnLocation, Sound.ENTITY_ENDER_DRAGON_GROWL, 2.0f, 0.5f);
        world.spawnParticle(Particle.EXPLOSION, spawnLocation, 5, 2, 2, 2, 0.1);

        plugin.getLogger().info("[BossEvent] Boss spawned successfully: " + currentBossType.getDisplayName() +
                " with " + currentBoss.getHealth() + "/" +
                currentBoss.getAttribute(Attribute.MAX_HEALTH).getValue() + " HP");
    }

    private LivingEntity spawnWitherSkeletonBoss(World world) {
        WitherSkeleton boss = (WitherSkeleton) world.spawnEntity(spawnLocation, EntityType.WITHER_SKELETON);

        double configHealth = plugin.getConfig().getDouble("boss.wither-skeleton.health", 1024.0);
        double actualHealth = Math.min(configHealth, 1024.0);
        double damage = plugin.getConfig().getDouble("boss.wither-skeleton.damage", 12.0);

        boss.getAttribute(Attribute.MAX_HEALTH).setBaseValue(actualHealth);
        boss.setHealth(actualHealth);
        boss.getAttribute(Attribute.ATTACK_DAMAGE).setBaseValue(damage);
        boss.getAttribute(Attribute.SCALE).setBaseValue(1.5);

        EntityEquipment equipment = boss.getEquipment();
        if (equipment != null) {
            ItemStack helmet = createArmorPiece(Material.NETHERITE_HELMET);
            ItemStack chestplate = createArmorPiece(Material.NETHERITE_CHESTPLATE);
            ItemStack leggings = createArmorPiece(Material.NETHERITE_LEGGINGS);
            ItemStack boots = createArmorPiece(Material.NETHERITE_BOOTS);

            ItemStack weapon = new ItemStack(Material.NETHERITE_SWORD);
            weapon.addUnsafeEnchantment(Enchantment.SHARPNESS, 5);
            weapon.addUnsafeEnchantment(Enchantment.FIRE_ASPECT, 2);
            ItemMeta weaponMeta = weapon.getItemMeta();
            if (weaponMeta != null) {
                weaponMeta.setUnbreakable(true);
                weapon.setItemMeta(weaponMeta);
            }

            equipment.setHelmet(helmet);
            equipment.setChestplate(chestplate);
            equipment.setLeggings(leggings);
            equipment.setBoots(boots);
            equipment.setItemInMainHand(weapon);

            equipment.setHelmetDropChance(0.0f);
            equipment.setChestplateDropChance(0.0f);
            equipment.setLeggingsDropChance(0.0f);
            equipment.setBootsDropChance(0.0f);
            equipment.setItemInMainHandDropChance(0.0f);
        }

        setGradientCustomName(boss, "☠ Визер-Скелет ☠", "FF0000", "8B0000");

        boss.setRemoveWhenFarAway(false);
        boss.setCanPickupItems(false);

        return boss;
    }

    private ItemStack createArmorPiece(Material material) {
        ItemStack item = new ItemStack(material);
        item.addUnsafeEnchantment(Enchantment.THORNS, 5);
        item.addUnsafeEnchantment(Enchantment.PROTECTION, 4);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setUnbreakable(true);
            item.setItemMeta(meta);
        }
        return item;
    }

    private LivingEntity spawnWardenBoss(World world) {
        // Спавним Вардена сразу, без задержки, чтобы избежать null
        // Красивая анимация будет после спавна

        Warden boss = (Warden) world.spawnEntity(spawnLocation, EntityType.WARDEN);

        double configHealth = plugin.getConfig().getDouble("boss.warden.health", 1024.0);
        double actualHealth = Math.min(configHealth, 1024.0);

        boss.getAttribute(Attribute.MAX_HEALTH).setBaseValue(actualHealth);
        boss.setHealth(actualHealth);
        boss.getAttribute(Attribute.SCALE).setBaseValue(1.3);

        setGradientCustomName(boss, "⚔ Хранитель ⚔", "00CED1", "001A1A");

        boss.setRemoveWhenFarAway(false);

        // Анимация появления Вардена
        world.playSound(spawnLocation, Sound.ENTITY_WARDEN_EMERGE, 2.0f, 1.0f);
        world.playSound(spawnLocation, Sound.BLOCK_SCULK_CREAK, 1.5f, 0.8f);

        // Создаем эффекты появления
        for (int i = 0; i < 5; i++) {
            final int tick = i;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Location loc = spawnLocation.clone();

                // Частицы скулка
                world.spawnParticle(Particle.SCULK_SOUL, loc, 15, 1.0, 0.5, 1.0, 0.05);
                world.spawnParticle(Particle.SONIC_BOOM, loc, 5, 0.5, 0.5, 0.5, 0.1);

                // Частицы земли
                if (tick > 0) {
                    world.spawnParticle(Particle.BLOCK, loc, 10, 0.8, 0.2, 0.8, 0,
                            Bukkit.createBlockData(org.bukkit.Material.DEEPSLATE));
                }

                if (tick == 4) {
                    // Финальный эффект
                    world.spawnParticle(Particle.SONIC_BOOM, loc, 30, 2, 1, 2, 0.1);
                    world.spawnParticle(Particle.SCULK_SOUL, loc, 40, 1.5, 0.5, 1.5, 0.05);
                    world.playSound(loc, Sound.ENTITY_WARDEN_ROAR, 1.5f, 0.8f);
                    world.playSound(loc, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.0f, 0.6f);

                    // Подбрасываем игроков рядом
                    for (Entity entity : boss.getNearbyEntities(10, 10, 10)) {
                        if (entity instanceof Player) {
                            Player player = (Player) entity;
                            Vector velocity = new Vector(0, 1.0, 0);
                            player.setVelocity(velocity);
                            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_HURT, 1.0f, 1.0f);
                        }
                    }
                }
            }, i * 4L);
        }

        return boss;
    }

    private LivingEntity spawnBreezeBoss(World world) {
        Breeze boss = (Breeze) world.spawnEntity(spawnLocation, EntityType.BREEZE);

        double configHealth = plugin.getConfig().getDouble("boss.breeze.health", 1024.0);
        double actualHealth = Math.min(configHealth, 1024.0);
        double damage = plugin.getConfig().getDouble("boss.breeze.damage", 8.0);

        boss.getAttribute(Attribute.MAX_HEALTH).setBaseValue(actualHealth);
        boss.setHealth(actualHealth);
        boss.getAttribute(Attribute.ATTACK_DAMAGE).setBaseValue(damage);
        boss.getAttribute(Attribute.SCALE).setBaseValue(1.5);

        setGradientCustomName(boss, "☁ Вихрь ☁", "E0E0E0", "404040");

        boss.setRemoveWhenFarAway(false);

        return boss;
    }

    private LivingEntity spawnSnifferBoss(World world) {
        Sniffer boss = (Sniffer) world.spawnEntity(spawnLocation, EntityType.SNIFFER);

        double configHealth = plugin.getConfig().getDouble("boss.sniffer.health", 1024.0);
        double actualHealth = Math.min(configHealth, 1024.0);
        double speed = plugin.getConfig().getDouble("boss.sniffer.speed", 0.5);

        boss.getAttribute(Attribute.MAX_HEALTH).setBaseValue(actualHealth);
        boss.setHealth(actualHealth);
        boss.getAttribute(Attribute.MOVEMENT_SPEED).setBaseValue(speed);
        boss.getAttribute(Attribute.SCALE).setBaseValue(1.8);

        setGradientCustomName(boss, "✦ Нюхач ✦", "90EE90", "006400");

        boss.setRemoveWhenFarAway(false);

        return boss;
    }

    private LivingEntity spawnIllusionerBoss(World world) {
        plugin.getLogger().info("[BossEvent] Creating Illusioner entity...");

        Illusioner boss = (Illusioner) world.spawnEntity(spawnLocation, EntityType.ILLUSIONER);

        double configHealth = plugin.getConfig().getDouble("boss.illusioner.health", 1024.0);
        double actualHealth = Math.min(configHealth, 1024.0);
        double speed = plugin.getConfig().getDouble("boss.illusioner.speed", 0.35);
        double damage = plugin.getConfig().getDouble("boss.illusioner.damage", 20.0);

        plugin.getLogger().info("[BossEvent] Illusioner stats: HP=" + actualHealth + ", Speed=" + speed + ", Damage=" + damage);

        boss.getAttribute(Attribute.MAX_HEALTH).setBaseValue(actualHealth);
        boss.setHealth(actualHealth);
        boss.getAttribute(Attribute.MOVEMENT_SPEED).setBaseValue(speed);
        boss.getAttribute(Attribute.ATTACK_DAMAGE).setBaseValue(damage);
        boss.getAttribute(Attribute.SCALE).setBaseValue(1.4);

        EntityEquipment equipment = boss.getEquipment();
        if (equipment != null) {
            ItemStack bow = new ItemStack(Material.BOW);
            bow.addUnsafeEnchantment(Enchantment.POWER, 5);
            bow.addUnsafeEnchantment(Enchantment.FLAME, 2);
            bow.addUnsafeEnchantment(Enchantment.PUNCH, 2);
            ItemMeta bowMeta = bow.getItemMeta();
            if (bowMeta != null) {
                bowMeta.setUnbreakable(true);
                bow.setItemMeta(bowMeta);
            }

            equipment.setItemInMainHand(bow);
            equipment.setItemInMainHandDropChance(0.0f);
        }

        setGradientCustomName(boss, "✨ Иллюзионист ✨", "FF00FF", "9400D3");

        boss.setRemoveWhenFarAway(false);

        plugin.getLogger().info("[BossEvent] Illusioner created successfully!");

        return boss;
    }

    private void startBossTask() {
        bossTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (!running || currentBoss == null || currentBoss.isDead()) {
                    cancel();
                    return;
                }

                updateBoss();
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    private void updateBoss() {
        if (currentBoss == null || currentBoss.isDead()) {
            if (bossBar != null) {
                bossBar.removeAll();
                bossBar = null;
            }
            if (bossTask != null) {
                bossTask.cancel();
                bossTask = null;
            }
            return;
        }

        double currentHealth = currentBoss.getHealth();
        double maxHealth = currentBoss.getAttribute(Attribute.MAX_HEALTH).getValue();
        double healthPercent = currentHealth / maxHealth;

        switch (currentBossType) {
            case WITHER_SKELETON:
                updateWitherSkeleton(currentHealth, maxHealth);
                break;
            case WARDEN:
                updateWarden(currentHealth, maxHealth);
                break;
            case BREEZE:
                updateBreeze(currentHealth, maxHealth);
                break;
            case SNIFFER:
                updateSniffer(currentHealth, maxHealth);
                break;
            case ILLUSIONER:
                updateIllusioner(currentHealth, maxHealth);
                break;
        }

        updateBossBar(healthPercent);
    }

    private void updateBossBar(double healthPercent) {
        if (bossBar == null || currentBoss == null || currentBoss.isDead()) {
            return;
        }

        if (Double.isNaN(healthPercent) || healthPercent < 0) {
            healthPercent = 0.0;
        }
        if (healthPercent > 1.0) {
            healthPercent = 1.0;
        }

        // Принудительно обновляем прогресс
        bossBar.setProgress(healthPercent);

        BarColor color;
        if (healthPercent < 0.3) {
            color = BarColor.RED;
        } else if (healthPercent < 0.6) {
            color = BarColor.YELLOW;
        } else {
            color = BarColor.GREEN;
        }
        bossBar.setColor(color);

        String gradientName = "";
        switch (currentBossType) {
            case WITHER_SKELETON:
                gradientName = createGradientForBossBar("☠ Визер-Скелет ☠", "FF0000", "8B0000");
                break;
            case WARDEN:
                gradientName = createGradientForBossBar("⚔ Хранитель ⚔", "00CED1", "001A1A");
                break;
            case BREEZE:
                gradientName = createGradientForBossBar("☁ Вихрь ☁", "E0E0E0", "404040");
                break;
            case SNIFFER:
                gradientName = createGradientForBossBar("✦ Нюхач ✦", "90EE90", "006400");
                break;
            case ILLUSIONER:
                gradientName = createGradientForBossBar("✨ Иллюзионист ✨", "FF00FF", "9400D3");
                break;
        }

        double maxHealth = currentBoss.getAttribute(Attribute.MAX_HEALTH).getValue();
        int currentHp = (int) Math.max(0, currentBoss.getHealth());
        int maxHp = (int) maxHealth;

        String healthText = net.md_5.bungee.api.ChatColor.WHITE + " " + currentHp + "/" + maxHp + " HP";

        bossBar.setTitle(gradientName + healthText);

        // Дебаг для боссбара
        if (plugin.getConfig().getBoolean("settings.debug", false)) {
            plugin.getLogger().info("[BossBar Debug] Health: " + currentHp + "/" + maxHp +
                    " (" + String.format("%.1f%%", healthPercent * 100) + ")");
        }

        updateCustomNameWithHP();
    }

    private void updateCustomNameWithHP() {
        if (currentBoss == null || currentBoss.isDead()) {
            return;
        }

        double currentHealth = Math.max(0, currentBoss.getHealth());
        double maxHealth = currentBoss.getAttribute(Attribute.MAX_HEALTH).getValue();

        Component gradientName = null;
        switch (currentBossType) {
            case WITHER_SKELETON:
                gradientName = createAdventureGradient("☠ Визер-Скелет ☠", "FF0000", "8B0000");
                break;
            case WARDEN:
                gradientName = createAdventureGradient("⚔ Хранитель ⚔", "00CED1", "001A1A");
                break;
            case BREEZE:
                gradientName = createAdventureGradient("☁ Вихрь ☁", "E0E0E0", "404040");
                break;
            case SNIFFER:
                gradientName = createAdventureGradient("✦ Нюхач ✦", "90EE90", "006400");
                break;
            case ILLUSIONER:
                gradientName = createAdventureGradient("✨ Иллюзионист ✨", "FF00FF", "9400D3");
                break;
        }

        if (gradientName == null) {
            return;
        }

        int currentHp = (int) currentHealth;
        int maxHp = (int) maxHealth;

        Component healthComponent = Component.text(" ")
                .append(Component.text(currentHp + "/" + maxHp + " HP")
                        .color(TextColor.color(255, 255, 255)));

        Component fullName = gradientName.append(healthComponent);
        currentBoss.customName(fullName);
    }

    private void updateWitherSkeleton(double currentHealth, double maxHealth) {
        double threshold1 = Math.min(1000, maxHealth * 0.8);
        double threshold2 = Math.min(100, maxHealth * 0.1);

        if ((currentHealth <= threshold1 && lastHealthThreshold > threshold1) ||
                (currentHealth <= threshold2 && lastHealthThreshold > threshold2)) {

            throwNearbyPlayers(15.0);

            currentBoss.getWorld().playSound(currentBoss.getLocation(), Sound.ENTITY_WITHER_SHOOT, 2.0f, 0.5f);
            currentBoss.getWorld().spawnParticle(Particle.EXPLOSION, currentBoss.getLocation(), 10, 3, 3, 3, 0.1);
        }

        // Особые атаки из конфига
        trySpecialAttacks("wither-skeleton");

        lastHealthThreshold = currentHealth;
    }

    private void updateWarden(double currentHealth, double maxHealth) {
        if (new Random().nextInt(5) == 0) {
            launchFireStorm();
        }

        if (currentHealth < maxHealth * 0.3 && new Random().nextInt(5) == 0) {
            throwNearbyPlayers(10.0);
        }

        // Особые атаки из конфига
        trySpecialAttacks("warden");
    }

    private void updateBreeze(double currentHealth, double maxHealth) {
        if (new Random().nextInt(8) == 0) {
            launchTornado();
        }

        // Особые атаки из конфига
        trySpecialAttacks("breeze");
    }

    private void updateSniffer(double currentHealth, double maxHealth) {
        double threshold = Math.min(300, maxHealth * 0.3);

        if (currentHealth <= threshold && new Random().nextInt(5) == 0) {
            launchFireStorm();
        }

        // Особые атаки из конфига (для нюхача по умолчанию отключены)
        trySpecialAttacks("sniffer");
    }

    private void updateIllusioner(double currentHealth, double maxHealth) {
        Random random = new Random();

        // Особые атаки из конфига (включая унифицированную огненную стрелу)
        trySpecialAttacks("illusioner");

        if (!illusionsCreated && currentHealth < maxHealth * 0.5) {
            createIllusions();
            illusionsCreated = true;
        }

        if (currentHealth < maxHealth * 0.25 && random.nextInt(15) == 0) {
            teleportRandomly();
        }

        lastHealthThreshold = currentHealth;
    }

    private void launchFireArrow() {
        if (currentBoss == null || currentBoss.isDead()) {
            return;
        }

        Location bossLoc = currentBoss.getLocation();
        World world = bossLoc.getWorld();

        Player target = null;
        double closestDistance = Double.MAX_VALUE;

        for (Entity entity : currentBoss.getNearbyEntities(30, 30, 30)) {
            if (entity instanceof Player) {
                double distance = entity.getLocation().distance(bossLoc);
                if (distance < closestDistance) {
                    closestDistance = distance;
                    target = (Player) entity;
                }
            }
        }

        if (target == null) {
            return;
        }

        final Player finalTarget = target;

        // Получаем урон из конфига
        double damage = 20.0;
        String configKey = "boss." + getConfigKeyForBoss(currentBossType) + ".abilities.fire-arrow.damage";
        damage = plugin.getConfig().getDouble(configKey, 20.0);

        world.playSound(bossLoc, Sound.ITEM_FIRECHARGE_USE, 1.5f, 1.2f);
        world.spawnParticle(Particle.FLAME, bossLoc.clone().add(0, 1.5, 0), 20, 0.3, 0.3, 0.3, 0.05);

        Arrow arrow = world.spawn(bossLoc.clone().add(0, 1.5, 0), Arrow.class);

        try {
            if (currentBoss instanceof ProjectileSource) {
                arrow.setShooter((ProjectileSource) currentBoss);
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to set arrow shooter: " + e.getMessage());
        }

        arrow.setFireTicks(Integer.MAX_VALUE);
        arrow.setGlowing(true);
        arrow.setDamage(damage);
        arrow.addCustomEffect(new PotionEffect(PotionEffectType.WITHER, 60, 1), true);

        Vector direction = finalTarget.getEyeLocation().toVector().subtract(bossLoc.toVector()).normalize();
        arrow.setVelocity(direction.multiply(2.5));

        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (ticks > 100 || arrow.isDead() || !arrow.isValid() || arrow.isOnGround()) {
                    cancel();

                    if (arrow.isValid()) {
                        Location explosionLoc = arrow.getLocation();
                        world.spawnParticle(Particle.FLAME, explosionLoc, 50, 2, 2, 2, 0.1);
                        world.spawnParticle(Particle.LAVA, explosionLoc, 20, 1, 1, 1, 0);
                        world.spawnParticle(Particle.EXPLOSION, explosionLoc, 3, 0.5, 0.5, 0.5, 0);
                        world.playSound(explosionLoc, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 1.2f);

                        for (Entity nearby : world.getNearbyEntities(explosionLoc, 3, 3, 3)) {
                            if (nearby instanceof Player) {
                                Player p = (Player) nearby;
                                p.damage(damage);
                                p.setFireTicks(100);
                                p.sendMessage(plugin.getMessageUtil().colorize("&c&l🔥 Огненная стрела поразила вас!"));
                            }
                        }
                    }
                    return;
                }

                Location arrowLoc = arrow.getLocation();

                world.spawnParticle(Particle.FLAME, arrowLoc, 5, 0.1, 0.1, 0.1, 0.02);
                world.spawnParticle(Particle.SMOKE, arrowLoc, 3, 0.05, 0.05, 0.05, 0.01);

                if (ticks % 2 == 0) {
                    double angle = ticks * 0.5;
                    double radius = 0.3;

                    for (int i = 0; i < 2; i++) {
                        double currentAngle = angle + (i * Math.PI);
                        double x = arrowLoc.getX() + Math.cos(currentAngle) * radius;
                        double z = arrowLoc.getZ() + Math.sin(currentAngle) * radius;
                        Location spiralLoc = new Location(world, x, arrowLoc.getY(), z);

                        world.spawnParticle(Particle.ENCHANTED_HIT, spiralLoc, 1, 0, 0, 0, 0);
                    }
                }

                ticks++;
            }
        }.runTaskTimer(plugin, 0L, 1L);

        finalTarget.sendMessage(plugin.getMessageUtil().colorize("&c&l⚡ " + currentBossType.getDisplayName() + " выпустил огненную стрелу в вас!"));
    }

    private void trySpecialAttacks(String bossConfigKey) {
        long currentTime = System.currentTimeMillis();

        // Проверяем огненную стрелу
        boolean fireArrowEnabled = plugin.getConfig().getBoolean("boss." + bossConfigKey + ".abilities.fire-arrow.enabled", false);
        if (fireArrowEnabled) {
            int fireArrowCooldown = plugin.getConfig().getInt("boss." + bossConfigKey + ".abilities.fire-arrow.cooldown", 5) * 1000;
            int fireArrowChance = plugin.getConfig().getInt("boss." + bossConfigKey + ".abilities.fire-arrow.chance", 5);

            if (currentTime - lastFireArrowTime >= fireArrowCooldown && new Random().nextInt(fireArrowChance) == 0) {
                launchFireArrow();
                lastFireArrowTime = currentTime;
            }
        }

        // Проверяем мировой разрез
        boolean worldSlashEnabled = plugin.getConfig().getBoolean("boss." + bossConfigKey + ".abilities.world-slash.enabled", false);
        if (worldSlashEnabled) {
            int worldSlashCooldown = plugin.getConfig().getInt("boss." + bossConfigKey + ".abilities.world-slash.cooldown", 10) * 1000;
            int worldSlashChance = plugin.getConfig().getInt("boss." + bossConfigKey + ".abilities.world-slash.chance", 8);

            if (currentTime - lastWorldSlashTime >= worldSlashCooldown && new Random().nextInt(worldSlashChance) == 0) {
                launchWorldSlash();
                lastWorldSlashTime = currentTime;
            }
        }
    }

    private void createIllusions() {
        if (currentBoss == null || currentBoss.isDead()) {
            return;
        }

        Location bossLoc = currentBoss.getLocation();
        World world = bossLoc.getWorld();

        world.playSound(bossLoc, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 2.0f, 1.0f);
        world.spawnParticle(Particle.PORTAL, bossLoc, 100, 1, 1, 1, 1);

        int illusionCount = 2 + new Random().nextInt(2);

        for (int i = 0; i < illusionCount; i++) {
            double offsetX = (new Random().nextDouble() - 0.5) * 10;
            double offsetZ = (new Random().nextDouble() - 0.5) * 10;
            Location illusionLoc = bossLoc.clone().add(offsetX, 0, offsetZ);

            Illusioner illusion = (Illusioner) world.spawnEntity(illusionLoc, EntityType.ILLUSIONER);

            illusion.getAttribute(Attribute.MAX_HEALTH).setBaseValue(100);
            illusion.setHealth(100);
            illusion.customName(Component.text("✧ Иллюзия ✧").color(TextColor.color(200, 200, 200)));
            illusion.setCustomNameVisible(true);

            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (illusion.isValid() && !illusion.isDead()) {
                    world.spawnParticle(Particle.PORTAL, illusion.getLocation(), 50, 0.5, 0.5, 0.5, 0.5);
                    illusion.remove();
                }
            }, 600L);
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendMessage(plugin.getMessageUtil().colorize("&d&l✨ Иллюзионист создал иллюзии!"));
        }
    }

    private void teleportRandomly() {
        if (currentBoss == null || currentBoss.isDead()) {
            return;
        }

        Location bossLoc = currentBoss.getLocation();
        World world = bossLoc.getWorld();

        world.spawnParticle(Particle.PORTAL, bossLoc, 50, 0.5, 1, 0.5, 0.5);
        world.playSound(bossLoc, Sound.ENTITY_ENDERMAN_TELEPORT, 1.5f, 1.0f);

        double offsetX = (new Random().nextDouble() - 0.5) * 20;
        double offsetZ = (new Random().nextDouble() - 0.5) * 20;
        Location newLoc = bossLoc.clone().add(offsetX, 0, offsetZ);

        newLoc.setY(world.getHighestBlockYAt(newLoc));

        currentBoss.teleport(newLoc);

        world.spawnParticle(Particle.PORTAL, newLoc, 50, 0.5, 1, 0.5, 0.5);
        world.playSound(newLoc, Sound.ENTITY_ENDERMAN_TELEPORT, 1.5f, 1.2f);
    }

    private void throwNearbyPlayers(double height) {
        if (currentBoss == null) return;

        Location loc = currentBoss.getLocation();

        for (Entity entity : currentBoss.getNearbyEntities(15, 15, 15)) {
            if (entity instanceof Player) {
                Player player = (Player) entity;
                Vector velocity = new Vector(0, height / 5.0, 0);
                player.setVelocity(velocity);

                player.sendMessage(plugin.getMessageUtil().colorize(
                        "&c&l⚠ Босс использовал мощную способность!"));
                player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 1.0f, 0.5f);
            }
        }
    }

    private void launchFireStorm() {
        if (currentBoss == null || currentBoss.isDead()) {
            return;
        }

        Location loc = currentBoss.getLocation();
        World world = loc.getWorld();

        world.playSound(loc, Sound.ENTITY_BLAZE_SHOOT, 2.0f, 0.5f);
        world.spawnParticle(Particle.FLAME, loc, 100, 5, 2, 5, 0.2);

        for (Entity entity : currentBoss.getNearbyEntities(10, 10, 10)) {
            if (entity instanceof Player) {
                Player player = (Player) entity;
                player.damage(20.0);
                player.setFireTicks(100);

                player.sendMessage(plugin.getMessageUtil().colorize(
                        "&c&l☄ Огненная буря наносит вам урон!"));
            }
        }
    }

    private void launchTornado() {
        if (currentBoss == null || currentBoss.isDead()) {
            return;
        }

        Location loc = currentBoss.getLocation();
        World world = loc.getWorld();

        world.playSound(loc, Sound.ENTITY_PHANTOM_FLAP, 2.0f, 0.5f);

        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (ticks >= 60 || !running) {
                    cancel();
                    return;
                }

                world.spawnParticle(Particle.CLOUD, loc, 50, 3, 3, 3, 0.1);

                for (Entity entity : world.getNearbyEntities(loc, 8, 8, 8)) {
                    if (entity instanceof Player) {
                        Player player = (Player) entity;

                        Vector toCenter = loc.toVector().subtract(entity.getLocation().toVector()).normalize();
                        toCenter.setY(0.5);
                        entity.setVelocity(toCenter);

                        if (ticks % 10 == 0) {
                            player.damage(5.0);
                        }
                    }
                }

                ticks++;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    private void launchWorldSlash() {
        if (currentBoss == null || currentBoss.isDead()) {
            return;
        }

        Location bossLoc = currentBoss.getLocation();
        World world = bossLoc.getWorld();

        // Получаем урон из конфига
        double damage = 10.0;
        String configKey = "boss." + getConfigKeyForBoss(currentBossType) + ".abilities.world-slash.damage";
        damage = plugin.getConfig().getDouble(configKey, 10.0);

        // Звук атаки
        world.playSound(bossLoc, Sound.ENTITY_WARDEN_SONIC_BOOM, 2.0f, 0.8f);
        world.playSound(bossLoc, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.5f, 0.5f);

        // Находим ближайшего игрока
        Player target = null;
        double closestDistance = Double.MAX_VALUE;

        for (Entity entity : currentBoss.getNearbyEntities(25, 25, 25)) {
            if (entity instanceof Player) {
                double distance = entity.getLocation().distance(bossLoc);
                if (distance < closestDistance) {
                    closestDistance = distance;
                    target = (Player) entity;
                }
            }
        }

        if (target == null) {
            return;
        }

        final Player finalTarget = target;

        // Создаем луч от босса к цели
        new BukkitRunnable() {
            int ticks = 0;
            final int maxTicks = 15;

            @Override
            public void run() {
                if (ticks >= maxTicks || !running || currentBoss.isDead()) {
                    cancel();

                    // Финальный взрыв на позиции цели
                    if (finalTarget.isValid() && !finalTarget.isDead()) {
                        Location targetLoc = finalTarget.getLocation().add(0, 1, 0);

                        // Красно-белый взрыв
                        for (int i = 0; i < 5; i++) {
                            double offset = i * 0.5;
                            world.spawnParticle(Particle.REDSTONE, targetLoc, 30, offset, offset, offset, 0,
                                    new org.bukkit.Particle.DustOptions(org.bukkit.Color.RED, 2.0f));
                            world.spawnParticle(Particle.REDSTONE, targetLoc, 30, offset, offset, offset, 0,
                                    new org.bukkit.Particle.DustOptions(org.bukkit.Color.WHITE, 2.0f));
                        }

                        world.spawnParticle(Particle.SWEEP_ATTACK, targetLoc, 10, 0.5, 0.5, 0.5, 0.1);
                        world.playSound(targetLoc, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 1.2f);

                        // Наносим урон
                        finalTarget.damage(damage);
                        finalTarget.sendMessage(plugin.getMessageUtil().colorize("&c&l⚔ Мировой разрез поразил вас на " + damage + " HP!"));
                    }
                    return;
                }

                // Линия частиц от босса к цели
                Location bossCurrentLoc = currentBoss.getLocation();
                Location targetLoc = finalTarget.getLocation().add(0, 1, 0);

                Vector direction = targetLoc.toVector().subtract(bossCurrentLoc.toVector()).normalize();
                double distance = bossCurrentLoc.distance(targetLoc);

                // Рисуем линию из красно-белых частиц
                for (double d = 0; d < distance; d += 0.3) {
                    Location point = bossCurrentLoc.clone().add(direction.clone().multiply(d));
                    point.add(0, 1 + (d / distance) * 2, 0); // Легкий изгиб вверх

                    // Чередуем красный и белый
                    boolean isRed = (ticks + (int)(d * 10)) % 2 == 0;
                    org.bukkit.Color color = isRed ? org.bukkit.Color.RED : org.bukkit.Color.WHITE;

                    world.spawnParticle(Particle.REDSTONE, point, 3, 0.1, 0.1, 0.1, 0,
                            new org.bukkit.Particle.DustOptions(color, 1.5f));

                    // Добавляем дополнительные эффекты
                    if (d % 1.5 < 0.3) {
                        world.spawnParticle(Particle.ENCHANTED_HIT, point, 2, 0.05, 0.05, 0.05, 0);
                    }
                }

                // Звук полета
                if (ticks == 0) {
                    world.playSound(bossCurrentLoc, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1.0f, 1.2f);
                }

                ticks++;
            }
        }.runTaskTimer(plugin, 0L, 1L);

        finalTarget.sendMessage(plugin.getMessageUtil().colorize("&c&l⚠ Босс готовит мировой разрез!"));
    }

    private String getConfigKeyForBoss(BossType type) {
        switch (type) {
            case WITHER_SKELETON: return "wither-skeleton";
            case WARDEN: return "warden";
            case BREEZE: return "breeze";
            case SNIFFER: return "sniffer";
            case ILLUSIONER: return "illusioner";
            default: return "unknown";
        }
    }

    private String createGradientForBossBar(String text, String startHex, String endHex) {
        StringBuilder result = new StringBuilder();
        int length = text.length();

        int startR = Integer.parseInt(startHex.substring(0, 2), 16);
        int startG = Integer.parseInt(startHex.substring(2, 4), 16);
        int startB = Integer.parseInt(startHex.substring(4, 6), 16);

        int endR = Integer.parseInt(endHex.substring(0, 2), 16);
        int endG = Integer.parseInt(endHex.substring(2, 4), 16);
        int endB = Integer.parseInt(endHex.substring(4, 6), 16);

        for (int i = 0; i < length; i++) {
            float ratio = length > 1 ? (float) i / (float) (length - 1) : 0;

            int r = (int) (startR + ratio * (endR - startR));
            int g = (int) (startG + ratio * (endG - startG));
            int b = (int) (startB + ratio * (endB - startB));

            String hex = String.format("#%02X%02X%02X", r, g, b);
            result.append(net.md_5.bungee.api.ChatColor.of(hex));
            result.append("§l");
            result.append(text.charAt(i));
        }

        return result.toString();
    }

    private void createBossBar() {
        String title = "";
        BarColor color = BarColor.RED;

        switch (currentBossType) {
            case WITHER_SKELETON:
                title = createGradientForBossBar("☠ Визер-Скелет ☠", "FF0000", "8B0000");
                color = BarColor.RED;
                break;
            case WARDEN:
                title = createGradientForBossBar("⚔ Хранитель ⚔", "00CED1", "001A1A");
                color = BarColor.BLUE;
                break;
            case BREEZE:
                title = createGradientForBossBar("☁ Вихрь ☁", "E0E0E0", "404040");
                color = BarColor.WHITE;
                break;
            case SNIFFER:
                title = createGradientForBossBar("✦ Нюхач ✦", "90EE90", "006400");
                color = BarColor.GREEN;
                break;
            case ILLUSIONER:
                title = createGradientForBossBar("✨ Иллюзионист ✨", "FF00FF", "9400D3");
                color = BarColor.PURPLE;
                break;
        }

        bossBar = Bukkit.createBossBar(title, color, BarStyle.SOLID);
        bossBar.setProgress(1.0);
        bossBar.setVisible(true);

        for (Player player : Bukkit.getOnlinePlayers()) {
            bossBar.addPlayer(player);
        }
    }

    public void onBossKilled(Player killer) {
        if (!running) {
            return;
        }

        plugin.getLogger().info("Boss killed by " + killer.getName());

        if (bossBar != null) {
            bossBar.removeAll();
            bossBar = null;
        }

        running = false;

        if (bossTask != null) {
            bossTask.cancel();
            bossTask = null;
        }

        distributeRewards(killer);
        dropLoot();

        Map<String, String> placeholders = MessageUtil.createPlaceholders(
                "boss", currentBossType.getDisplayName(),
                "player", killer.getName()
        );

        String message = plugin.getMessageUtil().getMessage("boss.killed", placeholders);
        plugin.getMessageUtil().broadcast(message);

        currentBoss = null;
        currentBossType = null;
        participants.clear();
        illusionsCreated = false;
        lastFireArrowTime = 0;
        lastWorldSlashTime = 0;
    }

    private void distributeRewards(Player killer) {
        int rubies = currentBossType.getRewardRubies();

        plugin.getEconomy().depositPlayer(killer, rubies);

        Map<String, String> placeholders = MessageUtil.createPlaceholders(
                "amount", String.valueOf(rubies)
        );

        plugin.getMessageUtil().sendMessage(killer, "boss.reward", placeholders);

        int participantReward = rubies / 4;
        for (UUID uuid : participants) {
            Player participant = Bukkit.getPlayer(uuid);
            if (participant != null && !participant.equals(killer)) {
                plugin.getEconomy().depositPlayer(participant, participantReward);

                Map<String, String> partPlaceholders = MessageUtil.createPlaceholders(
                        "amount", String.valueOf(participantReward)
                );

                plugin.getMessageUtil().sendMessage(participant, "boss.participant-reward", partPlaceholders);
            }
        }
    }

    private void dropLoot() {
        if (currentBoss == null || currentBossType == null) {
            return;
        }

        Location dropLoc = currentBoss.getLocation().clone().add(0, 1, 0);
        World world = dropLoc.getWorld();

        ItemStack[] loot = bossLoot.get(currentBossType);

        if (loot == null || loot.length == 0) {
            plugin.getLogger().warning("No loot configured for " + currentBossType.getDisplayName());
            return;
        }

        Random random = new Random();

        for (ItemStack item : loot) {
            if (item != null && item.getType() != Material.AIR) {
                double offsetX = (random.nextDouble() - 0.5) * 3;
                double offsetZ = (random.nextDouble() - 0.5) * 3;
                Location itemLoc = dropLoc.clone().add(offsetX, 0.5, offsetZ);

                org.bukkit.entity.Item droppedItem = world.dropItem(itemLoc, item.clone());
                droppedItem.setGlowing(true);
                droppedItem.setPickupDelay(20);

                Vector velocity = new Vector(
                        (random.nextDouble() - 0.5) * 0.3,
                        0.3 + random.nextDouble() * 0.2,
                        (random.nextDouble() - 0.5) * 0.3
                );
                droppedItem.setVelocity(velocity);

                animateItemParticles(droppedItem, world, random);
            }
        }

        world.spawnParticle(Particle.FIREWORK, dropLoc, 50, 1, 1, 1, 0.2);
        world.spawnParticle(Particle.END_ROD, dropLoc, 30, 1.5, 1.5, 1.5, 0.1);
        world.playSound(dropLoc, Sound.ENTITY_PLAYER_LEVELUP, 2.0f, 1.0f);
        world.playSound(dropLoc, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.5f, 1.2f);
    }

    private void animateItemParticles(org.bukkit.entity.Item item, World world, Random random) {
        new BukkitRunnable() {
            int ticks = 0;
            final int maxTicks = 60;

            @Override
            public void run() {
                if (ticks >= maxTicks || item.isDead() || !item.isValid()) {
                    cancel();
                    return;
                }

                Location itemLoc = item.getLocation();

                if (ticks < 20) {
                    world.spawnParticle(Particle.FIREWORK, itemLoc, 3, 0.2, 0.2, 0.2, 0.02);
                    world.spawnParticle(Particle.GLOW, itemLoc, 2, 0.1, 0.1, 0.1, 0);
                } else if (ticks < 40) {
                    world.spawnParticle(Particle.END_ROD, itemLoc, 2, 0.15, 0.15, 0.15, 0.01);
                    world.spawnParticle(Particle.GLOW_SQUID_INK, itemLoc, 1, 0.1, 0.1, 0.1, 0);
                } else {
                    world.spawnParticle(Particle.CLOUD, itemLoc, 1, 0.1, 0.1, 0.1, 0);
                }

                if (ticks % 3 == 0) {
                    double angle = ticks * 0.3;
                    double radius = 0.5;
                    double x = itemLoc.getX() + Math.cos(angle) * radius;
                    double z = itemLoc.getZ() + Math.sin(angle) * radius;
                    Location spiralLoc = new Location(world, x, itemLoc.getY() + 0.3, z);

                    world.spawnParticle(Particle.ENCHANTED_HIT, spiralLoc, 1, 0, 0, 0, 0);
                }

                ticks++;
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    public void addParticipant(Player player) {
        participants.add(player.getUniqueId());
    }

    public Location getSpawnLocation() {
        return spawnLocation;
    }

    public void setSpawnLocation(Location location) {
        this.spawnLocation = location;
        saveSpawnLocation(location);
    }

    public void saveBossLoot(BossType type, ItemStack[] items) {
        File file = new File(plugin.getDataFolder(), "boss_loot_" + type.getId() + ".yml");
        FileConfiguration config = new YamlConfiguration();

        plugin.getLogger().info("Saving loot for " + type.getDisplayName() + " (" + items.length + " items)");

        for (int i = 0; i < items.length; i++) {
            if (items[i] != null && items[i].getType() != Material.AIR) {
                config.set("items." + i, items[i]);
                plugin.getLogger().info("Saved item " + i + ": " + items[i].getType() + " x" + items[i].getAmount());
            }
        }

        try {
            config.save(file);
            bossLoot.put(type, items);
            plugin.getLogger().info("Successfully saved loot file: " + file.getName());
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save boss loot: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void loadBossLoot() {
        plugin.getLogger().info("[BossEvent] Loading boss loot files...");

        for (BossType type : BossType.values()) {
            File file = new File(plugin.getDataFolder(), "boss_loot_" + type.getId() + ".yml");

            if (!file.exists()) {
                plugin.getLogger().info("[BossEvent] No loot file found for " + type.getDisplayName() + " (boss_loot_" + type.getId() + ".yml)");
                continue;
            }

            FileConfiguration config = YamlConfiguration.loadConfiguration(file);

            List<ItemStack> items = new ArrayList<>();

            var section = config.getConfigurationSection("items");
            if (section != null) {
                for (String key : section.getKeys(false)) {
                    ItemStack item = config.getItemStack("items." + key);
                    if (item != null) {
                        items.add(item);
                        plugin.getLogger().info("[BossEvent] Loaded item for " + type.getDisplayName() + ": " + item.getType() + " x" + item.getAmount());
                    }
                }
            }

            bossLoot.put(type, items.toArray(new ItemStack[0]));
            plugin.getLogger().info("[BossEvent] Loaded " + items.size() + " items for " + type.getDisplayName());
        }
    }

    private void saveSpawnLocation(Location location) {
        FileConfiguration config = plugin.getConfig();

        config.set("boss.spawn.world", location.getWorld().getName());
        config.set("boss.spawn.x", location.getX());
        config.set("boss.spawn.y", location.getY());
        config.set("boss.spawn.z", location.getZ());
        config.set("boss.spawn.yaw", location.getYaw());
        config.set("boss.spawn.pitch", location.getPitch());

        plugin.saveConfig();
    }

    private Location loadSpawnLocation() {
        FileConfiguration config = plugin.getConfig();

        String worldName = config.getString("boss.spawn.world");
        if (worldName == null) {
            return null;
        }

        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return null;
        }

        double x = config.getDouble("boss.spawn.x");
        double y = config.getDouble("boss.spawn.y");
        double z = config.getDouble("boss.spawn.z");
        float yaw = (float) config.getDouble("boss.spawn.yaw");
        float pitch = (float) config.getDouble("boss.spawn.pitch");

        return new Location(world, x, y, z, yaw, pitch);
    }

    private void setGradientCustomName(LivingEntity entity, String text, String startHex, String endHex) {
        net.kyori.adventure.text.Component name = createAdventureGradient(text, startHex, endHex);
        entity.customName(name);
        entity.setCustomNameVisible(true);
    }

    private net.kyori.adventure.text.Component createAdventureGradient(String text, String startHex, String endHex) {
        net.kyori.adventure.text.TextComponent.Builder builder = net.kyori.adventure.text.Component.text();

        int length = text.length();

        int startR = Integer.parseInt(startHex.substring(0, 2), 16);
        int startG = Integer.parseInt(startHex.substring(2, 4), 16);
        int startB = Integer.parseInt(startHex.substring(4, 6), 16);

        int endR = Integer.parseInt(endHex.substring(0, 2), 16);
        int endG = Integer.parseInt(endHex.substring(2, 4), 16);
        int endB = Integer.parseInt(endHex.substring(4, 6), 16);

        for (int i = 0; i < length; i++) {
            float ratio = length > 1 ? (float) i / (float) (length - 1) : 0;

            int r = (int) (startR + ratio * (endR - startR));
            int g = (int) (startG + ratio * (endG - startG));
            int b = (int) (startB + ratio * (endB - startB));

            net.kyori.adventure.text.format.TextColor color =
                    net.kyori.adventure.text.format.TextColor.color(r, g, b);

            builder.append(
                    net.kyori.adventure.text.Component.text(String.valueOf(text.charAt(i)))
                            .color(color)
                            .decorate(net.kyori.adventure.text.format.TextDecoration.BOLD)
            );
        }

        return builder.build();
    }

    private void announceStart() {
        Map<String, String> placeholders = MessageUtil.createPlaceholders(
                "boss", currentBossType.getDisplayName()
        );

        String message = plugin.getMessageUtil().getMessage("boss.announcement", placeholders);
        plugin.getMessageUtil().broadcast(message);

        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1.0f, 0.5f);
            player.sendTitle(
                    ChatColor.RED + "" + ChatColor.BOLD + "⚠ БОСС ⚠",
                    ChatColor.YELLOW + currentBossType.getDisplayName(),
                    10, 70, 20
            );
        }
    }

    public LivingEntity getCurrentBoss() {
        return currentBoss;
    }

    public BossType getCurrentBossType() {
        return currentBossType;
    }
}