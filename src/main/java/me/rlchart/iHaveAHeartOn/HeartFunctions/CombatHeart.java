package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.util.Vector;

import java.util.List;

public class CombatHeart extends HeartBase {

    private static final double AUTO_CRIT_SECONDS = 10.0;
    private static final double AIMBOT_SECONDS = 12.0;
    private static final double HOMING_RADIUS = 25.0;

    public CombatHeart(AbilityHandler handler) {
        super(handler, HeartTypes.COMBAT_HEART);
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_1, AUTO_CRIT_SECONDS, () -> {});
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Auto Crit ist bereits aktiv!"));
            return;
        }
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.PLAYERS, 1.0f, 1.2f);
        AbilityEffectCommons.particleRing(player, player.getLocation().add(0, 0.2, 0),
                Particle.CRIT, 1.0f, 16, false);
    }

    @EventHandler
    public void onMeleeCrit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)) return;
        if (!hasThisHeart(attacker)) return;
        if (!handler.getState(attacker.getUniqueId(), AbilitySlot.ACTIVE_1).isActive()) return;

        if (!event.isCritical()) {
            event.setDamage(event.getDamage() * 1.5);
        }
        Location hitLoc = event.getEntity().getLocation().add(0, 1.1, 0);
        hitLoc.getWorld().spawnParticle(Particle.CRIT, hitLoc, 14, 0.3, 0.3, 0.3, 0.1);
        hitLoc.getWorld().spawnParticle(Particle.DUST, hitLoc, 6, 0.2, 0.2, 0.2, 0,
                AbilityEffectCommons.dust(0xD32F2F, 1.2f));
        hitLoc.getWorld().playSound(hitLoc, Sound.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.PLAYERS, 1.0f, 1.0f);
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_2, AIMBOT_SECONDS, () -> {});
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Aimbot ist bereits aktiv!"));
            return;
        }
        player.playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_END, SoundCategory.PLAYERS, 1.0f, 1.2f);
        AbilityEffectCommons.particleRing(player, player.getLocation().add(0, 0.2, 0),
                Particle.DUST, 1.0f, 16, false, AbilityEffectCommons.dust(0xFF8A80, 1.1f));
    }

    @EventHandler
    public void onBowShoot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player shooter)) return;
        if (!(event.getProjectile() instanceof AbstractArrow arrow)) return;
        if (!hasThisHeart(shooter)) return;
        if (!handler.getState(shooter.getUniqueId(), AbilitySlot.ACTIVE_2).isActive()) return;

        Bukkit.getScheduler().runTaskTimer(handler.getPlugin(), task -> {
            if (!arrow.isValid() || arrow.isInBlock() || arrow.isDead()) {
                task.cancel();
                return;
            }

            arrow.getWorld().spawnParticle(Particle.DUST, arrow.getLocation(), 1, 0, 0, 0, 0,
                    AbilityEffectCommons.dust(0xD32F2F, 1.0f));

            List<Player> enemies = getNearbyEnemies(arrow.getLocation(), shooter, HOMING_RADIUS);
            if (enemies.isEmpty()) return;

            Player nearest = enemies.get(0);
            double bestDist = nearest.getLocation().distanceSquared(arrow.getLocation());
            for (int i = 1; i < enemies.size(); i++) {
                double d = enemies.get(i).getLocation().distanceSquared(arrow.getLocation());
                if (d < bestDist) {
                    bestDist = d;
                    nearest = enemies.get(i);
                }
            }

            Vector toTarget = nearest.getEyeLocation().toVector().subtract(arrow.getLocation().toVector()).normalize();
            Vector current = arrow.getVelocity();
            double speed = current.length();
            if (speed < 0.1) return;

            Vector steered = current.normalize().multiply(0.75).add(toTarget.multiply(0.25)).normalize().multiply(speed);
            arrow.setVelocity(steered);
        }, 1L, 1L);
    }
}
