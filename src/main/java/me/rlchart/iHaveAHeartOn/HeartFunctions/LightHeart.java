package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilityPhase;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Collection;
import java.util.List;

public class LightHeart extends HeartBase {

    private static final double CHARGE_MAX_SECONDS = 180.0;
    private static final double BEAM_RANGE = 100.0;
    private static final double LIGHTNING_RADIUS = 15.0;

    public LightHeart(AbilityHandler handler) {
        super(handler, HeartTypes.LIGHT_HEART);
    }

    @Override
    public void onEquip(Player player) {
        player.addPotionEffect(
                new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 0, true, false, true));
    }

    @Override
    public void onUnequip(Player player) {
        player.removePotionEffect(PotionEffectType.SPEED);
    }

    @EventHandler
    public void onPotionEffect(EntityPotionEffectEvent event) {
        if (!(event.getEntity() instanceof Player player))
            return;
        if (!hasThisHeart(player))
            return;
        if (event.getNewEffect() == null || !event.getNewEffect().getType().equals(PotionEffectType.SPEED))
            return;
        if (event.getNewEffect().getAmplifier() != 0)
            return;

        EntityPotionEffectEvent.Cause cause = event.getCause();
        if (cause != EntityPotionEffectEvent.Cause.POTION_DRINK
                && cause != EntityPotionEffectEvent.Cause.POTION_SPLASH
                && cause != EntityPotionEffectEvent.Cause.AREA_EFFECT_CLOUD) {
            return;
        }

        PotionEffect incoming = event.getNewEffect();
        event.setCancelled(true);
        Bukkit.getScheduler().runTask(handler.getPlugin(),
                () -> player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, incoming.getDuration(), 1,
                        incoming.isAmbient(), incoming.hasParticles(), incoming.hasIcon())));
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        if (state.getPhase() == AbilityPhase.READY) {
            state.startCharging(CHARGE_MAX_SECONDS);
            state.putData("notified_full", false);
            state.putData("last_sound_step", 0);
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 0.85f, 1.4f);
            player.playSound(player.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, SoundCategory.PLAYERS, 0.5f, 1.8f);

            long percentStepTicks = Math.max(1L, Math.round((CHARGE_MAX_SECONDS / 100.0) * 20.0));
            handler.runTimer(player, AbilitySlot.ACTIVE_1, 0L, percentStepTicks, () -> {
                if (state.getPhase() != AbilityPhase.CHARGING)
                    return;
                double progress = state.getChargeProgress(CHARGE_MAX_SECONDS);
                AbilityEffectCommons.particleRing(player, player.getLocation().add(0, 0.15, 0),
                        Particle.DUST, (float) (progress * 0.5), 14, false,
                        AbilityEffectCommons.dust(0xFFF174, (float) Math.max(0.01, progress)));

                int step = (int) Math.floor(progress * 10.0);
                Integer lastStepObj = state.getData("last_sound_step", Integer.class);
                int lastStep = lastStepObj != null ? lastStepObj : 0;
                if (step > lastStep && step < 10) {
                    state.putData("last_sound_step", step);
                    player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS,
                            0.55f, 0.8f + (float) progress * 1.1f);
                    player.playSound(player.getLocation(), Sound.BLOCK_BEACON_AMBIENT, SoundCategory.PLAYERS,
                            0.35f, 1.0f + (float) progress * 0.8f);
                }

                if (progress >= 1.0 && !Boolean.TRUE.equals(state.getData("notified_full", Boolean.class))) {
                    state.putData("notified_full", true);
                    player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS,
                            1.0f, 1.5f);
                    player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS,
                            1.0f, 1.8f);
                    player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS,
                            0.6f, 1.6f);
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

        Location start = player.getEyeLocation();
        Vector dir = start.getDirection().normalize();

        double recoilStrength = fullCharge ? 0.75 : 0.35 + progress * 0.35;
        Vector recoil = dir.clone().multiply(-recoilStrength);
        recoil.setY(Math.min(Math.max(recoil.getY() + 0.15, 0.1), 0.45));
        player.setVelocity(player.getVelocity().add(recoil));

        Location end = findBeamEnd(start, dir, BEAM_RANGE);
        double beamLength = start.distance(end);

        spawnLightBeamVisuals(start, end, fullCharge);
        if (fullCharge) {
            player.getWorld().playSound(start, Sound.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 1.2f, 1.35f);
            player.getWorld().playSound(start, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.PLAYERS, 0.7f, 1.8f);
            player.getWorld().playSound(start, Sound.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 0.9f, 1.7f);
            end.getWorld().playSound(end, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 0.8f, 1.5f);
            end.getWorld().playSound(end, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, SoundCategory.PLAYERS, 1.0f, 1.2f);
        } else {
            float p = (float) Math.clamp(progress, 0.0, 1.0);
            player.getWorld().playSound(start, Sound.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 0.4f + 0.6f * p, 1.6f - 0.25f * p);
            player.getWorld().playSound(start, Sound.ENTITY_GUARDIAN_ATTACK, SoundCategory.PLAYERS, 0.7f, 1.3f + 0.5f * p);
            player.getWorld().playSound(start, Sound.ENTITY_FIREWORK_ROCKET_BLAST, SoundCategory.PLAYERS, 0.7f, 1.4f + 0.4f * p);
            end.getWorld().playSound(end, Sound.BLOCK_AMETHYST_BLOCK_BREAK, SoundCategory.PLAYERS, 0.7f, 1.4f);
        }

        if (beamLength >= 0.01) {
            double hitRadius = fullCharge ? 1.05 : 0.6;
            Vector startVec = start.toVector();

            for (Player target : player.getWorld().getPlayers()) {
                if (target.getUniqueId().equals(player.getUniqueId()))
                    continue;
                if (isTeammate(player, target))
                    continue;
                if (target.isDead()
                        || target.getGameMode() == GameMode.CREATIVE
                        || target.getGameMode() == GameMode.SPECTATOR)
                    continue;

                RayTraceResult boxHit = target.getBoundingBox().clone().expand(hitRadius).rayTrace(startVec, dir,
                        beamLength);
                if (boxHit == null)
                    continue;

                double hitDistance = startVec.distance(boxHit.getHitPosition());
                double damage = (16.0 + hitDistance / 10.0) * progress;
                if (damage > 0) {
                    applyTrueDamage(target, player, damage);
                }
            }
        }
    }

    /**
     * Applies true damage bypassing armor, Protection enchantments, shields, and
     * Resistance.
     */
    private void applyTrueDamage(LivingEntity target, Player attacker, double amount) {
        if (amount <= 0)
            return;
        if (target instanceof Player targetPlayer
                && (targetPlayer.getGameMode() == GameMode.CREATIVE
                        || targetPlayer.getGameMode() == GameMode.SPECTATOR)) {
            return;
        }
        if (target.isInvulnerable()) {
            return;
        }

        double remaining = amount;
        double absorption = target.getAbsorptionAmount();
        if (absorption > 0) {
            double absorbed = Math.min(absorption, remaining);
            target.setAbsorptionAmount(absorption - absorbed);
            remaining -= absorbed;
        }

        if (remaining <= 0) {
            target.playHurtAnimation(0.0f);
            if (target instanceof Player) {
                target.getWorld().playSound(target.getLocation(), Sound.ENTITY_PLAYER_HURT, SoundCategory.PLAYERS, 1.0f,
                        1.0f);
            }
            return;
        }

        double newHealth = target.getHealth() - remaining;
        if (newHealth <= 0.0) {
            target.setHealth(Math.min(target.getHealth(), 0.01));
            DamageSource lethal = DamageSource.builder(DamageType.PLAYER_EXPLOSION)
                    .withCausingEntity(attacker)
                    .withDirectEntity(attacker)
                    .build();
            target.setNoDamageTicks(0);
            target.damage(1000.0, lethal);
        } else {
            target.setHealth(newHealth);
            target.playHurtAnimation(0.0f);
            if (target instanceof Player) {
                target.getWorld().playSound(target.getLocation(), Sound.ENTITY_PLAYER_HURT, SoundCategory.PLAYERS, 1.0f,
                        1.0f);
            }
        }
    }

    private boolean isFullBlock(Block block) {
        if (block.isPassable() || !block.getType().isSolid())
            return false;
        Collection<BoundingBox> boxes = block.getCollisionShape().getBoundingBoxes();
        if (boxes.size() != 1)
            return false;
        BoundingBox box = boxes.iterator().next();
        return box.getWidthX() >= 1.0 && box.getHeight() >= 1.0 && box.getWidthZ() >= 1.0;
    }

    private Location findBeamEnd(Location start, Vector dir, double maxRange) {
        for (double d = 0.25; d <= maxRange; d += 0.25) {
            Location sample = start.clone().add(dir.clone().multiply(d));
            if (isFullBlock(sample.getBlock())) {
                return sample;
            }
        }
        return start.clone().add(dir.clone().multiply(maxRange));
    }

    /**
     * Spawns a thick, sonic-boom-style light beam with shockwave rings and an
     * impact flash.
     */
    private void spawnLightBeamVisuals(Location start, Location end, boolean fullCharge) {
        World world = start.getWorld();
        if (world == null)
            return;

        Vector delta = end.toVector().subtract(start.toVector());
        double distance = delta.length();
        if (distance < 0.01)
            return;

        Vector dir = delta.clone().divide(new Vector(distance, distance, distance));
        Vector refUp = Math.abs(dir.getY()) > 0.98 ? new Vector(1, 0, 0) : new Vector(0, 1, 0);
        Vector right = dir.clone().crossProduct(refUp).normalize();
        Vector up = right.clone().crossProduct(dir).normalize();

        Particle.DustTransition coreDust = AbilityEffectCommons.dustTransition(0xF1C40F, 0xFEF9E7,
                fullCharge ? 3.8f : 2.4f);
        int coreCount = fullCharge ? 3 : 2;
        double coreSpread = fullCharge ? 0.22 : 0.12;
        int stepIndex = 0;

        for (double d = 0.5; d <= distance; d += 0.5, stepIndex++) {
            Location point = start.clone().add(dir.clone().multiply(d));
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, coreCount, coreSpread, coreSpread, coreSpread, 0,
                    coreDust, true);
            if (fullCharge && stepIndex % 2 == 0) {
                world.spawnParticle(Particle.END_ROD, point, 1, 0.15, 0.15, 0.15, 0, null, true);
            }
        }

        Particle.DustTransition ringDust = AbilityEffectCommons.dustTransition(0xFEF9E7, 0xF1C40F,
                fullCharge ? 3.0f : 2.0f);
        double ringSpacing = fullCharge ? 2.5 : 3.0;
        double ringRadius = fullCharge ? 1.5 : 0.75;
        int ringPoints = fullCharge ? 14 : 10;

        for (double d = 1.2; d <= distance; d += ringSpacing) {
            Location center = start.clone().add(dir.clone().multiply(d));
            for (int i = 0; i < ringPoints; i++) {
                double angle = (2.0 * Math.PI * i) / ringPoints;
                Vector offset = right.clone().multiply(Math.cos(angle) * ringRadius)
                        .add(up.clone().multiply(Math.sin(angle) * ringRadius));
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center.clone().add(offset), 1, 0, 0, 0, 0, ringDust,
                        true);
                world.spawnParticle(Particle.WAX_ON, center.clone().add(offset.multiply(0.7)), 1, 0, 0, 0, 0, null,
                        true);
            }
        }

        if (fullCharge) {
            world.spawnParticle(Particle.FLASH, end, 2, 0.2, 0.2, 0.2, 0, Color.fromRGB(0xFEF9E7), true);
        }
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        List<LivingEntity> enemies = getNearbyEnemyEntities(player, LIGHTNING_RADIUS);
        if (enemies.isEmpty()) {
            player.sendMessage(MessageProviders.ErrorMessage("Keine Gegner in Reichweite!"));
            return;
        }

        long playerCount = enemies.stream()
                .filter(e -> e instanceof Player p
                        && p.getGameMode() != GameMode.CREATIVE
                        && p.getGameMode() != GameMode.SPECTATOR)
                .count();
        double trueDamage = playerCount * 2.0;

        for (LivingEntity enemy : enemies) {
            Location loc = enemy.getLocation();
            Location groundLoc = AbilityEffectCommons.snapToGround(loc);
            enemy.getWorld().strikeLightningEffect(loc);
            applyTrueDamage(enemy, player, trueDamage);
            AbilityEffectCommons.particleHelix(loc, Particle.ELECTRIC_SPARK, 0.7, 3.0, 5.0, 18, null);
            AbilityEffectCommons.particleHelix(loc, Particle.ELECTRIC_SPARK, 0.7, 3.0, -5.0, 18, null);
            AbilityEffectCommons.particleShockwave(handler.getPlugin(), groundLoc.clone().add(0, 0.15, 0), Particle.DUST, 1.5, 4, 2L,
                    AbilityEffectCommons.dust(0xFFF174, 1.2f));
        }
        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_2);
    }
}
