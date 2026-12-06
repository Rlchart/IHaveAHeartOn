package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

public class FireHeart extends HeartBase {

    private static final double METEOR_SPEED_PER_TICK = 1.35;
    private static final int METEOR_MAX_TICKS = 40;
    private static final float METEOR_EXPLOSION_POWER = 4.0f;
    private static final double FIRE_ASPECT_DURATION_SECONDS = 15.0;

    public FireHeart(AbilityHandler handler) {
        super(handler, HeartTypes.FIRE_HEART);
    }

    @Override
    public void onEquip(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, PotionEffect.INFINITE_DURATION, 0, true, false, true));
    }

    @Override
    public void onUnequip(Player player) {
        player.removePotionEffect(PotionEffectType.FIRE_RESISTANCE);
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        Location spawnLoc = player.getEyeLocation().add(player.getEyeLocation().getDirection().multiply(1.5));
        Vector velocity = player.getEyeLocation().getDirection().normalize().multiply(METEOR_SPEED_PER_TICK);

        BlockDisplay meteor = player.getWorld().spawn(spawnLoc, BlockDisplay.class, display -> {
            display.setBlock(Bukkit.createBlockData(Material.MAGMA_BLOCK));
            display.setTransformation(new Transformation(
                    new Vector3f(-0.75f, -0.75f, -0.75f),
                    new AxisAngle4f(0, 0, 1, 0),
                    new Vector3f(1.5f, 1.5f, 1.5f),
                    new AxisAngle4f(0, 0, 1, 0)
            ));
        });

        player.getWorld().playSound(spawnLoc, Sound.ENTITY_GHAST_SHOOT, SoundCategory.PLAYERS, 1.0f, 0.6f);
        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_1);

        final int[] ticks = {0};
        final Location current = spawnLoc.clone();

        handler.runTimer(player, AbilitySlot.ACTIVE_1, 1L, 1L, () -> {
            if (!meteor.isValid()) {
                handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1);
                return;
            }
            ticks[0]++;
            current.add(velocity);
            meteor.teleport(current);

            // Subtle particles so combat visibility stays clear
            current.getWorld().spawnParticle(Particle.SMALL_FLAME, current, 2, 0.25, 0.25, 0.25, 0.01);
            current.getWorld().spawnParticle(Particle.DUST, current, 2, 0.2, 0.2, 0.2, 0,
                    AbilityEffectCommons.dust(0xE65100, 1.0f));

            boolean hitBlock = !current.getBlock().isPassable();
            boolean hitPlayer = !getNearbyEnemies(current, player, 1.6).isEmpty();

            if (hitBlock || hitPlayer || ticks[0] >= METEOR_MAX_TICKS) {
                meteor.remove();
                handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1);
                current.getWorld().createExplosion(current, METEOR_EXPLOSION_POWER, true, true, player);
                AbilityEffectCommons.particleRing(player, current, Particle.FLAME, 2.0f, 20, false);
            }
        });
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_2, FIRE_ASPECT_DURATION_SECONDS,
                () -> handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_2));
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Fire Aspect ist bereits aktiv!"));
            return;
        }

        player.getWorld().playSound(player.getLocation(), Sound.ITEM_FIRECHARGE_USE, SoundCategory.PLAYERS, 1.0f, 1.0f);
        handler.runTimer(player, AbilitySlot.ACTIVE_2, 0L, 10L, () -> {
            if (!state.isActive()) return;
            AbilityEffectCommons.particleRing(player, player.getLocation().add(0, 0.2, 0),
                    Particle.SMALL_FLAME, 0.8f, 10, false);
        });
    }

    @EventHandler
    public void onMeleeHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)) return;
        if (!hasThisHeart(attacker)) return;

        AbilityState state = handler.getState(attacker.getUniqueId(), AbilitySlot.ACTIVE_2);
        if (!state.isActive()) return;

        event.getEntity().setFireTicks(100);
        Location hitLoc = event.getEntity().getLocation().add(0, 1.0, 0);
        hitLoc.getWorld().spawnParticle(Particle.FLAME, hitLoc, 8, 0.3, 0.3, 0.3, 0.03);
        hitLoc.getWorld().playSound(hitLoc, Sound.ITEM_FIRECHARGE_USE, SoundCategory.PLAYERS, 0.7f, 1.2f);
    }
}
