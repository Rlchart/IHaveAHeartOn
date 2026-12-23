package me.rlchart.iHaveAHeartOn.Ability;

import me.rlchart.iHaveAHeartOn.Framework.HeartManager;
import me.rlchart.iHaveAHeartOn.HeartFunctions.ChronosHeart;
import me.rlchart.iHaveAHeartOn.HeartFunctions.SoulHeart;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;

public class AbilityCommand implements CommandExecutor, TabCompleter {
    private final AbilityHandler abilityHandler;

    public AbilityCommand(AbilityHandler abilityHandler) {
        this.abilityHandler = abilityHandler;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) return true;
        if (args.length == 0) return false;

        if (ChronosHeart.slowedPlayers.contains(player.getUniqueId()) || SoulHeart.extractedSouls.containsKey(player.getUniqueId())) {
            player.sendMessage(MessageProviders.ErrorMessage("Abilitys sind gerade nicht verfügbar!"));
            return true;
        }

        AbilitySlot slot = switch (args[0]) {
            case "1" -> AbilitySlot.ACTIVE_1;
            case "2" -> AbilitySlot.ACTIVE_2;
            default -> null;
        };
        if (slot == null) return false;

        if (!HeartManager.hasHeart(player)) {
            player.sendMessage(MessageProviders.ErrorMessage("Ability nicht verfügbar!"));
            return true;
        }

        abilityHandler.trigger(player, slot);
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command cmd, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("1", "2").stream()
                    .filter(sub -> sub.startsWith(args[0]))
                    .toList();
        }
        return List.of();
    }
}