package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartManager;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.util.RayTraceResult;

import java.util.List;

public abstract class HeartBase implements Listener {
    protected final AbilityHandler handler;
    protected final HeartTypes type;

    protected HeartBase(AbilityHandler handler, HeartTypes type) {
        this.handler = handler;
        this.type = type;
    }

    public HeartTypes getType() {
        return type;
    }

    public void onActive1(Player player, AbilityState state) {}
    public void onActive2(Player player, AbilityState state) {}

    public void onEquip(Player player) {}
    public void onUnequip(Player player) {}

    public void onCleanup(Player player, AbilitySlot slot, AbilityState state) {}

    public void onDisable() {}

    public void onCooldownBlocked(Player player, AbilitySlot slot, AbilityState state) {
        player.sendMessage(MessageProviders.ErrorMessage(
                String.format("Noch %d Sekunden", state.getRemainingCooldownSeconds())
        ));
    }

    protected boolean hasThisHeart(Player player) {
        return HeartManager.getHeart(player) == this.type;
    }

    protected NamespacedKey key(String suffix) {
        return new NamespacedKey(handler.getPlugin(), type.name().toLowerCase() + "_" + suffix);
    }

    protected void applyTransientModifier(Player player, Attribute attribute, NamespacedKey key, double amount, AttributeModifier.Operation op) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(key);
        instance.addTransientModifier(new AttributeModifier(key, amount, op));
    }

    protected void removeModifier(Player player, Attribute attribute, NamespacedKey key) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) {
            instance.removeModifier(key);
        }
    }

    protected Player getTargetPlayer(Player caster, double maxDistance) {
        RayTraceResult result = caster.getWorld().rayTraceEntities(
                caster.getEyeLocation(),
                caster.getEyeLocation().getDirection(),
                maxDistance,
                0.5,
                entity -> entity instanceof Player target
                        && !target.getUniqueId().equals(caster.getUniqueId())
                        && target.getGameMode() != GameMode.SPECTATOR
                        && !SoulHeart.extractedSouls.containsKey(target.getUniqueId())
                        && !isTeammate(caster, target)
        );
        return (result != null && result.getHitEntity() instanceof Player target) ? target : null;
    }

    protected List<Player> getNearbyEnemies(Player caster, double radius) {
        return getNearbyEnemies(caster.getLocation(), caster, radius);
    }

    protected List<Player> getNearbyEnemies(Location center, Player caster, double radius) {
        return center.getNearbyPlayers(radius).stream()
                .filter(p -> !p.getUniqueId().equals(caster.getUniqueId()))
                .filter(p -> p.getGameMode() != GameMode.SPECTATOR)
                .filter(p -> !SoulHeart.extractedSouls.containsKey(p.getUniqueId()))
                .filter(p -> !isTeammate(caster, p))
                .toList();
    }

    protected List<LivingEntity> getNearbyEnemyEntities(Player caster, double radius) {
        return getNearbyEnemyEntities(caster.getLocation(), caster, radius);
    }

    protected List<LivingEntity> getNearbyEnemyEntities(Location center, Player caster, double radius) {
        return center.getNearbyLivingEntities(radius).stream()
                .filter(e -> !e.getUniqueId().equals(caster.getUniqueId()))
                .filter(e -> !e.isDead())
                .filter(e -> !(e instanceof ArmorStand stand && stand.isMarker()))
                .filter(e -> !(e instanceof Player p && (p.getGameMode() == GameMode.SPECTATOR || SoulHeart.extractedSouls.containsKey(p.getUniqueId()) || isTeammate(caster, p))))
                .toList();
    }

    protected boolean isTeammate(Player a, Player b) {
        return false; // connect to team system later if wanted
    }
}
