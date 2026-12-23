package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.HeartFunctions.Special.PlayerHandler;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

public class BloodHeart extends HeartBase {

    private static final double LIFESTEAL_DURATION_SECONDS = 12.0;
    private static final double LIFESTEAL_RATIO = 0.40;
    private static final double TRACKING_DURATION_SECONDS = 20.0;

    private static class TrackingGuiHolder implements InventoryHolder {
        @Override
        public @NotNull Inventory getInventory() {
            return Bukkit.createInventory(this, 27);
        }
    }

    private static final Class<?> PRELOADED_HOLDER = TrackingGuiHolder.class;

    public BloodHeart(AbilityHandler handler) {
        super(handler, HeartTypes.BLOOD_HEART);
    }

    @Override
    public void onEquip(Player player) {
        player.addPotionEffect(
                new PotionEffect(PotionEffectType.STRENGTH, PotionEffect.INFINITE_DURATION, 0, true, false, true));
    }

    @Override
    public void onUnequip(Player player) {
        player.removePotionEffect(PotionEffectType.STRENGTH);
    }

    @Override
    public void onActive1(Player player, AbilityState state) {
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_1, LIFESTEAL_DURATION_SECONDS,
                () -> handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_1));
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Lifesteal ist bereits aktiv!"));
            return;
        }

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_VILLAGER_CONVERTED, SoundCategory.PLAYERS,
                0.8f, 1.4f);
        AbilityEffectCommons.particleRing(player, player.getLocation().add(0, 0.2, 0),
                Particle.DUST, 1.1f, 20, false, AbilityEffectCommons.dust(0xE74C3C, 1.2f));
    }

    @EventHandler
    public void onMeleeHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker))
            return;
        if (!hasThisHeart(attacker))
            return;

        AbilityState state = handler.getState(attacker.getUniqueId(), AbilitySlot.ACTIVE_1);
        if (!state.isActive())
            return;

        AttributeInstance maxHp = attacker.getAttribute(Attribute.MAX_HEALTH);
        double max = maxHp != null ? maxHp.getValue() : 20.0;
        double heal = event.getFinalDamage() * LIFESTEAL_RATIO;
        attacker.setHealth(Math.min(max, attacker.getHealth() + heal));

        Location targetLoc = event.getEntity().getLocation().add(0, 1.0, 0);
        targetLoc.getWorld().spawnParticle(Particle.CRIMSON_SPORE, targetLoc, 10, 0.3, 0.3, 0.3, 0.02);
        AbilityEffectCommons.particleLine(attacker, targetLoc, attacker.getEyeLocation(),
                Particle.DUST, 0.3, false, AbilityEffectCommons.dust(0xE74C3C, 2f));
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        List<Player> targets = Bukkit.getOnlinePlayers().stream()
                .filter(p -> !p.getUniqueId().equals(player.getUniqueId()))
                .filter(p -> !PlayerHandler.isVanished(p))
                .filter(p -> !p.hasPotionEffect(PotionEffectType.INVISIBILITY))
                .map(p -> (Player) p)
                .toList();

        if (targets.isEmpty()) {
            player.sendMessage(MessageProviders.ErrorMessage("Keine anderen Spieler online!"));
            return;
        }

        int size = Math.min(54, Math.max(9, ((targets.size() + 8) / 9) * 9));
        Inventory gui = Bukkit.createInventory(new TrackingGuiHolder(), size,
                Component.text("Blood Tracking", NamedTextColor.RED));

        for (int i = 0; i < Math.min(targets.size(), size); i++) {
            Player target = targets.get(i);
            ItemStack head = ItemStack.of(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setOwningPlayer(target);
            meta.displayName(Component.text(target.getName(), NamedTextColor.RED).decoration(TextDecoration.ITALIC, false));
            meta.lore(null);
            meta.addItemFlags(ItemFlag.values());
            head.setItemMeta(meta);
            gui.setItem(i, head);
        }

        player.openInventory(gui);
    }

    @EventHandler
    public void onGuiClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof TrackingGuiHolder))
            return;
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player))
            return;
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() != Material.PLAYER_HEAD)
            return;
        if (!(clicked.getItemMeta() instanceof SkullMeta meta) || meta.getOwningPlayer() == null)
            return;

        UUID targetId = meta.getOwningPlayer().getUniqueId();
        player.closeInventory();

        Player target = Bukkit.getPlayer(targetId);
        if (target == null || !target.isOnline() || PlayerHandler.isVanished(target)) {
            player.sendMessage(MessageProviders.ErrorMessage("Spieler ist nicht mehr online!"));
            return;
        }

        AbilityState state = handler.getState(player.getUniqueId(), AbilitySlot.ACTIVE_2);
        state.putData("track_target", targetId);
        player.playSound(player.getLocation(), Sound.ENTITY_ENDER_EYE_LAUNCH, SoundCategory.PLAYERS, 1.0f, 1.0f);

        handler.runTimer(player, AbilitySlot.ACTIVE_2, 0L, 5L, () -> {
            Player t = Bukkit.getPlayer(targetId);
            if (t == null || !t.isOnline() || PlayerHandler.isVanished(t) || !t.getWorld().equals(player.getWorld()))
                return;

            Location start = player.getEyeLocation().subtract(0, 0.5, 0);
            Vector dir = t.getEyeLocation().toVector().subtract(start.toVector()).normalize();
            Location end = start.clone().add(dir.multiply(Math.min(6.0, start.distance(t.getEyeLocation()))));
            AbilityEffectCommons.particleLine(player, start, end, Particle.DUST, 0.35, true,
                    AbilityEffectCommons.dust(0xE74C3C, 2f));
        });

        handler.runLater(player, AbilitySlot.ACTIVE_2, (long) (TRACKING_DURATION_SECONDS * 20L),
                () -> handler.cancelTasks(player.getUniqueId(), AbilitySlot.ACTIVE_2));
        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_2);
    }

    @Override
    public void onDisable() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof TrackingGuiHolder) {
                player.closeInventory();
            }
        }
    }
}
