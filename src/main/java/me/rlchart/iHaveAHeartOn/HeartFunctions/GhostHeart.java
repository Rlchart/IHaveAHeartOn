package me.rlchart.iHaveAHeartOn.HeartFunctions;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class GhostHeart extends HeartBase {

    private static final double GHOST_MODE_SECONDS = 10.0;
    private static final double GHOST_VISION_SECONDS = 15.0;
    private static final double VISION_RADIUS = 64.0;
    private static final byte GLOWING_FLAG = 0x40;
    private static final long VISION_UPDATE_PERIOD_TICKS = 2L;

    private final Map<UUID, Map<UUID, Integer>> activeVisionTargets = new HashMap<>();
    private final Map<UUID, Set<Integer>> activeGlowingEntityIds = new ConcurrentHashMap<>();
    private PacketListenerCommon packetListener;

    public GhostHeart(AbilityHandler handler) {
        super(handler, HeartTypes.GHOST_HEART);
        registerPacketListener();
    }

    private boolean isPacketEventsEnabled() {
        return Bukkit.getPluginManager().isPluginEnabled("packetevents");
    }

    private void registerPacketListener() {
        if (!isPacketEventsEnabled()) {
            return;
        }
        this.packetListener = PacketEvents.getAPI().getEventManager().registerListener(
                new PacketListenerAbstract(PacketListenerPriority.NORMAL) {
                    @Override
                    @SuppressWarnings("unchecked")
                    public void onPacketSend(PacketSendEvent event) {
                        if (event.getPacketType() != PacketType.Play.Server.ENTITY_METADATA) {
                            return;
                        }
                        if (event.getUser() == null || event.getUser().getUUID() == null) {
                            return;
                        }
                        Set<Integer> glowingIds = activeGlowingEntityIds.get(event.getUser().getUUID());
                        if (glowingIds == null || glowingIds.isEmpty()) {
                            return;
                        }

                        WrapperPlayServerEntityMetadata wrapper = new WrapperPlayServerEntityMetadata(event);
                        if (!glowingIds.contains(wrapper.getEntityId())) {
                            return;
                        }

                        for (EntityData<?> data : wrapper.getEntityMetadata()) {
                            if (data.getIndex() == 0 && data.getValue() instanceof Byte flags) {
                                if ((flags & GLOWING_FLAG) == 0) {
                                    ((EntityData<Byte>) data).setValue((byte) (flags | GLOWING_FLAG));
                                    event.markForReEncode(true);
                                }
                                break;
                            }
                        }
                    }
                }
        );
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_1, GHOST_MODE_SECONDS, () -> {
            handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1);
            revealPlayer(player);
        });
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Ghost Mode ist bereits aktiv!"));
            return;
        }

        hidePlayer(player);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_VEX_AMBIENT, SoundCategory.PLAYERS, 1.0f, 1.2f);
        AbilityEffectCommons.particleRing(player, player.getLocation().add(0, 0.5, 0), Particle.POOF, 1.0f, 16, false);

        handler.runTimer(player, AbilitySlot.ACTIVE_1, 20L, 20L, () -> {
            if (!state.isActive()) return;
            revealPlayer(player);
            player.getWorld().spawnParticle(Particle.WHITE_SMOKE, player.getLocation().add(0.25, 1.0, 0.25), 20, 0.2, 0.3, 0.2, 0.01);
            handler.runLater(player, AbilitySlot.ACTIVE_1, 4L, () -> {
                if (state.isActive()) {
                    hidePlayer(player);
                }
            });
        });
    }

    private void hidePlayer(Player target) {
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.getUniqueId().equals(target.getUniqueId())) {
                other.hideEntity(handler.getPlugin(), target);
            }
        }
    }

    private void revealPlayer(Player target) {
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.getUniqueId().equals(target.getUniqueId())) {
                other.showEntity(handler.getPlugin(), target);
            }
        }
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!hasThisHeart(player)) return;
        if (handler.getState(player.getUniqueId(), AbilitySlot.ACTIVE_1).isActive()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player joined = event.getPlayer();
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (hasThisHeart(online) && handler.getState(online.getUniqueId(), AbilitySlot.ACTIVE_1).isActive()) {
                joined.hideEntity(handler.getPlugin(), online);
            }
        }
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        if (!isPacketEventsEnabled()) {
            player.sendMessage(MessageProviders.ErrorMessage("PacketEvents ist nicht aktiv!"));
            return;
        }

        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_2, GHOST_VISION_SECONDS, () -> {
            handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_2);
            clearVisionGlow(player);
        });
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Ghost Vision ist bereits aktiv!"));
            return;
        }

        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_AMBIENT, SoundCategory.PLAYERS, 1.0f, 1.6f);
        activeVisionTargets.put(player.getUniqueId(), new HashMap<>());
        activeGlowingEntityIds.put(player.getUniqueId(), ConcurrentHashMap.newKeySet());

        handler.runTimer(player, AbilitySlot.ACTIVE_2, 0L, VISION_UPDATE_PERIOD_TICKS, () -> {
            if (!state.isActive() || !player.isOnline()) return;
            updateVisionGlow(player);
        });
    }

    private void updateVisionGlow(Player viewer) {
        Map<UUID, Integer> glowingTargets = activeVisionTargets.computeIfAbsent(viewer.getUniqueId(), k -> new HashMap<>());
        Set<Integer> glowingIds = activeGlowingEntityIds.computeIfAbsent(viewer.getUniqueId(), k -> ConcurrentHashMap.newKeySet());

        double maxDistSq = VISION_RADIUS * VISION_RADIUS;
        Set<UUID> stillGlowing = new HashSet<>();

        for (Player target : Bukkit.getOnlinePlayers()) {
            if (target.getUniqueId().equals(viewer.getUniqueId())) continue;
            if (target.getGameMode() == GameMode.SPECTATOR) continue;
            if (!viewer.canSee(target)) continue;
            if (!target.getWorld().equals(viewer.getWorld())) continue;
            if (target.getLocation().distanceSquared(viewer.getLocation()) > maxDistSq) continue;

            if (isBehindBlocks(viewer, target)) {
                UUID targetUuid = target.getUniqueId();
                stillGlowing.add(targetUuid);
                if (!glowingTargets.containsKey(targetUuid)) {
                    glowingTargets.put(targetUuid, target.getEntityId());
                    glowingIds.add(target.getEntityId());
                    sendGlowPacket(viewer, target, true);
                }
            }
        }

        Iterator<Map.Entry<UUID, Integer>> iterator = glowingTargets.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Integer> entry = iterator.next();
            if (!stillGlowing.contains(entry.getKey())) {
                iterator.remove();
                glowingIds.remove(entry.getValue());
                Player target = Bukkit.getPlayer(entry.getKey());
                if (target != null && target.isOnline() && target.getWorld().equals(viewer.getWorld())) {
                    sendGlowPacket(viewer, target, false);
                }
            }
        }
    }

    private boolean isBehindBlocks(Player viewer, Player target) {
        Location eye = viewer.getEyeLocation();
        Location targetEye = target.getEyeLocation();
        Location targetCenter = target.getLocation().add(0, target.getHeight() * 0.5, 0);
        return isPointOccluded(eye, targetEye) && isPointOccluded(eye, targetCenter);
    }

    private boolean isPointOccluded(Location from, Location to) {
        Vector delta = to.toVector().subtract(from.toVector());
        double distance = delta.length();
        if (distance < 0.05) {
            return false;
        }
        RayTraceResult hit = from.getWorld().rayTraceBlocks(from, delta.normalize(), distance, FluidCollisionMode.NEVER, true);
        return hit != null && hit.getHitBlock() != null;
    }

    private void sendGlowPacket(Player viewer, Player target, boolean glowing) {
        if (!isPacketEventsEnabled() || !viewer.isOnline()) {
            return;
        }
        byte flags = buildEntityFlags(target, glowing);
        WrapperPlayServerEntityMetadata packet = new WrapperPlayServerEntityMetadata(
                target.getEntityId(),
                Collections.singletonList(new EntityData<>(0, EntityDataTypes.BYTE, flags))
        );
        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, packet);
    }

    private byte buildEntityFlags(Player target, boolean glowing) {
        byte flags = 0;
        if (target.getFireTicks() > 0) flags |= 0x01;
        if (target.isSneaking()) flags |= 0x02;
        if (target.isSprinting()) flags |= 0x08;
        if (target.isSwimming()) flags |= 0x10;
        if (target.isInvisible()) flags |= 0x20;
        if (glowing || target.isGlowing()) flags |= GLOWING_FLAG;
        if (target.isGliding()) flags |= (byte) 0x80;
        return flags;
    }

    private void clearVisionGlow(Player viewer) {
        clearVisionGlow(viewer.getUniqueId());
    }

    private void clearVisionGlow(UUID viewerUuid) {
        Map<UUID, Integer> removed = activeVisionTargets.remove(viewerUuid);
        activeGlowingEntityIds.remove(viewerUuid);
        if (removed != null) {
            Player viewer = Bukkit.getPlayer(viewerUuid);
            if (viewer != null && viewer.isOnline()) {
                for (UUID targetUuid : removed.keySet()) {
                    Player target = Bukkit.getPlayer(targetUuid);
                    if (target != null && target.isOnline() && target.getWorld().equals(viewer.getWorld())) {
                        sendGlowPacket(viewer, target, false);
                    }
                }
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID quittingUuid = event.getPlayer().getUniqueId();
        for (Map.Entry<UUID, Map<UUID, Integer>> entry : activeVisionTargets.entrySet()) {
            Integer removedId = entry.getValue().remove(quittingUuid);
            if (removedId != null) {
                Set<Integer> ids = activeGlowingEntityIds.get(entry.getKey());
                if (ids != null) {
                    ids.remove(removedId);
                }
            }
        }
    }

    @Override
    public void onCleanup(Player player, AbilitySlot slot, AbilityState state) {
        if (slot == AbilitySlot.ACTIVE_1) {
            revealPlayer(player);
        } else if (slot == AbilitySlot.ACTIVE_2) {
            clearVisionGlow(player);
        }
    }

    @Override
    public void onDisable() {
        for (UUID uuid : new ArrayList<>(activeVisionTargets.keySet())) {
            clearVisionGlow(uuid);
        }
        activeGlowingEntityIds.clear();
        if (packetListener != null && isPacketEventsEnabled()) {
            PacketEvents.getAPI().getEventManager().unregisterListener(packetListener);
            packetListener = null;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            revealPlayer(player);
        }
    }
}
