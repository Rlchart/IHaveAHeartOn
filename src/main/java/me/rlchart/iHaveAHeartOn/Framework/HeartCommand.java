package me.rlchart.iHaveAHeartOn.Framework;

import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.stream.Collectors;

public class HeartCommand implements CommandExecutor, TabCompleter {

    private final AbilityHandler abilityHandler;

    public HeartCommand(AbilityHandler abilityHandler) {
        this.abilityHandler = abilityHandler;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) return false;

        if (args[0].equalsIgnoreCase("reload")) {
            handleReload(sender);
            return true;
        }

        if (!(sender instanceof Player player)) return true;

        switch (args[0].toLowerCase()) {
            case "give" -> handleGive(player, args);
            case "withdraw" -> handleWithdraw(player);
            case "info" -> handleInfo(player, args);
            case "helpme" -> handleHelpMe(player, args);
            default -> sender.sendMessage(MessageProviders.ErrorMessage("Unbekannter Subcommand"));
        }
        return true;
    }

    private void handleReload(CommandSender sender) {
        HeartItemFactory.reload();
        sender.sendMessage(MessageProviders.SuccessMessage("hearts.yml wurde erfolgreich neu geladen."));
    }

    private void handleGive(Player player, String[] args) {
        if (args.length <= 1) return;
        HeartTypes heart = HeartTypes.fromString(args[1]);

        if (heart == null) {
            player.sendMessage(MessageProviders.ErrorMessage("Wert nicht gefunden!"));
            String available = HeartTypes.getAll().stream()
                    .map(type -> type.name().toLowerCase())
                    .collect(Collectors.joining(", "));

            player.sendMessage(MessageProviders.ErrorMessage("Mögliche Werte: " + available));
            return;
        }

        HeartManager.giveItem(player, HeartManager.giveHeart(heart));
        player.sendMessage(heart.getDisplayName() + " erhalten");
    }

    private void handleWithdraw(Player player) {
        HeartTypes heart = HeartManager.getHeart(player);

        if (heart == null) {
            player.sendMessage(MessageProviders.ErrorMessage("Du hast kein aktives Herz."));
            return;
        }

        if (!abilityHandler.areAllAbilitiesReady(player.getUniqueId())) {
            player.sendMessage(MessageProviders.ErrorMessage("Du kannst dein Herz erst ablegen, wenn alle Fähigkeiten bereit sind."));
            return;
        }

        player.playSound(player, Sound.BLOCK_BEACON_DEACTIVATE, SoundCategory.MASTER, 1, 2);
        //player.playSound(player, Sound.BLOCK_BEACON_DEACTIVATE, SoundCategory.MASTER, 1, 0);
        abilityHandler.cleanupPlayer(player);
        HeartManager.removeHeart(player);

        HeartManager.giveItem(player, HeartManager.giveHeart(heart));
    }

    private void handleInfo(Player player, String[] args) {
        HeartTypes heart;
        if (args.length > 1) {
            heart = HeartTypes.fromString(args[1]);
            if (heart == null) {
                player.sendMessage(MessageProviders.ErrorMessage("Wert nicht gefunden!"));
                String available = HeartTypes.getAll().stream()
                        .map(type -> type.name().toLowerCase())
                        .collect(Collectors.joining(", "));
                player.sendMessage(MessageProviders.ErrorMessage("Mögliche Werte: " + available));
                return;
            }
        } else {
            heart = HeartManager.getHeart(player);
            if (heart == null) {
                player.sendMessage(MessageProviders.ErrorMessage("Du hast kein aktives Herz. Nutze /heart info <herz>"));
                return;
            }
        }
        player.showDialog(HeartItemFactory.createInfoDialog(heart));
    }

    private void handleHelpMe(Player player, String[] args) {
        if (args.length <= 1) {
            player.sendMessage(MessageProviders.ErrorMessage("Benutzung: /heart helpme <animated|my_heart_is_gone|make_rift_border_fancy>"));
            return;
        }
        switch (args[1].toLowerCase()) {
            case "animated" -> handleAnimated(player, args);
            case "my_heart_is_gone" -> handleMyHeartIsGone(player, args);
            case "make_rift_border_fancy" -> handleMakeRiftBorderFancy(player, args);
            default -> player.sendMessage(MessageProviders.ErrorMessage("Unbekannter helpme-Subcommand! Mögliche Werte: animated, my_heart_is_gone, make_rift_border_fancy"));
        }
    }

    private Boolean parseYesNo(Player player, String[] args, String subcommand) {
        if (args.length <= 2) {
            player.sendMessage(MessageProviders.ErrorMessage("Benutzung: /heart helpme " + subcommand + " <yes|no>"));
            return null;
        }
        if (args[2].equalsIgnoreCase("yes")) {
            return Boolean.TRUE;
        }
        if (args[2].equalsIgnoreCase("no")) {
            return Boolean.FALSE;
        }
        player.sendMessage(MessageProviders.ErrorMessage("Ungültiger Wert! Mögliche Werte: yes, no"));
        return null;
    }

    private void handleAnimated(Player player, String[] args) {
        Boolean choice = parseYesNo(player, args, "animated");
        if (choice == null) return;
        HeartManager.setAnimated(player, choice);
        player.sendMessage(MessageProviders.SuccessMessage(
                choice ? "Herz-Animation aktiviert." : "Herz-Animation deaktiviert."
        ));
    }

    private void handleMyHeartIsGone(Player player, String[] args) {
        Boolean choice = parseYesNo(player, args, "my_heart_is_gone");
        if (choice == null) return;
        HeartManager.setActionbarFix(player, choice);
        player.sendMessage(MessageProviders.SuccessMessage(
                choice ? "Actionbar-Fix aktiviert." : "Actionbar-Fix deaktiviert."
        ));
    }

    private void handleMakeRiftBorderFancy(Player player, String[] args) {
        Boolean choice = parseYesNo(player, args, "make_rift_border_fancy");
        if (choice == null) return;
        HeartManager.setRiftBorderFancy(player, choice);
        player.sendMessage(MessageProviders.SuccessMessage(
                choice ? "Fancy Rift-Border aktiviert. (danki ich hab da iwie 6h dran gearbeitet)" : "Fancy Rift-Border deaktiviert."
        ));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("give", "withdraw", "info", "helpme", "reload").stream()
                    .filter(sub -> sub.startsWith(args[0].toLowerCase()))
                    .toList();
        }

        if (args.length == 2 && (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("info"))) {
            return HeartTypes.getAll().stream()
                    .map(type -> type.name().toLowerCase())
                    .filter(name -> name.startsWith(args[1].toLowerCase()))
                    .toList();
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("helpme")) {
            return List.of("animated", "my_heart_is_gone", "make_rift_border_fancy").stream()
                    .filter(sub -> sub.startsWith(args[1].toLowerCase()))
                    .toList();
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("helpme")
                && (args[1].equalsIgnoreCase("animated")
                || args[1].equalsIgnoreCase("my_heart_is_gone")
                || args[1].equalsIgnoreCase("make_rift_border_fancy"))) {
            return List.of("yes", "no").stream()
                    .filter(val -> val.startsWith(args[2].toLowerCase()))
                    .toList();
        }

        return List.of();
    }
}
