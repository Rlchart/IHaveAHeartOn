package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilityPhase;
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
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class CrystalHeart extends HeartBase {

    private static final double FREEZE_RANGE = 14.0;
    private static final long FREEZE_DURATION_TICKS = 5L * 20L;
    private static final int BARRAGE_CRYSTALS = 5;
    private static final int PROJECTILE_MAX_TICKS = 25;
    private static final double PROJECTILE_SPEED = 1.4;
    private static final Quaternionf CRYSTAL_BASE_ROTATION =
            new Quaternionf(0.270598f, 0.6532815f, 0.27059802f, 0.65328145f);
    private static final Transformation CRYSTAL_TRANSFORMATION = new Transformation(
            new Vector3f(0.0f, 0.0f, 0.0f),
            CRYSTAL_BASE_ROTATION,
            new Vector3f(0.7f, 0.6999999f, 0.6999999f),
            new Quaternionf(0.0f, 0.0f, 0.0f, 1.0f)
    );
    private static final Transformation PROJECTILE_END_TRANSFORMATION = new Transformation(
            new Vector3f(0.0f, 0.0f, (float) (PROJECTILE_MAX_TICKS * PROJECTILE_SPEED)),
            CRYSTAL_BASE_ROTATION,
            new Vector3f(0.7f, 0.6999999f, 0.6999999f),
            new Quaternionf(0.0f, 0.0f, 0.0f, 1.0f)
    );

    private record FrozenState(Location anchor, boolean prevAllowFlight, boolean prevFlying, float prevFlySpeed) {}

    private final NamespacedKey freezeKbKey;
    private final NamespacedKey freezeGravityKey;
    private final NamespacedKey freezeMoveSpeedKey;
    private final Map<UUID, FrozenState> frozenPlayers = new HashMap<>();
    private final Map<UUID, ItemDisplay[]> orbitingCrystals = new HashMap<>();
    private final Set<ItemDisplay> activeProjectiles = new HashSet<>();

    public CrystalHeart(AbilityHandler handler) {
        super(handler, HeartTypes.CRYSTAL_HEART);
        this.freezeKbKey = key("freeze_kb");
        this.freezeGravityKey = key("freeze_gravity");
        this.freezeMoveSpeedKey = key("freeze_movement_speed");
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        Player target = getTargetPlayer(player, FREEZE_RANGE);
        if (target == null) {
            player.sendMessage(MessageProviders.ErrorMessage("Kein Spieler im Visier!"));
            return;
        }

        FrozenState existing = frozenPlayers.get(target.getUniqueId());
        if (existing == null) {
            frozenPlayers.put(target.getUniqueId(), new FrozenState(
                    target.getLocation().clone(),
                    target.getAllowFlight(),
                    target.isFlying(),
                    target.getFlySpeed()
            ));
        } else {
            frozenPlayers.put(target.getUniqueId(), new FrozenState(
                    target.getLocation().clone(),
                    existing.prevAllowFlight(),
                    existing.prevFlying(),
                    existing.prevFlySpeed()
            ));
        }
        applyTransientModifier(target, Attribute.KNOCKBACK_RESISTANCE, freezeKbKey, 1.0, AttributeModifier.Operation.ADD_NUMBER);
        applyTransientModifier(target, Attribute.GRAVITY, freezeGravityKey, -1.0, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        applyTransientModifier(target, Attribute.MOVEMENT_SPEED, freezeMoveSpeedKey, -1.0, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        target.setAllowFlight(true);
        target.setFlySpeed(0.0f);
        target.setFlying(true);
        target.setVelocity(new Vector(0, 0, 0));

        target.getWorld().playSound(target.getLocation(), Sound.BLOCK_GLASS_BREAK, SoundCategory.PLAYERS, 1.0f, 1.5f);
        AbilityEffectCommons.particleSphere(target.getLocation().add(0, 1.0, 0), Particle.SNOWFLAKE, 1.2, 24, null);

        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_1);

        final int[] ticks = {0};
        handler.runTimer(player, AbilitySlot.ACTIVE_1, 4L, 4L, () -> {
            ticks[0] += 4;
            if (ticks[0] >= FREEZE_DURATION_TICKS || !target.isOnline()) {
                unfreeze(target);
                handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1);
                return;
            }
            Location targetLoc = target.getLocation();
            Location ringCenter = AbilityEffectCommons.snapToGround(targetLoc).add(0, 0.2, 0);
            float ringRadius = 0.9f;
            AbilityEffectCommons.particleRing(player, ringCenter,
                    Particle.DUST_COLOR_TRANSITION, ringRadius, 12, false,
                    AbilityEffectCommons.dustTransition(0xFF88FD, 0xA000B9, 1.6f));

            Location chainTop = targetLoc.clone().add(0, 1.0, 0);
            for (int i = 0; i < 4; i++) {
                double a = Math.PI / 4.0 + i * (Math.PI / 2.0);
                Location chainBase = ringCenter.clone().add(Math.cos(a) * ringRadius, 0, Math.sin(a) * ringRadius);
                AbilityEffectCommons.particleLine(player, chainBase, chainTop,
                        Particle.DUST, 0.15, false, AbilityEffectCommons.dust(0xFF88FD, 0.75f));
            }
        });
    }

    private void unfreeze(Player target) {
        FrozenState saved = frozenPlayers.remove(target.getUniqueId());
        removeModifier(target, Attribute.KNOCKBACK_RESISTANCE, freezeKbKey);
        removeModifier(target, Attribute.GRAVITY, freezeGravityKey);
        removeModifier(target, Attribute.MOVEMENT_SPEED, freezeMoveSpeedKey);
        if (saved != null) {
            target.setFlySpeed(saved.prevFlySpeed());
            if (saved.prevAllowFlight()) {
                target.setAllowFlight(true);
                target.setFlying(saved.prevFlying());
            } else {
                target.setFlying(false);
                target.setAllowFlight(false);
            }
        }
    }

    @EventHandler
    public void onFrozenMove(PlayerMoveEvent event) {
        FrozenState state = frozenPlayers.get(event.getPlayer().getUniqueId());
        if (state == null) return;
        Location anchor = state.anchor();
        Location to = event.getTo();
        if (to.getX() != anchor.getX() || to.getY() != anchor.getY() || to.getZ() != anchor.getZ()) {
            Location locked = anchor.clone();
            locked.setYaw(to.getYaw());
            locked.setPitch(to.getPitch());
            event.setTo(locked);
            event.getPlayer().setVelocity(new Vector(0, 0, 0));
        }
    }

    @EventHandler
    public void onFrozenToggleFlight(PlayerToggleFlightEvent event) {
        if (frozenPlayers.containsKey(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onFrozenDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player target)) return;
        if (frozenPlayers.containsKey(target.getUniqueId())) {
            Bukkit.getScheduler().runTask(handler.getPlugin(), () -> target.setVelocity(new Vector(0, 0, 0)));
        }
    }

    private void configureCrystalDisplay(ItemDisplay display) {
        display.setItemStack(ItemStack.of(Material.AMETHYST_SHARD));
        display.setBrightness(new Display.Brightness(15, 15));
        display.setTeleportDuration(1);
        display.setTransformation(CRYSTAL_TRANSFORMATION);
    }

    private record CrystalSlotPose(Vector offset, Vector back, float ty, float yawRad) {}

    private CrystalSlotPose computeCrystalSlotPose(int slotIndex, float yaw, int bobTick) {
        double yawRad = Math.toRadians(yaw);
        Vector forward = new Vector(-Math.sin(yawRad), 0, Math.cos(yawRad));
        Vector back = forward.clone().multiply(-1.0);
        Vector right = new Vector(-forward.getZ(), 0, forward.getX());

        double radius = 1.35;
        double halfArc = Math.toRadians(75.0);
        double t = (BARRAGE_CRYSTALS == 1) ? 0.5 : (double) slotIndex / (BARRAGE_CRYSTALS - 1);
        double theta = -halfArc + t * (2.0 * halfArc);
        Vector offset = back.clone().multiply(Math.cos(theta) * radius)
                .add(right.clone().multiply(Math.sin(theta) * radius));
        float ty = (float) (-0.45 + Math.cos(theta) * 0.45 + Math.sin(bobTick * 0.15 + slotIndex * 0.7) * 0.08);
        return new CrystalSlotPose(offset, back, ty, (float) yawRad);
    }

    private Transformation buildCrystalSlotTransform(CrystalSlotPose pose) {
        Quaternionf rot = new Quaternionf().rotateY(-pose.yawRad()).mul(CRYSTAL_BASE_ROTATION);
        return new Transformation(
                new Vector3f((float) pose.offset().getX(), pose.ty(), (float) pose.offset().getZ()),
                rot,
                new Vector3f(0.7f, 0.7f, 0.7f),
                new Quaternionf()
        );
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        if (state.getPhase() != AbilityPhase.READY) return;

        state.clearSessionData();
        state.setPhase(AbilityPhase.ACTIVE);
        state.setCharges(BARRAGE_CRYSTALS);
        Location spawnLoc = player.getLocation().clone();
        spawnLoc.setYaw(0.0f);
        spawnLoc.setPitch(0.0f);
        float initialYaw = player.getLocation().getYaw();

        ItemDisplay[] slots = new ItemDisplay[BARRAGE_CRYSTALS];
        for (int i = 0; i < BARRAGE_CRYSTALS; i++) {
            final int slotIdx = i;
            ItemDisplay disp = player.getWorld().spawn(spawnLoc, ItemDisplay.class, d -> {
                configureCrystalDisplay(d);
                d.setInterpolationDelay(-1);
                d.setTransformation(buildCrystalSlotTransform(computeCrystalSlotPose(slotIdx, initialYaw, 0)));
            });
            player.addPassenger(disp);
            slots[i] = disp;
        }
        orbitingCrystals.put(player.getUniqueId(), slots);
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1.0f, 1.4f);

        final int[] bobTick = {0};
        handler.runTimer(player, AbilitySlot.ACTIVE_2, 1L, 1L, () -> {
            if (!state.isActive() || !player.isOnline()) return;
            if (player.isDead()) {
                handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_2);
                clearOrbiting(player.getUniqueId());
                handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_2);
                return;
            }
            int tTick = bobTick[0]++;
            ItemDisplay[] crystals = orbitingCrystals.get(player.getUniqueId());
            if (crystals == null) return;

            Location baseLoc = player.getLocation();
            double passengerAnchorY = baseLoc.getY() + player.getHeight();
            float yaw = baseLoc.getYaw();
            for (int i = 0; i < crystals.length; i++) {
                ItemDisplay d = crystals[i];
                if (d == null || !d.isValid()) continue;
                CrystalSlotPose pose = computeCrystalSlotPose(i, yaw, tTick);
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(1);
                d.setTransformation(buildCrystalSlotTransform(pose));

                Location backTip = new Location(
                        baseLoc.getWorld(),
                        baseLoc.getX() + pose.offset().getX() + pose.back().getX() * 0.35,
                        passengerAnchorY + pose.ty(),
                        baseLoc.getZ() + pose.offset().getZ() + pose.back().getZ() * 0.35
                );
                baseLoc.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, backTip, 1, 0, 0, 0, 0,
                        AbilityEffectCommons.dustTransition(0xFF88FD, 0xA000B9, 0.6f));
            }
        });
    }

    @EventHandler
    public void onLeftClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.LEFT_CLICK_AIR && event.getAction() != Action.LEFT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        if (!hasThisHeart(player)) return;

        AbilityState state = handler.getState(player.getUniqueId(), AbilitySlot.ACTIVE_2);
        if (!state.isActive() || !state.consumeCharge()) return;

        ItemDisplay[] crystals = orbitingCrystals.get(player.getUniqueId());
        if (crystals != null) {
            for (int i = 0; i < crystals.length; i++) {
                ItemDisplay d = crystals[i];
                if (d != null) {
                    crystals[i] = null;
                    player.removePassenger(d);
                    if (d.isValid()) d.remove();
                    break;
                }
            }
        }

        fireCrystalProjectile(player);
        if (state.getCharges() <= 0) {
            handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_2);
            clearOrbiting(player.getUniqueId());
            handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_2);
        }
    }

    private void fireCrystalProjectile(Player player) {
        Location start = player.getEyeLocation().add(player.getEyeLocation().getDirection().multiply(0.8));
        Vector step = player.getEyeLocation().getDirection().normalize().multiply(PROJECTILE_SPEED);

        ItemDisplay proj = player.getWorld().spawn(start, ItemDisplay.class, d -> {
            configureCrystalDisplay(d);
            d.setInterpolationDelay(-1);
        });
        activeProjectiles.add(proj);
        player.getWorld().playSound(start, Sound.BLOCK_AMETHYST_BLOCK_BREAK, SoundCategory.PLAYERS, 1.0f, 1.6f);

        final int[] ticks = {0};
        final Location current = start.clone();
        Bukkit.getScheduler().runTaskTimer(handler.getPlugin(), task -> {
            if (!proj.isValid() || ticks[0] >= PROJECTILE_MAX_TICKS) {
                activeProjectiles.remove(proj);
                if (proj.isValid()) proj.remove();
                task.cancel();
                return;
            }
            if (ticks[0] == 0) {
                proj.setInterpolationDelay(0);
                proj.setInterpolationDuration(PROJECTILE_MAX_TICKS);
                proj.setTransformation(PROJECTILE_END_TRANSFORMATION);
            }
            ticks[0]++;
            current.add(step);
            current.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, current, 1, 0, 0, 0, 0,
                    AbilityEffectCommons.dustTransition(0xFF88FD, 0xA000B9, 1.0f));

            List<LivingEntity> hit = getNearbyEnemyEntities(current, player, 1.2);
            if (!hit.isEmpty() || !current.getBlock().isPassable()) {
                if (!hit.isEmpty()) {
                    hit.get(0).damage(5.0, player);
                }
                current.getWorld().spawnParticle(Particle.END_ROD, current, 8, 0.2, 0.2, 0.2, 0.05);
                current.getWorld().playSound(current, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, SoundCategory.PLAYERS, 1.0f, 1.4f);
                activeProjectiles.remove(proj);
                proj.remove();
                task.cancel();
            }
        }, 2L, 1L);
    }

    private void clearOrbiting(UUID uuid) {
        ItemDisplay[] slots = orbitingCrystals.remove(uuid);
        if (slots != null) {
            Player owner = Bukkit.getPlayer(uuid);
            for (ItemDisplay d : slots) {
                if (d == null) continue;
                if (owner != null) {
                    owner.removePassenger(d);
                }
                if (d.isValid()) d.remove();
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        unfreeze(event.getPlayer());
    }

    @Override
    public void onCleanup(Player player, AbilitySlot slot, AbilityState state) {
        if (slot == AbilitySlot.ACTIVE_2) {
            clearOrbiting(player.getUniqueId());
        }
    }

    @Override
    public void onDisable() {
        for (UUID uuid : new ArrayList<>(frozenPlayers.keySet())) {
            Player target = Bukkit.getPlayer(uuid);
            if (target != null && target.isOnline()) {
                unfreeze(target);
            }
        }
        frozenPlayers.clear();

        for (UUID uuid : new ArrayList<>(orbitingCrystals.keySet())) {
            clearOrbiting(uuid);
        }
        orbitingCrystals.clear();

        for (ItemDisplay proj : activeProjectiles) {
            if (proj.isValid()) proj.remove();
        }
        activeProjectiles.clear();
    }
}
