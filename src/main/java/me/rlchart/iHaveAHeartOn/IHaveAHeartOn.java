package me.rlchart.iHaveAHeartOn;

import me.rlchart.iHaveAHeartOn.Framework.HeartCommand;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class IHaveAHeartOn extends JavaPlugin {

    @Override
    public void onEnable() {
        getCommand("heart").setExecutor(new HeartCommand());
    }

    @Override
    public void onDisable() {

    }
}
