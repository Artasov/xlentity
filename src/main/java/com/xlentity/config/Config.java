package com.xlentity.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

@SuppressWarnings("unused")
public final class Config {

    /* ---------- PUBLIC: структуры, которыми пользуются остальные классы ---------- */

    // Карты — неизменяемые снимки: reload публикует новую карту одним присваиванием volatile-поля,
    // поэтому потоки спавна никогда не видят наполовину заполненную карту. Читатель берёт поле один раз.
    public static volatile Map<Integer, Double> HEALTH_CONFIG = Map.of();
    public static volatile Map<Integer, Double> DAMAGE_CONFIG = Map.of();
    public static volatile Map<Integer, Double> SPEED_CONFIG = Map.of();

    public static volatile Map<String, Double> POTIONS = Map.of();

    public static volatile double ARMOR_DROP_CHANCE;
    public static volatile double WEAPON_DROP_CHANCE;
    public static volatile double ARMOR_ENCHANT_CHANCE;
    public static volatile double WEAPON_ENCHANT_CHANCE;
    public static volatile boolean MODIFY_FRIENDLY;
    public static volatile NightmareStalkerSettings NIGHTMARE_STALKER = new NightmareStalkerSettings();

    public static volatile Map<String, Double> ARMOR_ITEM = Map.of();
    public static volatile Map<String, Double> ARMOR_TYPE = Map.of();
    public static volatile Map<String, Double> WEAPON_ITEM = Map.of();
    public static volatile Map<String, Double> WEAPON_TYPE = Map.of();
    public static volatile Map<String, Double> ENCHANT = Map.of();

    /* ---------- внутренняя кухня ---------- */

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FMLPaths.CONFIGDIR.get().resolve("xlentity.json");

    static {
        try {
            reload();
        } catch (IllegalStateException invalid) {
            com.mojang.logging.LogUtils.getLogger().error("Using defaults in memory for {}", PATH, invalid);
            applyToStatics(createDefaults());
        }
    }

    private Config() {}

    public static synchronized void reload() {
        try {
            if (Files.notExists(PATH)) {
                Files.createDirectories(PATH.getParent());
                Files.writeString(PATH, GSON.toJson(createDefaults()), StandardOpenOption.CREATE_NEW);
            }
            applyToStatics(parse(Files.readString(PATH)));
        } catch (IOException | RuntimeException failure) {
            throw new IllegalStateException("xlentity.json — " + failure.getMessage(), failure);
        }
    }

    private static ConfigData parse(String json) {
        var root = GSON.fromJson(json, com.google.gson.JsonObject.class);
        if (root == null || !root.has("attributes") || !root.has("equipment")) {
            throw new IllegalArgumentException("Отсутствуют attributes или equipment");
        }
        var d = GSON.fromJson(root, ConfigData.class);
        var e = d.equipment;
        for (var weights : java.util.List.of(d.attributes.maxHealth, d.attributes.attackDamage,
                d.attributes.movementSpeed, d.potions, e.armor.item, e.armor.type, e.weapon.item,
                e.weapon.type, e.enchant)) {
            weights.forEach((key, value) -> {
                if (key.isBlank() || value == null || !Double.isFinite(value) || value < 0)
                    throw new IllegalArgumentException("Неверный вес " + key);
            });
        }
        for (var attributes : java.util.List.of(d.attributes.maxHealth, d.attributes.attackDamage,
                d.attributes.movementSpeed)) attributes.keySet().forEach(Integer::parseInt);
        return d;
    }

