package me.rlchart.iHaveAHeartOn.HeartFunctions;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTickingState;
import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class ChronosHeart extends HeartBase {

    private static final double REWIND_DELAY_SECONDS = 5.0;
    private static final double TIME_FIELD_SECONDS = 10.0;
    private static final double TIME_FIELD_RADIUS = 5.0;
    private static final float TIME_FIELD_TICK_RATE = 8.0f;
    private static final double TIME_FIELD_MOVE_SPEED_MOD = -0.45;
    private static final double TIME_FIELD_ATTACK_SPEED_MOD = -0.5;
    private static final double TIME_FIELD_BLOCK_BREAK_MOD = -0.5;
    private static final double TIME_FIELD_GRAVITY_MOD = -0.5;
    private static final double TIME_FIELD_JUMP_STRENGTH_MOD = -0.3;

    private final NamespacedKey timeFieldMoveSpeedKey;
    private final NamespacedKey timeFieldAttackSpeedKey;
    private final NamespacedKey timeFieldBlockBreakKey;
    private final NamespacedKey timeFieldGravityKey;
    private final NamespacedKey timeFieldJumpStrengthKey;

    private final Map<UUID, Location> activeFields = new HashMap<>();
    public static Set<UUID> slowedPlayers = new HashSet<>();

    public ChronosHeart(AbilityHandler handler) {
        super(handler, HeartTypes.CHRONOS_HEART);
        this.timeFieldMoveSpeedKey = key("time_field_move_speed");
        this.timeFieldAttackSpeedKey = key("time_field_attack_speed");
        this.timeFieldBlockBreakKey = key("time_field_block_break");
        this.timeFieldGravityKey = key("time_field_gravity");
        this.timeFieldJumpStrengthKey = key("time_field_jump_strength");
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        Location anchor = AbilityEffectCommons.snapToGround(player.getLocation());
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_1, REWIND_DELAY_SECONDS, () -> {
            handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1);
            if (player.isOnline()) {
                Location beforeTp = player.getLocation().clone();
                World tpWorld = beforeTp.getWorld();
                if (tpWorld != null) {
                    AbilityEffectCommons.particleRing(player, AbilityEffectCommons.snapToGround(beforeTp).add(0, 0.15, 0),
                            Particle.DUST_COLOR_TRANSITION, 1.0f, 18, false,
                            AbilityEffectCommons.dustTransition(0xEFC00E, 0x4DD0E1, 1.5f));
                    if (anchor.getWorld() != null && tpWorld.equals(anchor.getWorld()) && beforeTp.distance(anchor) <= 40.0) {
                        AbilityEffectCommons.particleLine(player, beforeTp.clone().add(0, 1.0, 0),
                                anchor.clone().add(0, 1.0, 0), Particle.DUST_COLOR_TRANSITION, 0.6, false,
                                AbilityEffectCommons.dustTransition(0x4DD0E1, 0xEFC00E, 1.3f));
                    }
                }
                player.teleport(anchor.clone().setRotation(player.getLocation().getRotation()));
                anchor.getWorld().playSound(anchor, Sound.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1.0f, 1.3f);
                anchor.getWorld().playSound(anchor, Sound.BLOCK_BELL_RESONATE, SoundCategory.PLAYERS, 0.7f, 1.6f);
                AbilityEffectCommons.particleHelix(anchor, Particle.DUST, 1.0, 2.0, 2.0, 24, AbilityEffectCommons.dust(0xEFC00E, 1.8f));
                AbilityEffectCommons.particleHelix(anchor, Particle.DUST, 0.85, 2.0, -2.0, 24, AbilityEffectCommons.dust(0x4DD0E1, 1.6f));
                AbilityEffectCommons.particleShockwave(handler.getPlugin(), anchor.clone().add(0, 0.15, 0),
                        Particle.DUST, 2.2, 4, 1L, AbilityEffectCommons.dust(0xEFC00E, 1.6f));
            }
        });
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Rewind ist bereits aktiv!"));
            return;
        }

        World world = player.getWorld();

        player.playSound(anchor, Sound.BLOCK_BELL_USE, SoundCategory.PLAYERS, 1.0f, 1.5f);
        player.playSound(anchor, Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.7f, 1.3f);
        AbilityEffectCommons.particleRing(player, anchor.clone().add(0, 0.15, 0), Particle.DUST_COLOR_TRANSITION,
                1.0f, 20, false, AbilityEffectCommons.dustTransition(0xEFC00E, 0x4DD0E1, 1.6f));

        final int[] tick = {0};
        handler.runTimer(player, AbilitySlot.ACTIVE_1, 0L, 4L, () -> {
            if (!state.isActive()) return;
            int t = tick[0]++;
            Location ringCenter = anchor.clone().add(0, 0.15, 0);
            AbilityEffectCommons.particleRing(player, ringCenter.clone().add(0, 0.05, 0), Particle.WAX_ON, 0.8f, 16, true, null);
            AbilityEffectCommons.particleRing(player, ringCenter, Particle.DUST_COLOR_TRANSITION, 1.0f, 20, false,
                    AbilityEffectCommons.dustTransition(0xEFC00E, 0x4DD0E1, 1.4f));

            double handAngle = t * 0.45;
            Location handTip = ringCenter.clone().add(Math.cos(handAngle) * 0.9, 0, Math.sin(handAngle) * 0.9);
            AbilityEffectCommons.particleLine(player, ringCenter, handTip, Particle.DUST, 0.25, false,
                    AbilityEffectCommons.dust(0x4DD0E1, 1.1f));

            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, player.getLocation().add(0, 1.0, 0), 3, 0.2, 0.3, 0.2, 0,
                    AbilityEffectCommons.dustTransition(0xEFC00E, 0x4DD0E1, 1.4f));

            if (t % 5 == 0) {
                float pitch = Math.min(2.0f, 1.0f + (t / 5) * 0.15f);
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, SoundCategory.PLAYERS, 0.6f, pitch);
            }
        });
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        Location center = AbilityEffectCommons.snapToGround(player.getLocation());
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_2, TIME_FIELD_SECONDS, () -> {
            handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_2);
            endTimeField(player.getUniqueId());
            if (center.getWorld() != null) {
                center.getWorld().playSound(center, Sound.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 0.7f, 1.2f);
            }
        });
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Time Field ist bereits aktiv!"));
            return;
        }
        AbilityEffectCommons.particleRing(player, center.clone().add(0, 0.2, 0), Particle.WAX_ON, (float) TIME_FIELD_RADIUS, 40, true);
        AbilityEffectCommons.particleShockwave(handler.getPlugin(), center.clone().add(0, 0.15, 0),
                Particle.DUST_COLOR_TRANSITION, TIME_FIELD_RADIUS, 5, 1L,
                AbilityEffectCommons.dustTransition(0xEFC00E, 0x4DD0E1, 1.6f));
        activeFields.put(player.getUniqueId(), center);
        center.getWorld().playSound(center, Sound.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 1.0f, 0.7f);
        center.getWorld().playSound(center, Sound.BLOCK_BELL_RESONATE, SoundCategory.PLAYERS, 0.8f, 0.8f);

        final int[] tick = {0};
        handler.runTimer(player, AbilitySlot.ACTIVE_2, 0L, 4L, () -> {
            if (!state.isActive()) return;
            int t = tick[0]++;
            Location ringBase = center.clone().add(0, 0.15, 0);
            AbilityEffectCommons.particleRing(player, ringBase, Particle.DUST_COLOR_TRANSITION,
                    (float) TIME_FIELD_RADIUS, 36, false, AbilityEffectCommons.dustTransition(0xEFC00E, 0x4DD0E1, 1.6f));
            if (t % 2 == 0) {
                AbilityEffectCommons.particleRing(player, ringBase.clone().add(0, 0.1, 0), Particle.WAX_ON,
                        (float) TIME_FIELD_RADIUS, 12, false);
            }

            double minuteAngle = t * 0.28;
            double hourAngle = t * 0.07;
            Location minuteTip = ringBase.clone().add(Math.cos(minuteAngle) * (TIME_FIELD_RADIUS * 0.9), 0, Math.sin(minuteAngle) * (TIME_FIELD_RADIUS * 0.9));
            Location hourTip = ringBase.clone().add(Math.cos(hourAngle) * (TIME_FIELD_RADIUS * 0.55), 0, Math.sin(hourAngle) * (TIME_FIELD_RADIUS * 0.55));
            AbilityEffectCommons.particleLine(player, ringBase, minuteTip, Particle.DUST, 0.35, false, AbilityEffectCommons.dust(0x4DD0E1, 1.3f));
            AbilityEffectCommons.particleLine(player, ringBase, hourTip, Particle.DUST, 0.35, false, AbilityEffectCommons.dust(0xEFC00E, 1.5f));

            for (Player p : center.getNearbyPlayers(TIME_FIELD_RADIUS)) {
                if (p.getUniqueId().equals(player.getUniqueId())) {
                    continue;
                }
                if (SoulHeart.extractedSouls.containsKey(p.getUniqueId())) {
                    clearTimeFieldEffects(p);
                    continue;
                }
                if (isInsideField(center, p.getLocation())) {
                    applyTimeFieldEffects(p);
                    p.getWorld().spawnParticle(Particle.DUST, p.getLocation().add(0, 1.0, 0), 2, 0.2, 0.3, 0.2, 0,
                            AbilityEffectCommons.dust(0xEFC00E, 1.0f));
                }
            }
            for (LivingEntity entity : center.getNearbyLivingEntities(TIME_FIELD_RADIUS)) {
                if (!(entity instanceof Player) && isInsideField(center, entity.getLocation())) {
                    entity.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 2));
                }
            }
            reconcileSlowedPlayers();

            for (Projectile proj : center.getNearbyEntitiesByType(Projectile.class, TIME_FIELD_RADIUS)) {
                proj.setVelocity(proj.getVelocity().multiply(0.4));
                proj.getWorld().spawnParticle(Particle.DUST, proj.getLocation(), 1, 0, 0, 0, 0,
                        AbilityEffectCommons.dust(0x4DD0E1, 0.9f));
            }

            if (t % 5 == 0) {
                center.getWorld().playSound(center, Sound.BLOCK_NOTE_BLOCK_BASEDRUM, SoundCategory.PLAYERS, 0.5f, 0.55f);
                center.getWorld().playSound(center, Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.35f, 0.6f);
            }
        });
    }

    private void applyTimeFieldEffects(Player target) {
        if (slowedPlayers.add(target.getUniqueId())) {
            sendTickRate(target, TIME_FIELD_TICK_RATE, false);
            applyTimeFieldModifiers(target);
        }
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 2));
        target.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 30, 2));
    }

    private void clearTimeFieldEffects(Player target) {
        if (!slowedPlayers.remove(target.getUniqueId())) {
            return;
        }
        clearTimeFieldModifiers(target);
        target.removePotionEffect(PotionEffectType.SLOWNESS);
        target.removePotionEffect(PotionEffectType.MINING_FATIGUE);
        sendNormalTickRate(target);
    }

    private void applyTimeFieldModifiers(Player target) {
        applyTransientModifier(target, Attribute.MOVEMENT_SPEED, timeFieldMoveSpeedKey,
                TIME_FIELD_MOVE_SPEED_MOD, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        applyTransientModifier(target, Attribute.ATTACK_SPEED, timeFieldAttackSpeedKey,
                TIME_FIELD_ATTACK_SPEED_MOD, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        applyTransientModifier(target, Attribute.BLOCK_BREAK_SPEED, timeFieldBlockBreakKey,
                TIME_FIELD_BLOCK_BREAK_MOD, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        applyTransientModifier(target, Attribute.GRAVITY, timeFieldGravityKey,
                TIME_FIELD_GRAVITY_MOD, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        applyTransientModifier(target, Attribute.JUMP_STRENGTH, timeFieldJumpStrengthKey,
                TIME_FIELD_JUMP_STRENGTH_MOD, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
    }

    private void clearTimeFieldModifiers(Player target) {
        removeModifier(target, Attribute.MOVEMENT_SPEED, timeFieldMoveSpeedKey);
        removeModifier(target, Attribute.ATTACK_SPEED, timeFieldAttackSpeedKey);
        removeModifier(target, Attribute.BLOCK_BREAK_SPEED, timeFieldBlockBreakKey);
        removeModifier(target, Attribute.GRAVITY, timeFieldGravityKey);
        removeModifier(target, Attribute.JUMP_STRENGTH, timeFieldJumpStrengthKey);
    }

    private void sendTickRate(Player target, float tickRate, boolean frozen) {
        if (!Bukkit.getPluginManager().isPluginEnabled("packetevents")) {
            return;
        }
        PacketEvents.getAPI().getPlayerManager().sendPacket(
                target,
                new WrapperPlayServerTickingState(tickRate, frozen)
        );
    }

    private void sendNormalTickRate(Player target) {
        ServerTickManager tickManager = Bukkit.getServer().getServerTickManager();
        sendTickRate(target, tickManager.getTickRate(), tickManager.isFrozen());
    }

    private boolean isInsideField(Location center, Location location) {
        return center != null
                && location != null
                && center.getWorld() != null
                && center.getWorld().equals(location.getWorld())
                && center.distanceSquared(location) <= TIME_FIELD_RADIUS * TIME_FIELD_RADIUS;
    }

    private boolean isInsideAnyField(UUID targetUuid, Location location) {
        for (Map.Entry<UUID, Location> entry : activeFields.entrySet()) {
            if (entry.getKey().equals(targetUuid)) {
                continue;
            }
            if (isInsideField(entry.getValue(), location)) {
                return true;
            }
        }
        return false;
    }

    private void reconcileSlowedPlayers() {
        for (UUID uuid : new ArrayList<>(slowedPlayers)) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null || !p.isOnline()) {
                slowedPlayers.remove(uuid);
                continue;
            }
            if (!isInsideAnyField(uuid, p.getLocation())) {
                clearTimeFieldEffects(p);
            }
        }
    }

    private void endTimeField(UUID casterUuid) {
        activeFields.remove(casterUuid);
        reconcileSlowedPlayers();
    }

    private void updatePlayerFieldState(Player target, Location location) {
        if (SoulHeart.extractedSouls.containsKey(target.getUniqueId())) {
            clearTimeFieldEffects(target);
            return;
        }
        if (isInsideAnyField(target.getUniqueId(), location)) {
            if (!slowedPlayers.contains(target.getUniqueId())) {
                applyTimeFieldEffects(target);
            }
        } else if (slowedPlayers.contains(target.getUniqueId())) {
            clearTimeFieldEffects(target);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        if (activeFields.isEmpty() && slowedPlayers.isEmpty()) return;
        if (event.getTo() == null || !event.hasChangedPosition()) return;
        updatePlayerFieldState(event.getPlayer(), event.getTo());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        if (activeFields.isEmpty() && slowedPlayers.isEmpty()) return;
        if (event.getTo() == null) return;
        updatePlayerFieldState(event.getPlayer(), event.getTo());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerChangedWorld(PlayerChangedWorldEvent event) {
        if (activeFields.isEmpty() && slowedPlayers.isEmpty()) return;
        updatePlayerFieldState(event.getPlayer(), event.getPlayer().getLocation());
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (slowedPlayers.remove(event.getPlayer().getUniqueId())) {
            clearTimeFieldModifiers(event.getPlayer());
        }
    }

    @Override
    public void onCleanup(Player player, AbilitySlot slot, AbilityState state) {
        if (slot == AbilitySlot.ACTIVE_2) {
            endTimeField(player.getUniqueId());
        }
    }

    @Override
    public void onDisable() {
        activeFields.clear();
        for (UUID uuid : new ArrayList<>(slowedPlayers)) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                clearTimeFieldEffects(player);
            }
        }
        slowedPlayers.clear();
    }
}
