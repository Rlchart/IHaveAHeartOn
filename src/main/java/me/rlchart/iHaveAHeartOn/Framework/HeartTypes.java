package me.rlchart.iHaveAHeartOn.Framework;

import net.kyori.adventure.text.format.TextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public enum HeartTypes {

    SHADOW_HEART(1, "\uE001", "Schaduwhart", 1, false, 60, 45, 0, 0x6C3483, 0xBB8FCE, true),
    LIFE_HEART(2, "\uE002", "Levenshart", 1, true, 90, 120, 0, 0x2ECC71, 0xA9DFBF, false),
    BLOOD_HEART(3, "\uE003", "Bloedhart", 1, true, 60, 45, 0, 0x990000, 0xE74C3C, true),
    LIGHT_HEART(4, "\uE004", "Lichthart", 1, true, 120, 90, 0, 0xF1C40F, 0xFEF9E7, false),
    FIRE_HEART(5, "\uE005", "Vuurhart", 1, true, 120, 60, 0, 0xE65100, 0xFFB74D, false),
    SOUL_HEART(6, "\uE006", "Zielenhart", 1, false, 45, 90, 0, 0x00ACC1, 0x80DEEA, false),
    GHOST_HEART(7, "\uE007", "Geesthart", 1, false, 120, 60, 0, 0xB0BEC5, 0xECEFF1, true),
    WIND_HEART(8, "\uE008", "Windhart", 1, true, 45, 45, 10, 0x81D4FA, 0xE1F5FE, false),
    IRON_HEART(9, "\uE009", "IJzerhart", 1, true, 90, 90, 0, 0x78909C, 0xCFD8DC, true),
    CHRONOS_HEART(10, "\uE010", "Chronoshart", 1, false, 90, 120, 0, 0xD4AF37, 0x4DD0E1, false),
    RIFT_HEART(11, "\uE011", "Breukhart", 1, false, 120, 60, 0, 0x7B1FA2, 0xEA80FC, false),
    CRYSTAL_HEART(12, "\uE012", "Kristalhart", 1, false, 90, 60, 0, 0x00E5FF, 0xB388FF, true),
    COMBAT_HEART(13, "\uE013", "Strijdhart", 1, false, 45, 90, 0, 0xD32F2F, 0xFF8A80, false),
    ANOMALY_HEART(14, "\uE014", "Anomaliehart", 1, false, 60, 60, 0, 0xFF007F, 0x00FFAA, true),
    GRAVITY_HEART(15, "\uE015", "Zwaartekrachthart", 1, false, 45, 90, 0, 0x4527A0, 0x9575CD, false);

    //times in seconds

    private final int id;
    private final String symbol;
    private final String displayName;
    private final int weight;
    private final boolean hasPassive;
    private final int active1Cooldown;
    private final int active2Cooldown;
    private final int passiveCooldown;
    private final TextColor color;
    private final TextColor accentColor;
    private final boolean isAnimated;

    HeartTypes(int id, String symbol, String displayName, int weight, boolean hasPassive,
               int active1Cooldown, int active2Cooldown, int passiveCooldown,
               int colorHex, int accentColorHex, boolean isAnimated) {
        this.id = id;
        this.symbol = symbol;
        this.displayName = displayName;
        this.weight = weight;
        this.hasPassive = hasPassive;
        this.active1Cooldown = active1Cooldown;
        this.active2Cooldown = active2Cooldown;
        this.passiveCooldown = passiveCooldown;
        this.color = TextColor.color(colorHex);
        this.accentColor = TextColor.color(accentColorHex);
        this.isAnimated = isAnimated;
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

    public TextColor getColor() { return color; }

    public TextColor getAccentColor() { return accentColor; }

    public boolean isAnimated() {
        return isAnimated;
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