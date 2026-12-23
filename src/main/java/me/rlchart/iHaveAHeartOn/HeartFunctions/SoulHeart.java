package me.rlchart.iHaveAHeartOn.HeartFunctions;

import com.destroystokyo.paper.ClientOption;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class SoulHeart extends HeartBase {

    private static final double ZONE_DURATION_SECONDS = 15.0;
    private static final double ZONE_RADIUS = 4.0;
    private static final double EXTRACTION_RANGE = 12.0;
    private static final double LEASH_EXTRA_RANGE = 10.0;
    private static final byte GLOWING_FLAG = 0x40;

    private static final class ExtractedSoul {
        final UUID bodyId;
        final boolean previousAllowFlight;
        final boolean previousFlying;
        final double initialBodyHealth;
        final boolean previousInvulnerable;
        volatile double maxLeashRange;
        volatile boolean leashActive;

        ExtractedSoul(UUID bodyId, boolean previousAllowFlight, boolean previousFlying,
                      double initialBodyHealth, boolean previousInvulnerable) {
            this.bodyId = bodyId;
            this.previousAllowFlight = previousAllowFlight;
            this.previousFlying = previousFlying;
            this.initialBodyHealth = initialBodyHealth;
            this.previousInvulnerable = previousInvulnerable;
            this.maxLeashRange = 28.0;
            this.leashActive = false;
        }

        UUID bodyId() { return bodyId; }
        boolean previousAllowFlight() { return previousAllowFlight; }
        boolean previousFlying() { return previousFlying; }
        double initialBodyHealth() { return initialBodyHealth; }
        boolean previousInvulnerable() { return previousInvulnerable; }
    }

    public static Map<UUID, ExtractedSoul> extractedSouls = new HashMap<>();
    private final Map<UUID, UUID> bodyToPlayer = new HashMap<>();
    private final Map<UUID, Integer> glowingBodyEntityIds = new ConcurrentHashMap<>();
    private final Map<UUID, Component> pendingDeathMessages = new HashMap<>();
    private PacketListenerCommon packetListener;

    public SoulHeart(AbilityHandler handler) {
        super(handler, HeartTypes.SOUL_HEART);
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
                        Integer bodyEntityId = glowingBodyEntityIds.get(event.getUser().getUUID());
                        if (bodyEntityId == null) {
                            return;
                        }

                        WrapperPlayServerEntityMetadata wrapper = new WrapperPlayServerEntityMetadata(event);
                        if (wrapper.getEntityId() != bodyEntityId) {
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

    private void sendBodyGlowPacket(Player viewer, Mannequin body, boolean glowing) {
        if (!isPacketEventsEnabled() || !viewer.isOnline()) {
            return;
        }
        byte flags = 0;
        if (body.getFireTicks() > 0) flags |= 0x01;
        if (glowing || body.isGlowing()) flags |= GLOWING_FLAG;
        WrapperPlayServerEntityMetadata packet = new WrapperPlayServerEntityMetadata(
                body.getEntityId(),
                Collections.singletonList(new EntityData<>(0, EntityDataTypes.BYTE, flags))
        );
        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, packet);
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

    @Override
    public void onActive1(Player player, AbilityState state) {
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_1, ZONE_DURATION_SECONDS, () -> {
            handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1);
            if (player.isOnline()) {
                player.getWorld().playSound(player.getLocation(), Sound.PARTICLE_SOUL_ESCAPE, SoundCategory.PLAYERS, 0.8f, 0.55f);
            }
        });
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Soul Zone ist bereits aktiv!"));
            return;
        }

        Location startLoc = player.getLocation();
        startLoc.getWorld().playSound(startLoc, Sound.PARTICLE_SOUL_ESCAPE, SoundCategory.PLAYERS, 1.3f, 0.75f);
        startLoc.getWorld().playSound(startLoc, Sound.ENTITY_WARDEN_HEARTBEAT, SoundCategory.PLAYERS, 0.9f, 0.85f);
        startLoc.getWorld().playSound(startLoc, Sound.BLOCK_SOUL_SAND_BREAK, SoundCategory.PLAYERS, 0.8f, 0.65f);
        startLoc.getWorld().playSound(startLoc, Sound.ENTITY_WITHER_AMBIENT, SoundCategory.PLAYERS, 0.45f, 0.7f);

        final int[] tick = {0};
        handler.runTimer(player, AbilitySlot.ACTIVE_1, 0L, 5L, () -> {
            if (!state.isActive() || !player.isOnline()) return;
            int t = tick[0]++;
            Location center = player.getLocation();
            Location ringBase = AbilityEffectCommons.snapToGround(center, 2.0);
            AbilityEffectCommons.particleRing(player, ringBase.clone().add(0, 0.2, 0),
                    Particle.TRIAL_SPAWNER_DETECTION_OMINOUS, (float) ZONE_RADIUS, 34, false);
            AbilityEffectCommons.particleRing(player, ringBase.clone().add(0, 0.1, 0),
                    Particle.DUST, (float) ZONE_RADIUS, 65, false, AbilityEffectCommons.dust(0x00ACC1, 1.2f));
            center.getWorld().spawnParticle(Particle.SOUL, center.clone().add(0, 1.0, 0), 4, 1.6, 0.8, 1.6, 0.02);

            if (t % 4 == 0) {
                float pitch = 0.8f + ThreadLocalRandom.current().nextFloat() * 0.2f;
                center.getWorld().playSound(center, Sound.PARTICLE_SOUL_ESCAPE, SoundCategory.PLAYERS, 0.85f, pitch);
            }
            if (t % 8 == 0) {
                center.getWorld().playSound(center, Sound.ENTITY_WARDEN_HEARTBEAT, SoundCategory.PLAYERS, 0.6f, 0.9f);
            }

            for (LivingEntity enemy : getNearbyEnemyEntities(center, player, ZONE_RADIUS)) {
                enemy.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 40, 1));
            }
        });
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        Player target = getTargetPlayer(player, EXTRACTION_RANGE);
        if (target == null) {
            player.sendMessage(MessageProviders.ErrorMessage("Kein Spieler im Visier!"));
            return;
        }
        if (extractedSouls.containsKey(target.getUniqueId())) {
            player.sendMessage(MessageProviders.ErrorMessage("Seele wurde bereits extrahiert!"));
            return;
        }

        Location bodyLoc = target.getLocation().clone();
        Mannequin body = bodyLoc.getWorld().spawn(bodyLoc, Mannequin.class, mannequin -> {
            mannequin.setProfile(ResolvableProfile.resolvableProfile(target.getPlayerProfile()));
            mannequin.setSkinParts(target.getClientOption(ClientOption.SKIN_PARTS));
            mannequin.setMainHand(target.getMainHand());
            mannequin.setImmovable(false);
            mannequin.setInvulnerable(false);
            mannequin.setGlowing(false);
            mannequin.setRemoveWhenFarAway(false);
            mannequin.customName(Component.text(target.getName(), NamedTextColor.WHITE));
            mannequin.setCustomNameVisible(true);
            mannequin.setDescription(null);

            AttributeInstance targetMaxHealth = target.getAttribute(Attribute.MAX_HEALTH);
            AttributeInstance bodyMaxHealth = mannequin.getAttribute(Attribute.MAX_HEALTH);
            if (targetMaxHealth != null && bodyMaxHealth != null) {
                bodyMaxHealth.setBaseValue(targetMaxHealth.getValue());
                mannequin.setHealth(Math.min(target.getHealth(), bodyMaxHealth.getValue()));
            }

            EntityEquipment equipment = mannequin.getEquipment();
            equipment.setHelmet(cloneIfPresent(target.getInventory().getHelmet()));
            equipment.setChestplate(cloneIfPresent(target.getInventory().getChestplate()));
            equipment.setLeggings(cloneIfPresent(target.getInventory().getLeggings()));
            equipment.setBoots(cloneIfPresent(target.getInventory().getBoots()));
        });

        UUID targetUuid = target.getUniqueId();
        UUID bodyId = body.getUniqueId();
        boolean previousInvulnerable = target.isInvulnerable();

        target.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, PotionEffect.INFINITE_DURATION, 0, false, false, true));
        extractedSouls.put(targetUuid, new ExtractedSoul(bodyId, target.getAllowFlight(), target.isFlying(), body.getHealth(), previousInvulnerable));
        bodyToPlayer.put(bodyId, targetUuid);
        glowingBodyEntityIds.put(targetUuid, body.getEntityId());

        sendBodyGlowPacket(target, body, true);
        Bukkit.getScheduler().runTaskLater(handler.getPlugin(), () -> {
            ExtractedSoul current = extractedSouls.get(targetUuid);
            if (current != null && current.bodyId().equals(bodyId) && target.isOnline() && body.isValid()) {
                sendBodyGlowPacket(target, body, true);
            }
        }, 1L);

        target.setAllowFlight(true);
        target.setFlying(false);
        target.setInvisible(true);
        target.setCollidable(false);
        target.setInvulnerable(true);
        target.setFireTicks(0);
        hidePlayer(target);

        Vector backDir = player.getLocation().getDirection().setY(0);
        if (backDir.lengthSquared() < 0.01) backDir = new Vector(0, 0, 1);
        Vector launchDir = backDir.normalize();
        target.setVelocity(launchDir.clone().multiply(3.2).setY(0.75));

        Bukkit.getScheduler().runTaskLater(handler.getPlugin(), () -> {
            ExtractedSoul current = extractedSouls.get(targetUuid);
            if (current != null && current.bodyId().equals(bodyId) && target.isOnline() && !target.isDead()) {
                target.setVelocity(launchDir.clone().multiply(2.4).setY(0.65));
            }
        }, 3L);

        Bukkit.getScheduler().runTaskLater(handler.getPlugin(), () -> {
            ExtractedSoul current = extractedSouls.get(targetUuid);
            if (current != null && current.bodyId().equals(bodyId) && target.isOnline() && !target.isDead()) {
                target.setAllowFlight(true);
                target.setFlying(true);
                double flownDist = body.isValid() && target.getWorld().equals(body.getWorld())
                        ? target.getLocation().distance(body.getLocation())
                        : 12.0;
                current.maxLeashRange = Math.max(18.0, flownDist + LEASH_EXTRA_RANGE);
                current.leashActive = true;
            }
        }, 8L);

        Vector particleDir = backDir.clone().normalize();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < 25; i++) {
            Location spawnPos = bodyLoc.clone().add(
                    rng.nextDouble(-0.4, 0.4),
                    rng.nextDouble(0.4, 1.6),
                    rng.nextDouble(-0.4, 0.4)
            );
            double dx = particleDir.getX() + rng.nextDouble(-0.15, 0.15);
            double dy = particleDir.getY() + rng.nextDouble(-0.1, 0.1);
            double dz = particleDir.getZ() + rng.nextDouble(-0.15, 0.15);
            double speed = rng.nextDouble(0.25, 0.55);
            bodyLoc.getWorld().spawnParticle(Particle.SOUL, spawnPos, 0, dx, dy, dz, speed);
        }
        bodyLoc.getWorld().playSound(bodyLoc, Sound.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 0.8f, 1.5f);

        /*target.showTitle(Title.title(
                Component.text("Seele extrahiert!", NamedTextColor.AQUA),
                Component.text("Seele extrahiert!", NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(4), Duration.ofMillis(400))
        ));*/

        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_2);
    }

    private ItemStack cloneIfPresent(ItemStack item) {
        return item == null ? null : item.clone();
    }

    @EventHandler
    public void onInteractBody(PlayerInteractAtEntityEvent event) {
        if (extractedSouls.containsKey(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (extractedSouls.containsKey(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPreAttackEntity(PrePlayerAttackEntityEvent event) {
        Player player = event.getPlayer();
        ExtractedSoul soul = extractedSouls.get(player.getUniqueId());
        if (soul == null) return;

        event.setCancelled(true);
        if (event.getAttacked().getUniqueId().equals(soul.bodyId())) {
            restoreSoul(player);
        }
    }

    @EventHandler
    public void onArmSwing(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
        Player player = event.getPlayer();
        ExtractedSoul soul = extractedSouls.get(player.getUniqueId());
        if (soul == null) return;

        if (Bukkit.getEntity(soul.bodyId()) instanceof Mannequin m
                && m.getWorld().equals(player.getWorld())
                && m.getBoundingBox().overlaps(player.getBoundingBox())) {
            restoreSoul(player);
            return;
        }

        RayTraceResult hit = player.getWorld().rayTraceEntities(
                player.getEyeLocation(),
                player.getEyeLocation().getDirection(),
                3.2,
                0.25,
                entity -> entity.getUniqueId().equals(soul.bodyId())
        );
        if (hit != null) {
            restoreSoul(player);
        }
    }

    @EventHandler
    public void onDamageBody(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        ExtractedSoul soul = extractedSouls.get(player.getUniqueId());
        if (soul == null) return;

        event.setCancelled(true);
        if (event.getEntity().getUniqueId().equals(soul.bodyId())) {
            restoreSoul(player);
        }
    }

    @EventHandler
    public void onSoulInteract(PlayerInteractEvent event) {
        if (extractedSouls.containsKey(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSoulBlockBreak(BlockBreakEvent event) {
        if (extractedSouls.containsKey(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSoulBlockPlace(BlockPlaceEvent event) {
        if (extractedSouls.containsKey(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSoulDropItem(PlayerDropItemEvent event) {
        if (extractedSouls.containsKey(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSoulPickupItem(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player p && extractedSouls.containsKey(p.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSoulTarget(EntityTargetLivingEntityEvent event) {
        if (event.getTarget() instanceof Player p && extractedSouls.containsKey(p.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSoulDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player p && extractedSouls.containsKey(p.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSoulCombust(EntityCombustEvent event) {
        if (event.getEntity() instanceof Player p && extractedSouls.containsKey(p.getUniqueId())) {
            event.setCancelled(true);
            p.setFireTicks(0);
        }
    }

    @EventHandler
    public void onSoulPotionEffect(EntityPotionEffectEvent event) {
        if (!(event.getEntity() instanceof Player p) || !extractedSouls.containsKey(p.getUniqueId())) {
            return;
        }
        if ((event.getAction() == EntityPotionEffectEvent.Action.ADDED || event.getAction() == EntityPotionEffectEvent.Action.CHANGED)
                && event.getNewEffect() != null
                && !event.getNewEffect().getType().equals(PotionEffectType.DARKNESS)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBodyDeath(EntityDeathEvent event) {
        UUID playerUuid = bodyToPlayer.remove(event.getEntity().getUniqueId());
        if (playerUuid == null) return;

        event.getDrops().clear();
        event.setDroppedExp(0);
        if (event.getEntity() instanceof Mannequin m) {
            m.getEquipment().clear();
        }

        ExtractedSoul soul = extractedSouls.remove(playerUuid);
        glowingBodyEntityIds.remove(playerUuid);
        Location deathLoc = event.getEntity().getLocation().clone();
        Component bodyDeathMessage = event.getEntity().getCombatTracker().getDeathMessage();

        Player target = Bukkit.getPlayer(playerUuid);
        if (target != null && target.isOnline()) {
            clearExtractionEffects(target, soul);
            target.teleport(deathLoc);
            if (!target.isDead()) {
                pendingDeathMessages.put(playerUuid, bodyDeathMessage);
                try {
                    target.setHealth(0.0);
                } finally {
                    pendingDeathMessages.remove(playerUuid);
                }
            }
        }
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        Component bodyDeathMessage = pendingDeathMessages.remove(player.getUniqueId());
        if (bodyDeathMessage != null) {
            event.deathMessage(bodyDeathMessage);
        }

        ExtractedSoul soul = extractedSouls.remove(player.getUniqueId());
        if (soul == null) return;

        bodyToPlayer.remove(soul.bodyId());
        clearExtractionEffects(player, soul);
        if (Bukkit.getEntity(soul.bodyId()) instanceof Mannequin mannequin) {
            mannequin.remove();
        }
    }

    private void restoreSoul(Player player) {
        ExtractedSoul soul = extractedSouls.remove(player.getUniqueId());
        if (soul == null) return;

        bodyToPlayer.remove(soul.bodyId());
        double damageTaken = 0.0;
        if (Bukkit.getEntity(soul.bodyId()) instanceof Mannequin mannequin) {
            damageTaken = Math.max(0.0, soul.initialBodyHealth() - mannequin.getHealth());
            Location loc = mannequin.getLocation();
            mannequin.remove();
            player.teleport(loc);
            loc.getWorld().playSound(loc, Sound.PARTICLE_SOUL_ESCAPE, SoundCategory.PLAYERS, 1.0f, 1.4f);
            AbilityEffectCommons.particleRing(player, loc.add(0, 0.2, 0), Particle.SOUL_FIRE_FLAME, 1.0f, 16, false);
        }
        clearExtractionEffects(player, soul);
        if (damageTaken > 0.0 && player.isOnline() && !player.isDead()) {
            double newHealth = Math.max(0.0, player.getHealth() - damageTaken);
            player.setHealth(newHealth);
            if (newHealth > 0.0) {
                player.playHurtAnimation(0f);
            }
        }
    }

    private void clearExtractionEffects(Player player, ExtractedSoul soul) {
        glowingBodyEntityIds.remove(player.getUniqueId());
        player.removePotionEffect(PotionEffectType.DARKNESS);
        player.setInvisible(false);
        player.setCollidable(true);
        player.setInvulnerable(soul != null && soul.previousInvulnerable());
        player.setFireTicks(0);
        revealPlayer(player);
        player.setFallDistance(0f);
        if (soul != null) {
            if (!soul.previousAllowFlight()) {
                player.setFlying(false);
                player.setAllowFlight(false);
            } else {
                player.setAllowFlight(true);
                player.setFlying(soul.previousFlying());
            }
        }
    }

    @EventHandler
    public void onSoulMove(PlayerMoveEvent event) {
        if (!event.hasChangedPosition()) return;
        Player player = event.getPlayer();
        ExtractedSoul soul = extractedSouls.get(player.getUniqueId());
        if (soul == null || !soul.leashActive) return;

        Entity bodyEntity = Bukkit.getEntity(soul.bodyId());
        if (!(bodyEntity instanceof Mannequin body) || !body.isValid()) return;

        Location bodyLoc = body.getLocation();
        Location to = event.getTo();
        if (!to.getWorld().equals(bodyLoc.getWorld())) {
            event.setTo(bodyLoc.clone().add(0, 1.0, 0));
            return;
        }

        Vector offset = to.toVector().subtract(bodyLoc.toVector());
        double maxDist = soul.maxLeashRange;
        if (offset.lengthSquared() > maxDist * maxDist) {
            Vector dir = offset.normalize();
            Vector clamped = bodyLoc.toVector().add(dir.clone().multiply(maxDist));
            Location clampedLoc = clamped.toLocation(bodyLoc.getWorld(), to.getYaw(), to.getPitch());
            event.setTo(clampedLoc);
            player.setVelocity(dir.multiply(-0.35));
            bodyLoc.getWorld().spawnParticle(Particle.SOUL, clampedLoc.clone().add(0, 1.0, 0), 3, 0.15, 0.2, 0.15, 0.02);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player joined = event.getPlayer();
        for (UUID extractedUuid : extractedSouls.keySet()) {
            Player extracted = Bukkit.getPlayer(extractedUuid);
            if (extracted != null && extracted.isOnline() && !extracted.getUniqueId().equals(joined.getUniqueId())) {
                joined.hideEntity(handler.getPlugin(), extracted);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        restoreSoul(event.getPlayer());
    }

    @Override
    public void onDisable() {
        for (UUID uuid : new java.util.ArrayList<>(extractedSouls.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                restoreSoul(player);
            } else {
                ExtractedSoul soul = extractedSouls.remove(uuid);
                if (soul != null) {
                    bodyToPlayer.remove(soul.bodyId());
                    if (Bukkit.getEntity(soul.bodyId()) instanceof Mannequin mannequin) {
                        mannequin.remove();
                    }
                }
            }
        }
        extractedSouls.clear();
        bodyToPlayer.clear();
        glowingBodyEntityIds.clear();
        pendingDeathMessages.clear();
        if (packetListener != null && isPacketEventsEnabled()) {
            PacketEvents.getAPI().getEventManager().unregisterListener(packetListener);
            packetListener = null;
        }
    }
}
