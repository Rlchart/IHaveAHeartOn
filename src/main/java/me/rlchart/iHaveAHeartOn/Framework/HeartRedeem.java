package me.rlchart.iHaveAHeartOn.Framework;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

public class HeartRedeem implements Listener {

    @EventHandler
    public static void saas(PlayerInteractEvent event){
        if (event.getPlayer().isOnline()) return;

        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();

        if (HeartManager.hasHeart(player)) return;
        if (item.getType() != Material.ECHO_SHARD) return;
        HeartTypes heart = HeartTypes.fromItem(player.getInventory().getItemInMainHand());
        if (heart == null) return;

        item.setAmount(0); // must be set to "item.getAmount() - 1" if the item will be stackable

        HeartManager.setHeart(player, heart);
    }
}
