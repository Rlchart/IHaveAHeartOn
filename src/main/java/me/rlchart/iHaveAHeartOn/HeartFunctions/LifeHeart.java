package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class LifeHeart extends HeartBase {

    private static final double VITALITY_BONUS_HEALTH = 4.0;
    private static final double OVERHEAL_DURATION_SECONDS = 30.0;
    private static final double OVERHEAL_MAX_ABSORPTION = 24.0;
    private static final double DRAIN_ARMED_SECONDS = 10.0;
    private static final double DRAIN_PENALTY_HEALTH = -4.0;
    private static final long DRAIN_DURATION_TICKS = 15L * 20L;

    private final NamespacedKey vitalityKey;
    private final NamespacedKey overhealKey;
    private final NamespacedKey drainKey;
    private final Map<UUID, BukkitTask> drainedVictims = new HashMap<>();

    public LifeHeart(AbilityHandler handler) {
        super(handler, HeartTypes.LIFE_HEART);
        this.vitalityKey = key("vitality");
        this.overhealKey = key("overheal_max_abs");
        this.drainKey = key("heart_drain");
    }

    @Override
    public void onEquip(Player player) {
        applyTransientModifier(player, Attribute.MAX_HEALTH, vitalityKey, VITALITY_BONUS_HEALTH, AttributeModifier.Operation.ADD_NUMBER);
    }

    @Override
    public void onUnequip(Player player) {
        removeModifier(player, Attribute.MAX_HEALTH, vitalityKey);
        AttributeInstance maxHp = player.getAttribute(Attribute.MAX_HEALTH);
        if (maxHp != null && player.getHealth() > maxHp.getValue()) {
            player.setHealth(maxHp.getValue());
        }
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_1, OVERHEAL_DURATION_SECONDS, () -> {
            handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1);
            cleanupOverheal(player);
        });
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Overheal ist bereits aktiv!"));
            return;
        }

        applyTransientModifier(player, Attribute.MAX_ABSORPTION, overhealKey, OVERHEAL_MAX_ABSORPTION, AttributeModifier.Operation.ADD_NUMBER);
        double currentAbs = player.getAbsorptionAmount();
        double targetAbs = currentAbs > 0 ? Math.min(OVERHEAL_MAX_ABSORPTION, currentAbs * 2.0) : 8.0;
        player.setAbsorptionAmount(targetAbs);

        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 1.0f, 1.3f);
        player.getWorld().spawnParticle(Particle.HEART, player.getLocation().add(0, 1.2, 0), 10, 0.5, 0.5, 0.5, 0);

        handler.runTimer(player, AbilitySlot.ACTIVE_1, 10L, 10L, () -> {
            if (!state.isActive()) return;
            AbilityEffectCommons.particleRing(player, player.getLocation().add(0, 0.15, 0),
                    Particle.DUST_COLOR_TRANSITION, 0.9f, 12, false, AbilityEffectCommons.dustTransition(0xFF4D49, 0xA40020, 1.2f));
        });
    }

    @EventHandler
    public void onPotionEffect(EntityPotionEffectEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!hasThisHeart(player)) return;
        if (event.getNewEffect() == null || !event.getNewEffect().getType().equals(PotionEffectType.ABSORPTION)) return;

        AbilityState state = handler.getState(player.getUniqueId(), AbilitySlot.ACTIVE_1);
        if (!state.isActive()) return;

        PotionEffect incoming = event.getNewEffect();
        int boostedAmp = Math.min(9, (incoming.getAmplifier() + 1) * 2 - 1);
        if (boostedAmp != incoming.getAmplifier()) {
            event.setCancelled(true);
            Bukkit.getScheduler().runTask(handler.getPlugin(), () ->
                    player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, incoming.getDuration(), boostedAmp, incoming.isAmbient(), incoming.hasParticles(), incoming.hasIcon())));
        }
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_2, DRAIN_ARMED_SECONDS, () -> {});
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Heart Drain ist bereits bereit!"));
            return;
        }
        state.setCharges(1);
        player.playSound(player.getLocation(), Sound.ENTITY_ALLAY_AMBIENT_WITH_ITEM, SoundCategory.PLAYERS, 1.0f, 0.8f);
        AbilityEffectCommons.particleRing(player, player.getLocation().add(0, 0.3, 0),
                Particle.DUST_COLOR_TRANSITION, 0.8f, 16, false, AbilityEffectCommons.dustTransition(0xFF4D49, 0xA40020, 1.2f));
    }

    @EventHandler
    public void onMeleeHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)) return;
        if (!(event.getEntity() instanceof Player victim)) return;
        if (!hasThisHeart(attacker) || isTeammate(attacker, victim)) return;

        AbilityState state = handler.getState(attacker.getUniqueId(), AbilitySlot.ACTIVE_2);
        if (!state.isActive() || !state.consumeCharge()) return;

        applyDrain(victim);
        AbilityEffectCommons.particleLine(attacker, victim.getEyeLocation(), attacker.getEyeLocation(),
                Particle.DUST_COLOR_TRANSITION, 0.25, false,
                AbilityEffectCommons.dustTransition(0xFF4D49, 0xA40020, 1.5f));
        victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_WITHER_SHOOT, SoundCategory.PLAYERS, 0.8f, 1.2f);

        handler.cancelTasks(attacker.getUniqueId(), AbilitySlot.ACTIVE_2);
        handler.startDefaultCooldown(attacker, type, AbilitySlot.ACTIVE_2);
    }

    private void applyDrain(Player victim) {
        BukkitTask prev = drainedVictims.remove(victim.getUniqueId());
        if (prev != null) prev.cancel();

        applyTransientModifier(victim, Attribute.MAX_HEALTH, drainKey, DRAIN_PENALTY_HEALTH, AttributeModifier.Operation.ADD_NUMBER);
        AttributeInstance maxHp = victim.getAttribute(Attribute.MAX_HEALTH);
        if (maxHp != null && victim.getHealth() > maxHp.getValue()) {
            victim.setHealth(maxHp.getValue());
        }

        BukkitTask task = Bukkit.getScheduler().runTaskLater(handler.getPlugin(), () -> restoreDrain(victim), DRAIN_DURATION_TICKS);
        drainedVictims.put(victim.getUniqueId(), task);
    }

    private void restoreDrain(Player victim) {
        BukkitTask task = drainedVictims.remove(victim.getUniqueId());
        if (task != null) task.cancel();
        removeModifier(victim, Attribute.MAX_HEALTH, drainKey);
    }

    private void cleanupOverheal(Player player) {
        removeModifier(player, Attribute.MAX_ABSORPTION, overhealKey);
        AttributeInstance maxAbs = player.getAttribute(Attribute.MAX_ABSORPTION);
        double cap = maxAbs != null ? maxAbs.getValue() : 0.0;
        if (player.getAbsorptionAmount() > cap) {
            player.setAbsorptionAmount(cap);
        }
    }

    @EventHandler
    public void onVictimQuit(PlayerQuitEvent event) {
        restoreDrain(event.getPlayer());
    }

    @Override
    public void onCleanup(Player player, AbilitySlot slot, AbilityState state) {
        if (slot == AbilitySlot.ACTIVE_1) {
            cleanupOverheal(player);
        }
    }

    @Override
    public void onDisable() {
        for (UUID uuid : new java.util.ArrayList<>(drainedVictims.keySet())) {
            BukkitTask task = drainedVictims.remove(uuid);
            if (task != null) task.cancel();
            Player victim = Bukkit.getPlayer(uuid);
            if (victim != null && victim.isOnline()) {
                removeModifier(victim, Attribute.MAX_HEALTH, drainKey);
            }
        }
        drainedVictims.clear();
    }
}
