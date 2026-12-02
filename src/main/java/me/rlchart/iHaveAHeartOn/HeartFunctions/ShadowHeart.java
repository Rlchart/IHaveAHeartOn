package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.*;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.Location;
import org.bukkit.Particle;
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
            var hit = player.rayTraceBlocks(32.0);
            if (hit != null && hit.getHitPosition() != null) {
                player.sendMessage(MessageProviders.ErrorMessage("Kein Block in Reichweite!"));
                return;
            }
            Location point = hit.getHitPosition().toLocation(player.getWorld());

            state.putData("tp_point", point);
            state.setPhase(AbilityPhase.ACTIVE);
            AbilityEffectCommons.particleRing(player,point, Particle.FIREWORK,0.3f,20, true);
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