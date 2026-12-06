package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilityPhase;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;

import java.util.List;

public class LightHeart extends HeartBase {

    private static final double CHARGE_MAX_SECONDS = 90.0;
    private static final double BEAM_RANGE = 35.0;
    private static final double LIGHTNING_RADIUS = 10.0;

    public LightHeart(AbilityHandler handler) {
        super(handler, HeartTypes.LIGHT_HEART);
    }

    @Override
    public void onEquip(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 0, true, false, true));
    }

    @Override
    public void onUnequip(Player player) {
        player.removePotionEffect(PotionEffectType.SPEED);
    }

    @EventHandler
    public void onPotionEffect(EntityPotionEffectEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!hasThisHeart(player)) return;
        if (event.getNewEffect() == null || !event.getNewEffect().getType().equals(PotionEffectType.SPEED)) return;
        if (event.getNewEffect().getAmplifier() != 0) return;

        EntityPotionEffectEvent.Cause cause = event.getCause();
        if (cause != EntityPotionEffectEvent.Cause.POTION_DRINK
                && cause != EntityPotionEffectEvent.Cause.POTION_SPLASH
                && cause != EntityPotionEffectEvent.Cause.AREA_EFFECT_CLOUD) {
            return;
        }

        PotionEffect incoming = event.getNewEffect();
        event.setCancelled(true);
        Bukkit.getScheduler().runTask(handler.getPlugin(), () ->
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, incoming.getDuration(), 1, incoming.isAmbient(), incoming.hasParticles(), incoming.hasIcon())));
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        if (state.getPhase() == AbilityPhase.READY) {
            state.startCharging();
            state.putData("notified_full", false);
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 0.8f, 1.5f);

            handler.runTimer(player, AbilitySlot.ACTIVE_1, 0L, 10L, () -> {
                if (state.getPhase() != AbilityPhase.CHARGING) return;
                double progress = state.getChargeProgress(CHARGE_MAX_SECONDS);
                AbilityEffectCommons.particleRing(player, player.getLocation().add(0, 0.15, 0),
                        Particle.DUST, (float) (0.5 + progress * 0.7), 14, false,
                        AbilityEffectCommons.dust(0xF1C40F, (float) (0.8 + progress * 0.6)));

                if (progress >= 1.0 && !Boolean.TRUE.equals(state.getData("notified_full", Boolean.class))) {
                    state.putData("notified_full", true);
                    player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1.0f, 1.5f);
                    player.sendMessage(MessageProviders.WarningMessage("Lichtstrahl 100% aufgeladen!"));
                }
            });
            return;
        }

        if (state.getPhase() == AbilityPhase.CHARGING) {
            double progress = state.getChargeProgress(CHARGE_MAX_SECONDS);
            handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1);
            fireLightBeam(player, progress);
            handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_1);
        }
    }

    private void fireLightBeam(Player player, double progress) {
        boolean fullCharge = progress >= 1.0;
        double damage = fullCharge ? 18.0 : 4.0 + progress * 8.0;

        Location start = player.getEyeLocation();
        RayTraceResult hit = player.getWorld().rayTrace(
                start,
                start.getDirection(),
                BEAM_RANGE,
                FluidCollisionMode.NEVER,
                true,
                fullCharge ? 0.9 : 0.5,
                entity -> entity instanceof Player target
                        && !target.getUniqueId().equals(player.getUniqueId())
                        && !isTeammate(player, target)
        );

        Location end = (hit != null)
                ? hit.getHitPosition().toLocation(player.getWorld())
                : start.clone().add(start.getDirection().multiply(BEAM_RANGE));

        AbilityEffectCommons.particleLine(player, start, end, Particle.DUST_COLOR_TRANSITION, 0.25, false,
                AbilityEffectCommons.dustTransition(0xF1C40F, 0xFEF9E7, fullCharge ? 1.8f : 1.1f));
        if (fullCharge) {
            AbilityEffectCommons.particleLine(player, start, end, Particle.END_ROD, 0.5, false);
            player.getWorld().spawnParticle(Particle.FLASH, end, 2, 0.2, 0.2, 0.2, 0);
            player.getWorld().playSound(start, Sound.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 1.0f, 1.4f);
        } else {
            player.getWorld().playSound(start, Sound.ENTITY_GUARDIAN_ATTACK, SoundCategory.PLAYERS, 1.0f, 1.6f);
        }

        if (hit != null && hit.getHitEntity() instanceof Player target) {
            target.damage(damage, player);
            if (fullCharge) {
                target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 40, 0));
                target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 0));
            }
        }
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        List<Player> enemies = getNearbyEnemies(player, LIGHTNING_RADIUS);
        if (enemies.isEmpty()) {
            player.sendMessage(MessageProviders.ErrorMessage("Keine Gegner in Reichweite!"));
            return;
        }

        for (Player enemy : enemies) {
            Location loc = enemy.getLocation();
            enemy.getWorld().strikeLightningEffect(loc);
            enemy.damage(7.0, player);
            AbilityEffectCommons.particleHelix(loc, Particle.END_ROD, 0.7, 3.5, 1.5, 18, null);
            AbilityEffectCommons.particleShockwave(handler.getPlugin(), loc, Particle.DUST, 2.5, 4, 2L,
                    AbilityEffectCommons.dust(0xF1C40F, 1.2f));
        }
        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_2);
    }
}
