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
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class GravityHeart extends HeartBase {

    private static final double EARTH_DURATION_SECONDS = 15.0;
    private static final int EARTH_BLOCKS = 5;
    private static final double VOLLEY_EXPLOSION_RADIUS = 5.5;
    private static final double CRUSH_RADIUS = 10.0;

    private final NamespacedKey crushGravityKey;
    private final Map<UUID, List<BlockDisplay>> orbitingBlocks = new HashMap<>();
    private final Set<BlockDisplay> activeProjectiles = new HashSet<>();
    private final Set<UUID> suspendedPlayers = new HashSet<>();
    private final Set<UUID> suspendedMobs = new HashSet<>();
    private boolean suppressingCrushExplosionDamage = false;

    public GravityHeart(AbilityHandler handler) {
        super(handler, HeartTypes.GRAVITY_HEART);
        this.crushGravityKey = key("crush_gravity");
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

        state.setCharges(1);
        Block ground = player.getLocation().subtract(0, 1, 0).getBlock();
        BlockData data = (!ground.isPassable() && !ground.isLiquid())
                ? ground.getBlockData()
                : Bukkit.createBlockData(Material.STONE);

        Location spawnLoc = player.getLocation().clone();
        spawnLoc.setYaw(0.0f);
        spawnLoc.setPitch(0.0f);

        List<BlockDisplay> list = new ArrayList<>();
        for (int i = 0; i < EARTH_BLOCKS; i++) {
            double a0 = (2.0 * Math.PI * i) / EARTH_BLOCKS;
            float ox = (float) (Math.cos(a0) * 1.6) - 0.25f;
            float oz = (float) (Math.sin(a0) * 1.6) - 0.25f;
            BlockDisplay bd = player.getWorld().spawn(spawnLoc, BlockDisplay.class, d -> {
                d.setBlock(data);
                d.setTeleportDuration(1);
                d.setInterpolationDelay(-1);
                d.setTransformation(new Transformation(
                        new Vector3f(ox, -2.2f - 0.25f, oz),
                        new AxisAngle4f(0, 0, 1, 0),
                        new Vector3f(0.5f, 0.5f, 0.5f),
                        new AxisAngle4f(0, 0, 1, 0)
                ));
            });
            player.addPassenger(bd);
            list.add(bd);
        }
        orbitingBlocks.put(player.getUniqueId(), list);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_STONE_BREAK, SoundCategory.PLAYERS, 1.0f, 0.8f);

        final int[] tick = {0};
        final double[] angle = {0.0};
        handler.runTimer(player, AbilitySlot.ACTIVE_1, 1L, 1L, () -> {
            if (!state.isActive() || !player.isOnline()) return;
            int t = tick[0]++;
            angle[0] += 0.1;
            double p = Math.min(1.0, (double) t / 14.0);
            double eased = 1.0 - (1.0 - p) * (1.0 - p);
            float ty = (float) (-2.2 + eased * 1.8);

            if (t <= 14 && t % 3 == 0) {
                Location groundCenter = AbilityEffectCommons.snapToGround(player.getLocation());
                AbilityEffectCommons.particleRing(player, groundCenter.clone().add(0, 0.15, 0),
                        Particle.BLOCK, 1.6f, 12, false, data);
            }

            List<BlockDisplay> blocks = orbitingBlocks.get(player.getUniqueId());
            if (blocks == null) return;
            for (int i = 0; i < blocks.size(); i++) {
                BlockDisplay d = blocks.get(i);
                if (!d.isValid()) continue;
                double a = angle[0] + (2.0 * Math.PI * i / Math.max(1, blocks.size()));
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(1);
                d.setTransformation(new Transformation(
                        new Vector3f((float) (Math.cos(a) * 1.6) - 0.25f, ty - 0.25f, (float) (Math.sin(a) * 1.6) - 0.25f),
                        new AxisAngle4f(0, 0, 1, 0),
                        new Vector3f(0.5f, 0.5f, 0.5f),
                        new AxisAngle4f(0, 0, 1, 0)
                ));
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

        List<BlockDisplay> blocks = orbitingBlocks.remove(player.getUniqueId());
        List<BlockData> dataList = new ArrayList<>();
        if (blocks != null) {
            for (BlockDisplay bd : blocks) {
                dataList.add(bd.getBlock());
                player.removePassenger(bd);
                if (bd.isValid()) bd.remove();
            }
        }
        if (dataList.isEmpty()) {
            dataList.add(Bukkit.createBlockData(Material.STONE));
        }

        handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1);
        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_1);
        launchBlockVolley(player, dataList);
    }

    private void launchBlockVolley(Player player, List<BlockData> dataList) {
        Vector dir = player.getEyeLocation().getDirection().normalize();
        Location start = player.getEyeLocation().add(dir.clone().multiply(1.0));
        Vector vel = dir.clone().multiply(1.45);

        Vector refUp = Math.abs(dir.getY()) > 0.98 ? new Vector(1, 0, 0) : new Vector(0, 1, 0);
        Vector right = dir.clone().crossProduct(refUp).normalize();
        Vector up = right.clone().crossProduct(dir).normalize();

        List<Vector> clusterOffsets = new ArrayList<>(dataList.size());
        List<BlockDisplay> projectiles = new ArrayList<>(dataList.size());
        for (int i = 0; i < dataList.size(); i++) {
            Vector offset;
            if (i == 0) {
                offset = new Vector(0, 0, 0);
            } else {
                double a = (2.0 * Math.PI * (i - 1)) / Math.max(1, dataList.size() - 1);
                offset = right.clone().multiply(Math.cos(a) * 0.55).add(up.clone().multiply(Math.sin(a) * 0.55));
            }
            clusterOffsets.add(offset);
            BlockData data = dataList.get(i);
            BlockDisplay proj = player.getWorld().spawn(start.clone().add(offset), BlockDisplay.class, d -> {
                d.setBlock(data);
                d.setTeleportDuration(1);
                d.setTransformation(new Transformation(
                        new Vector3f(-0.32f, -0.32f, -0.32f),
                        new AxisAngle4f(0, 0, 1, 0),
                        new Vector3f(0.64f, 0.64f, 0.64f),
                        new AxisAngle4f(0, 0, 1, 0)
                ));
            });
            projectiles.add(proj);
            activeProjectiles.add(proj);
        }

        BlockData primaryData = dataList.get(0);
        player.getWorld().playSound(start, Sound.ENTITY_IRON_GOLEM_ATTACK, SoundCategory.PLAYERS, 1.0f, 0.7f);
        player.getWorld().playSound(start, Sound.ENTITY_BREEZE_SHOOT, SoundCategory.PLAYERS, 0.8f, 0.65f);

        final int[] ticks = {0};
        final Location current = start.clone();
        Bukkit.getScheduler().runTaskTimer(handler.getPlugin(), task -> {
            boolean anyValid = false;
            for (BlockDisplay proj : projectiles) {
                if (proj.isValid()) {
                    anyValid = true;
                    break;
                }
            }
            if (!anyValid || ticks[0]++ >= 40) {
                for (BlockDisplay proj : projectiles) {
                    activeProjectiles.remove(proj);
                    if (proj.isValid()) proj.remove();
                }
                task.cancel();
                return;
            }

            vel.setY(vel.getY() - 0.032);
            current.add(vel);
            for (int i = 0; i < projectiles.size(); i++) {
                BlockDisplay proj = projectiles.get(i);
                if (proj.isValid()) {
                    proj.teleport(current.clone().add(clusterOffsets.get(i)));
                }
            }
            current.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, current, 4, 0.35, 0.35, 0.35, 0,
                    AbilityEffectCommons.dustTransition(0x4527A0, 0x9575CD, 1.4f));

            List<LivingEntity> hit = getNearbyEnemyEntities(current, player, 1.8);
            if (!hit.isEmpty() || !current.getBlock().isPassable()) {
                for (LivingEntity enemy : getNearbyEnemyEntities(current, player, VOLLEY_EXPLOSION_RADIUS)) {
                    double dist = Math.min(VOLLEY_EXPLOSION_RADIUS, enemy.getLocation().distance(current));
                    double dmg = 12.0 - 6.0 * (dist / VOLLEY_EXPLOSION_RADIUS);
                    enemy.damage(dmg, player);
                    Vector kb = enemy.getLocation().toVector().subtract(current.toVector()).setY(0);
                    if (kb.lengthSquared() < 1e-4) {
                        kb = vel.clone().setY(0);
                    }
                    if (kb.lengthSquared() > 1e-4) {
                        kb.normalize();
                    }
                    enemy.setVelocity(kb.multiply(1.35).setY(0.65));
                }

                current.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, current, 3, 1.0, 0.6, 1.0, 0);
                current.getWorld().spawnParticle(Particle.BLOCK, current, 40, 1.2, 0.8, 1.2, 0.15, primaryData);
                current.getWorld().spawnParticle(Particle.LARGE_SMOKE, current, 20, 1.2, 0.8, 1.2, 0.08);
                Location shockLoc = AbilityEffectCommons.snapToGround(current).add(0, 0.15, 0);
                AbilityEffectCommons.particleShockwave(handler.getPlugin(), shockLoc,
                        Particle.DUST_COLOR_TRANSITION, VOLLEY_EXPLOSION_RADIUS, 6, 1L,
                        AbilityEffectCommons.dustTransition(0x4527A0, 0x9575CD, 1.6f));
                current.getWorld().playSound(current, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 1.4f, 0.75f);
                current.getWorld().playSound(current, Sound.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 0.7f, 0.55f);
                current.getWorld().playSound(current, Sound.BLOCK_STONE_BREAK, SoundCategory.PLAYERS, 1.2f, 0.6f);

                for (BlockDisplay proj : projectiles) {
                    activeProjectiles.remove(proj);
                    if (proj.isValid()) proj.remove();
                }
                task.cancel();
            }
        }, 1L, 1L);
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        List<LivingEntity> enemies = getNearbyEnemyEntities(player, CRUSH_RADIUS);
        if (enemies.isEmpty()) {
            player.sendMessage(MessageProviders.ErrorMessage("Keine Gegner in Reichweite!"));
            return;
        }

        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_2);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 0.9f, 0.65f);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BREEZE_JUMP, SoundCategory.PLAYERS, 1.0f, 0.6f);

        for (LivingEntity enemy : enemies) {
            enemy.setVelocity(new Vector(0, 2.05, 0));
            Location ringLoc = AbilityEffectCommons.snapToGround(enemy.getLocation()).add(0, 0.15, 0);
            AbilityEffectCommons.particleRing(player, ringLoc,
                    Particle.DUST, 1.1f, 16, false, AbilityEffectCommons.dust(0x9575CD, 1.2f));
        }

        handler.runLater(player, AbilitySlot.ACTIVE_2, 14L, () -> {
            for (LivingEntity enemy : enemies) {
                if (!enemy.isValid() || enemy.isDead()) continue;
                suspendEntity(enemy);
                enemy.getWorld().playSound(enemy.getLocation(), Sound.BLOCK_BEACON_AMBIENT, SoundCategory.PLAYERS, 0.8f, 1.5f);
            }
        });

        for (long t = 14L; t <= 28L; t += 2L) {
            handler.runLater(player, AbilitySlot.ACTIVE_2, t, () -> {
                for (LivingEntity enemy : enemies) {
                    if (!enemy.isValid() || enemy.isDead()) continue;
                    enemy.setVelocity(new Vector(0, 0, 0));
                    AbilityEffectCommons.particleRing(player, enemy.getLocation().add(0, 1.0, 0),
                            Particle.DUST, 0.8f, 12, false, AbilityEffectCommons.dust(0x9575CD, 1.1f));
                }
            });
        }

        handler.runLater(player, AbilitySlot.ACTIVE_2, 30L, () -> {
            Set<UUID> remainingToLand = new HashSet<>();
            for (LivingEntity enemy : enemies) {
                releaseSuspension(enemy);
                if (!enemy.isValid() || enemy.isDead()) continue;
                enemy.setVelocity(new Vector(0, -3.2, 0));
                enemy.getWorld().playSound(enemy.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, SoundCategory.PLAYERS, 1.0f, 0.5f);
                remainingToLand.add(enemy.getUniqueId());
            }

            if (remainingToLand.isEmpty()) return;

            final int[] smashTicks = {0};
            final org.bukkit.scheduler.BukkitTask[] smashTask = new org.bukkit.scheduler.BukkitTask[1];
            smashTask[0] = handler.runTimer(player, AbilitySlot.ACTIVE_2, 1L, 1L, () -> {
                smashTicks[0]++;
                boolean forceLand = smashTicks[0] >= 30;
                var it = remainingToLand.iterator();
                while (it.hasNext()) {
                    Entity entity = Bukkit.getEntity(it.next());
                    if (!(entity instanceof LivingEntity enemy) || !enemy.isValid() || enemy.isDead()) {
                        it.remove();
                        continue;
                    }
                    boolean onGround = enemy.isOnGround() || !enemy.getLocation().subtract(0, 0.5, 0).getBlock().isPassable();
                    if (onGround || forceLand) {
                        it.remove();
                        enemy.setFallDistance(0f);
                        Location impactLoc = AbilityEffectCommons.snapToGround(enemy.getLocation());
                        suppressingCrushExplosionDamage = true;
                        try {
                            impactLoc.getWorld().createExplosion(impactLoc, 2.8f, false, true, player);
                        } finally {
                            suppressingCrushExplosionDamage = false;
                        }
                        enemy.damage(9.0, player);
                        impactLoc.getWorld().playSound(impactLoc, Sound.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 1.1f, 0.55f);
                        AbilityEffectCommons.particleShockwave(handler.getPlugin(), impactLoc.clone().add(0, 0.15, 0),
                                Particle.DUST_COLOR_TRANSITION, 4.0, 5, 1L,
                                AbilityEffectCommons.dustTransition(0x4527A0, 0x9575CD, 1.4f));
                    } else {
                        enemy.setVelocity(new Vector(0, -3.2, 0));
                    }
                }
                if (remainingToLand.isEmpty() && smashTask[0] != null) {
                    smashTask[0].cancel();
                }
            });
        });
    }

    private void suspendEntity(LivingEntity enemy) {
        if (enemy instanceof Player p) {
            applyTransientModifier(p, Attribute.GRAVITY, crushGravityKey, -1.0, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
            suspendedPlayers.add(p.getUniqueId());
        } else {
            enemy.setGravity(false);
            suspendedMobs.add(enemy.getUniqueId());
        }
        enemy.setVelocity(new Vector(0, 0, 0));
    }

    private void releaseSuspension(LivingEntity enemy) {
        if (enemy instanceof Player p) {
            if (suspendedPlayers.remove(p.getUniqueId())) {
                removeModifier(p, Attribute.GRAVITY, crushGravityKey);
            }
        } else if (suspendedMobs.remove(enemy.getUniqueId())) {
            enemy.setGravity(true);
        }
    }

    @EventHandler
    public void onCrushExplosionDamage(EntityDamageEvent event) {
        if (!suppressingCrushExplosionDamage) return;
        if (!(event.getEntity() instanceof Player)) return;
        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
                || cause == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player p = event.getPlayer();
        if (suspendedPlayers.remove(p.getUniqueId())) {
            removeModifier(p, Attribute.GRAVITY, crushGravityKey);
        }
    }

    private void clearOrbiting(UUID uuid) {
        List<BlockDisplay> list = orbitingBlocks.remove(uuid);
        if (list != null) {
            Player owner = Bukkit.getPlayer(uuid);
            list.forEach(d -> {
                if (owner != null) {
                    owner.removePassenger(d);
                }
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

    @Override
    public void onDisable() {
        for (UUID uuid : new ArrayList<>(suspendedPlayers)) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && p.isOnline()) {
                removeModifier(p, Attribute.GRAVITY, crushGravityKey);
            }
        }
        suspendedPlayers.clear();

        for (UUID uuid : new ArrayList<>(suspendedMobs)) {
            Entity e = Bukkit.getEntity(uuid);
            if (e instanceof LivingEntity living && living.isValid()) {
                living.setGravity(true);
            }
        }
        suspendedMobs.clear();

        for (UUID uuid : new ArrayList<>(orbitingBlocks.keySet())) {
            clearOrbiting(uuid);
        }
        orbitingBlocks.clear();

        for (BlockDisplay proj : activeProjectiles) {
            if (proj.isValid()) proj.remove();
        }
        activeProjectiles.clear();
    }
}
