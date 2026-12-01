package me.rlchart.iHaveAHeartOn;

import me.rlchart.iHaveAHeartOn.Ability.AbilityCommand;
import me.rlchart.iHaveAHeartOn.Framework.HeartCommand;
import me.rlchart.iHaveAHeartOn.Framework.HeartDrop;
import me.rlchart.iHaveAHeartOn.Framework.HeartManager;
import me.rlchart.iHaveAHeartOn.Framework.HeartRedeem;
import me.rlchart.iHaveAHeartOn.TextVisuals.ActionbarStatus;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class IHaveAHeartOn extends JavaPlugin {

    @Override
    public void onEnable() {
        getCommand("heart").setExecutor(new HeartCommand());
        getCommand("ability").setExecutor(new AbilityCommand());
        getServer().getPluginManager().registerEvents(new HeartRedeem(), this);
        getServer().getPluginManager().registerEvents(new HeartDrop(), this);

        new ActionbarStatus(new HeartManager()).runTaskTimer(this, 0L, 5L);
    }

    @Override
    public void onDisable() {

    }
}
