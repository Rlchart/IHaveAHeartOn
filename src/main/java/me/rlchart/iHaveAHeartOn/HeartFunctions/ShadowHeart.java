package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.*;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;

public class ShadowHeart extends HeartBase {

    private static final double MAX_RAYTRACE_DISTANCE = 32.0;
    private static final double BLINDNESS_RADIUS = 6.0;
    private static final int BLINDNESS_DURATION_TICKS = 40;
    private static final double ANCHOR_DURATION_SECONDS = 5.0;
    private static final float ANCHOR_RING_MAX_RADIUS = 1.0f;
    private static final int ANCHOR_RING_POINTS = 20;
    private static final long ANCHOR_RING_PERIOD_TICKS = 2L;

    private static final double STRIKE_DURATION_SECONDS = 12.0;
    private static final int STRIKE_CHARGES = 5;
    private static final double STRIKE_ATTACK_SPEED_BONUS = 4.0;

    private final NamespacedKey attackSpeedKey;

    public ShadowHeart(AbilityHandler handler) {
        super(handler, HeartTypes.SHADOW_HEART);
        this.attackSpeedKey = key("strike_attack_speed");
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        if (state.getPhase() == AbilityPhase.READY) {
            RayTraceResult hit = player.getWorld().rayTraceBlocks(
                    player.getEyeLocation(),
                    player.getEyeLocation().getDirection(),
                    MAX_RAYTRACE_DISTANCE,
                    FluidCollisionMode.NEVER,
                    true);
            if (hit == null || hit.getHitBlock() == null) {
                player.sendMessage(MessageProviders.ErrorMessage("Kein Block in Reichweite!"));
                return;
            }

            Location point = findSafeTeleportLocation(hit);
            if (point == null) {
                player.sendMessage(MessageProviders.ErrorMessage("Position nicht sicher!"));
                return;
            }

            AbilityEffectCommons.particleRing(
                    player,
                    point.clone().add(0, 0.2, 0),
                    Particle.ELECTRIC_SPARK,
                    1f,
                    ANCHOR_RING_POINTS,
                    true,
                    null);

            state.putData("tp_point", point);
            handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_1, ANCHOR_DURATION_SECONDS,
                    () -> handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1));
            handler.runTimer(player, AbilitySlot.ACTIVE_1, 0L, ANCHOR_RING_PERIOD_TICKS, () -> {
                if (state.getPhase() != AbilityPhase.ACTIVE) {
                    return;
                }
                double progress = Math.max(0.0,
                        Math.min(1.0, state.getRemainingActiveSeconds() / ANCHOR_DURATION_SECONDS));
                float currentRadius = (float) (ANCHOR_RING_MAX_RADIUS * progress);
                if (currentRadius > 0.01f) {
                    AbilityEffectCommons.particleRing(
                            player,
                            point.clone(),
                            Particle.DUST_COLOR_TRANSITION,
                            currentRadius,
                            ANCHOR_RING_POINTS,
                            false,
                            AbilityEffectCommons.dustTransition(0xB83BA2, 0x2E0D60, 1.5f));
                }
            });
            return;
        }

        if (state.getPhase() == AbilityPhase.ACTIVE) {
            handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1);
            Location point = state.getData("tp_point", Location.class);

            if (point == null
                    || point.getWorld() == null
                    || !point.getWorld().equals(player.getWorld())
                    || !isSafeStandLocation(point.getBlock())) {
                player.sendMessage(MessageProviders.ErrorMessage("Position nicht mehr sicher!"));
                state.clearSessionData();
                state.setPhase(AbilityPhase.READY);
                return;
            }

            World world = player.getWorld();
            world.spawnParticle(Particle.SQUID_INK,player.getLocation(), 20, 0.1, 1, 0.1, 0);

            for (LivingEntity enemy : getNearbyEnemyEntities(player, BLINDNESS_RADIUS)) {
                enemy.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, BLINDNESS_DURATION_TICKS, 0));
            }

            Location destination = point.clone().setRotation(player.getLocation().getRotation());
            player.teleport(destination);
            destination.getWorld().playSound(destination, Sound.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1.0f, 1.0f);
            AbilityEffectCommons.particleRing(
                    player,
                    destination.clone().add(0, 0.1, 0),
                    Particle.TRIAL_SPAWNER_DETECTION_OMINOUS,
                    1.2f,
                    24,
                    false,
                    null);
            handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_1);
        }
    }

    private Location findSafeTeleportLocation(RayTraceResult hit) {
        Block hitBlock = hit.getHitBlock();
        BlockFace face = hit.getHitBlockFace();
        if (hitBlock == null || face == null) {
            return null;
        }

        Block feetBlock = hitBlock.getRelative(face);
        if (face == BlockFace.DOWN) {
            feetBlock = feetBlock.getRelative(BlockFace.DOWN);
        }

        if (!isSafeStandLocation(feetBlock)) {
            return null;
        }

        return feetBlock.getLocation().add(0.5, 0.0, 0.5);
    }

    private boolean isSafeStandLocation(Block feetBlock) {
        Block groundBlock = feetBlock.getRelative(BlockFace.DOWN);
        Block headBlock = feetBlock.getRelative(BlockFace.UP);
        return !groundBlock.isPassable()
                && feetBlock.isPassable()
                && !feetBlock.isLiquid()
                && headBlock.isPassable()
                && !headBlock.isLiquid();
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_2, STRIKE_DURATION_SECONDS,
                () -> removeModifier(player, Attribute.ATTACK_SPEED, attackSpeedKey));

        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Ability ist bereits aktiv!"));
            return;
        }

        state.setCharges(STRIKE_CHARGES);
        applyTransientModifier(player, Attribute.ATTACK_SPEED, attackSpeedKey, STRIKE_ATTACK_SPEED_BONUS, AttributeModifier.Operation.ADD_NUMBER);
        player.playSound(player.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, SoundCategory.PLAYERS, 1.0f, 0.8f);
        AbilityEffectCommons.particleRing(player, player.getLocation().add(0, 0.2, 0),
                Particle.DUST_COLOR_TRANSITION, 1.1f, 20, false,
                AbilityEffectCommons.dustTransition(0x6C3483, 0xBB8FCE, 1.2f));
    }

    @EventHandler(ignoreCancelled = true)
    public void onMeleeHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)) return;
        if (!hasThisHeart(attacker)) return;

        AbilityState state = handler.getState(attacker.getUniqueId(), AbilitySlot.ACTIVE_2);
        if (!state.isActive() || state.getCharges() <= 0) return;

        Location origin = attacker.getEyeLocation().add(attacker.getEyeLocation().getDirection().multiply(1.1)).subtract(0, 0.2, 0);
        double tilt = (state.getCharges() % 2 == 0) ? 22.0 : -22.0;

        AbilityEffectCommons.particleCrescent(
                origin,
                attacker.getEyeLocation().getDirection(),
                1.6,
                140.0,
                18,
                tilt,
                Particle.DUST_COLOR_TRANSITION,
                AbilityEffectCommons.dustTransition(0xA57B93, 0xA218AE, 1.4f));
        AbilityEffectCommons.particleCrescent(
                origin,
                attacker.getEyeLocation().getDirection(),
                1.6,
                140.0,
                10,
                tilt,
                Particle.ELECTRIC_SPARK,
                null);
        attacker.getWorld().spawnParticle(Particle.SWEEP_ATTACK, origin, 1, 0, 0, 0, 0);
        attacker.getWorld().playSound(origin, Sound.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 1.0f, 0.7f);

        if (event.getEntity() instanceof LivingEntity target) {
            Bukkit.getScheduler().runTask(handler.getPlugin(), () -> {
                if (target.isValid() && !target.isDead()) {
                    target.setNoDamageTicks(0);
                }
            });
        }

        state.consumeCharge();
        if (state.getCharges() <= 0) {
            handler.cancelTasks(attacker.getUniqueId(), AbilitySlot.ACTIVE_2);
            removeModifier(attacker, Attribute.ATTACK_SPEED, attackSpeedKey);
            handler.startDefaultCooldown(attacker, type, AbilitySlot.ACTIVE_2);
        }
    }

    @Override
    public void onCleanup(Player player, AbilitySlot slot, AbilityState state) {
        if (slot == AbilitySlot.ACTIVE_2) {
            removeModifier(player, Attribute.ATTACK_SPEED, attackSpeedKey);
        }
    }
}
