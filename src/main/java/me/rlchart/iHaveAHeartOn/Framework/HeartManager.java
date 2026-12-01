package me.rlchart.iHaveAHeartOn.Framework;

import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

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

    public static ItemStack giveHeart(HeartTypes heart) {

        NamespacedKey HEART_KEY = new NamespacedKey("ihaveahearton", "heartid");

        ItemStack item = ItemStack.of(Material.ECHO_SHARD);
        item.setAmount(1);
        item.editPersistentDataContainer(pdc -> {
            pdc.set(HEART_KEY, PersistentDataType.BYTE, (byte) 1);
        });
        item.setData(DataComponentTypes.ITEM_NAME, Component.text(heart.getDisplayName()));
        item.setData(DataComponentTypes.MAX_STACK_SIZE, 1);

        return item;
    }
}
