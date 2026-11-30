package me.rlchart.iHaveAHeartOn.Framework;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class HeartManager {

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

    //public static ItemStack GiveHeart()
}
