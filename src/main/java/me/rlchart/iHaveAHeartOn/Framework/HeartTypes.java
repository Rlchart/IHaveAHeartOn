package me.rlchart.iHaveAHeartOn.Framework;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public enum HeartTypes {

    SHADOW_HEART(1, "\uE001", "Schaduwhart", 1, false, 60, 45, 0),
    LIFE_HEART(2, "\uE002", "Levenshart", 1, true, 90, 120, 0),
    BLOOD_HEART(3, "\uE003", "Bloedhart", 1, true, 60, 45, 0),
    LIGHT_HEART(4, "\uE004", "Lichthart", 1, true, 120, 90, 0),
    FIRE_HEART(5, "\uE005", "Vuurhart", 1, true, 120, 60, 0),
    SOUL_HEART(6, "\uE006", "Zielenhart", 1, false, 45, 90, 0),
    GHOST_HEART(7, "\uE007", "Geesthart", 1, false, 120, 60, 0),
    WIND_HEART(8, "\uE008", "Windhart", 1, true, 45, 0, 10),
    IRON_HEART(9, "\uE009", "IJzerhart", 1, true, 90, 90, 0),
    CHRONOS_HEART(10, "\uE00A", "Chronoshart", 1, false, 90, 120, 0),
    RIFT_HEART(11, "\uE00B", "Breukhart", 1, false, 120, 60, 0),
    CRYSTAL_HEART(12, "\uE00C", "Kristalhart", 1, false, 90, 60, 0),
    COMBAT_HEART(13, "\uE00D", "Strijdhart", 1, false, 45, 90, 0),
    ANOMALIE_HEART(14, "\uE00E", "Anomaliehart", 1, false, 60, 60, 0),
    GRAVITY_HEART(15, "\uE00F", "Zwaartekrachthart", 1, false, 45, 90, 0);

    //times in seconds

    private final int id;
    private final String symbol;
    private final String displayName;
    private final int weight;
    private final boolean hasPassive;
    private final int active1Cooldown;
    private final int active2Cooldown;
    private final int passiveCooldown;

    HeartTypes(int id, String symbol, String displayName, int weight, boolean hasPassive, int active1Cooldown, int active2Cooldown, int passiveCooldown) {
        this.id = id;
        this.symbol = symbol;
        this.displayName = displayName;
        this.weight = weight;
        this.hasPassive = hasPassive;
        this.active1Cooldown = active1Cooldown;
        this.active2Cooldown = active2Cooldown;
        this.passiveCooldown = passiveCooldown;
    }

    public int getId() {
        return id;
    }

    public String getSymbol() {
        return symbol;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getWeight() {
        return weight;
    }

    public boolean hasPassive() {
        return hasPassive;
    }

    public int getActive1Cooldown() {
        return active1Cooldown;
    }

    public int getActive2Cooldown() {
        return active2Cooldown;
    }

    public int getPassiveCooldown() {
        return passiveCooldown;
    }

    public long getActive1CooldownTicks() {
        return active1Cooldown * 20L;
    }

    public long getActive2CooldownTicks() {
        return active2Cooldown * 20L;
    }

    public long getPassiveCooldownTicks() {
        return passiveCooldown * 20L;
    }

    private static final NamespacedKey HEART_KEY = new NamespacedKey("ihaveahearton", "heartid");

    public static HeartTypes fromId(int id) {
        for (HeartTypes type : values()) {
            if (type.id == id) return type;
        }
        return null;
    }

    public static HeartTypes fromItem(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return null;

        Byte id = item.getItemMeta().getPersistentDataContainer().get(HEART_KEY, PersistentDataType.BYTE);
        return id != null ? fromId(id) : null;
    }
    public static HeartTypes fromString(String input) {
        for (HeartTypes type : values()) {
            if (type.name().equalsIgnoreCase(input)) {
                return type;
            }
        }
        return null;
    }
    public static List<HeartTypes> getAll() {
        return List.of(values());
    }
}