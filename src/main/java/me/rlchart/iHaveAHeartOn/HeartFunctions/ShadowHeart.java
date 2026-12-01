package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.entity.Player;

public class ShadowHeart {
    public static void Ability1(Player player, HeartTypes heart) {
        player.sendMessage(MessageProviders.WarningMessage("Ability 1 ausgeführt"));
    }

    public static void Ability2(Player player, HeartTypes heart) {
        player.sendMessage(MessageProviders.WarningMessage("Ability 2 ausgeführt"));
    }
}
