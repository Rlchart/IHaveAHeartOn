package me.rlchart.iHaveAHeartOn.HeartFunctions;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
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
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class FireHeart extends HeartBase {

    private static final double METEOR_SPEED_PER_TICK = 2.7;
    private static final double METEOR_TARGET_RANGE = 60.0;
    private static final double METEOR_SPAWN_HEIGHT = 100.0;
    private static final float METEOR_EXPLOSION_POWER = 5.0f;
    private static final double METEOR_IMPACT_RADIUS = 5.0;
    private static final int MARKER_EXPAND_TICKS = 8;
    private static final double MARKER_CROSS_STEP = 0.35;
    private static final double MARKER_CROSS_ROTATION_SPEED = 0.04;
    private static final double METEOR_CORE_DAMAGE = 16.0;
    private static final double METEOR_EDGE_DAMAGE = 8.0;
    private static final double FIRE_ASPECT_DURATION_SECONDS = 15.0;
    private static final double METEOR_VIEW_DISTANCE_SQ = 256.0 * 256.0;
    private static final Particle.DustOptions IMPACT_RING_EXPAND_DUST = AbilityEffectCommons.dust(0xFF1717, 1.0f);
    private static final Particle.DustOptions IMPACT_RING_DUST = AbilityEffectCommons.dust(0xFF1717, 2.0f);
    private static final Particle.DustOptions IMPACT_CROSS_DUST = AbilityEffectCommons.dust(0xFF7B00, 1.0f);
    private static final Transformation METEOR_START_TRANSFORMATION = new Transformation(
            new Vector3f(-0.75f, -0.75f, -0.75f),
            new AxisAngle4f(0, 0, 1, 0),
            new Vector3f(1.5f, 1.5f, 1.5f),
            new AxisAngle4f(0, 0, 1, 0));
    private static final Transformation FIRE_START_TRANSFORMATION = new Transformation(
            new Vector3f(-0.6875f, -0.62857145f, -0.6875f),
            new AxisAngle4f(0, 0, 1, 0),
            new Vector3f(1.375f, 3.6666665f, 1.375f),
            new AxisAngle4f(0, 0, 1, 0));

    private final Set<ActiveMeteor> activeMeteors = new HashSet<>();
    private boolean suppressingMeteorExplosionDamage = false;

    private static boolean isPacketEventsEnabled() {
        return Bukkit.getPluginManager().isPluginEnabled("packetevents");
    }

    @SuppressWarnings("deprecation")
    private static int nextEntityId(World world) {
        return Bukkit.getUnsafe().nextEntityId(world);
    }

    private static final class ActiveMeteor {
        final World world;
        final Location spawnLoc;
        final boolean packetBased;
        final int meteorEntityId;
        final UUID meteorUuid;
        final int fireEntityId;
        final UUID fireUuid;
        final Set<UUID> viewers = new HashSet<>();
        BlockDisplay fallbackMeteor;
        BlockDisplay fallbackFire;
        boolean destroyed;

        ActiveMeteor(World world, Location spawnLoc, boolean packetBased,
                int meteorEntityId, UUID meteorUuid, int fireEntityId, UUID fireUuid) {
            this.world = world;
            this.spawnLoc = spawnLoc;
            this.packetBased = packetBased;
            this.meteorEntityId = meteorEntityId;
            this.meteorUuid = meteorUuid;
            this.fireEntityId = fireEntityId;
            this.fireUuid = fireUuid;
        }
    }

    private static final class MeteorPacketBridge {
        private static final int INDEX_INTERPOLATION_DELAY = 8;
        private static final int INDEX_INTERPOLATION_DURATION = 9;
        private static final int INDEX_TRANSLATION = 11;
        private static final int INDEX_SCALE = 12;
        private static final int INDEX_BRIGHTNESS = 16;
        private static final int INDEX_VIEW_RANGE = 17;
        private static final int INDEX_BLOCK_STATE = 23;

        private static final int FULL_BRIGHTNESS = (15 << 4) | (15 << 20);
        private static final com.github.retrooper.packetevents.util.Vector3f METEOR_START_TRANSLATION =
                new com.github.retrooper.packetevents.util.Vector3f(-0.75f, -0.75f, -0.75f);
        private static final com.github.retrooper.packetevents.util.Vector3f METEOR_SCALE =
                new com.github.retrooper.packetevents.util.Vector3f(1.5f, 1.5f, 1.5f);
        private static final com.github.retrooper.packetevents.util.Vector3f FIRE_START_TRANSLATION =
                new com.github.retrooper.packetevents.util.Vector3f(-0.6875f, -0.62857145f, -0.6875f);
        private static final com.github.retrooper.packetevents.util.Vector3f FIRE_SCALE =
                new com.github.retrooper.packetevents.util.Vector3f(1.375f, 3.6666665f, 1.375f);

        private static Integer magmaBlockStateId;
        private static Integer fireBlockStateId;

        private static int getMagmaBlockStateId() {
            if (magmaBlockStateId == null) {
                magmaBlockStateId = SpigotConversionUtil.fromBukkitBlockData(
                        Bukkit.createBlockData(Material.MAGMA_BLOCK)).getGlobalId();
            }
            return magmaBlockStateId;
        }

        private static int getFireBlockStateId() {
            if (fireBlockStateId == null) {
                fireBlockStateId = SpigotConversionUtil.fromBukkitBlockData(
                        Bukkit.createBlockData(Material.FIRE)).getGlobalId();
            }
            return fireBlockStateId;
        }

        static void spawnMeteor(Player viewer, ActiveMeteor meteor) {
            var pm = PacketEvents.getAPI().getPlayerManager();
            Vector3d pos = new Vector3d(
                    meteor.spawnLoc.getX(),
                    meteor.spawnLoc.getY(),
                    meteor.spawnLoc.getZ());

            pm.sendPacket(viewer, new WrapperPlayServerSpawnEntity(
                    meteor.meteorEntityId,
                    Optional.of(meteor.meteorUuid),
                    EntityTypes.BLOCK_DISPLAY,
                    pos,
                    0f, 0f, 0f, 0,
                    Optional.of(Vector3d.zero())));
            pm.sendPacket(viewer, new WrapperPlayServerEntityMetadata(
                    meteor.meteorEntityId,
                    List.of(
                            new EntityData<>(INDEX_INTERPOLATION_DELAY, EntityDataTypes.INT, -1),
                            new EntityData<>(INDEX_TRANSLATION, EntityDataTypes.VECTOR3F, METEOR_START_TRANSLATION),
                            new EntityData<>(INDEX_SCALE, EntityDataTypes.VECTOR3F, METEOR_SCALE),
                            new EntityData<>(INDEX_BRIGHTNESS, EntityDataTypes.INT, FULL_BRIGHTNESS),
                            new EntityData<>(INDEX_VIEW_RANGE, EntityDataTypes.FLOAT, 4.0f),
                            new EntityData<>(INDEX_BLOCK_STATE, EntityDataTypes.BLOCK_STATE, getMagmaBlockStateId()))));

            pm.sendPacket(viewer, new WrapperPlayServerSpawnEntity(
                    meteor.fireEntityId,
                    Optional.of(meteor.fireUuid),
                    EntityTypes.BLOCK_DISPLAY,
                    pos,
                    0f, 0f, 0f, 0,
                    Optional.of(Vector3d.zero())));
            pm.sendPacket(viewer, new WrapperPlayServerEntityMetadata(
                    meteor.fireEntityId,
                    List.of(
                            new EntityData<>(INDEX_INTERPOLATION_DELAY, EntityDataTypes.INT, -1),
                            new EntityData<>(INDEX_TRANSLATION, EntityDataTypes.VECTOR3F, FIRE_START_TRANSLATION),
                            new EntityData<>(INDEX_SCALE, EntityDataTypes.VECTOR3F, FIRE_SCALE),
                            new EntityData<>(INDEX_BRIGHTNESS, EntityDataTypes.INT, FULL_BRIGHTNESS),
                            new EntityData<>(INDEX_VIEW_RANGE, EntityDataTypes.FLOAT, 4.0f),
                            new EntityData<>(INDEX_BLOCK_STATE, EntityDataTypes.BLOCK_STATE, getFireBlockStateId()))));
        }

        static void startInterpolation(Player viewer, ActiveMeteor meteor, int flightTicks, float meteorEndY,
                float fireEndY) {
            var pm = PacketEvents.getAPI().getPlayerManager();
            pm.sendPacket(viewer, new WrapperPlayServerEntityMetadata(
                    meteor.meteorEntityId,
                    List.of(
                            new EntityData<>(INDEX_INTERPOLATION_DELAY, EntityDataTypes.INT, 0),
                            new EntityData<>(INDEX_INTERPOLATION_DURATION, EntityDataTypes.INT, flightTicks),
                            new EntityData<>(INDEX_TRANSLATION, EntityDataTypes.VECTOR3F,
                                    new com.github.retrooper.packetevents.util.Vector3f(-0.75f, meteorEndY, -0.75f)))));
            pm.sendPacket(viewer, new WrapperPlayServerEntityMetadata(
                    meteor.fireEntityId,
                    List.of(
                            new EntityData<>(INDEX_INTERPOLATION_DELAY, EntityDataTypes.INT, 0),
                            new EntityData<>(INDEX_INTERPOLATION_DURATION, EntityDataTypes.INT, flightTicks),
                            new EntityData<>(INDEX_TRANSLATION, EntityDataTypes.VECTOR3F,
                                    new com.github.retrooper.packetevents.util.Vector3f(-0.6875f, fireEndY, -0.6875f)))));
        }

        static void destroyMeteor(Player viewer, ActiveMeteor meteor) {
            PacketEvents.getAPI().getPlayerManager().sendPacket(
                    viewer,
                    new WrapperPlayServerDestroyEntities(meteor.meteorEntityId, meteor.fireEntityId));
        }
    }

    public FireHeart(AbilityHandler handler) {
        super(handler, HeartTypes.FIRE_HEART);
    }

    @Override
    public void onEquip(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, PotionEffect.INFINITE_DURATION, 0,
                true, false, true));
    }

    @Override
    public void onUnequip(Player player) {
        player.removePotionEffect(PotionEffectType.FIRE_RESISTANCE);
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        World world = player.getWorld();
        RayTraceResult targetHit = rayTraceFullBlock(
                world,
                player.getEyeLocation(),
                player.getEyeLocation().getDirection(),
                METEOR_TARGET_RANGE);
        if (targetHit == null) {
            player.sendMessage(MessageProviders.ErrorMessage("Kein Block in Reichweite!"));
            return;
        }

        Location clickedPoint = targetHit.getHitPosition().toLocation(world);
        Location spawnLoc = clickedPoint.clone().add(0, METEOR_SPAWN_HEIGHT, 0);
        spawnLoc.setYaw(0.0f);
        spawnLoc.setPitch(0.0f);

        RayTraceResult downHit = world.rayTraceBlocks(
                spawnLoc,
                new Vector(0, -1, 0),
                METEOR_SPAWN_HEIGHT,
                FluidCollisionMode.NEVER,
                true);
        Location impactLoc = (downHit != null) ? downHit.getHitPosition().toLocation(world) : clickedPoint;
        double travelDistance = Math.max(0.0, spawnLoc.getY() - impactLoc.getY());
        int flightTicks = Math.max(1, (int) Math.ceil(travelDistance / METEOR_SPEED_PER_TICK));
        double stepY = travelDistance / flightTicks;

        Transformation endTransformation = new Transformation(
                new Vector3f(-0.75f, (float) (-0.75 - travelDistance), -0.75f),
                new AxisAngle4f(0, 0, 1, 0),
                new Vector3f(1.5f, 1.5f, 1.5f),
                new AxisAngle4f(0, 0, 1, 0));
        Transformation fireEndTransformation = new Transformation(
                new Vector3f(-0.6875f, (float) (-0.62857145 - travelDistance), -0.6875f),
                new AxisAngle4f(0, 0, 1, 0),
                new Vector3f(1.375f, 3.6666665f, 1.375f),
                new AxisAngle4f(0, 0, 1, 0));

        boolean packetBased = isPacketEventsEnabled();
        ActiveMeteor meteor;
        if (packetBased) {
            meteor = new ActiveMeteor(
                    world,
                    spawnLoc.clone(),
                    true,
                    nextEntityId(world),
                    UUID.randomUUID(),
                    nextEntityId(world),
                    UUID.randomUUID());
            for (Player viewer : world.getPlayers()) {
                Location vLoc = viewer.getLocation();
                double dx = vLoc.getX() - spawnLoc.getX();
                double dz = vLoc.getZ() - spawnLoc.getZ();
                if (dx * dx + dz * dz <= METEOR_VIEW_DISTANCE_SQ) {
                    meteor.viewers.add(viewer.getUniqueId());
                    MeteorPacketBridge.spawnMeteor(viewer, meteor);
                }
            }
        } else {
            meteor = new ActiveMeteor(world, spawnLoc.clone(), false, -1, null, -1, null);
            meteor.fallbackMeteor = world.spawn(spawnLoc, BlockDisplay.class, display -> {
                display.setBlock(Bukkit.createBlockData(Material.MAGMA_BLOCK));
                display.setBrightness(new Display.Brightness(15, 15));
                display.setViewRange(4.0f);
                display.setTransformation(METEOR_START_TRANSFORMATION);
                display.setInterpolationDelay(-1);
            });
            meteor.fallbackFire = world.spawn(spawnLoc, BlockDisplay.class, display -> {
                display.setBlock(Bukkit.createBlockData(Material.FIRE));
                display.setBrightness(new Display.Brightness(15, 15));
                display.setViewRange(4.0f);
                display.setTransformation(FIRE_START_TRANSFORMATION);
                display.setInterpolationDelay(-1);
            });
        }
        activeMeteors.add(meteor);

        world.playSound(player.getLocation(), Sound.ENTITY_GHAST_SHOOT, SoundCategory.PLAYERS, 1.0f, 0.6f);
        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_1);

        final int[] ticks = { 0 };
        final Location current = spawnLoc.clone();
        final Location markerCenter = impactLoc.clone().add(0.0, 0.15, 0.0);
        final float meteorEndY = (float) (-0.75 - travelDistance);
        final float fireEndY = (float) (-0.62857145 - travelDistance);
        final BukkitTask[] taskRef = { null };

        taskRef[0] = handler.runTimer(player, AbilitySlot.ACTIVE_1, 2L, 1L, () -> {
            if (meteor.destroyed || (!meteor.packetBased && (meteor.fallbackMeteor == null || !meteor.fallbackMeteor.isValid()))) {
                destroyMeteor(meteor);
                if (taskRef[0] != null)
                    taskRef[0].cancel();
                return;
            }
            if (ticks[0] == 0) {
                if (meteor.packetBased) {
                    Iterator<UUID> it = meteor.viewers.iterator();
                    while (it.hasNext()) {
                        Player viewer = Bukkit.getPlayer(it.next());
                        if (viewer == null || !viewer.isOnline() || !viewer.getWorld().equals(meteor.world)) {
                            it.remove();
                            continue;
                        }
                        MeteorPacketBridge.startInterpolation(viewer, meteor, flightTicks, meteorEndY, fireEndY);
                    }
                } else {
                    meteor.fallbackMeteor.setInterpolationDelay(0);
                    meteor.fallbackMeteor.setInterpolationDuration(flightTicks);
                    meteor.fallbackMeteor.setTransformation(endTransformation);
                    if (meteor.fallbackFire != null && meteor.fallbackFire.isValid()) {
                        meteor.fallbackFire.setInterpolationDelay(0);
                        meteor.fallbackFire.setInterpolationDuration(flightTicks);
                        meteor.fallbackFire.setTransformation(fireEndTransformation);
                    }
                }
            }
            ticks[0]++;
            current.subtract(0, stepY, 0);

            AbilityEffectCommons.particleRing(player, current.clone().add(0.0, 2.0, 0.0),
                    Particle.DUST_COLOR_TRANSITION, 0.5f, 10, false,
                    AbilityEffectCommons.dustTransition(0xffad04, 0xffda64, 3.0f), true);
            AbilityEffectCommons.particleRing(player, current.clone().add(0.0, 4.0, 0.0),
                    Particle.DUST_COLOR_TRANSITION, 1.0f, 5, false,
                    AbilityEffectCommons.dustTransition(0xffad04, 0xc74403, 4.0f), true);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, current, 20, 0.35, 0.7, 0.35, 0,
                    AbilityEffectCommons.dustTransition(0xffda64, 0xffad04, 2.0f), true);
            // world.spawnParticle(Particle.WAX_ON, current, 8, 0.55, 0.8, 0.55, 0.05);
            // world.spawnParticle(Particle.FLAME, current, 6, 0.4, 0.7, 0.4, 0.04);
            // world.spawnParticle(Particle.LARGE_SMOKE, current, 4, 0.4, 0.7, 0.4, 0.03);

            float markerRadius = (float) (METEOR_IMPACT_RADIUS
                    * Math.min(1.0, (double) ticks[0] / MARKER_EXPAND_TICKS));
            int ringPoints = Math.max(12, (int) Math.round(markerRadius * 10));
            Particle.DustOptions ringDust = (ticks[0] < MARKER_EXPAND_TICKS) ? IMPACT_RING_EXPAND_DUST
                    : IMPACT_RING_DUST;
            AbilityEffectCommons.particleRing(player, markerCenter, Particle.DUST, markerRadius, ringPoints, false,
                    ringDust, true);
            spawnRotatingCross(world, markerCenter, markerRadius, ticks[0] * MARKER_CROSS_ROTATION_SPEED,
                    IMPACT_CROSS_DUST);

            boolean hitEntity = !getNearbyEnemyEntities(current, player, 1.6).isEmpty();
            boolean reachedImpact = ticks[0] >= flightTicks;

            if (hitEntity || reachedImpact) {
                Location explosionLoc = reachedImpact ? impactLoc : current;
                destroyMeteor(meteor);
                if (taskRef[0] != null)
                    taskRef[0].cancel();

                suppressingMeteorExplosionDamage = true;
                try {
                    world.createExplosion(explosionLoc, METEOR_EXPLOSION_POWER, true, true, player);
                } finally {
                    suppressingMeteorExplosionDamage = false;
                }
                applyMeteorPlayerDamage(player, explosionLoc);

                Location ringBase = AbilityEffectCommons.snapToGround(explosionLoc);
                AbilityEffectCommons.particleRing(player, ringBase, Particle.FLAME, 2.5f, 28, false, null, true);
                AbilityEffectCommons.particleRing(player, ringBase.clone().add(0, 0.3, 0), Particle.WAX_ON, 3.0f,
                        24, false, null, true);
                AbilityEffectCommons.particleSphere(explosionLoc, Particle.DUST, 2.2, 30,
                        AbilityEffectCommons.dust(0xFF6D00, 1.8f));
                world.spawnParticle(Particle.LAVA, explosionLoc, 16, 1.2, 0.8, 1.2, 0.05, null, true);
                world.spawnParticle(Particle.LARGE_SMOKE, explosionLoc, 14, 1.4, 0.8, 1.4, 0.05, null, true);
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, explosionLoc, 18, 1.3, 0.9, 1.3, 0,
                        AbilityEffectCommons.dustTransition(0xFFD600, 0xD50000, 2.0f), true);
            }
        });
    }

    private boolean isFullBlock(Block block) {
        if (block.isPassable())
            return false;
        var boxes = block.getCollisionShape().getBoundingBoxes();
        if (boxes.size() != 1)
            return false;
        BoundingBox box = boxes.iterator().next();
        return box.getWidthX() >= 1.0 - 1e-4
                && box.getHeight() >= 1.0 - 1e-4
                && box.getWidthZ() >= 1.0 - 1e-4;
    }

    private RayTraceResult rayTraceFullBlock(World world, Location start, Vector direction, double maxDistance) {
        Vector dir = direction.clone().normalize();
        double traveled = 0.0;
        Location cursor = start.clone();

        for (int i = 0; i < 512 && traveled < maxDistance; i++) {
            RayTraceResult result = world.rayTraceBlocks(
                    cursor,
                    dir,
                    maxDistance - traveled,
                    FluidCollisionMode.NEVER,
                    true);
            if (result == null || result.getHitBlock() == null) {
                return null;
            }
            if (isFullBlock(result.getHitBlock())) {
                return result;
            }
            double stepDist = cursor.toVector().distance(result.getHitPosition()) + 0.1;
            if (stepDist < 0.1)
                stepDist = 0.1;
            traveled += stepDist;
            cursor = start.clone().add(dir.clone().multiply(traveled));
        }
        return null;
    }

    private void spawnRotatingCross(World world, Location center, float radius, double angleRad,
            Particle.DustOptions dust) {
        if (radius <= 0.05f)
            return;
        for (int arm = 0; arm < 2; arm++) {
            double a = angleRad + arm * (Math.PI / 2.0);
            double dx = Math.cos(a);
            double dz = Math.sin(a);
            for (double d = -radius; d <= radius; d += MARKER_CROSS_STEP) {
                world.spawnParticle(
                        Particle.DUST,
                        center.getX() + dx * d,
                        center.getY(),
                        center.getZ() + dz * d,
                        1, 0, 0, 0, 0,
                        dust,
                        true);
            }
        }
    }

    @EventHandler
    public void onMeteorExplosionDamage(EntityDamageEvent event) {
        if (!suppressingMeteorExplosionDamage)
            return;
        if (!(event.getEntity() instanceof Player))
            return;
        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
                || cause == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION) {
            event.setCancelled(true);
        }
    }

    private void applyMeteorPlayerDamage(Player caster, Location explosionLoc) {
        DamageSource source = DamageSource.builder(DamageType.PLAYER_EXPLOSION)
                .withCausingEntity(caster)
                .withDirectEntity(caster)
                .withDamageLocation(explosionLoc)
                .build();

        for (Player target : explosionLoc.getNearbyPlayers(METEOR_IMPACT_RADIUS)) {
            if (target.getGameMode() == GameMode.SPECTATOR
                    || target.getGameMode() == GameMode.CREATIVE
                    || target.isDead()) {
                continue;
            }
            if (SoulHeart.extractedSouls.containsKey(target.getUniqueId())) {
                continue;
            }
            if (!target.getUniqueId().equals(caster.getUniqueId()) && isTeammate(caster, target)) {
                continue;
            }
            double distance = Math.min(METEOR_IMPACT_RADIUS, target.getLocation().distance(explosionLoc));
            double damage = METEOR_CORE_DAMAGE
                    - (METEOR_CORE_DAMAGE - METEOR_EDGE_DAMAGE) * (distance / METEOR_IMPACT_RADIUS);
            target.damage(damage, source);
        }
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_2, FIRE_ASPECT_DURATION_SECONDS,
                () -> handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_2));
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Fire Aspect ist bereits aktiv!"));
            return;
        }

        player.getWorld().playSound(player.getLocation(), Sound.ITEM_FIRECHARGE_USE, SoundCategory.PLAYERS, 1.0f, 1.0f);
        final double[] angleOffset = { 0.0 };
        handler.runTimer(player, AbilitySlot.ACTIVE_2, 1L, 1L, () -> {
            if (!state.isActive())
                return;
            Location center = player.getLocation().add(0, 0.25, 0);
            World world = center.getWorld();
            if (world == null)
                return;

            angleOffset[0] += 0.25;
            double y = center.getY() + Math.sin(angleOffset[0] * 0.7) * 0.1;
            int points = 5;
            double radius = 0.8;
            for (int i = 0; i < points; i++) {
                double angle = angleOffset[0] * 0.5 + i * (2.0 * Math.PI / points);
                world.spawnParticle(
                        Particle.DUST,
                        center.getX() + Math.cos(angle) * radius,
                        y,
                        center.getZ() + Math.sin(angle) * radius,
                        1, 0, 0, 0, 0, AbilityEffectCommons.dust(0xffad04, 0.6f));
            }
        });
    }

    @EventHandler
    public void onMeleeHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker))
            return;
        if (!hasThisHeart(attacker))
            return;

        AbilityState state = handler.getState(attacker.getUniqueId(), AbilitySlot.ACTIVE_2);
        if (!state.isActive())
            return;

        event.getEntity().setFireTicks(100);
        Location hitLoc = event.getEntity().getLocation().add(0, 1.0, 0);
        hitLoc.getWorld().spawnParticle(Particle.FLAME, hitLoc, 8, 0.3, 0.3, 0.3, 0.03);
        hitLoc.getWorld().playSound(hitLoc, Sound.ITEM_FIRECHARGE_USE, SoundCategory.PLAYERS, 0.7f, 1.2f);
    }

    private void destroyMeteor(ActiveMeteor meteor) {
        if (meteor.destroyed) {
            activeMeteors.remove(meteor);
            return;
        }
        meteor.destroyed = true;
        activeMeteors.remove(meteor);
        if (meteor.packetBased) {
            if (isPacketEventsEnabled()) {
                for (UUID viewerId : meteor.viewers) {
                    Player viewer = Bukkit.getPlayer(viewerId);
                    if (viewer != null && viewer.isOnline() && viewer.getWorld().equals(meteor.world)) {
                        MeteorPacketBridge.destroyMeteor(viewer, meteor);
                    }
                }
            }
            meteor.viewers.clear();
        } else {
            if (meteor.fallbackMeteor != null && meteor.fallbackMeteor.isValid()) {
                meteor.fallbackMeteor.remove();
            }
            if (meteor.fallbackFire != null && meteor.fallbackFire.isValid()) {
                meteor.fallbackFire.remove();
            }
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        for (ActiveMeteor meteor : activeMeteors) {
            meteor.viewers.remove(playerId);
        }
    }

    @EventHandler
    public void onPlayerChangedWorld(PlayerChangedWorldEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        for (ActiveMeteor meteor : activeMeteors) {
            meteor.viewers.remove(playerId);
        }
    }

    @Override
    public void onDisable() {
        for (ActiveMeteor meteor : new ArrayList<>(activeMeteors)) {
            destroyMeteor(meteor);
        }
        activeMeteors.clear();
    }
}
