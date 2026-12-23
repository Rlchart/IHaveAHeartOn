package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilityPhase;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.AbstractWindCharge;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class WindHeart extends HeartBase {

    private static final double STUN_CHANCE = 0.30;
    private static final double DASH_SPEED = 1.25;
    private static final int DASH_CHARGES = 3;
    private static final int DASH_DURATION_TICKS = 5;
    private static final double DASH_WINDOW_SECONDS = 8.0;
    private static final double POUND_HOP_Y = 0.75;
    private static final int POUND_HOP_TICKS = 8;
    private static final double POUND_SLAM_SPEED = -1.6;
    private static final int POUND_MAX_TICKS = 60;
    private static final double POUND_KNOCKBACK_HORIZONTAL = 1.6;
    private static final double POUND_KNOCKBACK_VERTICAL = 0.65;
    private static final double EARTHQUAKE_RADIUS = 5.0;
    private static final long EARTHQUAKE_RING_DELAY_TICKS = 3L;
    private static final int WIND_PARTICLE_FROM_RGB = 0xFFFFFF;
    private static final int WIND_PARTICLE_TO_RGB = 0x808080;
    private static final float WIND_PARTICLE_SIZE = 2.0f;

    private final Map<UUID, BukkitTask> activeDashTasks = new HashMap<>();
    private final Map<UUID, BukkitTask> dashWindowTasks = new HashMap<>();

    public WindHeart(AbilityHandler handler) {
        super(handler, HeartTypes.WIND_HEART);
    }

    @Override
    public void onEquip(Player player) {
        if (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE) {
            player.setAllowFlight(true);
        }
    }

    @Override
    public void onUnequip(Player player) {
        if (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE) {
            player.setAllowFlight(false);
            player.setFlying(false);
        }
    }

    @EventHandler
    public void onFallDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        if (hasThisHeart(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onWindChargeHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof AbstractWindCharge charge)) return;
        if (!(charge.getShooter() instanceof Player shooter)) return;
        if (!(event.getEntity() instanceof Player victim)) return;
        if (!hasThisHeart(shooter) || isTeammate(shooter, victim)) return;

        if (ThreadLocalRandom.current().nextDouble() <= STUN_CHANCE) {
            victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 5));
            victim.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 30, 128));
            victim.getWorld().spawnParticle(Particle.GUST, victim.getLocation().add(0, 1.0, 0), 3, 0.3, 0.3, 0.3, 0);
            victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, SoundCategory.PLAYERS, 1.0f, 0.8f);
        }
    }

    @EventHandler
    public void onDoubleJump(PlayerToggleFlightEvent event) {
        Player player = event.getPlayer();
        if (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) return;
        if (!hasThisHeart(player)) return;

        event.setCancelled(true);
        player.setAllowFlight(false);
        player.setFlying(false);

        AbilityState passiveState = handler.getState(player.getUniqueId(), AbilitySlot.PASSIVE);
        if (passiveState.getPhase() == AbilityPhase.COOLDOWN && passiveState.isOnCooldown()) {
            return;
        }

        Vector jump = player.getLocation().getDirection().setY(0).normalize().multiply(0.65).setY(0.85);
        player.setVelocity(jump);
        player.getWorld().spawnParticle(Particle.GUST, player.getLocation(), 2, 0.2, 0.1, 0.2, 0);
        AbilityEffectCommons.particleRing(player, player.getLocation(), Particle.DUST_COLOR_TRANSITION, 1.0f, 14, false,
                AbilityEffectCommons.dustTransition(WIND_PARTICLE_FROM_RGB, WIND_PARTICLE_TO_RGB, WIND_PARTICLE_SIZE));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BREEZE_JUMP, SoundCategory.PLAYERS, 1.0f, 1.2f);

        handler.startDefaultCooldown(player, type, AbilitySlot.PASSIVE);
        handler.runLater(player, AbilitySlot.PASSIVE, type.getPassiveCooldownTicks(), () -> {
            if (player.isOnline() && hasThisHeart(player)
                    && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE)) {
                player.setAllowFlight(true);
            }
        });
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        UUID uuid = player.getUniqueId();
        if (state.getPhase() == AbilityPhase.READY) {
            state.setActiveDurationSeconds(DASH_WINDOW_SECONDS);
            state.setCharges(DASH_CHARGES);

            BukkitTask existingWindow = dashWindowTasks.remove(uuid);
            if (existingWindow != null) existingWindow.cancel();

            BukkitTask windowTask = handler.runLater(player, AbilitySlot.ACTIVE_1, (long) (DASH_WINDOW_SECONDS * 20L), () -> {
                dashWindowTasks.remove(uuid);
                if (state.getPhase() == AbilityPhase.ACTIVE) {
                    BukkitTask dashTask = activeDashTasks.remove(uuid);
                    if (dashTask != null) dashTask.cancel();
                    handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_1);
                }
            });
            dashWindowTasks.put(uuid, windowTask);
        } else if (state.getPhase() != AbilityPhase.ACTIVE || state.getCharges() <= 0) {
            return;
        }

        if (!state.consumeCharge()) return;

        Vector dashVelocity = player.getEyeLocation().getDirection().normalize().multiply(DASH_SPEED);

        BukkitTask previousDash = activeDashTasks.remove(uuid);
        if (previousDash != null) previousDash.cancel();

        player.setVelocity(dashVelocity);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BREEZE_SLIDE, SoundCategory.PLAYERS, 1.2f, 1.1f);

        Set<UUID> hitDuringDash = new HashSet<>();
        final int[] ticks = {0};
        final BukkitTask[] self = new BukkitTask[1];

        self[0] = handler.runTimer(player, AbilitySlot.ACTIVE_1, 1L, 1L, () -> {
            ticks[0]++;
            if (!player.isOnline() || !hasThisHeart(player)) {
                self[0].cancel();
                activeDashTasks.remove(uuid, self[0]);
                return;
            }

            if (ticks[0] < DASH_DURATION_TICKS) {
                player.setVelocity(dashVelocity);
            }

            player.getWorld().spawnParticle(Particle.GUST, player.getLocation().add(0, 0.5, 0), 1, 0.2, 0.2, 0.2, 0);
            AbilityEffectCommons.particleRing(player, player.getLocation().add(0, 0.2, 0),
                    Particle.DUST_COLOR_TRANSITION, 0.9f, 10, false,
                    AbilityEffectCommons.dustTransition(WIND_PARTICLE_FROM_RGB, WIND_PARTICLE_TO_RGB, WIND_PARTICLE_SIZE));

            for (LivingEntity enemy : getNearbyEnemyEntities(player, 2.5)) {
                if (hitDuringDash.add(enemy.getUniqueId())) {
                    enemy.damage(5.0, player);
                }
            }

            if (ticks[0] >= DASH_DURATION_TICKS) {
                self[0].cancel();
                activeDashTasks.remove(uuid, self[0]);
            }
        });
        activeDashTasks.put(uuid, self[0]);

        if (state.getCharges() <= 0) {
            BukkitTask windowTask = dashWindowTasks.remove(uuid);
            if (windowTask != null) windowTask.cancel();
            handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_1);
        }
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        if (state.getPhase() != AbilityPhase.READY) return;

        state.setPhase(AbilityPhase.ACTIVE);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BREEZE_JUMP, SoundCategory.PLAYERS, 1.0f, 0.7f);
        player.setVelocity(new Vector(0, POUND_HOP_Y, 0));

        final int[] ticks = {0};
        final boolean[] slamming = {false};

        handler.runTimer(player, AbilitySlot.ACTIVE_2, 1L, 1L, () -> {
            ticks[0]++;
            if (!player.isOnline() || !hasThisHeart(player)) {
                handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_2);
                return;
            }

            if (!slamming[0]) {
                player.getWorld().spawnParticle(Particle.GUST, player.getLocation().add(0, 0.3, 0), 1, 0.15, 0.1, 0.15, 0);
                if (ticks[0] >= POUND_HOP_TICKS) {
                    slamming[0] = true;
                    player.setVelocity(new Vector(0, POUND_SLAM_SPEED, 0));
                }
                return;
            }

            Vector currentVel = player.getVelocity();
            if (currentVel.getY() > POUND_SLAM_SPEED) {
                player.setVelocity(new Vector(currentVel.getX() * 0.5, POUND_SLAM_SPEED, currentVel.getZ() * 0.5));
            }

            player.getWorld().spawnParticle(Particle.GUST, player.getLocation().add(0, 0.4, 0), 1, 0.2, 0.2, 0.2, 0);
            AbilityEffectCommons.particleRing(player, player.getLocation().add(0, 0.2, 0),
                    Particle.DUST_COLOR_TRANSITION, 0.9f, 10, false,
                    AbilityEffectCommons.dustTransition(WIND_PARTICLE_FROM_RGB, WIND_PARTICLE_TO_RGB, WIND_PARTICLE_SIZE));

            if (player.isOnGround() || ticks[0] >= POUND_MAX_TICKS) {
                handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_2);
                handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_2);
                triggerGroundPound(player);
            }
        });
    }

    private void triggerGroundPound(Player player) {
        Location center = AbilityEffectCommons.snapToGround(player.getLocation());
        center.getWorld().playSound(center, Sound.ENTITY_BREEZE_LAND, SoundCategory.PLAYERS, 1.2f, 0.7f);
        center.getWorld().spawnParticle(Particle.GUST_EMITTER_SMALL, center, 2, 0.5, 0.1, 0.5, 0);
        handler.runLater(player, AbilitySlot.ACTIVE_2, EARTHQUAKE_RING_DELAY_TICKS, () -> {
            if (!player.isOnline()) return;
            Location ringCenter = center.clone().add(0, 0.15, 0);
            AbilityEffectCommons.particleShockwave(handler.getPlugin(), ringCenter,
                    Particle.DUST_COLOR_TRANSITION, EARTHQUAKE_RADIUS, 5, 2L,
                    AbilityEffectCommons.dustTransition(WIND_PARTICLE_FROM_RGB, WIND_PARTICLE_TO_RGB, WIND_PARTICLE_SIZE));
        });

        Vector fallbackDir = player.getLocation().getDirection().setY(0);
        if (fallbackDir.lengthSquared() < 1e-6) {
            fallbackDir = new Vector(1, 0, 0);
        } else {
            fallbackDir.normalize();
        }

        DamageSource fallDamage = DamageSource.builder(DamageType.FALL)
                .withCausingEntity(player)
                .withDirectEntity(player)
                .build();

        for (LivingEntity enemy : getNearbyEnemyEntities(center, player, EARTHQUAKE_RADIUS)) {
            enemy.damage(6.0, fallDamage);
            Vector outward = enemy.getLocation().toVector().subtract(center.toVector()).setY(0);
            if (outward.lengthSquared() < 1e-6) {
                outward = fallbackDir.clone();
            } else {
                outward.normalize();
            }
            Vector knockback = outward.multiply(POUND_KNOCKBACK_HORIZONTAL).setY(POUND_KNOCKBACK_VERTICAL);
            enemy.setVelocity(knockback);
        }
    }

    @Override
    public void onCleanup(Player player, AbilitySlot slot, AbilityState state) {
        if (slot == AbilitySlot.ACTIVE_1) {
            UUID uuid = player.getUniqueId();
            BukkitTask dashTask = activeDashTasks.remove(uuid);
            if (dashTask != null) dashTask.cancel();
            BukkitTask windowTask = dashWindowTasks.remove(uuid);
            if (windowTask != null) windowTask.cancel();
        }
    }

    @Override
    public void onDisable() {
        activeDashTasks.values().forEach(BukkitTask::cancel);
        activeDashTasks.clear();
        dashWindowTasks.values().forEach(BukkitTask::cancel);
        dashWindowTasks.clear();
    }
}
