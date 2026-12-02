package me.rlchart.iHaveAHeartOn;

import me.rlchart.iHaveAHeartOn.Ability.AbilityCommand;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Framework.HeartCommand;
import me.rlchart.iHaveAHeartOn.Framework.HeartDrop;
import me.rlchart.iHaveAHeartOn.Framework.HeartRedeem;
import me.rlchart.iHaveAHeartOn.HeartFunctions.ShadowHeart;
import me.rlchart.iHaveAHeartOn.TextVisuals.ActionbarStatus;
import org.bukkit.plugin.java.JavaPlugin;

public final class IHaveAHeartOn extends JavaPlugin {

    private AbilityHandler abilityHandler;

    @Override
    public void onEnable() {
        this.abilityHandler = new AbilityHandler(this);

        //heart registrys
        abilityHandler.register(new ShadowHeart(abilityHandler));

        getCommand("heart").setExecutor(new HeartCommand(abilityHandler));
        getCommand("ability").setExecutor(new AbilityCommand(abilityHandler));
        getServer().getPluginManager().registerEvents(new HeartRedeem(abilityHandler), this);
        getServer().getPluginManager().registerEvents(new HeartDrop(), this);

        new ActionbarStatus(abilityHandler).runTaskTimer(this, 0L, 5L);
    }

    @Override
    public void onDisable() {

    }
}
