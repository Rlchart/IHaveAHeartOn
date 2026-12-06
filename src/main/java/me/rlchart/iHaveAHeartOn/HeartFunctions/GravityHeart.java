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
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class GravityHeart extends HeartBase {

    private static final double EARTH_DURATION_SECONDS = 15.0;
    private static final int EARTH_BLOCKS = 5;
    private static final double CRUSH_RADIUS = 10.0;

    private final Map<UUID, List<BlockDisplay>> orbitingBlocks = new HashMap<>();

    public GravityHeart(AbilityHandler handler) {
        super(handler, HeartTypes.GRAVITY_HEART);
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_1, EARTH_DURATION_SECONDS, () -> {
            handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1);
            clearOrbiting(player.getUniqueId());
        });
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Earth Manipulation ist bereits aktiv!"));
            return;
        }

        state.setCharges(EARTH_BLOCKS);
        Block ground = player.getLocation().subtract(0, 1, 0).getBlock();
        BlockData data = (!ground.isPassable() && !ground.isLiquid())
                ? ground.getBlockData()
                : Bukkit.createBlockData(Material.STONE);

        List<BlockDisplay> list = new ArrayList<>();
        for (int i = 0; i < EARTH_BLOCKS; i++) {
            BlockDisplay bd = player.getWorld().spawn(player.getLocation().add(0, 1.5, 0), BlockDisplay.class, d -> {
                d.setBlock(data);
                d.setTransformation(new Transformation(
                        new Vector3f(-0.25f, -0.25f, -0.25f),
                        new AxisAngle4f(0, 0, 1, 0),
                        new Vector3f(0.5f, 0.5f, 0.5f),
                        new AxisAngle4f(0, 0, 1, 0)
                ));
            });
            list.add(bd);
        }
        orbitingBlocks.put(player.getUniqueId(), list);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_STONE_BREAK, SoundCategory.PLAYERS, 1.0f, 0.8f);

        final double[] angle = {0.0};
        handler.runTimer(player, AbilitySlot.ACTIVE_1, 1L, 1L, () -> {
            if (!state.isActive()) return;
            angle[0] += 0.1;
            List<BlockDisplay> blocks = orbitingBlocks.get(player.getUniqueId());
            if (blocks == null) return;
            for (int i = 0; i < blocks.size(); i++) {
                BlockDisplay d = blocks.get(i);
                if (!d.isValid()) continue;
                double a = angle[0] + (2.0 * Math.PI * i / Math.max(1, blocks.size()));
                Location loc = player.getLocation().add(Math.cos(a) * 1.6, 1.4, Math.sin(a) * 1.6);
                d.teleport(loc);
            }
        });
    }

    @EventHandler
    public void onLeftClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.LEFT_CLICK_AIR && event.getAction() != Action.LEFT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        if (!hasThisHeart(player)) return;

        AbilityState state = handler.getState(player.getUniqueId(), AbilitySlot.ACTIVE_1);
        if (!state.isActive() || !state.consumeCharge()) return;

        List<BlockDisplay> blocks = orbitingBlocks.get(player.getUniqueId());
        BlockData data = Bukkit.createBlockData(Material.STONE);
        if (blocks != null && !blocks.isEmpty()) {
            BlockDisplay removed = blocks.remove(blocks.size() - 1);
            data = removed.getBlock();
            if (removed.isValid()) removed.remove();
        }

        launchBlockProjectile(player, data);

        if (state.getCharges() <= 0) {
            handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1);
            clearOrbiting(player.getUniqueId());
            handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_1);
        }
    }

    private void launchBlockProjectile(Player player, BlockData data) {
        Location start = player.getEyeLocation().add(player.getEyeLocation().getDirection().multiply(0.9));
        Vector vel = player.getEyeLocation().getDirection().normalize().multiply(1.3);

        BlockDisplay proj = player.getWorld().spawn(start, BlockDisplay.class, d -> {
            d.setBlock(data);
            d.setTransformation(new Transformation(
                    new Vector3f(-0.3f, -0.3f, -0.3f),
                    new AxisAngle4f(0, 0, 1, 0),
                    new Vector3f(0.6f, 0.6f, 0.6f),
                    new AxisAngle4f(0, 0, 1, 0)
            ));
        });
        player.getWorld().playSound(start, Sound.ENTITY_IRON_GOLEM_ATTACK, SoundCategory.PLAYERS, 0.8f, 0.8f);

        final int[] ticks = {0};
        final Location current = start.clone();
        Bukkit.getScheduler().runTaskTimer(handler.getPlugin(), task -> {
            if (!proj.isValid() || ticks[0]++ >= 35) {
                if (proj.isValid()) proj.remove();
                task.cancel();
                return;
            }
            vel.setY(vel.getY() - 0.035);
            current.add(vel);
            proj.teleport(current);
            current.getWorld().spawnParticle(Particle.DUST, current, 1, 0, 0, 0, 0,
                    AbilityEffectCommons.dust(0x4527A0, 1.0f));

            List<Player> hit = getNearbyEnemies(current, player, 1.5);
            if (!hit.isEmpty() || !current.getBlock().isPassable()) {
                for (Player enemy : getNearbyEnemies(current, player, 2.5)) {
                    enemy.damage(6.0, player);
                    enemy.setVelocity(vel.clone().normalize().multiply(0.8).setY(0.35));
                }
                current.getWorld().spawnParticle(Particle.BLOCK, current, 16, 0.4, 0.4, 0.4, 0.1, data);
                current.getWorld().playSound(current, Sound.BLOCK_STONE_BREAK, SoundCategory.PLAYERS, 1.0f, 0.7f);
                proj.remove();
                task.cancel();
            }
        }, 1L, 1L);
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        List<Player> enemies = getNearbyEnemies(player, CRUSH_RADIUS);
        if (enemies.isEmpty()) {
            player.sendMessage(MessageProviders.ErrorMessage("Keine Gegner in Reichweite!"));
            return;
        }

        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_2);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 0.9f, 0.6f);

        for (Player enemy : enemies) {
            enemy.setVelocity(new Vector(0, 1.45, 0));
            AbilityEffectCommons.particleRing(player, enemy.getLocation().add(0, 0.2, 0),
                    Particle.DUST, 1.0f, 16, false, AbilityEffectCommons.dust(0x9575CD, 1.2f));
        }

        handler.runLater(player, AbilitySlot.ACTIVE_2, 16L, () -> {
            for (Player enemy : enemies) {
                if (!enemy.isOnline()) continue;
                enemy.setVelocity(new Vector(0, -2.4, 0));
            }
        });

        handler.runLater(player, AbilitySlot.ACTIVE_2, 26L, () -> {
            for (Player enemy : enemies) {
                if (!enemy.isOnline()) continue;
                enemy.damage(7.0, player);
                Location loc = enemy.getLocation();
                loc.getWorld().playSound(loc, Sound.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 1.0f, 0.6f);
                AbilityEffectCommons.particleShockwave(handler.getPlugin(), loc.add(0, 0.15, 0),
                        Particle.DUST, 3.0, 4, 1L, AbilityEffectCommons.dust(0x4527A0, 1.3f));
            }
        });
    }

    private void clearOrbiting(UUID uuid) {
        List<BlockDisplay> list = orbitingBlocks.remove(uuid);
        if (list != null) {
            list.forEach(d -> {
                if (d.isValid()) d.remove();
            });
        }
    }

    @Override
    public void onCleanup(Player player, AbilitySlot slot, AbilityState state) {
        if (slot == AbilitySlot.ACTIVE_1) {
            clearOrbiting(player.getUniqueId());
        }
    }
}
