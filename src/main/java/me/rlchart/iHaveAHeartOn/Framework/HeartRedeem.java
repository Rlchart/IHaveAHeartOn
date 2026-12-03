package me.rlchart.iHaveAHeartOn.Framework;

import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public class HeartRedeem implements Listener {

    private final AbilityHandler abilityHandler;

    public HeartRedeem(AbilityHandler abilityHandler) {
        this.abilityHandler = abilityHandler;
    }

    @EventHandler
    public void UseHeart(PlayerInteractEvent event){
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();

        if (HeartManager.hasHeart(player)) return;
        if (item.getType() != Material.ECHO_SHARD) return;
        HeartTypes heart = HeartTypes.fromItem(item);
        if (heart == null) return;

        item.setAmount(0); // must be set to "item.getAmount() - 1" if the item will be stackable
        player.playSound(player, Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.MASTER, 1, 2);
        //player.playSound(player, Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.MASTER, 1, 0);

        HeartManager.setHeart(player, heart);
        abilityHandler.notifyEquip(player, heart);
    }
}
