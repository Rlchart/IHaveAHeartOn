package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilityPhase;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.AbstractWindCharge;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class WindHeart extends HeartBase {

    private static final double STUN_CHANCE = 0.30;
    private static final double DASH_SPEED = 1.85;
    private static final double EARTHQUAKE_RADIUS = 5.0;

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
        AbilityEffectCommons.particleRing(player, player.getLocation(), Particle.DUST, 1.0f, 14, false,
                AbilityEffectCommons.dust(0x81D4FA, 1.1f));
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
        Vector vel = player.getEyeLocation().getDirection().normalize().multiply(DASH_SPEED);
        if (vel.getY() < 0.35) vel.setY(0.35);
        player.setVelocity(vel);

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BREEZE_SLIDE, SoundCategory.PLAYERS, 1.2f, 1.1f);
        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_1);

        Set<UUID> hitDuringDash = new HashSet<>();
        final int[] ticks = {0};

        handler.runTimer(player, AbilitySlot.ACTIVE_1, 1L, 1L, () -> {
            ticks[0]++;
            player.getWorld().spawnParticle(Particle.GUST, player.getLocation().add(0, 0.5, 0), 1, 0.2, 0.2, 0.2, 0);
            AbilityEffectCommons.particleRing(player, player.getLocation().add(0, 0.2, 0),
                    Particle.DUST, 0.9f, 10, false, AbilityEffectCommons.dust(0xE1F5FE, 1.0f));

            for (Player enemy : getNearbyEnemies(player, 2.5)) {
                if (hitDuringDash.add(enemy.getUniqueId())) {
                    enemy.damage(5.0, player);
                }
            }

            if ((ticks[0] >= 4 && player.isOnGround()) || ticks[0] >= 40) {
                handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1);
                triggerEarthquake(player);
            }
        });
    }

    private void triggerEarthquake(Player player) {
        Location center = player.getLocation();
        center.getWorld().playSound(center, Sound.ENTITY_BREEZE_LAND, SoundCategory.PLAYERS, 1.2f, 0.7f);
        center.getWorld().spawnParticle(Particle.GUST_EMITTER_SMALL, center, 2, 0.5, 0.1, 0.5, 0);
        AbilityEffectCommons.particleShockwave(handler.getPlugin(), center.clone().add(0, 0.15, 0),
                Particle.DUST, EARTHQUAKE_RADIUS, 5, 2L, AbilityEffectCommons.dust(0x81D4FA, 1.3f));

        for (Player enemy : getNearbyEnemies(center, player, EARTHQUAKE_RADIUS)) {
            enemy.damage(6.0, player);
            enemy.setVelocity(enemy.getVelocity().add(new Vector(0, 0.55, 0)));
        }
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        player.sendMessage(MessageProviders.WarningMessage("Wind Heart hat keine zweite aktive Fähigkeit!"));
    }
}
