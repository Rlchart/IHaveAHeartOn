package me.rlchart.iHaveAHeartOn.Framework;

import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

public class HeartDrop implements Listener {
    private final AbilityHandler abilityHandler;

    public HeartDrop(AbilityHandler abilityHandler) {
        this.abilityHandler = abilityHandler;
    }

    @EventHandler
    public void OnDeath(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        HeartTypes activeHeart = HeartManager.getHeart(player);

        if (activeHeart == null) return;
        abilityHandler.cleanupPlayer(player);
        player.getWorld().dropItemNaturally(player.getLocation(), HeartManager.giveHeart(activeHeart));
        HeartManager.removeHeart(player);
    }
}
