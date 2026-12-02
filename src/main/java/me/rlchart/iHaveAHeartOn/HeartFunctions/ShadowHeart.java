package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilityPhase;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public class ShadowHeart extends HeartBase {

    public ShadowHeart(AbilityHandler handler) {
        super(handler, HeartTypes.SHADOW_HEART);
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        if (state.getPhase() == AbilityPhase.READY) {
            var hit = player.rayTraceBlocks(20.0);
            Location point = (hit != null && hit.getHitPosition() != null)
                    ? hit.getHitPosition().toLocation(player.getWorld())
                    : player.getEyeLocation().add(player.getEyeLocation().getDirection().multiply(15));

            state.putData("tp_point", point);
            state.setPhase(AbilityPhase.ACTIVE);
            player.sendMessage(MessageProviders.WarningMessage("Schattenpunkt gesetzt!"));
            return;
        }

        if (state.getPhase() == AbilityPhase.ACTIVE) {
            Location point = state.getData("tp_point", Location.class);
            if (point != null) {
                player.teleport(point);
                for (Player enemy : getNearbyEnemies(player, 6.0)) {
                    enemy.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 40, 0));
                }
            }
            handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_1);
        }
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_2, 10.0, () -> {
        });

        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Ability ist bereits aktiv!"));
            return;
        }
        player.sendMessage(MessageProviders.WarningMessage("Shadow Strike aktiviert! (does nothing yet)"));
    }
}