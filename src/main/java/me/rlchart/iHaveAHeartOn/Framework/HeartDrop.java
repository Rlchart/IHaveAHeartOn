package me.rlchart.iHaveAHeartOn.Framework;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

public class HeartDrop implements Listener {
    @EventHandler
    public void OnDeath(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        HeartTypes activeHeart = HeartManager.getHeart(player);

        if (activeHeart == null) return;
        player.getWorld().dropItemNaturally(player.getLocation(), HeartManager.giveHeart(activeHeart));
        HeartManager.removeHeart(player);
    }
}
