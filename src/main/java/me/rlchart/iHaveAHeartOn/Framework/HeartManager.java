package me.rlchart.iHaveAHeartOn.Framework;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class HeartManager {

    private static final NamespacedKey ANIMATED_KEY = new NamespacedKey("ihaveahearton", "heart_animated");
    private static final Map<UUID, HeartTypes> activeHearts = new HashMap<>();

    public static void setHeart(Player player, HeartTypes heart) {
        activeHearts.put(player.getUniqueId(), heart);
    }

    public static void removeHeart(Player player) {
        activeHearts.remove(player.getUniqueId());
    }

    public static HeartTypes getHeart(Player player) {
        return activeHearts.get(player.getUniqueId());
    }

    public static boolean hasHeart(Player player) {
        return activeHearts.containsKey(player.getUniqueId());
    }

    public static void setAnimated(Player player, boolean animated) {
        player.getPersistentDataContainer().set(ANIMATED_KEY, PersistentDataType.BOOLEAN, animated);
    }

    public static boolean isAnimated(Player player) {
        return player.getPersistentDataContainer().getOrDefault(ANIMATED_KEY, PersistentDataType.BOOLEAN, true);
    }

    public static ItemStack giveHeart(HeartTypes heart) {
        return HeartItemFactory.createHeart(heart);
    }

    public static void giveItem(Player player, ItemStack item) {
        HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(item);

        for (ItemStack drop : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), drop);
        }
    }
}
