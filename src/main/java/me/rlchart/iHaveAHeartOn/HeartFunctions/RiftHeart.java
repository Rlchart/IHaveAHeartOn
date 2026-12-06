package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class RiftHeart extends HeartBase {

    private static final double BORDER_DURATION_SECONDS = 12.0;
    private static final double BORDER_HALF_SIZE = 4.0;
    private static final long SWAP_MEMORY_MS = 30_000L;

    private record LastHit(UUID targetId, long timestampMs) {}

    private final Map<UUID, Set<UUID>> trappedByCaster = new HashMap<>();
    private final Map<UUID, LastHit> lastHits = new HashMap<>();

    public RiftHeart(AbilityHandler handler) {
        super(handler, HeartTypes.RIFT_HEART);
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        Location center = player.getLocation().clone();
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_1, BORDER_DURATION_SECONDS, () -> {
            handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1);
            releaseBorder(player.getUniqueId());
        });
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Rift Border ist bereits aktiv!"));
            return;
        }

        WorldBorder border = Bukkit.createWorldBorder();
        border.setCenter(center);
        border.setSize(BORDER_HALF_SIZE * 2.0);
        border.setDamageAmount(0.0);
        border.setWarningDistance(0);

        Set<UUID> trapped = new HashSet<>();
        for (Player enemy : getNearbyEnemies(center, player, BORDER_HALF_SIZE * 1.5)) {
            if (Math.abs(enemy.getLocation().getX() - center.getX()) <= BORDER_HALF_SIZE
                    && Math.abs(enemy.getLocation().getZ() - center.getZ()) <= BORDER_HALF_SIZE) {
                enemy.setWorldBorder(border);
                trapped.add(enemy.getUniqueId());
            }
        }
        trappedByCaster.put(player.getUniqueId(), trapped);

        center.getWorld().playSound(center, Sound.BLOCK_END_PORTAL_SPAWN, SoundCategory.PLAYERS, 0.8f, 1.3f);

        handler.runTimer(player, AbilitySlot.ACTIVE_1, 0L, 2L, () -> {
            if (!state.isActive()) return;
            AbilityEffectCommons.particleBoxEdges(center, BORDER_HALF_SIZE, 3.0, Particle.DUST_COLOR_TRANSITION, 0.6,
                    AbilityEffectCommons.dustTransition(0x7B1FA2, 0xEA80FC, 1.2f));

            for (UUID id : trapped) {
                Player victim = Bukkit.getPlayer(id);
                if (victim == null || !victim.isOnline() || !victim.getWorld().equals(center.getWorld())) continue;

                Location vLoc = victim.getLocation();
                double dx = vLoc.getX() - center.getX();
                double dz = vLoc.getZ() - center.getZ();
                double max = BORDER_HALF_SIZE - 0.35;
                if (Math.abs(dx) > max || Math.abs(dz) > max) {
                    double clampedX = center.getX() + Math.max(-max, Math.min(max, dx));
                    double clampedZ = center.getZ() + Math.max(-max, Math.min(max, dz));
                    Location pulled = new Location(center.getWorld(), clampedX, vLoc.getY(), clampedZ, vLoc.getYaw(), vLoc.getPitch());
                    victim.teleport(pulled);
                }
            }
        });
    }

    private void releaseBorder(UUID casterId) {
        Set<UUID> trapped = trappedByCaster.remove(casterId);
        if (trapped == null) return;
        for (UUID id : trapped) {
            Player victim = Bukkit.getPlayer(id);
            if (victim != null && victim.isOnline()) {
                victim.setWorldBorder(null);
            }
        }
    }

    @EventHandler
    public void onHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)) return;
        if (!(event.getEntity() instanceof Player victim)) return;
        if (!hasThisHeart(attacker) || isTeammate(attacker, victim)) return;

        lastHits.put(attacker.getUniqueId(), new LastHit(victim.getUniqueId(), System.currentTimeMillis()));
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        LastHit hit = lastHits.get(player.getUniqueId());
        if (hit == null || System.currentTimeMillis() - hit.timestampMs() > SWAP_MEMORY_MS) {
            player.sendMessage(MessageProviders.ErrorMessage("Kein kürzlich getroffener Gegner!"));
            return;
        }

        Player target = Bukkit.getPlayer(hit.targetId());
        if (target == null || !target.isOnline() || !target.getWorld().equals(player.getWorld())) {
            player.sendMessage(MessageProviders.ErrorMessage("Ziel nicht verfügbar!"));
            return;
        }

        Location locA = player.getLocation().clone();
        Location locB = target.getLocation().clone();

        player.teleport(locB);
        target.teleport(locA);

        AbilityEffectCommons.particleRing(player, locA.add(0, 0.2, 0), Particle.REVERSE_PORTAL, 1.0f, 20, false);
        AbilityEffectCommons.particleRing(player, locB.add(0, 0.2, 0), Particle.REVERSE_PORTAL, 1.0f, 20, false);
        locA.getWorld().playSound(locA, Sound.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1.0f, 1.2f);
        locB.getWorld().playSound(locB, Sound.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1.0f, 1.2f);

        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_2);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        event.getPlayer().setWorldBorder(null);
    }

    @Override
    public void onCleanup(Player player, AbilitySlot slot, AbilityState state) {
        if (slot == AbilitySlot.ACTIVE_1) {
            releaseBorder(player.getUniqueId());
        }
    }
}
