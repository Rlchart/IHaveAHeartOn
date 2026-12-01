package me.rlchart.iHaveAHeartOn.TextVisuals;

import me.rlchart.iHaveAHeartOn.Framework.HeartManager;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

public class ActionbarStatus extends BukkitRunnable {
    private final HeartManager heartManager;

    public ActionbarStatus(HeartManager heartManager) {
        this.heartManager = heartManager;
    }

    @Override
    public void run() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            HeartTypes activeHeart = HeartManager.getHeart(player);

            if (activeHeart == null) continue;

            Component actionBar = Component.text(activeHeart.getSymbol() + " ")
                    .append(Component.text(activeHeart.getDisplayName(), NamedTextColor.RED));

            player.sendActionBar(actionBar);
        }
    }
}
