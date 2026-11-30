package me.rlchart.iHaveAHeartOn.Framework;

import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public class HeartWithdraw implements CommandExecutor {

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) return true;

        HeartTypes heart = HeartManager.getHeart(player);

        if (heart == null) {
            player.sendMessage("Du hast kein aktives Herz.");
            return true;
        }

        HeartManager.removeHeart(player);

        //method call for item

        return true;
    }
}