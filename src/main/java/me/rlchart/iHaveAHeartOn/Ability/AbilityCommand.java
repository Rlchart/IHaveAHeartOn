package me.rlchart.iHaveAHeartOn.Ability;

import me.rlchart.iHaveAHeartOn.Framework.HeartManager;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.HeartFunctions.ShadowHeart;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Set;

public class AbilityCommand implements CommandExecutor, TabCompleter {

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) return true;
        if (args.length == 0) return false;

        int abilitynumber = Integer.parseInt(args[0]);
        if (!Set.of(1,2).contains(abilitynumber)) return false;

        HeartTypes heart = HeartManager.getHeart(player);
        if (heart == null) {
            sender.sendMessage(MessageProviders.ErrorMessage("Ability nicht verfügbar!"));
            return true;
        }

        switch (heart.name()) {
            case "SHADOW_HEART":
                if (abilitynumber == 1) ShadowHeart.Ability1(player, heart);
                if (abilitynumber == 2) ShadowHeart.Ability2(player, heart);
                break;
            //the others will follow
            default:
                sender.sendMessage(MessageProviders.ErrorMessage("Herz nicht gefunden!"));
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("1", "2").stream()
                    .filter(sub -> sub.startsWith(args[0].toLowerCase()))
                    .toList();
        }
        return List.of();
    }
}