    private static void applyToStatics(ConfigData d) {
        // Сначала строим все снимки в стороне (при ошибке в данных ничего не публикуется), затем публикуем.
        Map<Integer, Double> health = snapshot(toIntDoubleMap(d.attributes.maxHealth));
        Map<Integer, Double> damage = snapshot(toIntDoubleMap(d.attributes.attackDamage));
        Map<Integer, Double> speed = snapshot(toIntDoubleMap(d.attributes.movementSpeed));
        Map<String, Double> potions = snapshot(toStrDoubleMap(d.potions));
        Map<String, Double> armorItem = snapshot(toStrDoubleMap(d.equipment.armor.item));
        Map<String, Double> armorType = snapshot(toStrDoubleMap(d.equipment.armor.type));
        Map<String, Double> weaponItem = snapshot(toStrDoubleMap(d.equipment.weapon.item));
        Map<String, Double> weaponType = snapshot(toStrDoubleMap(d.equipment.weapon.type));
        Map<String, Double> enchant = snapshot(toStrDoubleMap(d.equipment.enchant));

        NIGHTMARE_STALKER = d.nightmareStalker == null ? new NightmareStalkerSettings() : d.nightmareStalker;

        HEALTH_CONFIG = health;
        DAMAGE_CONFIG = damage;
        SPEED_CONFIG = speed;

        POTIONS = potions;

        ARMOR_DROP_CHANCE = d.equipment.armorDropChance;
        WEAPON_DROP_CHANCE = d.equipment.weaponDropChance;
        ARMOR_ENCHANT_CHANCE = d.equipment.armorEnchantChance;
        WEAPON_ENCHANT_CHANCE = d.equipment.weaponEnchantChance;
        MODIFY_FRIENDLY = d.modifyFriendly != 0;

        ARMOR_ITEM = armorItem;
        ARMOR_TYPE = armorType;
        WEAPON_ITEM = weaponItem;
        WEAPON_TYPE = weaponType;
        ENCHANT = enchant;
    }

    /** Порядок записей сохраняется (взвешенный выбор от него зависит); карта после публикации не меняется. */
    private static <K, V> Map<K, V> snapshot(LinkedHashMap<K, V> fresh) {
        return Collections.unmodifiableMap(fresh);
    }

    /* =====================================================================
     *  helpers
     * ===================================================================*/
    private static LinkedHashMap<Integer, Double> toIntDoubleMap(Map<String, Double> src) {
        LinkedHashMap<Integer, Double> out = new LinkedHashMap<>();
        if (src != null)
            src.forEach((k, v) -> {
                try {
                    out.put(Integer.parseInt(k), v);
                } catch (NumberFormatException ignored) {
                }
            });
        return out;
    }

    private static LinkedHashMap<String, Double> toStrDoubleMap(Map<String, Double> src) {
        return src == null ? new LinkedHashMap<>() : new LinkedHashMap<>(src);
    }

