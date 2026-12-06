package me.rlchart.iHaveAHeartOn.TextVisuals;

import me.rlchart.iHaveAHeartOn.Ability.AbilityHandler;
import me.rlchart.iHaveAHeartOn.Ability.AbilitySlot;
import me.rlchart.iHaveAHeartOn.Ability.AbilityState;
import me.rlchart.iHaveAHeartOn.Framework.HeartManager;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Locale;

public class ActionbarStatus extends BukkitRunnable {
    private static final NamespacedKey ACTIONBAR_FONT = new NamespacedKey("minecraft", "actionbar");
    private static final Key ITEMS_ATLAS = Key.key("minecraft", "items");
    private static final String HEART_SPRITE_PREFIX = "item/hearts/";
    private static final int NORMAL_SIDE_LENGTH = 9;
    private static final String PADDING_CHAR = "\uF005";
    private static final String NARROW_PADDING_CHAR = "\uF006";
    private static final TextColor HEART_SYMBOL_COLOR = TextColor.color(253, 253, 253);
    private static final TextColor HEART_SYMBOL_STATIC_COLOR = TextColor.color(253, 253, 252);
    private static final TextColor HEART_SPRITE_COLOR = TextColor.color(253, 253, 254);
    private final AbilityHandler abilityHandler;

    public ActionbarStatus(AbilityHandler abilityHandler) {
        this.abilityHandler = abilityHandler;
    }

    @Override
    public void run() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            HeartTypes activeHeart = HeartManager.getHeart(player);

            if (activeHeart == null) {
                player.sendActionBar(Component.text()
                        .append(Component.text("\uE000").color(HEART_SYMBOL_COLOR))
                        .append(Component.text("\uF007"))
                        .shadowColor(ShadowColor.none())
                        .font(ACTIONBAR_FONT)
                        .build());
                continue;
            }

            String a1 = formatState(abilityHandler.getState(player.getUniqueId(), AbilitySlot.ACTIVE_1));
            AbilitySlot rightSlot = (activeHeart.getActive2Cooldown() == 0 && activeHeart.hasPassive()
                    && activeHeart.getPassiveCooldown() > 0)
                            ? AbilitySlot.PASSIVE
                            : AbilitySlot.ACTIVE_2;
            String a2 = formatState(abilityHandler.getState(player.getUniqueId(), rightSlot));

            String leftRaw = a1 + " - ";
            String rightRaw = " - " + a2;

            int leftNarrow = countNarrowChars(leftRaw);
            int rightNarrow = countNarrowChars(rightRaw);

            String left = padSide(leftRaw, leftNarrow, rightNarrow, true);
            String right = padSide(rightRaw, rightNarrow, leftNarrow, false);

            String heartSuffix = activeHeart.isAnimated() ? "\uF007" : "\uF007\uF007";
            Component heartComponent;
            if (activeHeart.isAnimated() && HeartManager.isAnimated(player)) {
                heartComponent = Component.object(ObjectContents.sprite(
                        ITEMS_ATLAS,
                        Key.key("minecraft", HEART_SPRITE_PREFIX + activeHeart.name().toLowerCase(Locale.ROOT))
                )).color(HEART_SPRITE_COLOR).shadowColor(ShadowColor.none());
            } else {
                TextColor symbolColor = (activeHeart.isAnimated() && !HeartManager.isAnimated(player))
                        ? HEART_SYMBOL_STATIC_COLOR
                        : HEART_SYMBOL_COLOR;
                heartComponent = Component.text(activeHeart.getSymbol()).color(symbolColor);
            }
            Component actionBar = Component.text()
                    .append(Component.text(left))
                    .append(heartComponent)
                    .append(Component.text(heartSuffix + right))
                    .shadowColor(ShadowColor.none())
                    .font(ACTIONBAR_FONT)
                    .build();

            player.sendActionBar(actionBar);
        }
    }

    private String padSide(String side, int ownNarrowCount, int otherNarrowCount, boolean padStart) {
        int normalLength = side.length() - ownNarrowCount;
        int normalPadding = Math.max(0, NORMAL_SIDE_LENGTH - normalLength);
        int narrowPadding = Math.max(0, otherNarrowCount - ownNarrowCount);
        if (normalPadding == 0 && narrowPadding == 0) {
            return side;
        }
        String padding = PADDING_CHAR.repeat(normalPadding) + NARROW_PADDING_CHAR.repeat(narrowPadding);
        return padStart ? padding + side : side + padding;
    }

    private int countNarrowChars(String text) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '.' || c == ',') {
                count++;
            }
        }
        return count;
    }

    private String formatState(AbilityState state) {
        return switch (state.getPhase()) {
            case READY -> "Bereit";
            case CHARGING -> String.format("%.0f%%", state.getChargeProgress(90.0) * 100);
            case ACTIVE -> state.getCharges() > 0
                    ? state.getCharges() + "x"
                    : (state.getRemainingActiveSeconds() > 0
                            ? String.format("%.1fs", state.getRemainingActiveSeconds())
                            : "Aktiv");
            case COOLDOWN -> String.format("%.0fs", Math.ceil(state.getRemainingCooldownSeconds()));
        };
    }
}