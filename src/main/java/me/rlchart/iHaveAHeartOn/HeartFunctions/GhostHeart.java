package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class GhostHeart extends HeartBase {

    private static final double GHOST_MODE_SECONDS = 10.0;
    private static final double GHOST_VISION_SECONDS = 15.0;
    private static final double VISION_RADIUS = 64.0;

    private final Map<UUID, Map<UUID, BlockDisplay>> visionDisplays = new HashMap<>();

    public GhostHeart(AbilityHandler handler) {
        super(handler, HeartTypes.GHOST_HEART);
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
        AbilityEffectCommons.particleRing(player, player.getLocation().add(0, 0.5, 0), Particle.CLOUD, 1.0f, 16, false);

        handler.runTimer(player, AbilitySlot.ACTIVE_1, 20L, 20L, () -> {
            if (!state.isActive()) return;
            revealPlayer(player);
            player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation().add(0, 1.0, 0), 6, 0.2, 0.3, 0.2, 0.01);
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
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_2, GHOST_VISION_SECONDS, () -> {
            handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_2);
            clearVisionDisplays(player.getUniqueId());
        });
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Ghost Vision ist bereits aktiv!"));
            return;
        }

        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_AMBIENT, SoundCategory.PLAYERS, 1.0f, 1.6f);
        Map<UUID, BlockDisplay> map = visionDisplays.computeIfAbsent(player.getUniqueId(), k -> new HashMap<>());

        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.getUniqueId().equals(player.getUniqueId())) continue;
            if (!other.getWorld().equals(player.getWorld())) continue;
            if (other.getLocation().distanceSquared(player.getLocation()) > VISION_RADIUS * VISION_RADIUS) continue;

            BlockDisplay display = other.getWorld().spawn(other.getLocation(), BlockDisplay.class, bd -> {
                bd.setBlock(Bukkit.createBlockData(Material.WHITE_STAINED_GLASS));
                bd.setVisibleByDefault(false);
                bd.setGlowing(true);
                bd.setGlowColorOverride(Color.fromRGB(0xECEFF1));
                bd.setTransformation(new Transformation(
                        new Vector3f(-0.275f, 0.0f, -0.275f),
                        new AxisAngle4f(0, 0, 1, 0),
                        new Vector3f(0.55f, 1.75f, 0.55f),
                        new AxisAngle4f(0, 0, 1, 0)
                ));
            });
            player.showEntity(handler.getPlugin(), display);
            map.put(other.getUniqueId(), display);
        }

        handler.runTimer(player, AbilitySlot.ACTIVE_2, 2L, 2L, () -> {
            if (!state.isActive()) return;
            Map<UUID, BlockDisplay> displays = visionDisplays.get(player.getUniqueId());
            if (displays == null) return;

            for (Map.Entry<UUID, BlockDisplay> entry : displays.entrySet()) {
                Player target = Bukkit.getPlayer(entry.getKey());
                BlockDisplay bd = entry.getValue();
                if (target != null && target.isOnline() && bd.isValid() && target.getWorld().equals(bd.getWorld())) {
                    Location loc = target.getLocation();
                    loc.setYaw(0);
                    loc.setPitch(0);
                    bd.teleport(loc);
                }
            }
        });
    }

    private void clearVisionDisplays(UUID uuid) {
        Map<UUID, BlockDisplay> displays = visionDisplays.remove(uuid);
        if (displays != null) {
            displays.values().forEach(d -> {
                if (d.isValid()) d.remove();
            });
        }
    }

    @Override
    public void onCleanup(Player player, AbilitySlot slot, AbilityState state) {
        if (slot == AbilitySlot.ACTIVE_1) {
            revealPlayer(player);
        } else if (slot == AbilitySlot.ACTIVE_2) {
            clearVisionDisplays(player.getUniqueId());
        }
    }
}
