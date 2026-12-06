package me.rlchart.iHaveAHeartOn;

import me.rlchart.iHaveAHeartOn.Ability.AbilityCommand;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Framework.HeartCommand;
import me.rlchart.iHaveAHeartOn.Framework.HeartDrop;
import me.rlchart.iHaveAHeartOn.Framework.HeartItemFactory;
import me.rlchart.iHaveAHeartOn.Framework.HeartRedeem;
import me.rlchart.iHaveAHeartOn.HeartFunctions.*;
import me.rlchart.iHaveAHeartOn.HeartFunctions.Special.PlayerHandler;
import me.rlchart.iHaveAHeartOn.TextVisuals.ActionbarStatus;
import org.bukkit.plugin.java.JavaPlugin;

public final class IHaveAHeartOn extends JavaPlugin {

    private AbilityHandler abilityHandler;
    private PlayerHandler playerHandler;

    @Override
    public void onEnable() {
        HeartItemFactory.init(this);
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

        getCommand("heart").setExecutor(new HeartCommand(abilityHandler));
        getCommand("ability").setExecutor(new AbilityCommand(abilityHandler));
        getServer().getPluginManager().registerEvents(new HeartRedeem(abilityHandler), this);
        getServer().getPluginManager().registerEvents(new HeartDrop(abilityHandler), this);

        this.playerHandler = new PlayerHandler(this);
        getServer().getPluginManager().registerEvents(playerHandler, this);

        new ActionbarStatus(abilityHandler).runTaskTimer(this, 0L, 2L);
    }

    @Override
    public void onDisable() {
        if (abilityHandler != null) {
            abilityHandler.cleanupAll();
        }
        if (playerHandler != null) {
            playerHandler.cleanup();
        }
    }
}
