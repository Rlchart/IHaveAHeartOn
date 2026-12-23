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
import org.bukkit.entity.LivingEntity;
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
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_1, AUTO_CRIT_SECONDS,
                () -> handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1));
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Auto Crit ist bereits aktiv!"));
            return;
        }
        Location ground = AbilityEffectCommons.snapToGround(player.getLocation());
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.PLAYERS, 1.0f, 1.2f);
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_PLACE, SoundCategory.PLAYERS, 0.45f, 1.6f);
        AbilityEffectCommons.particleRing(player, ground.clone().add(0, 0.2, 0),
                Particle.CRIT, 1.0f, 16, false);
        AbilityEffectCommons.particleShockwave(handler.getPlugin(), ground.clone().add(0, 0.15, 0),
                Particle.DUST, 2.2, 4, 1L, AbilityEffectCommons.dust(0xD32F2F, 1.3f));
        player.getWorld().spawnParticle(Particle.ENCHANTED_HIT, player.getLocation().add(0, 1.0, 0), 12, 0.35, 0.4, 0.35, 0.1);

        final int[] tick = {0};
        handler.runTimer(player, AbilitySlot.ACTIVE_1, 4L, 4L, () -> {
            if (!state.isActive() || !player.isOnline()) return;
            double angle = (tick[0]++) * 0.55;
            Location orbit = player.getLocation().add(Math.cos(angle) * 0.75, 1.0, Math.sin(angle) * 0.75);
            player.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, orbit, 2, 0.08, 0.08, 0.08, 0,
                    AbilityEffectCommons.dustTransition(0xD32F2F, 0xFF8A80, 1.0f));
            player.getWorld().spawnParticle(Particle.CRIT, player.getLocation().add(0, 1.0, 0), 2, 0.3, 0.35, 0.3, 0.05);
        });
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
        hitLoc.getWorld().spawnParticle(Particle.ENCHANTED_HIT, hitLoc, 10, 0.3, 0.3, 0.3, 0.12);
        hitLoc.getWorld().spawnParticle(Particle.DUST, hitLoc, 6, 0.2, 0.2, 0.2, 0,
                AbilityEffectCommons.dust(0xD32F2F, 1.2f));
        Location slashOrigin = attacker.getEyeLocation().add(attacker.getEyeLocation().getDirection().multiply(1.0)).subtract(0, 0.2, 0);
        AbilityEffectCommons.particleCrescent(slashOrigin, attacker.getEyeLocation().getDirection(), 1.4, 110.0, 12, 18.0,
                Particle.DUST_COLOR_TRANSITION, AbilityEffectCommons.dustTransition(0xD32F2F, 0xFF8A80, 1.2f));
        hitLoc.getWorld().playSound(hitLoc, Sound.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.PLAYERS, 1.0f, 1.0f);
        hitLoc.getWorld().playSound(hitLoc, Sound.ENTITY_PLAYER_ATTACK_STRONG, SoundCategory.PLAYERS, 0.75f, 1.2f);
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_2, AIMBOT_SECONDS,
                () -> handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_2));
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Aimbot ist bereits aktiv!"));
            return;
        }
        Location ground = AbilityEffectCommons.snapToGround(player.getLocation());
        player.playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_END, SoundCategory.PLAYERS, 1.0f, 1.2f);
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 0.55f, 1.8f);
        AbilityEffectCommons.particleRing(player, ground.clone().add(0, 0.2, 0),
                Particle.DUST_COLOR_TRANSITION, 1.0f, 16, false,
                AbilityEffectCommons.dustTransition(0xFF8A80, 0xD32F2F, 1.2f));
        AbilityEffectCommons.particleRing(player, ground.clone().add(0, 0.25, 0),
                Particle.END_ROD, 1.0f, 12, false);

        final int[] tick = {0};
        handler.runTimer(player, AbilitySlot.ACTIVE_2, 5L, 5L, () -> {
            if (!state.isActive() || !player.isOnline()) return;
            double angle = (tick[0]++) * 0.6;
            Location orbit = player.getLocation().add(Math.cos(angle) * 0.85, 1.2, Math.sin(angle) * 0.85);
            player.getWorld().spawnParticle(Particle.DUST, orbit, 2, 0.05, 0.05, 0.05, 0,
                    AbilityEffectCommons.dust(0xFF8A80, 1.0f));
            player.getWorld().spawnParticle(Particle.CRIT, orbit, 1, 0, 0, 0, 0.02);
        });
    }

    @EventHandler
    public void onBowShoot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player shooter)) return;
        if (!(event.getProjectile() instanceof AbstractArrow arrow)) return;
        if (!hasThisHeart(shooter)) return;
        if (!handler.getState(shooter.getUniqueId(), AbilitySlot.ACTIVE_2).isActive()) return;

        shooter.getWorld().playSound(shooter.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.5f, 1.8f);

        final int[] ticks = {0};
        Bukkit.getScheduler().runTaskTimer(handler.getPlugin(), task -> {
            if (!arrow.isValid() || arrow.isInBlock() || arrow.isDead()) {
                if (arrow.getWorld() != null) {
                    arrow.getWorld().spawnParticle(Particle.CRIT, arrow.getLocation(), 8, 0.2, 0.2, 0.2, 0.08);
                    arrow.getWorld().spawnParticle(Particle.DUST, arrow.getLocation(), 6, 0.2, 0.2, 0.2, 0,
                            AbilityEffectCommons.dust(0xD32F2F, 1.1f));
                }
                task.cancel();
                return;
            }

            int t = ticks[0]++;
            arrow.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, arrow.getLocation(), 1, 0, 0, 0, 0,
                    AbilityEffectCommons.dustTransition(0xD32F2F, 0xFF8A80, 1.1f));
            if (t % 2 == 0) {
                arrow.getWorld().spawnParticle(Particle.CRIT, arrow.getLocation(), 1, 0, 0, 0, 0.02);
            }

            List<LivingEntity> enemies = getNearbyEnemyEntities(arrow.getLocation(), shooter, HOMING_RADIUS);
            if (enemies.isEmpty()) return;

            LivingEntity nearest = enemies.get(0);
            double bestDist = nearest.getLocation().distanceSquared(arrow.getLocation());
            for (int i = 1; i < enemies.size(); i++) {
                double d = enemies.get(i).getLocation().distanceSquared(arrow.getLocation());
                if (d < bestDist) {
                    bestDist = d;
                    nearest = enemies.get(i);
                }
            }

            if (t % 4 == 0) {
                AbilityEffectCommons.particleRing(shooter, nearest.getLocation().add(0, 1.0, 0),
                        Particle.DUST, 0.65f, 8, false, AbilityEffectCommons.dust(0xD32F2F, 0.9f));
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
