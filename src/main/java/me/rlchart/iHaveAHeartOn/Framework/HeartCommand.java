package me.rlchart.iHaveAHeartOn.Framework;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.stream.Collectors;

public class HeartCommand implements CommandExecutor, TabCompleter {
    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) return true;
        if (args.length == 0) return false;

        switch (args[0].toLowerCase()) {
            case "give" -> handleGive(player, args);
            case "withdraw" -> handleWithdraw(player);
            case "info" -> handleInfo(player);
            default -> sender.sendMessage(Component.text("Unbekannter Subcommand").color(TextColor.color(255, 11, 58)));
        }
        return true;
    }

    private void handleGive(Player player, String[] args) {
        HeartTypes heart = HeartTypes.fromString(args[1]);

        if (heart == null) {
            player.sendMessage("Unbekanter Wert");
            String available = HeartTypes.getAll().stream()
                    .map(type -> type.name().toLowerCase())
                    .collect(Collectors.joining(", "));

            player.sendMessage("Mögliche Werte: " + available);
            return;
        }

        HeartManager.giveHeart(heart);
        player.sendMessage(heart.getDisplayName() + " erhalten");
    }

    private void handleWithdraw(Player player) {
        HeartTypes heart = HeartManager.getHeart(player);

        if (heart == null) {
            player.sendMessage("Du hast kein aktives Herz.");
            return;
        }

        HeartManager.removeHeart(player);

        HeartManager.giveHeart(heart);

    }

    private void handleInfo(Player player) {
        player.sendMessage("gibts noch nisch");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("give", "withdraw", "info").stream()
                    .filter(sub -> sub.startsWith(args[0].toLowerCase()))
                    .toList();
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            return HeartTypes.getAll().stream()
                    .map(type -> type.name().toLowerCase())
                    .filter(name -> name.startsWith(args[1].toLowerCase()))
                    .toList();
        }

        return List.of();
}
}
