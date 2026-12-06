package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.AbilityEffectCommons;
import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class IronHeart extends HeartBase {

    private static final double UPGRADE_DURATION_SECONDS = 20.0;
    private static final double MAGNET_RANGE = 16.0;

    private final NamespacedKey upgradedTagKey;
    private final Map<UUID, Map<ItemStack, Map<Enchantment, Integer>>> originalEnchants = new HashMap<>();

    public IronHeart(AbilityHandler handler) {
        super(handler, HeartTypes.IRON_HEART);
        this.upgradedTagKey = key("metal_upgraded");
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
        boolean started = handler.startTimedAbility(player, type, AbilitySlot.ACTIVE_1, UPGRADE_DURATION_SECONDS,
                () -> revertUpgrades(player));
        if (!started) {
            player.sendMessage(MessageProviders.ErrorMessage("Metal Upgrade ist bereits aktiv!"));
            return;
        }

        Map<ItemStack, Map<Enchantment, Integer>> saved = new HashMap<>();
        for (ItemStack armor : player.getInventory().getArmorContents()) {
            upgradeItem(armor, saved);
        }
        upgradeItem(player.getInventory().getItemInMainHand(), saved);

        if (!saved.isEmpty()) {
            originalEnchants.put(player.getUniqueId(), saved);
        }

        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, SoundCategory.PLAYERS, 0.8f, 1.3f);
        AbilityEffectCommons.particleHelix(player.getLocation(), Particle.DUST, 1.0, 2.0, 1.5, 24,
                AbilityEffectCommons.dust(0xCFD8DC, 1.2f));
    }

    private void upgradeItem(ItemStack item, Map<ItemStack, Map<Enchantment, Integer>> saved) {
        if (item == null || item.getType().isAir() || item.getEnchantments().isEmpty()) return;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;

        Map<Enchantment, Integer> orig = new HashMap<>(item.getEnchantments());
        saved.put(item, orig);
        meta.getPersistentDataContainer().set(upgradedTagKey, PersistentDataType.BYTE, (byte) 1);
        for (Map.Entry<Enchantment, Integer> entry : orig.entrySet()) {
            meta.addEnchant(entry.getKey(), entry.getValue() + 1, true);
        }
        item.setItemMeta(meta);
    }

    private void revertUpgrades(Player player) {
        Map<ItemStack, Map<Enchantment, Integer>> saved = originalEnchants.remove(player.getUniqueId());
        if (saved == null) return;

        for (ItemStack item : player.getInventory().getContents()) {
            restoreTaggedItem(item, saved);
        }
        for (ItemStack item : player.getInventory().getArmorContents()) {
            restoreTaggedItem(item, saved);
        }
    }

    private void restoreTaggedItem(ItemStack item, Map<ItemStack, Map<Enchantment, Integer>> saved) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        if (!meta.getPersistentDataContainer().has(upgradedTagKey, PersistentDataType.BYTE)) return;

        meta.getPersistentDataContainer().remove(upgradedTagKey);
        Map<Enchantment, Integer> orig = saved.get(item);
        if (orig != null) {
            for (Enchantment ench : meta.getEnchants().keySet()) {
                meta.removeEnchant(ench);
            }
            for (Map.Entry<Enchantment, Integer> entry : orig.entrySet()) {
                meta.addEnchant(entry.getKey(), entry.getValue(), true);
            }
        }
        item.setItemMeta(meta);
    }

    @Override
    public void onActive2(Player player, AbilityState state) {
        Player target = getTargetPlayer(player, MAGNET_RANGE);
        if (target == null) {
            player.sendMessage(MessageProviders.ErrorMessage("Kein Spieler im Visier!"));
            return;
        }

        handler.startDefaultCooldown(player, type, AbilitySlot.ACTIVE_2);

        for (int step = 0; step < 4; step++) {
            final boolean push = (step % 2 == 0);
            handler.runLater(player, AbilitySlot.ACTIVE_2, step * 11L, () -> {
                if (!player.isOnline() || !target.isOnline() || !player.getWorld().equals(target.getWorld())) return;

                Vector dir = target.getLocation().toVector().subtract(player.getLocation().toVector());
                if (dir.lengthSquared() < 0.01) dir = player.getLocation().getDirection();
                dir.setY(0).normalize();

                Vector vel = push
                        ? dir.multiply(1.5).setY(0.4)
                        : dir.multiply(-1.45).setY(0.35);

                target.setVelocity(vel);
                target.damage(2.5, player);

                AbilityEffectCommons.particleLine(player, player.getEyeLocation(), target.getEyeLocation(),
                        Particle.DUST, 0.35, false, AbilityEffectCommons.dust(0x78909C, 1.2f));
                target.getWorld().playSound(target.getLocation(), Sound.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.7f, push ? 1.4f : 0.8f);
            });
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        revertUpgrades(event.getPlayer());
    }

    @Override
    public void onCleanup(Player player, AbilitySlot slot, AbilityState state) {
        if (slot == AbilitySlot.ACTIVE_1) {
            revertUpgrades(player);
        }
    }
}
