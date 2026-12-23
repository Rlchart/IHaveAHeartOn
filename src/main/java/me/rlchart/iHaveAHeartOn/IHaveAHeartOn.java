package me.rlchart.iHaveAHeartOn;

import me.rlchart.iHaveAHeartOn.Ability.AbilityCommand;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Framework.HeartCommand;
import me.rlchart.iHaveAHeartOn.Framework.HeartDrop;
import me.rlchart.iHaveAHeartOn.Framework.HeartItemFactory;
import me.rlchart.iHaveAHeartOn.Framework.HeartManager;
import me.rlchart.iHaveAHeartOn.Framework.HeartRedeem;
import me.rlchart.iHaveAHeartOn.HeartFunctions.*;
import me.rlchart.iHaveAHeartOn.HeartFunctions.Special.PlayerHandler;
import me.rlchart.iHaveAHeartOn.TextVisuals.ActionbarStatus;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class IHaveAHeartOn extends JavaPlugin {

    private AbilityHandler abilityHandler;
    private PlayerHandler playerHandler;
    private BukkitTask actionbarTask;

    @Override
    public void onEnable() {
        HeartItemFactory.init(this);
        HeartManager.init(this);
        this.abilityHandler = new AbilityHandler(this);

        // heart registries
        abilityHandler.register(new ShadowHeart(abilityHandler));
        abilityHandler.register(new LifeHeart(abilityHandler));
        abilityHandler.register(new BloodHeart(abilityHandler));
        abilityHandler.register(new LightHeart(abilityHandler));
        abilityHandler.register(new FireHeart(abilityHandler));
        abilityHandler.register(new SoulHeart(abilityHandler));
        abilityHandler.register(new GhostHeart(abilityHandler));
        abilityHandler.register(new WindHeart(abilityHandler));
        abilityHandler.register(new IronHeart(abilityHandler));
        abilityHandler.register(new ChronosHeart(abilityHandler));
        abilityHandler.register(new RiftHeart(abilityHandler));
        abilityHandler.register(new CrystalHeart(abilityHandler));
        abilityHandler.register(new CombatHeart(abilityHandler));
        abilityHandler.register(new AnomalyHeart(abilityHandler));
        abilityHandler.register(new GravityHeart(abilityHandler));

        PluginCommand heartCmd = getCommand("heart");
        if (heartCmd != null) {
            HeartCommand executor = new HeartCommand(abilityHandler);
            heartCmd.setExecutor(executor);
            heartCmd.setTabCompleter(executor);
        }
        PluginCommand abilityCmd = getCommand("ability");
        if (abilityCmd != null) {
            AbilityCommand executor = new AbilityCommand(abilityHandler);
            abilityCmd.setExecutor(executor);
            abilityCmd.setTabCompleter(executor);
        }
        getServer().getPluginManager().registerEvents(new HeartRedeem(abilityHandler), this);
        getServer().getPluginManager().registerEvents(new HeartDrop(abilityHandler), this);

        this.playerHandler = new PlayerHandler(this);
        getServer().getPluginManager().registerEvents(playerHandler, this);

        abilityHandler.reequipOnlinePlayers();
        this.actionbarTask = new ActionbarStatus(abilityHandler).runTaskTimer(this, 0L, 2L);
    }

    @Override
    public void onDisable() {
        if (actionbarTask != null && !actionbarTask.isCancelled()) {
            actionbarTask.cancel();
        }
        actionbarTask = null;

        if (abilityHandler != null) {
            abilityHandler.cleanupAll();
            abilityHandler = null;
        }
        if (playerHandler != null) {
            playerHandler.cleanup();
            playerHandler = null;
        }

        Bukkit.getScheduler().cancelTasks(this);
        HandlerList.unregisterAll(this);
        HeartManager.shutdown();
        HeartItemFactory.shutdown();
    }
}
