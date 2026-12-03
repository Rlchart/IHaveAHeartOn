package me.rlchart.iHaveAHeartOn.TextVisuals;

import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartManager;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.ShadowColor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

public class ActionbarStatus extends BukkitRunnable {
    private static final NamespacedKey ACTIONBAR_FONT = new NamespacedKey("minecraft", "actionbar");
    private final AbilityHandler abilityHandler;

    public ActionbarStatus(AbilityHandler abilityHandler) {
        this.abilityHandler = abilityHandler;
    }

    @Override
    public void run() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            HeartTypes activeHeart = HeartManager.getHeart(player);

            if (activeHeart == null) {
                player.sendActionBar(Component.text("\uE000").shadowColor(ShadowColor.none()).font(ACTIONBAR_FONT));
                continue;
            }

            String a1 = formatState(abilityHandler.getState(player.getUniqueId(), AbilitySlot.ACTIVE_1));
            AbilitySlot rightSlot = (activeHeart.getActive2Cooldown() == 0 && activeHeart.hasPassive() && activeHeart.getPassiveCooldown() > 0)
                    ? AbilitySlot.PASSIVE
                    : AbilitySlot.ACTIVE_2;
            String a2 = formatState(abilityHandler.getState(player.getUniqueId(), rightSlot));

            Component actionBar = Component.text(a1 + " - " + activeHeart.getSymbol() + " - " + a2)
                    .shadowColor(ShadowColor.none())
                    .font(ACTIONBAR_FONT);

            player.sendActionBar(actionBar);
        }
    }

    private String formatState(AbilityState state) {
        return switch (state.getPhase()) {
            case READY -> "Bereit";
            case CHARGING -> String.format("%.0f%%", state.getChargeProgress(90.0) * 100);
            case ACTIVE -> state.getCharges() > 0
                    ? state.getCharges() + "x"
                    : (state.getRemainingActiveSeconds() > 0
                       ? String.format("%.1fs", state.getRemainingActiveSeconds())
                       : "Aktiv");
            case COOLDOWN -> String.format("%.0fs", Math.ceil(state.getRemainingCooldownSeconds()));
        };
    }
}