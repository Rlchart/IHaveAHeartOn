package me.rlchart.iHaveAHeartOn.HeartFunctions;

import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartManager;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.TextVisuals.MessageProviders;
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

    // Pflicht/Optional für jedes Herz
    public void onActive1(Player player, AbilityState state) {}
    public void onActive2(Player player, AbilityState state) {}

    // Für Passives (z. B. Life Herz 12 Herzen, Blood Herz Strength I)
    public void onEquip(Player player) {}
    public void onUnequip(Player player) {}

    // Aufräumen bei Quit, Withdraw oder Tod (z. B. Miniature, Ghost Mode, Soul Extraction)
    public void onCleanup(Player player, AbilitySlot slot, AbilityState state) {}

    public void onCooldownBlocked(Player player, AbilitySlot slot, AbilityState state) {
        player.sendMessage(MessageProviders.ErrorMessage(
                String.format("Noch %.1fs Cooldown!", state.getRemainingCooldownSeconds())
        ));
    }

    // Einzeiler für @EventHandler in den einzelnen Herzen
    protected boolean hasThisHeart(Player player) {
        return HeartManager.getHeart(player) == this.type;
    }

    // Raycast auf anvisierten Gegner
    protected Player getTargetPlayer(Player caster, double maxDistance) {
        RayTraceResult result = caster.getWorld().rayTraceEntities(
                caster.getEyeLocation(),
                caster.getEyeLocation().getDirection(),
                maxDistance,
                0.5,
                entity -> entity instanceof Player target
                        && !target.getUniqueId().equals(caster.getUniqueId())
                        && !isTeammate(caster, target)
        );
        return (result != null && result.getHitEntity() instanceof Player target) ? target : null;
    }

    // Alle Gegner im Radius
    protected List<Player> getNearbyEnemies(Player caster, double radius) {
        return caster.getLocation().getNearbyPlayers(radius).stream()
                .filter(p -> !p.getUniqueId().equals(caster.getUniqueId()))
                .filter(p -> !isTeammate(caster, p))
                .toList();
    }

    protected boolean isTeammate(Player a, Player b) {
        return false; // später ans Team-System anbinden
    }
}