    /* =====================================================================
     *  Полный дефолт – 1-в-1 как в образце JSON
     * ===================================================================*/
    private static ConfigData createDefaults() {
        ConfigData d = new ConfigData();

        /* --- глобальный флаг ------------------------------------------- */
        d.modifyFriendly = 0; // 0 – friendly-мобы НЕ затрагиваются

        /* --- атрибуты --------------------------------------------------- */
        d.attributes.maxHealth.put("1", 6.0);
        d.attributes.maxHealth.put("2", 5.0);
        d.attributes.maxHealth.put("3", 4.5);
        d.attributes.maxHealth.put("5", 4.0);
        d.attributes.maxHealth.put("10", 3.5);
        d.attributes.maxHealth.put("20", 3.0);
        d.attributes.maxHealth.put("80", 2.5);

        d.attributes.attackDamage.put("1", 4.0);
        d.attributes.attackDamage.put("2", 3.0);
        d.attributes.attackDamage.put("3", 2.0);
        d.attributes.attackDamage.put("5", 1.5);
        d.attributes.attackDamage.put("7", 1.3);
        d.attributes.attackDamage.put("10", 1.2);

        d.attributes.movementSpeed.put("1", 1.7);
        d.attributes.movementSpeed.put("2", 1.4);
        d.attributes.movementSpeed.put("3", 1.3);
        d.attributes.movementSpeed.put("4", 1.2);
        d.attributes.movementSpeed.put("5", 1.1);
        d.attributes.movementSpeed.put("10", 1.05);

        /* --- бесконечные эффекты --------------------------------------- */
        d.potions.put("regeneration1", 5.0);
        d.potions.put("regeneration2", 10.0);

        /* --- шансы ------------------------------------------------------ */
        d.equipment.armorDropChance = 10.0;
        d.equipment.weaponDropChance = 10.0;
        d.equipment.armorEnchantChance = 10.0;
        d.equipment.weaponEnchantChance = 10.0;

        /* armor → item-slots */
        d.equipment.armor.item.put("helmet", 25.0);
        d.equipment.armor.item.put("chestplate", 25.0);
        d.equipment.armor.item.put("leggings", 25.0);
        d.equipment.armor.item.put("boots", 25.0);

        /* armor → material */
        d.equipment.armor.type.put("nether", 0.2);
        d.equipment.armor.type.put("diamond", 1.0);
        d.equipment.armor.type.put("iron", 3.0);
        d.equipment.armor.type.put("gold", 5.0);
        d.equipment.armor.type.put("chainmail", 10.0);
        d.equipment.armor.type.put("leather", 20.0);

        /* weapon → item-categories */
        d.equipment.weapon.item.put("sword", 10.0);
        d.equipment.weapon.item.put("axe", 5.0);
        d.equipment.weapon.item.put("pickaxe", 5.0);
        d.equipment.weapon.item.put("shovel", 5.0);

        /* weapon → material */
        d.equipment.weapon.type.put("diamond", 1.0);
        d.equipment.weapon.type.put("iron", 3.0);
        d.equipment.weapon.type.put("gold", 5.0);
        d.equipment.weapon.type.put("stone", 6.0);
        d.equipment.weapon.type.put("wooden", 10.0);

        /* enchants */
        d.equipment.enchant.put("sharpness1", 5.0);
        d.equipment.enchant.put("sharpness2", 4.0);
        d.equipment.enchant.put("sharpness3", 3.0);
        d.equipment.enchant.put("sharpness4", 2.0);
        d.equipment.enchant.put("sharpness5", 1.0);

        d.equipment.enchant.put("protection1", 5.0);
        d.equipment.enchant.put("protection2", 4.0);
        d.equipment.enchant.put("protection3", 3.0);
        d.equipment.enchant.put("protection4", 2.0);

        d.equipment.enchant.put("power1", 5.0);
        d.equipment.enchant.put("power2", 4.0);
        d.equipment.enchant.put("power3", 3.0);
        d.equipment.enchant.put("power4", 2.0);
        d.equipment.enchant.put("power5", 1.0);

        return d;
    }

    /* =====================================================================
     *  POJO-структуры для GSON
     * ===================================================================*/
    private static final class ConfigData {
        NightmareStalkerSettings nightmareStalker = new NightmareStalkerSettings();
        int modifyFriendly = 0;
        AttributeSection attributes = new AttributeSection();
        Map<String, Double> potions = new LinkedHashMap<>();
        EquipmentSection equipment = new EquipmentSection();
    }

    public static final class NightmareStalkerSettings {
        public boolean enabled = true;
        public double maxHealth = 60.0;
        public double attackDamage = 6.0;
        public double movementSpeed = 0.25;
        public double followRange = 32.0;
    }

    private static final class AttributeSection {
        Map<String, Double> maxHealth = new LinkedHashMap<>();
        Map<String, Double> attackDamage = new LinkedHashMap<>();
        Map<String, Double> movementSpeed = new LinkedHashMap<>();
    }

    private static final class EquipmentSection {
        double armorDropChance = 10.0;
        double weaponDropChance = 10.0;
        double armorEnchantChance = 10.0;
        double weaponEnchantChance = 10.0;
        ArmorSection armor = new ArmorSection();
        WeaponSection weapon = new WeaponSection();
        Map<String, Double> enchant = new LinkedHashMap<>();
    }

    private static final class ArmorSection {
        Map<String, Double> item = new LinkedHashMap<>();
        Map<String, Double> type = new LinkedHashMap<>();
    }

    private static final class WeaponSection {
        Map<String, Double> item = new LinkedHashMap<>();
        Map<String, Double> type = new LinkedHashMap<>();
    }
}
