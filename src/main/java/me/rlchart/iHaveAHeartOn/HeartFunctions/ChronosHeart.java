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
        Location anchor = player.getLocation().clone();
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_1, REWIND_DELAY_SECONDS, () -> {
            handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1);
            if (player.isOnline()) {
                player.teleport(anchor.setRotation(player.getLocation().getRotation()));
                anchor.getWorld().playSound(anchor, Sound.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1.0f, 1.3f);
                AbilityEffectCommons.particleHelix(anchor, Particle.DUST, 1.0, 2.0, 2.0, 24, AbilityEffectCommons.dust(0xEFC00E, 2f));
            }
        });
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Rewind ist bereits aktiv!"));
            return;
        }

        World world = player.getWorld();

        player.playSound(anchor, Sound.BLOCK_BELL_USE, SoundCategory.PLAYERS, 1.0f, 1.5f);
        handler.runTimer(player, AbilitySlot.ACTIVE_1, 0L, 4L, () -> {
            if (!state.isActive()) return;
            AbilityEffectCommons.particleRing(player, anchor.clone().add(0, 0.2, 0), Particle.WAX_ON, 0.8f, 16, true,null);
            world.spawnParticle(Particle.DUST, player.getLocation(), 1, AbilityEffectCommons.dust(0xEFC00E, 2f));
        });
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        Location center = player.getLocation().clone();
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_2, TIME_FIELD_SECONDS, () -> {
            handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_2);
            endTimeField(player.getUniqueId());
        });
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Time Field ist bereits aktiv!"));
            return;
        }
        AbilityEffectCommons.particleRing(player, center.clone().add(0, 0.2, 0), Particle.WAX_ON, (float) TIME_FIELD_RADIUS, 40, true);
        activeFields.put(player.getUniqueId(), center);
        center.getWorld().playSound(center, Sound.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 1.0f, 0.7f);
        handler.runTimer(player, AbilitySlot.ACTIVE_2, 0L, 4L, () -> {
            if (!state.isActive()) return;
            AbilityEffectCommons.particleRing(player, center.clone().add(0, 0.2, 0), Particle.DUST, (float) TIME_FIELD_RADIUS, 28, false, AbilityEffectCommons.dust(0xEFC00E, 1.5f));

            for (Player p : center.getNearbyPlayers(TIME_FIELD_RADIUS)) {
                if (isInsideField(center, p.getLocation())) {
                    applyTimeFieldEffects(p);
                }
            }
            reconcileSlowedPlayers();

            for (Projectile proj : center.getNearbyEntitiesByType(Projectile.class, TIME_FIELD_RADIUS)) {
                proj.setVelocity(proj.getVelocity().multiply(0.4));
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

    private boolean isInsideAnyField(Location location) {
        for (Location center : activeFields.values()) {
            if (isInsideField(center, location)) {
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
            if (!isInsideAnyField(p.getLocation())) {
                clearTimeFieldEffects(p);
            }
        }
    }

    private void endTimeField(UUID casterUuid) {
        activeFields.remove(casterUuid);
        reconcileSlowedPlayers();
    }

    private void updatePlayerFieldState(Player target, Location location) {
        if (isInsideAnyField(location)) {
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
}
