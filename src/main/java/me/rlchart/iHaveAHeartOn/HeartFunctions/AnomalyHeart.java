package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.Bukkit;
import org.bukkit.Input;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class AnomalyHeart extends HeartBase {

    private static final double REVERSE_RANGE = 14.0;
    private static final double REVERSE_SECONDS = 8.0;
    private static final double MINIATURE_SECONDS = 10.0;

    private final NamespacedKey reverseSpeedKey;
    private final NamespacedKey scaleKey;
    private final Set<UUID> reversedTargets = new HashSet<>();

    public AnomalyHeart(AbilityHandler handler) {
        super(handler, HeartTypes.ANOMALY_HEART);
        this.reverseSpeedKey = key("reverse_speed");
        this.scaleKey = key("miniature_scale");
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        Player target = getTargetPlayer(player, REVERSE_RANGE);
        if (target == null) {
            player.sendMessage(MessageProviders.ErrorMessage("Kein Spieler im Visier!"));
            return;
        }

        reversedTargets.add(target.getUniqueId());
        applyTransientModifier(target, Attribute.MOVEMENT_SPEED, reverseSpeedKey, -1.0, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_ENDERMAN_STARE, SoundCategory.PLAYERS, 0.8f, 1.5f);

        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_1);

        final int[] ticks = {0};
        final int maxTicks = (int) (REVERSE_SECONDS * 20);
        Bukkit.getScheduler().runTaskTimer(handler.getPlugin(), task -> {
            ticks[0]++;
            if (ticks[0] >= maxTicks || !target.isOnline()) {
                reversedTargets.remove(target.getUniqueId());
                removeModifier(target, Attribute.MOVEMENT_SPEED, reverseSpeedKey);
                task.cancel();
                return;
            }

            Input input = target.getCurrentInput();
            Vector look = target.getLocation().getDirection().setY(0);
            if (look.lengthSquared() < 0.001) look = new Vector(0, 0, 1);
            look.normalize();
            Vector right = new Vector(-look.getZ(), 0, look.getX()).normalize();

            Vector move = new Vector(0, 0, 0);
            if (input.isForward()) move.subtract(look);
            if (input.isBackward()) move.add(look);
            if (input.isRight()) move.subtract(right);
            if (input.isLeft()) move.add(right);

            if (move.lengthSquared() > 0.001) {
                double speed = input.isSprint() ? 0.28 : 0.21;
                move.normalize().multiply(speed);
            }
            move.setY(target.getVelocity().getY());
            target.setVelocity(move);

            if (ticks[0] % 5 == 0) {
                target.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, target.getLocation().add(0, 1.0, 0),
                        4, 0.3, 0.4, 0.3, 0, AbilityEffectCommons.dustTransition(0xFF007F, 0x00FFAA, 1.1f));
            }
        }, 1L, 1L);
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_2, MINIATURE_SECONDS,
                () -> removeModifier(player, Attribute.SCALE, scaleKey));
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Miniature ist bereits aktiv!"));
            return;
        }

        applyTransientModifier(player, Attribute.SCALE, scaleKey, -0.45, AttributeModifier.Operation.ADD_NUMBER);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PUFFER_FISH_BLOW_OUT, SoundCategory.PLAYERS, 1.0f, 1.6f);
        AbilityEffectCommons.particleRing(player, player.getLocation().add(0, 0.2, 0),
                Particle.DUST_COLOR_TRANSITION, 0.8f, 16, false,
                AbilityEffectCommons.dustTransition(0xFF007F, 0x00FFAA, 1.1f));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        reversedTargets.remove(event.getPlayer().getUniqueId());
        removeModifier(event.getPlayer(), Attribute.MOVEMENT_SPEED, reverseSpeedKey);
    }

    @Override
    public void onCleanup(Player player, AbilitySlot slot, AbilityState state) {
        if (slot == AbilitySlot.ACTIVE_2) {
            removeModifier(player, Attribute.SCALE, scaleKey);
        }
    }

    @Override
    public void onDisable() {
        for (UUID uuid : reversedTargets) {
            Player target = Bukkit.getPlayer(uuid);
            if (target != null && target.isOnline()) {
                removeModifier(target, Attribute.MOVEMENT_SPEED, reverseSpeedKey);
            }
        }
        reversedTargets.clear();
    }
}
