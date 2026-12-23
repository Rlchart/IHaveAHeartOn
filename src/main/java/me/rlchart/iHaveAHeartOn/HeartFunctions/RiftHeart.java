package me.rlchart.iHaveAHeartOn.HeartFunctions;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.component.ComponentTypes;
import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemDyeColor;
import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemModel;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.resources.ResourceLocation;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.DyedItemColor;
import io.papermc.paper.math.BlockPosition;
import io.papermc.paper.math.Position;
import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartManager;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class RiftHeart extends HeartBase {

    private static final double BORDER_DURATION_SECONDS = 12.0;
    private static final int BORDER_SIZE = 8;
    private static final int BORDER_HALF_EXTENT = 4;
    private static final long SWAP_MEMORY_MS = 60_000L;
    private static final BlockData BARRIER_DATA = Material.BARRIER.createBlockData();
    private static final float BORDER_DISPLAY_SCALE = 7.99f;
    private static final Key BORDER_ITEM_MODEL = Key.key("forcefield", "forcefield_cube");
    private static final double[] FIXED_STACK_Y_OFFSETS = {-32.0, -24.0, -16.0, -8.0, 8.0, 16.0, 24.0, 32.0};
    private static final int BARRIER_WALL_HALF_HEIGHT = 8;
    private static final int BARRIER_RECENTER_THRESHOLD = 2;
    private static final Particle.DustOptions BORDER_EDGE_DUST = AbilityEffectCommons.dust(0xFF58D8, 0.85f);
    private static final double BORDER_EDGE_PARTICLE_SPACING = 0.5;
    private static final double BORDER_EDGE_PARTICLE_HALF_HEIGHT = 24.0;
    private static final double BORDER_EDGE_PARTICLE_VIEW_RADIUS_SQ = 64.0 * 64.0;
    private static final Transformation BORDER_DISPLAY_TRANSFORMATION = new Transformation(
            new Vector3f(0f, 0f, 0f),
            new Quaternionf(),
            new Vector3f(BORDER_DISPLAY_SCALE, BORDER_DISPLAY_SCALE, BORDER_DISPLAY_SCALE),
            new Quaternionf()
    );

    private enum BorderVisualMode {
        BLOCKING(0xFF58D8),     // 16734424: Normal / Blockierend
        PASSTHROUGH(0x00FFFF);  // 65535: Passthrough (Ability Owner)

        final int rgb;

        BorderVisualMode(int rgb) {
            this.rgb = rgb;
        }
    }

    private static ItemStack createBorderItem(BorderVisualMode mode) {
        ItemStack item = ItemStack.of(Material.PAPER, 1);
        item.setData(DataComponentTypes.ITEM_MODEL, BORDER_ITEM_MODEL);
        item.setData(DataComponentTypes.DYED_COLOR, DyedItemColor.dyedItemColor(Color.fromRGB(mode.rgb)));
        return item;
    }

    private static BorderVisualMode resolveVisualMode(UUID casterId, UUID viewerId) {
        return casterId.equals(viewerId) ? BorderVisualMode.PASSTHROUGH : BorderVisualMode.BLOCKING;
    }

    private static boolean isPacketEventsEnabled() {
        return Bukkit.getPluginManager().isPluginEnabled("packetevents");
    }

    @SuppressWarnings("deprecation")
    private static int nextEntityId(World world) {
        return Bukkit.getUnsafe().nextEntityId(world);
    }

    private record LastHit(UUID targetId, long timestampMs) {}

    private static final class TrackedProjectile {
        final boolean startedInside;
        double lastX;
        double lastY;
        double lastZ;

        TrackedProjectile(boolean startedInside, double lastX, double lastY, double lastZ) {
            this.startedInside = startedInside;
            this.lastX = lastX;
            this.lastY = lastY;
            this.lastZ = lastZ;
        }
    }

    private static final class ActiveBorder {
        final UUID casterId;
        final World world;
        final int minX;
        final int maxX;
        final int minY;
        final int maxY;
        final int minZ;
        final int maxZ;
        final Location displayCenter;
        final List<int[]> innerWallXZ;
        final List<int[]> outerWallXZ;
        final Set<UUID> trappedMobs = new HashSet<>();
        final Set<UUID> insidePlayers = new HashSet<>();
        final Set<UUID> outsidePlayers = new HashSet<>();
        final Map<UUID, Set<BlockPosition>> sentBarriers = new HashMap<>();
        final Map<UUID, Integer> barrierBandCenterY = new HashMap<>();
        final Map<UUID, TrackedProjectile> trackedProjectiles = new HashMap<>();
        final int[] fixedStackEntityIds;
        final UUID[] fixedStackUuids;
        final Set<UUID> fixedStackViewers = new HashSet<>();
        ItemDisplay borderDisplay;

        ActiveBorder(UUID casterId, World world, int centerX, int minY, int centerZ) {
            this.casterId = casterId;
            this.world = world;
            this.minX = centerX - BORDER_HALF_EXTENT;
            this.maxX = minX + BORDER_SIZE;
            this.minY = minY;
            this.maxY = minY + BORDER_SIZE;
            this.minZ = centerZ - BORDER_HALF_EXTENT;
            this.maxZ = minZ + BORDER_SIZE;
            this.displayCenter = new Location(world, (minX + maxX) / 2.0, minY + (BORDER_SIZE / 2.0), (minZ + maxZ) / 2.0);
            this.innerWallXZ = buildWallRingXZ(minX, maxX - 1, minZ, maxZ - 1);
            this.outerWallXZ = buildWallRingXZ(minX - 1, maxX, minZ - 1, maxZ);
            this.fixedStackEntityIds = new int[FIXED_STACK_Y_OFFSETS.length];
            this.fixedStackUuids = new UUID[FIXED_STACK_Y_OFFSETS.length];
            for (int i = 0; i < FIXED_STACK_Y_OFFSETS.length; i++) {
                this.fixedStackEntityIds[i] = nextEntityId(world);
                this.fixedStackUuids[i] = UUID.randomUUID();
            }
        }

        boolean isBlockInside(BlockPosition pos) {
            return pos.blockX() >= minX && pos.blockX() < maxX
                    && pos.blockZ() >= minZ && pos.blockZ() < maxZ;
        }

        boolean isInsideXZ(double x, double z) {
            return x >= minX && x <= maxX
                    && z >= minZ && z <= maxZ;
        }

        boolean isInside(Location loc) {
            return loc.getWorld() != null
                    && loc.getWorld().equals(world)
                    && isInsideXZ(loc.getX(), loc.getZ());
        }

        boolean isOnInnerWallXZ(int x, int z) {
            return x >= minX && x < maxX && z >= minZ && z < maxZ
                    && (x == minX || x == maxX - 1 || z == minZ || z == maxZ - 1);
        }

        boolean isOnOuterWallXZ(int x, int z) {
            return x >= minX - 1 && x <= maxX && z >= minZ - 1 && z <= maxZ
                    && (x == minX - 1 || x == maxX || z == minZ - 1 || z == maxZ);
        }

        boolean isWithinViewerBand(UUID viewerId, int blockY) {
            Integer centerY = barrierBandCenterY.get(viewerId);
            return centerY != null && Math.abs(blockY - centerY) <= BARRIER_WALL_HALF_HEIGHT;
        }

        private static List<int[]> buildWallRingXZ(int xStart, int xEnd, int zStart, int zEnd) {
            List<int[]> ring = new ArrayList<>();
            for (int x = xStart; x <= xEnd; x++) {
                for (int z = zStart; z <= zEnd; z++) {
                    if (x == xStart || x == xEnd || z == zStart || z == zEnd) {
                        ring.add(new int[]{x, z});
                    }
                }
            }
            return ring;
        }
    }

    private final Map<UUID, ActiveBorder> activeBorders = new HashMap<>();
    private final Map<UUID, LastHit> lastHits = new HashMap<>();
    private final Map<Integer, UUID> displayEntityToCaster = new ConcurrentHashMap<>();
    private Object borderDisplayPacketListener;

    public RiftHeart(AbilityHandler handler) {
        super(handler, HeartTypes.RIFT_HEART);
        for (Player online : Bukkit.getOnlinePlayers()) {
            HeartManager.syncRiftBorderFancy(online);
        }
        if (isPacketEventsEnabled()) {
            ensureBorderDisplayPacketListener();
        }
    }

    private void ensureBorderDisplayPacketListener() {
        if (borderDisplayPacketListener == null && isPacketEventsEnabled()) {
            borderDisplayPacketListener = BorderDisplayPacketBridge.register(displayEntityToCaster);
        }
    }

    private void unregisterBorderDisplayPacketListener() {
        if (borderDisplayPacketListener != null) {
            BorderDisplayPacketBridge.unregister(borderDisplayPacketListener);
            borderDisplayPacketListener = null;
        }
    }

    private static final class BorderDisplayPacketBridge {
        private static final ItemModel FIXED_ITEM_MODEL = new ItemModel(new ResourceLocation("forcefield", "fixed"));
        private static final com.github.retrooper.packetevents.util.Vector3f FIXED_SCALE =
                new com.github.retrooper.packetevents.util.Vector3f(BORDER_DISPLAY_SCALE, (float) BORDER_SIZE, BORDER_DISPLAY_SCALE);
        private static final int DISPLAY_SCALE_METADATA_INDEX = 12;
        private static final com.github.retrooper.packetevents.protocol.item.ItemStack FIXED_BORDER_PE_ITEM =
                com.github.retrooper.packetevents.protocol.item.ItemStack.builder()
                        .type(ItemTypes.PAPER)
                        .amount(1)
                        .component(ComponentTypes.ITEM_MODEL, FIXED_ITEM_MODEL)
                        .build();
        private static final List<EntityData<?>> FIXED_BORDER_DISPLAY_METADATA = List.of(
                new EntityData<>(DISPLAY_SCALE_METADATA_INDEX, EntityDataTypes.VECTOR3F, FIXED_SCALE),
                new EntityData<>(16, EntityDataTypes.INT, (15 << 4) | (15 << 20)),
                new EntityData<>(17, EntityDataTypes.FLOAT, 4.0f),
                new EntityData<>(23, EntityDataTypes.ITEMSTACK, FIXED_BORDER_PE_ITEM),
                new EntityData<>(24, EntityDataTypes.BYTE, (byte) 8)
        );

        static void spawnFixedStack(Player viewer, ActiveBorder border) {
            var pm = PacketEvents.getAPI().getPlayerManager();
            double x = border.displayCenter.getX();
            double baseY = border.displayCenter.getY();
            double z = border.displayCenter.getZ();
            for (int i = 0; i < FIXED_STACK_Y_OFFSETS.length; i++) {
                int entityId = border.fixedStackEntityIds[i];
                pm.sendPacket(viewer, new WrapperPlayServerSpawnEntity(
                        entityId,
                        Optional.of(border.fixedStackUuids[i]),
                        EntityTypes.ITEM_DISPLAY,
                        new Vector3d(x, baseY + FIXED_STACK_Y_OFFSETS[i], z),
                        0f, 0f, 0f, 0,
                        Optional.of(Vector3d.zero())
                ));
                pm.sendPacket(viewer, new WrapperPlayServerEntityMetadata(entityId, FIXED_BORDER_DISPLAY_METADATA));
            }
        }

        static void destroyFixedStack(Player viewer, ActiveBorder border) {
            PacketEvents.getAPI().getPlayerManager().sendPacket(
                    viewer,
                    new WrapperPlayServerDestroyEntities(border.fixedStackEntityIds)
            );
        }

        static PacketListenerCommon register(Map<Integer, UUID> displayEntityToCaster) {
            PacketListenerAbstract listener = new PacketListenerAbstract(PacketListenerPriority.NORMAL) {
                @Override
                public void onPacketSend(PacketSendEvent event) {
                    if (event.getPacketType() != PacketType.Play.Server.ENTITY_METADATA || displayEntityToCaster.isEmpty()) {
                        return;
                    }
                    User user = event.getUser();
                    UUID viewerId = user != null ? user.getUUID() : null;
                    if (viewerId == null) {
                        return;
                    }

                    boolean fixedMode = !HeartManager.isRiftBorderFancy(viewerId);
                    if (!fixedMode && !displayEntityToCaster.containsValue(viewerId)) {
                        return;
                    }

                    WrapperPlayServerEntityMetadata wrapper = new WrapperPlayServerEntityMetadata(event);
                    UUID casterId = displayEntityToCaster.get(wrapper.getEntityId());
                    if (casterId == null) {
                        return;
                    }

                    if (fixedMode) {
                        List<EntityData<?>> current = wrapper.getEntityMetadata();
                        List<EntityData<?>> updated = new ArrayList<>(current.size());
                        boolean modified = false;
                        for (EntityData<?> data : current) {
                            if (data.getType() == EntityDataTypes.ITEMSTACK
                                    && data.getValue() instanceof com.github.retrooper.packetevents.protocol.item.ItemStack peItem) {
                                com.github.retrooper.packetevents.protocol.item.ItemStack copy = peItem.copy();
                                copy.setComponent(ComponentTypes.ITEM_MODEL, FIXED_ITEM_MODEL);
                                copy.unsetComponent(ComponentTypes.DYED_COLOR);
                                updated.add(new EntityData<>(data.getIndex(), EntityDataTypes.ITEMSTACK, copy));
                                modified = true;
                            } else if (data.getIndex() == DISPLAY_SCALE_METADATA_INDEX
                                    && data.getType() == EntityDataTypes.VECTOR3F) {
                                updated.add(new EntityData<>(data.getIndex(), EntityDataTypes.VECTOR3F, FIXED_SCALE));
                                modified = true;
                            } else {
                                updated.add(data);
                            }
                        }

                        if (modified) {
                            wrapper.setEntityMetadata(updated);
                            event.markForReEncode(true);
                        }
                        return;
                    }

                    BorderVisualMode mode = resolveVisualMode(casterId, viewerId);
                    if (mode == BorderVisualMode.BLOCKING) {
                        return;
                    }

                    List<EntityData<?>> current = wrapper.getEntityMetadata();
                    List<EntityData<?>> updated = new ArrayList<>(current.size());
                    boolean modified = false;
                    for (EntityData<?> data : current) {
                        if (data.getType() == EntityDataTypes.ITEMSTACK
                                && data.getValue() instanceof com.github.retrooper.packetevents.protocol.item.ItemStack peItem) {
                            com.github.retrooper.packetevents.protocol.item.ItemStack copy = peItem.copy();
                            copy.setComponent(ComponentTypes.DYED_COLOR, new ItemDyeColor(mode.rgb));
                            updated.add(new EntityData<>(data.getIndex(), EntityDataTypes.ITEMSTACK, copy));
                            modified = true;
                        } else {
                            updated.add(data);
                        }
                    }

                    if (modified) {
                        wrapper.setEntityMetadata(updated);
                        event.markForReEncode(true);
                    }
                }
            };
            return PacketEvents.getAPI().getEventManager().registerListener(listener);
        }

        static void unregister(Object listener) {
            if (listener instanceof PacketListenerCommon common && isPacketEventsEnabled()) {
                PacketEvents.getAPI().getEventManager().unregisterListener(common);
            }
        }
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        Location pLoc = AbilityEffectCommons.snapToGround(player.getLocation());
        World world = pLoc.getWorld();
        if (world == null) return;

        int centerX = (int) Math.round(pLoc.getX());
        int minY = pLoc.getBlockY();
        int centerZ = (int) Math.round(pLoc.getZ());

        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_1, BORDER_DURATION_SECONDS, () -> {
            handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1);
            releaseBorder(player.getUniqueId());
        });
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Rift Border ist bereits aktiv!"));
            return;
        }

        ActiveBorder border = new ActiveBorder(player.getUniqueId(), world, centerX, minY, centerZ);
        spawnBorderDisplay(border);
        activeBorders.put(player.getUniqueId(), border);

        for (LivingEntity enemy : getNearbyEnemyEntities(border.displayCenter, player, BORDER_SIZE * 1.5)) {
            if (!(enemy instanceof Player) && border.isInside(enemy.getLocation())) {
                border.trappedMobs.add(enemy.getUniqueId());
            }
        }

        for (Projectile proj : world.getEntitiesByClass(Projectile.class)) {
            if (proj.getShooter() instanceof Player shooter
                    && !shooter.getUniqueId().equals(border.casterId)
                    && shooter.getGameMode() != GameMode.SPECTATOR) {
                Location projLoc = proj.getLocation();
                border.trackedProjectiles.put(proj.getUniqueId(), new TrackedProjectile(
                        border.isInside(projLoc),
                        projLoc.getX(),
                        projLoc.getY(),
                        projLoc.getZ()
                ));
            }
        }

        for (Player viewer : world.getPlayers()) {
            applyViewerToBorder(viewer, border);
        }

        world.playSound(border.displayCenter, Sound.BLOCK_END_PORTAL_SPAWN, SoundCategory.PLAYERS, 0.8f, 1.3f);

        int[] tick = {0};
        handler.runTimer(player, AbilitySlot.ACTIVE_1, 0L, 1L, () -> {
            if (!state.isActive()) return;

            int currentTick = tick[0]++;
            if (currentTick % 4 == 0) {
                spawnBorderEdgeParticles(border);
            }
            updateDynamicBarriers(border, currentTick % 2 == 0);
            tickTrackedProjectiles(border);

            for (UUID id : border.trappedMobs) {
                Entity victim = Bukkit.getEntity(id);
                if (victim == null || !victim.isValid() || victim.isDead() || !victim.getWorld().equals(border.world)) {
                    continue;
                }
                Location vLoc = victim.getLocation();
                double minClampX = border.minX + 0.4;
                double maxClampX = border.maxX - 0.4;
                double minClampZ = border.minZ + 0.4;
                double maxClampZ = border.maxZ - 0.4;
                if (vLoc.getX() < minClampX || vLoc.getX() > maxClampX
                        || vLoc.getZ() < minClampZ || vLoc.getZ() > maxClampZ) {
                    double clampedX = Math.max(minClampX, Math.min(maxClampX, vLoc.getX()));
                    double clampedZ = Math.max(minClampZ, Math.min(maxClampZ, vLoc.getZ()));
                    victim.teleport(new Location(border.world, clampedX, vLoc.getY(), clampedZ, vLoc.getYaw(), vLoc.getPitch()));
                }
            }

            for (UUID id : new ArrayList<>(border.insidePlayers)) {
                Player victim = Bukkit.getPlayer(id);
                if (victim == null || !victim.isOnline() || victim.isDead()
                        || !victim.getWorld().equals(border.world)
                        || victim.getGameMode() == GameMode.SPECTATOR) {
                    continue;
                }
                Location vLoc = victim.getLocation();
                double x = vLoc.getX();
                double z = vLoc.getZ();
                if (x < border.minX - 0.1 || x > border.maxX + 0.1
                        || z < border.minZ - 0.1 || z > border.maxZ + 0.1) {
                    double clampedX = Math.max(border.minX + 0.5, Math.min(border.maxX - 0.5, x));
                    double clampedZ = Math.max(border.minZ + 0.5, Math.min(border.maxZ - 0.5, z));
                    victim.teleport(new Location(border.world, clampedX, vLoc.getY(), clampedZ, vLoc.getYaw(), vLoc.getPitch()));
                }
            }

            for (UUID id : new ArrayList<>(border.outsidePlayers)) {
                Player outsider = Bukkit.getPlayer(id);
                if (outsider == null || !outsider.isOnline() || outsider.isDead()
                        || !outsider.getWorld().equals(border.world)
                        || outsider.getGameMode() == GameMode.SPECTATOR) {
                    continue;
                }
                Location oLoc = outsider.getLocation();
                double x = oLoc.getX();
                double z = oLoc.getZ();
                if (x > border.minX + 0.05 && x < border.maxX - 0.05
                        && z > border.minZ + 0.05 && z < border.maxZ - 0.05) {
                    double distMinX = x - border.minX;
                    double distMaxX = border.maxX - x;
                    double distMinZ = z - border.minZ;
                    double distMaxZ = border.maxZ - z;
                    double minDist = Math.min(Math.min(distMinX, distMaxX), Math.min(distMinZ, distMaxZ));
                    double pushX = x;
                    double pushZ = z;
                    if (minDist == distMinX) {
                        pushX = border.minX - 0.6;
                    } else if (minDist == distMaxX) {
                        pushX = border.maxX + 0.6;
                    } else if (minDist == distMinZ) {
                        pushZ = border.minZ - 0.6;
                    } else {
                        pushZ = border.maxZ + 0.6;
                    }
                    outsider.teleport(new Location(border.world, pushX, oLoc.getY(), pushZ, oLoc.getYaw(), oLoc.getPitch()));
                }
            }
        });
    }

    private void spawnBorderDisplay(ActiveBorder border) {
        ensureBorderDisplayPacketListener();
        border.borderDisplay = border.world.spawn(border.displayCenter, ItemDisplay.class, display -> {
            displayEntityToCaster.put(display.getEntityId(), border.casterId);
            display.setItemStack(createBorderItem(BorderVisualMode.BLOCKING));
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            display.setTransformation(BORDER_DISPLAY_TRANSFORMATION);
            display.setBrightness(new Display.Brightness(15, 15));
            display.setViewRange(4.0f);
            display.setPersistent(false);
        });
    }

    private void spawnBorderEdgeParticles(ActiveBorder border) {
        World world = border.world;
        double minX = border.minX;
        double maxX = border.maxX;
        double minZ = border.minZ;
        double maxZ = border.maxZ;
        double eps = 1e-6;
        double worldMinY = world.getMinHeight();
        double worldMaxY = world.getMaxHeight();
        double centerX = border.displayCenter.getX();
        double centerZ = border.displayCenter.getZ();

        for (Player viewer : world.getPlayers()) {
            if (!viewer.isOnline()) continue;
            Location vLoc = viewer.getLocation();
            double dx = vLoc.getX() - centerX;
            double dz = vLoc.getZ() - centerZ;
            if (dx * dx + dz * dz > BORDER_EDGE_PARTICLE_VIEW_RADIUS_SQ) continue;

            double centerY = vLoc.getY();
            double startY = Math.max(
                    worldMinY,
                    Math.floor((centerY - BORDER_EDGE_PARTICLE_HALF_HEIGHT) / BORDER_EDGE_PARTICLE_SPACING) * BORDER_EDGE_PARTICLE_SPACING
            );
            double endY = Math.min(worldMaxY, centerY + BORDER_EDGE_PARTICLE_HALF_HEIGHT);
            for (double y = startY; y <= endY + eps; y += BORDER_EDGE_PARTICLE_SPACING) {
                viewer.spawnParticle(Particle.DUST, minX, y, minZ, 1, 0, 0, 0, 0, BORDER_EDGE_DUST);
                viewer.spawnParticle(Particle.DUST, maxX, y, minZ, 1, 0, 0, 0, 0, BORDER_EDGE_DUST);
                viewer.spawnParticle(Particle.DUST, minX, y, maxZ, 1, 0, 0, 0, 0, BORDER_EDGE_DUST);
                viewer.spawnParticle(Particle.DUST, maxX, y, maxZ, 1, 0, 0, 0, 0, BORDER_EDGE_DUST);
            }
        }
    }

    private void updateDynamicBarriers(ActiveBorder border, boolean fillMissingPassable) {
        updateDynamicBarriersForGroup(border, border.insidePlayers, border.outerWallXZ, fillMissingPassable);
        updateDynamicBarriersForGroup(border, border.outsidePlayers, border.innerWallXZ, fillMissingPassable);
    }

    private void updateDynamicBarriersForGroup(ActiveBorder border, Set<UUID> playerIds, List<int[]> wallXZ, boolean fillMissingPassable) {
        if (playerIds.isEmpty()) return;
        for (UUID id : playerIds) {
            Player viewer = Bukkit.getPlayer(id);
            if (viewer == null || !viewer.isOnline() || !viewer.getWorld().equals(border.world)
                    || viewer.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            updateBarrierBandForPlayer(viewer, border, wallXZ, fillMissingPassable);
        }
    }

    private void updateBarrierBandForPlayer(Player viewer, ActiveBorder border, List<int[]> wallXZ, boolean fillMissingPassable) {
        UUID viewerId = viewer.getUniqueId();
        int currentY = viewer.getLocation().getBlockY();
        Integer prevCenter = border.barrierBandCenterY.get(viewerId);
        boolean recenter = prevCenter == null || Math.abs(currentY - prevCenter) >= BARRIER_RECENTER_THRESHOLD;
        if (!recenter && !fillMissingPassable) {
            return;
        }

        int targetCenterY = recenter ? currentY : prevCenter;
        int worldMinY = border.world.getMinHeight();
        int worldMaxY = border.world.getMaxHeight() - 1;
        int bandMinY = Math.max(worldMinY, targetCenterY - BARRIER_WALL_HALF_HEIGHT);
        int bandMaxY = Math.min(worldMaxY, targetCenterY + BARRIER_WALL_HALF_HEIGHT);

        Set<BlockPosition> sent = border.sentBarriers.computeIfAbsent(viewerId, k -> new HashSet<>());
        if (recenter && !sent.isEmpty()) {
            Set<BlockPosition> outOfBand = null;
            Iterator<BlockPosition> it = sent.iterator();
            while (it.hasNext()) {
                BlockPosition pos = it.next();
                if (pos.blockY() < bandMinY || pos.blockY() > bandMaxY) {
                    if (outOfBand == null) outOfBand = new HashSet<>();
                    outOfBand.add(pos);
                    it.remove();
                }
            }
            if (outOfBand != null && !outOfBand.isEmpty()) {
                restoreBlocksWithOverlapCheck(viewer, border, outOfBand);
            }
        }

        Map<BlockPosition, BlockData> toAdd = null;
        for (int[] xz : wallXZ) {
            int x = xz[0];
            int z = xz[1];
            for (int y = bandMinY; y <= bandMaxY; y++) {
                BlockPosition pos = Position.block(x, y, z);
                if (!border.world.getBlockAt(x, y, z).isPassable()) {
                    sent.remove(pos);
                    continue;
                }
                if (sent.contains(pos)) continue;
                if (toAdd == null) toAdd = new HashMap<>();
                toAdd.put(pos, BARRIER_DATA);
                sent.add(pos);
            }
        }
        if (toAdd != null && !toAdd.isEmpty()) {
            viewer.sendMultiBlockChange(toAdd);
        }
        border.barrierBandCenterY.put(viewerId, targetCenterY);
    }

    private void restoreBlocksWithOverlapCheck(Player viewer, ActiveBorder excludedBorder, Set<BlockPosition> positions) {
        if (positions.isEmpty() || !viewer.isOnline() || !viewer.getWorld().equals(excludedBorder.world)) {
            return;
        }
        Map<BlockPosition, BlockData> restore = new HashMap<>(positions.size());
        for (BlockPosition pos : positions) {
            restore.put(pos, excludedBorder.world.getBlockAt(pos.blockX(), pos.blockY(), pos.blockZ()).getBlockData());
        }
        viewer.sendMultiBlockChange(restore);

        Map<BlockPosition, BlockData> reapply = new HashMap<>();
        for (ActiveBorder other : activeBorders.values()) {
            if (other == excludedBorder || !other.world.equals(excludedBorder.world)) continue;
            Set<BlockPosition> otherSent = other.sentBarriers.get(viewer.getUniqueId());
            if (otherSent == null || otherSent.isEmpty()) continue;
            for (BlockPosition pos : positions) {
                if (otherSent.contains(pos) && excludedBorder.world.getBlockAt(pos.blockX(), pos.blockY(), pos.blockZ()).isPassable()) {
                    reapply.put(pos, BARRIER_DATA);
                }
            }
        }
        if (!reapply.isEmpty()) {
            viewer.sendMultiBlockChange(reapply);
        }
    }

    private void clearBarriersForPlayer(Player viewer, ActiveBorder border) {
        border.barrierBandCenterY.remove(viewer.getUniqueId());
        Set<BlockPosition> sent = border.sentBarriers.remove(viewer.getUniqueId());
        if (sent == null || sent.isEmpty()) {
            return;
        }
        restoreBlocksWithOverlapCheck(viewer, border, sent);
    }

    private void spawnFixedStackForPlayer(Player viewer, ActiveBorder border) {
        if (!isPacketEventsEnabled() || !viewer.isOnline() || !border.fixedStackViewers.add(viewer.getUniqueId())) {
            return;
        }
        BorderDisplayPacketBridge.spawnFixedStack(viewer, border);
    }

    private void destroyFixedStackForPlayer(Player viewer, ActiveBorder border) {
        if (!border.fixedStackViewers.remove(viewer.getUniqueId())) {
            return;
        }
        if (!isPacketEventsEnabled() || !viewer.isOnline()) {
            return;
        }
        BorderDisplayPacketBridge.destroyFixedStack(viewer, border);
    }

    private void applyViewerToBorder(Player viewer, ActiveBorder border) {
        if (!HeartManager.isRiftBorderFancy(viewer)) {
            spawnFixedStackForPlayer(viewer, border);
        }

        boolean isCaster = viewer.getUniqueId().equals(border.casterId);
        if (isCaster || viewer.getGameMode() == GameMode.SPECTATOR) {
            return;
        }

        if (border.isInside(viewer.getLocation())) {
            border.outsidePlayers.remove(viewer.getUniqueId());
            border.insidePlayers.add(viewer.getUniqueId());
            updateBarrierBandForPlayer(viewer, border, border.outerWallXZ, true);
        } else {
            border.insidePlayers.remove(viewer.getUniqueId());
            border.outsidePlayers.add(viewer.getUniqueId());
            updateBarrierBandForPlayer(viewer, border, border.innerWallXZ, true);
        }
    }

    private void updatePlayerSide(ActiveBorder border, Player target) {
        if (target.getUniqueId().equals(border.casterId)) return;
        clearBarriersForPlayer(target, border);
        border.insidePlayers.remove(target.getUniqueId());
        border.outsidePlayers.remove(target.getUniqueId());
        if (target.getGameMode() != GameMode.SPECTATOR) {
            if (border.isInside(target.getLocation())) {
                border.insidePlayers.add(target.getUniqueId());
                updateBarrierBandForPlayer(target, border, border.outerWallXZ, true);
            } else {
                border.outsidePlayers.add(target.getUniqueId());
                updateBarrierBandForPlayer(target, border, border.innerWallXZ, true);
            }
        }
    }

    private void releaseBorder(UUID casterId) {
        ActiveBorder border = activeBorders.remove(casterId);
        if (border == null) return;

        if (border.borderDisplay != null) {
            displayEntityToCaster.remove(border.borderDisplay.getEntityId());
            if (border.borderDisplay.isValid()) {
                border.borderDisplay.remove();
            }
        }

        for (UUID viewerId : new ArrayList<>(border.fixedStackViewers)) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null && viewer.isOnline()) {
                destroyFixedStackForPlayer(viewer, border);
            }
        }
        border.fixedStackViewers.clear();

        for (UUID viewerId : new ArrayList<>(border.sentBarriers.keySet())) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null && viewer.isOnline()) {
                clearBarriersForPlayer(viewer, border);
            }
        }
        border.insidePlayers.clear();
        border.outsidePlayers.clear();
        border.sentBarriers.clear();
        border.barrierBandCenterY.clear();
        border.trackedProjectiles.clear();
        border.trappedMobs.clear();
    }

    private static boolean resolveShooterInside(ActiveBorder border, Player shooter, Location fallbackLoc) {
        if (border.insidePlayers.contains(shooter.getUniqueId())) return true;
        if (border.outsidePlayers.contains(shooter.getUniqueId())) return false;
        return border.isInside(fallbackLoc);
    }

    private static double segmentAabbIntersectionT(double x0, double z0, double x1, double z1,
                                                 double minX, double maxX, double minZ, double maxZ) {
        double dx = x1 - x0;
        double dz = z1 - z0;
        double tMin = 0.0;
        double tMax = 1.0;

        if (Math.abs(dx) < 1e-9) {
            if (x0 < minX || x0 > maxX) return -1.0;
        } else {
            double invDx = 1.0 / dx;
            double t1 = (minX - x0) * invDx;
            double t2 = (maxX - x0) * invDx;
            if (t1 > t2) {
                double tmp = t1;
                t1 = t2;
                t2 = tmp;
            }
            tMin = Math.max(tMin, t1);
            tMax = Math.min(tMax, t2);
            if (tMin > tMax) return -1.0;
        }

        if (Math.abs(dz) < 1e-9) {
            if (z0 < minZ || z0 > maxZ) return -1.0;
        } else {
            double invDz = 1.0 / dz;
            double t1 = (minZ - z0) * invDz;
            double t2 = (maxZ - z0) * invDz;
            if (t1 > t2) {
                double tmp = t1;
                t1 = t2;
                t2 = tmp;
            }
            tMin = Math.max(tMin, t1);
            tMax = Math.min(tMax, t2);
            if (tMin > tMax) return -1.0;
        }

        return tMin;
    }

    private static boolean crossedBorderXZ(ActiveBorder border, boolean startedInside,
                                           double prevX, double prevZ, double currX, double currZ) {
        boolean currInside = border.isInsideXZ(currX, currZ);
        if (currInside != startedInside) {
            return true;
        }
        return segmentAabbIntersectionT(prevX, prevZ, currX, currZ, border.minX, border.maxX, border.minZ, border.maxZ) >= 0.0
                && !startedInside;
    }

    private void tickTrackedProjectiles(ActiveBorder border) {
        if (border.trackedProjectiles.isEmpty()) return;
        Iterator<Map.Entry<UUID, TrackedProjectile>> it = border.trackedProjectiles.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, TrackedProjectile> entry = it.next();
            Entity entity = Bukkit.getEntity(entry.getKey());
            if (!(entity instanceof Projectile proj) || !proj.isValid() || proj.isDead() || !proj.getWorld().equals(border.world)) {
                it.remove();
                continue;
            }
            Location loc = proj.getLocation();
            TrackedProjectile tracked = entry.getValue();
            if (crossedBorderXZ(border, tracked.startedInside, tracked.lastX, tracked.lastZ, loc.getX(), loc.getZ())) {
                blockProjectile(border, proj, tracked.startedInside, tracked.lastX, tracked.lastY, tracked.lastZ);
                it.remove();
                continue;
            }
            tracked.lastX = loc.getX();
            tracked.lastY = loc.getY();
            tracked.lastZ = loc.getZ();
        }
    }

    private void blockProjectile(ActiveBorder border, Projectile proj, boolean startedInside,
                                 double prevX, double prevY, double prevZ) {
        Location curr = proj.getLocation();
        double impactX = Math.max(border.minX, Math.min(border.maxX, (prevX + curr.getX()) * 0.5));
        double impactY = (prevY + curr.getY()) * 0.5;
        double impactZ = Math.max(border.minZ, Math.min(border.maxZ, (prevZ + curr.getZ()) * 0.5));
        Location impactLoc = new Location(border.world, impactX, impactY, impactZ);

        border.world.spawnParticle(Particle.DUST, impactLoc, 6, 0.15, 0.15, 0.15, 0, BORDER_EDGE_DUST);
        border.world.playSound(impactLoc, Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.4f, 1.6f);

        if (proj instanceof Trident) {
            double safeX;
            double safeZ;
            if (startedInside) {
                safeX = Math.max(border.minX + 0.3, Math.min(border.maxX - 0.3, prevX));
                safeZ = Math.max(border.minZ + 0.3, Math.min(border.maxZ - 0.3, prevZ));
            } else {
                double distMinX = Math.abs(prevX - border.minX);
                double distMaxX = Math.abs(border.maxX - prevX);
                double distMinZ = Math.abs(prevZ - border.minZ);
                double distMaxZ = Math.abs(border.maxZ - prevZ);
                double minDist = Math.min(Math.min(distMinX, distMaxX), Math.min(distMinZ, distMaxZ));
                safeX = prevX;
                safeZ = prevZ;
                if (border.isInsideXZ(safeX, safeZ)) {
                    if (minDist == distMinX) safeX = border.minX - 0.3;
                    else if (minDist == distMaxX) safeX = border.maxX + 0.3;
                    else if (minDist == distMinZ) safeZ = border.minZ - 0.3;
                    else safeZ = border.maxZ + 0.3;
                }
            }
            Vector vel = proj.getVelocity();
            proj.teleport(new Location(border.world, safeX, prevY, safeZ, curr.getYaw(), curr.getPitch()));
            proj.setVelocity(new Vector(-vel.getX() * 0.25, Math.min(0.0, vel.getY()), -vel.getZ() * 0.25));
            return;
        }

        if (proj instanceof FishHook) {
            proj.remove();
            return;
        }

        proj.remove();
    }

    @EventHandler
    public void onHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)) return;
        if (!(event.getEntity() instanceof Player victim)) return;
        if (!hasThisHeart(attacker) || isTeammate(attacker, victim)) return;

        lastHits.put(attacker.getUniqueId(), new LastHit(victim.getUniqueId(), System.currentTimeMillis()));
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        UUID deadId = event.getEntity().getUniqueId();
        lastHits.remove(deadId);
        lastHits.values().removeIf(hit -> hit.targetId().equals(deadId));
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        LastHit hit = lastHits.get(player.getUniqueId());
        if (hit == null || System.currentTimeMillis() - hit.timestampMs() > SWAP_MEMORY_MS) {
            if (hit != null) {
                lastHits.remove(player.getUniqueId());
            }
            player.sendMessage(MessageProviders.ErrorMessage("Kein kürzlich getroffener Gegner!"));
            return;
        }

        Player target = Bukkit.getPlayer(hit.targetId());
        if (target == null || !target.isOnline() || target.isDead() || !target.getWorld().equals(player.getWorld())) {
            player.sendMessage(MessageProviders.ErrorMessage("Ziel nicht verfügbar!"));
            return;
        }

        Location locA = player.getLocation().clone();
        Location locB = target.getLocation().clone();

        player.teleport(locB);
        target.teleport(locA);

        for (ActiveBorder border : activeBorders.values()) {
            if (border.world.equals(player.getWorld())) {
                updatePlayerSide(border, target);
            }
        }

        AbilityEffectCommons.particleRing(player, locA.add(0, 0.2, 0), Particle.REVERSE_PORTAL, 1.0f, 20, false);
        AbilityEffectCommons.particleRing(player, locB.add(0, 0.2, 0), Particle.REVERSE_PORTAL, 1.0f, 20, false);
        locA.getWorld().playSound(locA, Sound.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1.0f, 1.2f);
        locB.getWorld().playSound(locB, Sound.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1.0f, 1.2f);

        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_2);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (activeBorders.isEmpty() || event.getClickedBlock() == null) return;
        Player p = event.getPlayer();
        BlockPosition clicked = Position.block(event.getClickedBlock().getLocation());
        for (ActiveBorder border : activeBorders.values()) {
            if (!border.world.equals(p.getWorld())) continue;
            Set<BlockPosition> sent = border.sentBarriers.get(p.getUniqueId());
            if (sent != null && sent.contains(clicked)) {
                Bukkit.getScheduler().runTaskLater(handler.getPlugin(), () -> {
                    if (activeBorders.get(border.casterId) != border || !p.isOnline() || !p.getWorld().equals(border.world)) {
                        return;
                    }
                    Set<BlockPosition> currentSent = border.sentBarriers.get(p.getUniqueId());
                    if (currentSent != null && currentSent.contains(clicked)
                            && border.world.getBlockAt(clicked.blockX(), clicked.blockY(), clicked.blockZ()).isPassable()) {
                        p.sendBlockChange(clicked.toLocation(border.world), BARRIER_DATA);
                    }
                }, 1L);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreakProtect(BlockBreakEvent event) {
        if (activeBorders.isEmpty()) return;
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR) return;
        Block block = event.getBlock();
        BlockPosition pos = Position.block(block.getLocation());
        UUID playerId = player.getUniqueId();

        for (ActiveBorder border : activeBorders.values()) {
            if (!border.world.equals(block.getWorld())) continue;
            if (playerId.equals(border.casterId)) continue;
            if (!border.insidePlayers.contains(playerId)) continue;
            if (!border.isBlockInside(pos)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (activeBorders.isEmpty()) return;
        Projectile proj = event.getEntity();
        if (!(proj.getShooter() instanceof Player shooter)) return;
        if (shooter.getGameMode() == GameMode.SPECTATOR) return;

        World world = proj.getWorld();
        Location projLoc = proj.getLocation();
        Location shooterLoc = shooter.getLocation();
        for (ActiveBorder border : activeBorders.values()) {
            if (!border.world.equals(world) || shooter.getUniqueId().equals(border.casterId)) continue;
            boolean shooterInside = resolveShooterInside(border, shooter, shooterLoc);
            if (border.isInside(projLoc) != shooterInside) {
                if (proj instanceof Trident) {
                    blockProjectile(border, proj, shooterInside, shooterLoc.getX(), shooterLoc.getY() + 1.0, shooterLoc.getZ());
                } else {
                    event.setCancelled(true);
                    border.world.spawnParticle(Particle.DUST, projLoc, 6, 0.15, 0.15, 0.15, 0, BORDER_EDGE_DUST);
                    border.world.playSound(projLoc, Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.4f, 1.6f);
                }
                return;
            }
            border.trackedProjectiles.put(proj.getUniqueId(), new TrackedProjectile(
                    shooterInside, projLoc.getX(), projLoc.getY(), projLoc.getZ()
            ));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        if (activeBorders.isEmpty()) return;
        Projectile proj = event.getEntity();
        if (!(proj.getShooter() instanceof Player shooter)) return;
        if (shooter.getGameMode() == GameMode.SPECTATOR) return;

        World world = proj.getWorld();
        Location hitLoc = event.getHitEntity() != null
                ? event.getHitEntity().getLocation()
                : (event.getHitBlock() != null ? event.getHitBlock().getLocation().toCenterLocation() : proj.getLocation());

        for (ActiveBorder border : activeBorders.values()) {
            if (!border.world.equals(world) || shooter.getUniqueId().equals(border.casterId)) continue;
            TrackedProjectile tracked = border.trackedProjectiles.get(proj.getUniqueId());
            boolean startedInside = tracked != null
                    ? tracked.startedInside
                    : resolveShooterInside(border, shooter, shooter.getLocation());
            double prevX = tracked != null ? tracked.lastX : proj.getLocation().getX();
            double prevY = tracked != null ? tracked.lastY : proj.getLocation().getY();
            double prevZ = tracked != null ? tracked.lastZ : proj.getLocation().getZ();

            if (crossedBorderXZ(border, startedInside, prevX, prevZ, hitLoc.getX(), hitLoc.getZ())) {
                event.setCancelled(true);
                blockProjectile(border, proj, startedInside, prevX, prevY, prevZ);
                border.trackedProjectiles.remove(proj.getUniqueId());
                return;
            }
            border.trackedProjectiles.remove(proj.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        if (activeBorders.isEmpty() || event.getCause() != PlayerTeleportEvent.TeleportCause.ENDER_PEARL) return;
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR) return;
        Location to = event.getTo();
        if (to == null || to.getWorld() == null) return;

        UUID playerId = player.getUniqueId();
        for (ActiveBorder border : activeBorders.values()) {
            if (!border.world.equals(to.getWorld()) || playerId.equals(border.casterId)) continue;
            boolean currentlyInside;
            if (border.insidePlayers.contains(playerId)) {
                currentlyInside = true;
            } else if (border.outsidePlayers.contains(playerId)) {
                currentlyInside = false;
            } else {
                continue;
            }
            if (border.isInside(to) != currentlyInside) {
                event.setCancelled(true);
                return;
            }
        }
    }

    private void scheduleWallBarrierRefresh(World world, BlockPosition pos) {
        scheduleWallBarrierRefresh(world, List.of(pos));
    }

    private void scheduleWallBarrierRefresh(World world, List<BlockPosition> positions) {
        if (activeBorders.isEmpty() || positions.isEmpty()) return;
        int worldMinY = world.getMinHeight();
        int worldMaxY = world.getMaxHeight() - 1;

        for (ActiveBorder border : activeBorders.values()) {
            if (!border.world.equals(world)) continue;
            Set<BlockPosition> candidates = new HashSet<>();
            for (BlockPosition pos : positions) {
                int x = pos.blockX();
                int z = pos.blockZ();
                if (!border.isOnInnerWallXZ(x, z) && !border.isOnOuterWallXZ(x, z)) continue;
                int y = pos.blockY();
                for (int dy = -1; dy <= 1; dy++) {
                    int ny = y + dy;
                    if (ny >= worldMinY && ny <= worldMaxY) {
                        candidates.add(Position.block(x, ny, z));
                    }
                }
            }
            if (candidates.isEmpty()) continue;

            Bukkit.getScheduler().runTaskLater(handler.getPlugin(), () -> {
                if (activeBorders.get(border.casterId) != border) return;
                Map<UUID, Map<BlockPosition, BlockData>> perViewerUpdates = new HashMap<>();
                for (BlockPosition candidate : candidates) {
                    if (!border.world.getBlockAt(candidate.blockX(), candidate.blockY(), candidate.blockZ()).isPassable()) {
                        continue;
                    }
                    boolean inInner = border.isOnInnerWallXZ(candidate.blockX(), candidate.blockZ());
                    boolean inOuter = border.isOnOuterWallXZ(candidate.blockX(), candidate.blockZ());
                    if (inInner) {
                        queueWallBarrierForGroup(border, border.outsidePlayers, candidate, perViewerUpdates);
                    }
                    if (inOuter) {
                        queueWallBarrierForGroup(border, border.insidePlayers, candidate, perViewerUpdates);
                    }
                }
                for (Map.Entry<UUID, Map<BlockPosition, BlockData>> entry : perViewerUpdates.entrySet()) {
                    Player viewer = Bukkit.getPlayer(entry.getKey());
                    if (viewer != null && viewer.isOnline() && viewer.getWorld().equals(border.world)) {
                        viewer.sendMultiBlockChange(entry.getValue());
                    }
                }
            }, 1L);
        }
    }

    private static void queueWallBarrierForGroup(ActiveBorder border, Set<UUID> group, BlockPosition pos,
                                                 Map<UUID, Map<BlockPosition, BlockData>> perViewerUpdates) {
        for (UUID id : group) {
            Player viewer = Bukkit.getPlayer(id);
            if (viewer == null || !viewer.isOnline() || !viewer.getWorld().equals(border.world)
                    || viewer.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            if (!border.isWithinViewerBand(id, pos.blockY())
                    && Math.abs(pos.blockY() - viewer.getLocation().getBlockY()) > BARRIER_WALL_HALF_HEIGHT) {
                continue;
            }
            perViewerUpdates.computeIfAbsent(id, k -> new HashMap<>()).put(pos, BARRIER_DATA);
            border.sentBarriers.computeIfAbsent(id, k -> new HashSet<>()).add(pos);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (activeBorders.isEmpty()) return;
        Block block = event.getBlock();
        scheduleWallBarrierRefresh(block.getWorld(), Position.block(block.getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (activeBorders.isEmpty() || event.getBlockPlaced().isPassable()) return;
        Block block = event.getBlockPlaced();
        BlockPosition pos = Position.block(block.getLocation());
        for (ActiveBorder border : activeBorders.values()) {
            if (!border.world.equals(block.getWorld())) continue;
            if (border.isOnInnerWallXZ(pos.blockX(), pos.blockZ())) {
                for (UUID id : border.outsidePlayers) {
                    Set<BlockPosition> sent = border.sentBarriers.get(id);
                    if (sent != null) sent.remove(pos);
                }
            }
            if (border.isOnOuterWallXZ(pos.blockX(), pos.blockZ())) {
                for (UUID id : border.insidePlayers) {
                    Set<BlockPosition> sent = border.sentBarriers.get(id);
                    if (sent != null) sent.remove(pos);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (activeBorders.isEmpty() || event.blockList().isEmpty()) return;
        List<BlockPosition> positions = new ArrayList<>(event.blockList().size());
        for (Block block : event.blockList()) {
            positions.add(Position.block(block.getLocation()));
        }
        scheduleWallBarrierRefresh(event.getLocation().getWorld(), positions);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (activeBorders.isEmpty() || event.blockList().isEmpty()) return;
        List<BlockPosition> positions = new ArrayList<>(event.blockList().size());
        for (Block block : event.blockList()) {
            positions.add(Position.block(block.getLocation()));
        }
        scheduleWallBarrierRefresh(event.getBlock().getWorld(), positions);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        if (activeBorders.isEmpty()) return;
        Block block = event.getBlock();
        scheduleWallBarrierRefresh(block.getWorld(), Position.block(block.getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBurn(BlockBurnEvent event) {
        if (activeBorders.isEmpty()) return;
        Block block = event.getBlock();
        scheduleWallBarrierRefresh(block.getWorld(), Position.block(block.getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockFade(BlockFadeEvent event) {
        if (activeBorders.isEmpty()) return;
        Block block = event.getBlock();
        scheduleWallBarrierRefresh(block.getWorld(), Position.block(block.getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLeavesDecay(LeavesDecayEvent event) {
        if (activeBorders.isEmpty()) return;
        Block block = event.getBlock();
        scheduleWallBarrierRefresh(block.getWorld(), Position.block(block.getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (activeBorders.isEmpty() || event.getBlocks().isEmpty()) return;
        List<BlockPosition> positions = new ArrayList<>(event.getBlocks().size());
        for (Block block : event.getBlocks()) {
            positions.add(Position.block(block.getLocation()));
        }
        scheduleWallBarrierRefresh(event.getBlock().getWorld(), positions);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (activeBorders.isEmpty() || event.getBlocks().isEmpty()) return;
        List<BlockPosition> positions = new ArrayList<>(event.getBlocks().size());
        for (Block block : event.getBlocks()) {
            positions.add(Position.block(block.getLocation()));
        }
        scheduleWallBarrierRefresh(event.getBlock().getWorld(), positions);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player joined = event.getPlayer();
        HeartManager.syncRiftBorderFancy(joined);
        for (ActiveBorder border : activeBorders.values()) {
            if (border.world.equals(joined.getWorld())) {
                applyViewerToBorder(joined, border);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        if (activeBorders.isEmpty()) return;
        Player player = event.getPlayer();
        GameMode newMode = event.getNewGameMode();
        if (newMode == GameMode.SPECTATOR) {
            for (ActiveBorder border : activeBorders.values()) {
                if (border.world.equals(player.getWorld()) && !player.getUniqueId().equals(border.casterId)) {
                    clearBarriersForPlayer(player, border);
                    border.insidePlayers.remove(player.getUniqueId());
                    border.outsidePlayers.remove(player.getUniqueId());
                }
            }
        } else if (player.getGameMode() == GameMode.SPECTATOR) {
            Bukkit.getScheduler().runTaskLater(handler.getPlugin(), () -> {
                if (!player.isOnline()) return;
                for (ActiveBorder border : activeBorders.values()) {
                    if (border.world.equals(player.getWorld())) {
                        applyViewerToBorder(player, border);
                    }
                }
            }, 1L);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        if (activeBorders.isEmpty()) return;
        Player player = event.getPlayer();
        World respawnWorld = event.getRespawnLocation().getWorld();
        Bukkit.getScheduler().runTaskLater(handler.getPlugin(), () -> {
            if (!player.isOnline()) return;
            UUID id = player.getUniqueId();
            for (ActiveBorder border : activeBorders.values()) {
                if (respawnWorld != null && border.world.equals(respawnWorld)) {
                    updatePlayerSide(border, player);
                } else {
                    border.insidePlayers.remove(id);
                    border.outsidePlayers.remove(id);
                    border.sentBarriers.remove(id);
                    border.barrierBandCenterY.remove(id);
                }
            }
        }, 1L);
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        World from = event.getFrom();
        for (ActiveBorder border : activeBorders.values()) {
            if (border.world.equals(from)) {
                border.insidePlayers.remove(id);
                border.outsidePlayers.remove(id);
                border.sentBarriers.remove(id);
                border.barrierBandCenterY.remove(id);
                border.fixedStackViewers.remove(id);
            }
        }
        for (ActiveBorder border : activeBorders.values()) {
            if (border.world.equals(player.getWorld())) {
                applyViewerToBorder(player, border);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        HeartManager.unloadPlayer(id);
        for (ActiveBorder border : activeBorders.values()) {
            border.insidePlayers.remove(id);
            border.outsidePlayers.remove(id);
            border.sentBarriers.remove(id);
            border.barrierBandCenterY.remove(id);
            border.fixedStackViewers.remove(id);
        }
    }

    @Override
    public void onCleanup(Player player, AbilitySlot slot, AbilityState state) {
        if (slot == AbilitySlot.ACTIVE_1) {
            releaseBorder(player.getUniqueId());
        }
    }

    @Override
    public void onDisable() {
        for (UUID casterId : new ArrayList<>(activeBorders.keySet())) {
            releaseBorder(casterId);
        }
        displayEntityToCaster.clear();
        unregisterBorderDisplayPacketListener();
    }
}
