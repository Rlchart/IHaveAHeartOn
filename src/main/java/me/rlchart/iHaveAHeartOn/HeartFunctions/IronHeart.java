package me.rlchart.iHaveAHeartOn.HeartFunctions;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.vector.vecdelta.LinearVecDelta;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRelativeMove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class IronHeart extends HeartBase {

    private static final double MAGNET_RANGE = 16.0;
    private static final double MAGNET_MAX_TETHER_RANGE = 32.0;
    private static final int MAGNET_PULSES = 4;
    private static final long MAGNET_PULSE_INTERVAL_TICKS = 11L;

    private static final int ANVIL_RAIN_RADIUS = 7;
    private static final int ANVIL_SPAWN_HEIGHT = 10;
    private static final int ANVIL_CYCLES = 5;
    private static final int WAVE_STEP_TICKS = 3;
    private static final double ANVIL_VIEW_DISTANCE_SQ = 64.0 * 64.0;
    private static final double ANVIL_GRAVITY = 0.04;
    private static final double ANVIL_DRAG = 0.98;
    private static final double ANVIL_DAMAGE_PER_BLOCK = 2.0;
    private static final double ANVIL_MAX_DAMAGE = 40.0;
    private static final int MAX_LANDING_SOUNDS_PER_TICK = 5;
    private static final BlockData ANVIL_BLOCK_DATA = Bukkit.createBlockData(Material.ANVIL);
    private static final List<List<int[]>> WAVE_RINGS = buildWaveRings();

    private final Map<UUID, AnvilRainSession> activeRains = new HashMap<>();

    private static List<List<int[]>> buildWaveRings() {
        List<List<int[]>> rings = new ArrayList<>(ANVIL_RAIN_RADIUS + 1);
        for (int r = 0; r <= ANVIL_RAIN_RADIUS; r++) {
            rings.add(new ArrayList<>());
        }
        int radiusSq = ANVIL_RAIN_RADIUS * ANVIL_RAIN_RADIUS;
        for (int dx = -ANVIL_RAIN_RADIUS; dx <= ANVIL_RAIN_RADIUS; dx++) {
            for (int dz = -ANVIL_RAIN_RADIUS; dz <= ANVIL_RAIN_RADIUS; dz++) {
                if (dx * dx + dz * dz <= radiusSq) {
                    int ring = Math.min(ANVIL_RAIN_RADIUS, (int) Math.round(Math.hypot(dx, dz)));
                    rings.get(ring).add(new int[]{dx, dz});
                }
            }
        }
        return rings;
    }

    public IronHeart(AbilityHandler handler) {
        super(handler, HeartTypes.IRON_HEART);
    }

    @EventHandler
    public void onBlockDrop(BlockDropItemEvent event) {
        Player player = event.getPlayer();
        if (!hasThisHeart(player)) return;

        ItemStack tool = player.getInventory().getItemInMainHand();
        if (tool.containsEnchantment(Enchantment.SILK_TOUCH)) return;

        boolean smeltedAny = false;
        for (Item itemEntity : event.getItems()) {
            ItemStack stack = itemEntity.getItemStack();
            Material smelted = switch (stack.getType()) {
                case RAW_IRON -> Material.IRON_INGOT;
                case RAW_GOLD -> Material.GOLD_INGOT;
                case RAW_COPPER -> Material.COPPER_INGOT;
                case ANCIENT_DEBRIS -> Material.NETHERITE_SCRAP;
                default -> null;
            };
            if (smelted != null) {
                itemEntity.setItemStack(new ItemStack(smelted, stack.getAmount()));
                smeltedAny = true;
            }
        }
        if (smeltedAny) {
            event.getBlock().getWorld().spawnParticle(Particle.FLAME, event.getBlock().getLocation().add(0.5, 0.5, 0.5), 6, 0.2, 0.2, 0.2, 0.01);
        }
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        if (!Bukkit.getPluginManager().isPluginEnabled("packetevents")
                || PacketEvents.getAPI() == null
                || !PacketEvents.getAPI().isInitialized()) {
            player.sendMessage(MessageProviders.ErrorMessage("PacketEvents ist nicht verfügbar!"));
            return;
        }

        AnvilRainSession previous = activeRains.remove(player.getUniqueId());
        if (previous != null) {
            destroySession(previous);
        }

        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_1);

        Location origin = AbilityEffectCommons.snapToGround(player.getLocation()).getBlock().getLocation();
        World world = origin.getWorld();
        if (world == null) return;

        world.playSound(player.getLocation(), Sound.BLOCK_ANVIL_PLACE, SoundCategory.PLAYERS, 0.8f, 0.9f);

        AnvilRainSession session = new AnvilRainSession(
                player.getUniqueId(),
                world,
                origin.getBlockX(),
                origin.getBlockY(),
                origin.getBlockZ()
        );
        activeRains.put(player.getUniqueId(), session);

        int totalWaves = ANVIL_CYCLES * WAVE_RINGS.size();
        session.task = handler.runTimer(player, AbilitySlot.ACTIVE_1, 0L, 1L, () -> {
            if (!world.isChunkLoaded(session.originX >> 4, session.originZ >> 4)) {
                activeRains.remove(session.casterId);
                destroySession(session);
                return;
            }

            List<Player> viewers = collectViewers(world, session.originX + 0.5, session.originY, session.originZ + 0.5);
            for (Player viewer : viewers) {
                session.viewerIds.add(viewer.getUniqueId());
            }

            if (session.nextWaveIndex < totalWaves && session.tickCounter % WAVE_STEP_TICKS == 0) {
                int ringIndex = session.nextWaveIndex % WAVE_RINGS.size();
                session.nextWaveIndex++;
                spawnWaveRing(session, ringIndex, viewers);
            }

            tickAnvils(session, viewers);
            session.tickCounter++;

            if (session.nextWaveIndex >= totalWaves && session.activeAnvils.isEmpty()) {
                activeRains.remove(session.casterId);
                if (session.task != null) {
                    session.task.cancel();
                }
            }
        });
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        Player target = getTargetPlayer(player, MAGNET_RANGE);
        if (target == null) {
            player.sendMessage(MessageProviders.ErrorMessage("Kein Spieler im Visier!"));
            return;
        }

        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_2);

        final int[] tetherTicks = {0};
        final long maxTetherTicks = (MAGNET_PULSES - 1) * MAGNET_PULSE_INTERVAL_TICKS + 4L;
        final BukkitTask[] tetherTask = new BukkitTask[1];
        tetherTask[0] = handler.runTimer(player, AbilitySlot.ACTIVE_2, 0L, 2L, () -> {
            tetherTicks[0] += 2;
            if (tetherTicks[0] > maxTetherTicks
                    || !isMagnetTargetValid(player, target)
                    || player.getLocation().distanceSquared(target.getLocation()) > MAGNET_MAX_TETHER_RANGE * MAGNET_MAX_TETHER_RANGE) {
                if (tetherTask[0] != null) {
                    tetherTask[0].cancel();
                }
                return;
            }
            AbilityEffectCommons.particleLine(player, player.getEyeLocation(), target.getEyeLocation(),
                    Particle.DUST, 0.45, false, AbilityEffectCommons.dust(0x78909C, 0.9f));
        });

        for (int step = 0; step < MAGNET_PULSES; step++) {
            final boolean push = (step % 2 == 0);
            handler.runLater(player, AbilitySlot.ACTIVE_2, step * MAGNET_PULSE_INTERVAL_TICKS, () -> {
                if (!isMagnetTargetValid(player, target)) return;

                Vector dir = target.getLocation().toVector().subtract(player.getLocation().toVector()).setY(0);
                double dist = dir.length();
                if (dist > MAGNET_MAX_TETHER_RANGE) return;

                if (dist < 1e-4) {
                    dir = player.getLocation().getDirection().setY(0);
                    if (dir.lengthSquared() < 1e-8) {
                        dir = new Vector(1, 0, 0);
                    }
                }
                dir.normalize();

                double pullSpeed = Math.clamp(dist * 0.22, 0.95, 1.85);
                Vector vel = push
                        ? dir.multiply(1.55).setY(0.42)
                        : dir.multiply(-pullSpeed).setY(0.32);

                target.setVelocity(vel);
                target.damage(2.5, player);

                AbilityEffectCommons.particleLine(player, player.getEyeLocation(), target.getEyeLocation(),
                        Particle.DUST, 0.3, false, AbilityEffectCommons.dust(push ? 0xCFD8DC : 0x546E7A, 1.25f));
                AbilityEffectCommons.particleRing(player, target.getLocation().add(0, 1.0, 0),
                        Particle.DUST, push ? 1.2f : 0.85f, 14, false,
                        AbilityEffectCommons.dust(push ? 0xCFD8DC : 0x78909C, 1.1f));
                target.getWorld().spawnParticle(Particle.CRIT, target.getLocation().add(0, 1.0, 0), 8, 0.3, 0.4, 0.3, 0.15);
                target.getWorld().playSound(target.getLocation(), Sound.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.7f, push ? 1.45f : 0.75f);
                target.getWorld().playSound(target.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 0.45f, push ? 1.6f : 0.7f);
            });
        }
    }

    private boolean isMagnetTargetValid(Player player, Player target) {
        return player.isOnline()
                && target.isOnline()
                && !target.isDead()
                && target.getGameMode() != GameMode.SPECTATOR
                && !SoulHeart.extractedSouls.containsKey(target.getUniqueId())
                && player.getWorld().equals(target.getWorld());
    }

    private List<Player> collectViewers(World world, double cx, double cy, double cz) {
        List<Player> viewers = new ArrayList<>();
        for (Player p : world.getPlayers()) {
            Location loc = p.getLocation();
            double dx = loc.getX() - cx;
            double dy = loc.getY() - cy;
            double dz = loc.getZ() - cz;
            if (dx * dx + dy * dy + dz * dz <= ANVIL_VIEW_DISTANCE_SQ) {
                viewers.add(p);
            }
        }
        return viewers;
    }

    private void spawnWaveRing(AnvilRainSession session, int ringIndex, List<Player> viewers) {
        World world = session.world;
        int maxTopY = Math.min(world.getMaxHeight() - 1, session.originY + ANVIL_SPAWN_HEIGHT);
        int minSearchY = Math.max(world.getMinHeight(), session.originY - 16);
        Map<ClientVersion, Integer> anvilIdsByVersion = new EnumMap<>(ClientVersion.class);

        for (int[] offset : WAVE_RINGS.get(ringIndex)) {
            int bx = session.originX + offset[0];
            int bz = session.originZ + offset[1];

            int spawnBlockY = -1;
            for (int y = maxTopY; y >= session.originY; y--) {
                if (world.getBlockAt(bx, y, bz).isPassable()) {
                    spawnBlockY = y;
                    break;
                }
            }
            if (spawnBlockY < 0) continue;

            double impactY = minSearchY;
            for (int y = spawnBlockY; y >= minSearchY; y--) {
                Block block = world.getBlockAt(bx, y, bz);
                if (!block.isPassable()) {
                    BoundingBox box = block.getBoundingBox();
                    impactY = (box.getVolume() > 0.0 && box.getMaxY() > block.getY())
                            ? box.getMaxY()
                            : block.getY() + 1.0;
                    break;
                }
            }

            double spawnY = spawnBlockY;
            if (spawnY <= impactY) continue;

            int entityId = SpigotReflectionUtil.generateEntityId();
            session.activeAnvils.add(new FallingAnvil(entityId, bx, bz, spawnY, impactY));

            Vector3d spawnPos = new Vector3d(bx + 0.5, spawnY, bz + 0.5);
            for (Player viewer : viewers) {
                int anvilGlobalId = resolveAnvilGlobalId(viewer, anvilIdsByVersion);
                WrapperPlayServerSpawnEntity spawnPacket = new WrapperPlayServerSpawnEntity(
                        entityId,
                        Optional.of(UUID.randomUUID()),
                        EntityTypes.FALLING_BLOCK,
                        spawnPos,
                        0f,
                        0f,
                        0f,
                        anvilGlobalId,
                        Optional.of(Vector3d.zero())
                );
                PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, spawnPacket);
            }
        }
    }

    private int resolveAnvilGlobalId(Player viewer, Map<ClientVersion, Integer> cache) {
        ClientVersion cv = PacketEvents.getAPI().getPlayerManager().getClientVersion(viewer);
        if (cv == null) {
            cv = PacketEvents.getAPI().getServerManager().getVersion().toClientVersion();
        }
        return cache.computeIfAbsent(cv, v -> WrappedBlockState.getDefaultState(v, StateTypes.ANVIL).getGlobalId());
    }

    private void tickAnvils(AnvilRainSession session, List<Player> viewers) {
        if (session.activeAnvils.isEmpty()) return;

        World world = session.world;
        Player caster = Bukkit.getPlayer(session.casterId);
        List<Integer> destroyedIds = new ArrayList<>();
        int landingSoundsThisTick = 0;

        Iterator<FallingAnvil> iterator = session.activeAnvils.iterator();
        while (iterator.hasNext()) {
            FallingAnvil anvil = iterator.next();
            anvil.vy -= ANVIL_GRAVITY;
            double prevY = anvil.y;
            anvil.y += anvil.vy;
            anvil.vy *= ANVIL_DRAG;

            if (anvil.y <= anvil.impactY) {
                iterator.remove();
                destroyedIds.add(anvil.entityId);

                double fallDistance = anvil.spawnY - anvil.impactY;
                int fallBlocks = (int) Math.ceil(fallDistance - 1.0);
                double damage = fallBlocks > 0
                        ? Math.min(Math.floor(fallBlocks * ANVIL_DAMAGE_PER_BLOCK), ANVIL_MAX_DAMAGE)
                        : 0.0;

                Location impactLoc = new Location(world, anvil.blockX + 0.5, anvil.impactY, anvil.blockZ + 0.5);
                world.spawnParticle(Particle.BLOCK, impactLoc, 4, 0.25, 0.1, 0.25, 0.05, ANVIL_BLOCK_DATA);

                boolean hitAny = false;
                if (damage > 0.0) {
                    BoundingBox box = new BoundingBox(
                            anvil.blockX, anvil.impactY, anvil.blockZ,
                            anvil.blockX + 1.0, anvil.impactY + 1.2, anvil.blockZ + 1.0
                    );
                    for (Entity entity : world.getNearbyEntities(box)) {
                        if (!(entity instanceof LivingEntity living)) continue;
                        if (living.getUniqueId().equals(session.casterId) || living.isDead()) continue;
                        if (living instanceof ArmorStand stand && stand.isMarker()) continue;
                        if (living instanceof Player targetPlayer) {
                            if (targetPlayer.getGameMode() == GameMode.SPECTATOR
                                    || SoulHeart.extractedSouls.containsKey(targetPlayer.getUniqueId())
                                    || (caster != null && isTeammate(caster, targetPlayer))) {
                                continue;
                            }
                        }

                        DamageSource.Builder sourceBuilder = DamageSource.builder(DamageType.FALLING_ANVIL)
                                .withDamageLocation(impactLoc);
                        if (caster != null) {
                            sourceBuilder.withCausingEntity(caster).withDirectEntity(caster);
                        }
                        living.damage(damage, sourceBuilder.build());
                        float pitch = 0.9f + ThreadLocalRandom.current().nextFloat() * 0.2f;
                        world.playSound(impactLoc, Sound.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.85f, pitch);
                        hitAny = true;
                    }
                }

                if (!hitAny && landingSoundsThisTick < MAX_LANDING_SOUNDS_PER_TICK) {
                    float pitch = 0.85f + ThreadLocalRandom.current().nextFloat() * 0.3f;
                    world.playSound(impactLoc, Sound.BLOCK_ANVIL_LAND, SoundCategory.BLOCKS, 0.55f, pitch);
                    landingSoundsThisTick++;
                }
            } else {
                double dy = anvil.y - prevY;
                for (Player viewer : viewers) {
                    WrapperPlayServerEntityRelativeMove movePacket = new WrapperPlayServerEntityRelativeMove(
                            anvil.entityId,
                            new LinearVecDelta(0.0, dy, 0.0),
                            false
                    );
                    PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, movePacket);
                }
            }
        }

        if (!destroyedIds.isEmpty()) {
            sendDestroyPackets(session.viewerIds, destroyedIds);
        }
    }

    private void sendDestroyPackets(Set<UUID> viewerIds, List<Integer> entityIds) {
        if (entityIds.isEmpty() || viewerIds.isEmpty()) return;
        int[] ids = entityIds.stream().mapToInt(Integer::intValue).toArray();
        for (UUID viewerId : viewerIds) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null && viewer.isOnline()) {
                PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, new WrapperPlayServerDestroyEntities(ids));
            }
        }
    }

    private void destroySession(AnvilRainSession session) {
        if (session.task != null) {
            session.task.cancel();
        }
        if (!session.activeAnvils.isEmpty()) {
            List<Integer> remainingIds = new ArrayList<>(session.activeAnvils.size());
            for (FallingAnvil anvil : session.activeAnvils) {
                remainingIds.add(anvil.entityId);
            }
            sendDestroyPackets(session.viewerIds, remainingIds);
            session.activeAnvils.clear();
        }
    }

    @Override
    public void onCleanup(Player player, AbilitySlot slot, AbilityState state) {
        if (slot == AbilitySlot.ACTIVE_1) {
            AnvilRainSession session = activeRains.remove(player.getUniqueId());
            if (session != null) {
                destroySession(session);
            }
        }
    }

    @Override
    public void onDisable() {
        for (AnvilRainSession session : activeRains.values()) {
            destroySession(session);
        }
        activeRains.clear();
    }

    private static final class FallingAnvil {
        final int entityId;
        final int blockX;
        final int blockZ;
        final double spawnY;
        final double impactY;
        double y;
        double vy;

        FallingAnvil(int entityId, int blockX, int blockZ, double spawnY, double impactY) {
            this.entityId = entityId;
            this.blockX = blockX;
            this.blockZ = blockZ;
            this.spawnY = spawnY;
            this.y = spawnY;
            this.impactY = impactY;
            this.vy = 0.0;
        }
    }

    private static final class AnvilRainSession {
        final UUID casterId;
        final World world;
        final int originX;
        final int originY;
        final int originZ;
        final List<FallingAnvil> activeAnvils = new ArrayList<>();
        final Set<UUID> viewerIds = new HashSet<>();
        int tickCounter = 0;
        int nextWaveIndex = 0;
        BukkitTask task;

        AnvilRainSession(UUID casterId, World world, int originX, int originY, int originZ) {
            this.casterId = casterId;
            this.world = world;
            this.originX = originX;
            this.originY = originY;
            this.originZ = originZ;
        }
    }
}
