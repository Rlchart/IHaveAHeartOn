package me.rlchart.iHaveAHeartOn.HeartFunctions;

import com.destroystokyo.paper.event.player.PlayerStartSpectatingEntityEvent;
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
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class SoulHeart extends HeartBase {

    private static final double ZONE_DURATION_SECONDS = 15.0;
    private static final double ZONE_RADIUS = 6.0;
    private static final double EXTRACTION_RANGE = 12.0;

    private record ExtractedSoul(UUID bodyId, GameMode previousMode) {}

    public static Map<UUID, ExtractedSoul> extractedSouls = new HashMap<>();

    public SoulHeart(AbilityHandler handler) {
        super(handler, HeartTypes.SOUL_HEART);
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        Location center = player.getLocation().clone();
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_1, ZONE_DURATION_SECONDS,
                () -> handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1));
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Soul Zone ist bereits aktiv!"));
            return;
        }

        center.getWorld().playSound(center, Sound.PARTICLE_SOUL_ESCAPE, SoundCategory.PLAYERS, 1.2f, 0.8f);
        handler.runTimer(player, AbilitySlot.ACTIVE_1, 0L, 5L, () -> {
            if (!state.isActive()) return;
            AbilityEffectCommons.particleRing(player, center.clone().add(0, 0.2, 0),
                    Particle.SOUL_FIRE_FLAME, (float) ZONE_RADIUS, 28, false);
            AbilityEffectCommons.particleRing(player, center.clone().add(0, 0.1, 0),
                    Particle.DUST, (float) ZONE_RADIUS, 24, false, AbilityEffectCommons.dust(0x00ACC1, 1.2f));
            center.getWorld().spawnParticle(Particle.SOUL, center.clone().add(0, 1.0, 0), 4, 2.5, 0.8, 2.5, 0.02);

            for (Player enemy : getNearbyEnemies(center, player, ZONE_RADIUS)) {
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
        ArmorStand body = bodyLoc.getWorld().spawn(bodyLoc, ArmorStand.class, stand -> {
            stand.setGravity(false);
            stand.setInvulnerable(true);
            stand.setGlowing(true);
            stand.setBasePlate(false);
            stand.setArms(true);
            stand.customName(Component.text(target.getName() + "s Körper", NamedTextColor.AQUA));
            stand.setCustomNameVisible(true);

            ItemStack head = ItemStack.of(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setOwningPlayer(target);
            head.setItemMeta(meta);
            stand.getEquipment().setHelmet(head);
            stand.getEquipment().setChestplate(target.getInventory().getChestplate());
            stand.getEquipment().setLeggings(target.getInventory().getLeggings());
            stand.getEquipment().setBoots(target.getInventory().getBoots());
        });

        extractedSouls.put(target.getUniqueId(), new ExtractedSoul(body.getUniqueId(), target.getGameMode()));
        target.setGameMode(GameMode.SPECTATOR);

        Vector backDir = player.getLocation().getDirection().setY(0);
        if (backDir.lengthSquared() < 0.01) backDir = new Vector(0, 0, 1);
        backDir.normalize().multiply(10.0).setY(2.0);

        Location soulLoc = bodyLoc.clone().add(backDir);
        if (!soulLoc.getBlock().isPassable()) {
            soulLoc = bodyLoc.clone().add(0, 4.0, 0);
        }
        target.teleport(soulLoc);

        AbilityEffectCommons.particleLine(player, bodyLoc.clone().add(0, 1, 0), soulLoc,
                Particle.SOUL, 0.3, false);
        bodyLoc.getWorld().playSound(bodyLoc, Sound.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 0.8f, 1.5f);

        target.showTitle(Title.title(
                Component.text("Seele extrahiert!", NamedTextColor.AQUA),
                Component.text("Fliege zu deinem Körper und klicke ihn mit Linksklick an!", NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(4), Duration.ofMillis(400))
        ));

        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_2);
    }

    @EventHandler
    public void onStartSpectate(PlayerStartSpectatingEntityEvent event) {
        ExtractedSoul soul = extractedSouls.get(event.getPlayer().getUniqueId());
        if (soul == null) return;
        event.setCancelled(true);
        if (event.getNewSpectatorTarget().getUniqueId().equals(soul.bodyId())) {
            restoreSoul(event.getPlayer());
        }
    }

    @EventHandler
    public void onArmSwing(PlayerAnimationEvent event) {
        Player player = event.getPlayer();
        ExtractedSoul soul = extractedSouls.get(player.getUniqueId());
        if (soul == null) return;

        RayTraceResult hit = player.getWorld().rayTraceEntities(
                player.getEyeLocation(),
                player.getEyeLocation().getDirection(),
                4.5,
                0.6,
                entity -> entity.getUniqueId().equals(soul.bodyId())
        );
        if (hit != null) {
            restoreSoul(player);
        }
    }

    @EventHandler
    public void onInteractBody(PlayerInteractAtEntityEvent event) {
        ExtractedSoul soul = extractedSouls.get(event.getPlayer().getUniqueId());
        if (soul != null && event.getRightClicked().getUniqueId().equals(soul.bodyId())) {
            event.setCancelled(true);
            restoreSoul(event.getPlayer());
        }
    }

    @EventHandler
    public void onDamageBody(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        ExtractedSoul soul = extractedSouls.get(player.getUniqueId());
        if (soul != null && event.getEntity().getUniqueId().equals(soul.bodyId())) {
            event.setCancelled(true);
            restoreSoul(player);
        }
    }

    private void restoreSoul(Player player) {
        ExtractedSoul soul = extractedSouls.remove(player.getUniqueId());
        if (soul == null) return;

        if (Bukkit.getEntity(soul.bodyId()) instanceof ArmorStand stand) {
            Location loc = stand.getLocation();
            stand.remove();
            player.teleport(loc);
            loc.getWorld().playSound(loc, Sound.PARTICLE_SOUL_ESCAPE, SoundCategory.PLAYERS, 1.0f, 1.4f);
            AbilityEffectCommons.particleRing(player, loc.add(0, 0.2, 0), Particle.SOUL_FIRE_FLAME, 1.0f, 16, false);
        }
        player.setGameMode(soul.previousMode());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        restoreSoul(event.getPlayer());
    }
}
