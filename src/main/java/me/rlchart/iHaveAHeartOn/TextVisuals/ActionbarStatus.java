package me.rlchart.iHaveAHeartOn.TextVisuals;

import me.rlchart.iHaveAHeartOn.Framework.HeartManager;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.NamespacedKey;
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

            if (activeHeart == null) {
                player.sendActionBar(Component.text("\uE000").shadowColor(ShadowColor.none()).font(new NamespacedKey("minecraft", "actionbar")));
                continue;
            }

            Component actionBar = Component.text("Ability 1 - " + activeHeart.getSymbol() + " - Ability 2").shadowColor(ShadowColor.none()).font(new NamespacedKey("minecraft", "actionbar"));

            player.sendActionBar(actionBar);
        }
    }
}
