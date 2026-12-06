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
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class CrystalHeart extends HeartBase {

    private static final double FREEZE_RANGE = 14.0;
    private static final long FREEZE_DURATION_TICKS = 5L * 20L;
    private static final double BARRAGE_DURATION_SECONDS = 15.0;
    private static final int BARRAGE_CRYSTALS = 5;

    private final NamespacedKey freezeKbKey;
    private final Map<UUID, Location> frozenPlayers = new HashMap<>();
    private final Map<UUID, List<ItemDisplay>> orbitingCrystals = new HashMap<>();

    public CrystalHeart(AbilityHandler handler) {
        super(handler, HeartTypes.CRYSTAL_HEART);
        this.freezeKbKey = key("freeze_kb");
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        Player target = getTargetPlayer(player, FREEZE_RANGE);
        if (target == null) {
            player.sendMessage(MessageProviders.ErrorMessage("Kein Spieler im Visier!"));
            return;
        }

        frozenPlayers.put(target.getUniqueId(), target.getLocation().clone());
        applyTransientModifier(target, Attribute.KNOCKBACK_RESISTANCE, freezeKbKey, 1.0, AttributeModifier.Operation.ADD_NUMBER);
        target.setVelocity(new Vector(0, 0, 0));

        target.getWorld().playSound(target.getLocation(), Sound.BLOCK_GLASS_BREAK, SoundCategory.PLAYERS, 1.0f, 1.5f);
        AbilityEffectCommons.particleSphere(target.getLocation().add(0, 1.0, 0), Particle.SNOWFLAKE, 1.2, 24, null);
        target.sendMessage(MessageProviders.WarningMessage("Du wurdest eingefroren!"));

        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_1);

        final int[] ticks = {0};
        handler.runTimer(player, AbilitySlot.ACTIVE_1, 4L, 4L, () -> {
            ticks[0] += 4;
            if (ticks[0] >= FREEZE_DURATION_TICKS || !target.isOnline()) {
                unfreeze(target);
                handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1);
                return;
            }
            AbilityEffectCommons.particleRing(player, target.getLocation().add(0, 0.2, 0),
                    Particle.DUST_COLOR_TRANSITION, 0.9f, 12, false,
                    AbilityEffectCommons.dustTransition(0x00E5FF, 0xB388FF, 1.1f));
        });
    }

    private void unfreeze(Player target) {
        frozenPlayers.remove(target.getUniqueId());
        removeModifier(target, Attribute.KNOCKBACK_RESISTANCE, freezeKbKey);
    }

    @EventHandler
    public void onFrozenMove(PlayerMoveEvent event) {
        Location anchor = frozenPlayers.get(event.getPlayer().getUniqueId());
        if (anchor == null) return;
        Location to = event.getTo();
        if (to.getX() != anchor.getX() || to.getY() != anchor.getY() || to.getZ() != anchor.getZ()) {
            Location locked = anchor.clone();
            locked.setYaw(to.getYaw());
            locked.setPitch(to.getPitch());
            event.setTo(locked);
        }
    }

    @EventHandler
    public void onFrozenDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player target)) return;
        if (frozenPlayers.containsKey(target.getUniqueId())) {
            Bukkit.getScheduler().runTask(handler.getPlugin(), () -> target.setVelocity(new Vector(0, 0, 0)));
        }
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        if (state.getPhase() == AbilityPhase.READY) {
            boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_2, BARRAGE_DURATION_SECONDS, () -> {
                handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_2);
                clearOrbiting(player.getUniqueId());
            });
            if (!started) return;

            state.setCharges(BARRAGE_CRYSTALS);
            List<ItemDisplay> list = new ArrayList<>();
            for (int i = 0; i < BARRAGE_CRYSTALS; i++) {
                ItemDisplay disp = player.getWorld().spawn(player.getLocation().add(0, 1.5, 0), ItemDisplay.class, d -> {
                    d.setItemStack(ItemStack.of(Material.AMETHYST_SHARD));
                    d.setTransformation(new Transformation(
                            new Vector3f(0, 0, 0),
                            new AxisAngle4f(0, 0, 1, 0),
                            new Vector3f(0.6f, 0.6f, 0.6f),
                            new AxisAngle4f(0, 0, 1, 0)
                    ));
                });
                list.add(disp);
            }
            orbitingCrystals.put(player.getUniqueId(), list);
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1.0f, 1.4f);

            final double[] angle = {0.0};
            handler.runTimer(player, AbilitySlot.ACTIVE_2, 1L, 1L, () -> {
                if (!state.isActive()) return;
                angle[0] += 0.12;
                List<ItemDisplay> crystals = orbitingCrystals.get(player.getUniqueId());
                if (crystals == null) return;
                for (int i = 0; i < crystals.size(); i++) {
                    ItemDisplay d = crystals.get(i);
                    if (!d.isValid()) continue;
                    double a = angle[0] + (2.0 * Math.PI * i / Math.max(1, crystals.size()));
                    Location loc = player.getLocation().add(Math.cos(a) * 1.4, 1.35, Math.sin(a) * 1.4);
                    d.teleport(loc);
                }
            });
            return;
        }

        if (state.getPhase() == AbilityPhase.ACTIVE && state.consumeCharge()) {
            List<ItemDisplay> crystals = orbitingCrystals.get(player.getUniqueId());
            if (crystals != null && !crystals.isEmpty()) {
                ItemDisplay removed = crystals.remove(crystals.size() - 1);
                if (removed.isValid()) removed.remove();
            }

            fireCrystalProjectile(player);
            if (state.getCharges() <= 0) {
                handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_2);
                clearOrbiting(player.getUniqueId());
                handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_2);
            }
        }
    }

    private void fireCrystalProjectile(Player player) {
        Location start = player.getEyeLocation().add(player.getEyeLocation().getDirection().multiply(0.8));
        Vector step = player.getEyeLocation().getDirection().normalize().multiply(1.4);

        ItemDisplay proj = player.getWorld().spawn(start, ItemDisplay.class, d -> {
            d.setItemStack(ItemStack.of(Material.AMETHYST_SHARD));
            d.setTransformation(new Transformation(
                    new Vector3f(0, 0, 0),
                    new AxisAngle4f(0, 0, 1, 0),
                    new Vector3f(0.7f, 0.7f, 0.7f),
                    new AxisAngle4f(0, 0, 1, 0)
            ));
        });
        player.getWorld().playSound(start, Sound.BLOCK_AMETHYST_BLOCK_BREAK, SoundCategory.PLAYERS, 1.0f, 1.6f);

        final int[] ticks = {0};
        final Location current = start.clone();
        Bukkit.getScheduler().runTaskTimer(handler.getPlugin(), task -> {
            if (!proj.isValid() || ticks[0]++ >= 25) {
                if (proj.isValid()) proj.remove();
                task.cancel();
                return;
            }
            current.add(step);
            proj.teleport(current);
            current.getWorld().spawnParticle(Particle.DUST, current, 1, 0, 0, 0, 0,
                    AbilityEffectCommons.dust(0x00E5FF, 1.0f));

            List<Player> hit = getNearbyEnemies(current, player, 1.2);
            if (!hit.isEmpty() || !current.getBlock().isPassable()) {
                if (!hit.isEmpty()) {
                    hit.get(0).damage(5.0, player);
                }
                current.getWorld().spawnParticle(Particle.END_ROD, current, 8, 0.2, 0.2, 0.2, 0.05);
                current.getWorld().playSound(current, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, SoundCategory.PLAYERS, 1.0f, 1.4f);
                proj.remove();
                task.cancel();
            }
        }, 1L, 1L);
    }

    private void clearOrbiting(UUID uuid) {
        List<ItemDisplay> list = orbitingCrystals.remove(uuid);
        if (list != null) {
            list.forEach(d -> {
                if (d.isValid()) d.remove();
            });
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
}
