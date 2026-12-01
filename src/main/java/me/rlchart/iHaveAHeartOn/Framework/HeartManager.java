package me.rlchart.iHaveAHeartOn.Framework;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.List;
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
        MiniMessage mm = MiniMessage.miniMessage();

        ItemStack item = ItemStack.of(Material.ECHO_SHARD);
        item.setAmount(1);
        item.editPersistentDataContainer(pdc -> {
            pdc.set(HEART_KEY, PersistentDataType.BYTE, (byte) heart.getId());
        });
        item.setData(DataComponentTypes.ITEM_NAME, Component.text(heart.getDisplayName()));
        item.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        item.setData(DataComponentTypes.ITEM_MODEL, new NamespacedKey("minecraft",heart.name().toLowerCase()));

        //temporary
        List<Component> loreLines = List.of(
                mm.deserialize("<italic><gray>originaly " + heart.name())
        );
        item.setData(DataComponentTypes.LORE, ItemLore.lore(loreLines));
        return item;
    }

    public static void giveItem(Player player, ItemStack item) {
        HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(item);

        for (ItemStack drop : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), drop);
        }
    }
}
