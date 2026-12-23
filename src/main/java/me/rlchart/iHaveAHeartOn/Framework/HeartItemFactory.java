package me.rlchart.iHaveAHeartOn.Framework;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class HeartItemFactory {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final Key FONT_TITLE = Key.key("minecraft", "upheavtt");
    private static final Key FONT_LORE = Key.key("minecraft", "minecraft-five");
    private static final Key DEFAULT_FONT_BOX = Key.key("minecraft", "box");
    private static final NamespacedKey HEART_KEY = new NamespacedKey("ihaveahearton", "heartid");
    private static final char BOX_TOP = '\uE200';
    private static final char BOX_MID = '\uE201';
    private static final char BOX_BOT = '\uE202';

    private static JavaPlugin plugin;
    private static File heartsFile;
    private static FileConfiguration heartsConfig;
    private static Map<String, String> variables = new LinkedHashMap<>();
    private static String footer = "";
    private static Key fontBox = DEFAULT_FONT_BOX;
    private static int boxWidth = 193;
    private static int boxPaddingLeft = 6;
    private static int boxOffsetX = 1;

    public static void init(JavaPlugin pluginInstance) {
        plugin = pluginInstance;
        heartsFile = new File(plugin.getDataFolder(), "hearts.yml");
        reload();
    }

    public static void shutdown() {
        plugin = null;
        heartsFile = null;
        heartsConfig = null;
        variables = new LinkedHashMap<>();
    }

    public static void reload() {
        if (plugin == null) return;
        if (!heartsFile.exists()) {
            plugin.saveResource("hearts.yml", false);
        }
        heartsConfig = YamlConfiguration.loadConfiguration(heartsFile);
        footer = heartsConfig.getString("footer", "");

        Map<String, String> loadedVariables = new LinkedHashMap<>();
        ConfigurationSection varSec = heartsConfig.getConfigurationSection("variables");
        if (varSec != null) {
            for (String key : varSec.getKeys(false)) {
                loadedVariables.put(key, varSec.getString(key, ""));
            }
        }
        variables = loadedVariables;

        ConfigurationSection boxSec = heartsConfig.getConfigurationSection("box");
        if (boxSec != null) {
            String fontStr = boxSec.getString("font", "minecraft:box");
            try {
                fontBox = Key.key(fontStr);
            } catch (IllegalArgumentException ignored) {
                fontBox = DEFAULT_FONT_BOX;
            }
            boxWidth = boxSec.getInt("width", 193);
            boxPaddingLeft = boxSec.getInt("padding-left", 6);
            boxOffsetX = boxSec.getInt("offset-x", 1);
        } else {
            fontBox = DEFAULT_FONT_BOX;
            boxWidth = 193;
            boxPaddingLeft = 6;
            boxOffsetX = 1;
        }
    }

    public static FileConfiguration getConfig() {
        return heartsConfig;
    }

    public static ItemStack fromConfig(ConfigurationSection sec) {
        Material mat = Material.matchMaterial(sec.getString("material", "ECHO_SHARD"));
        if (mat == null || !mat.isItem()) {
            mat = Material.ECHO_SHARD;
        }
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();

        String style = sec.getString("tooltip-style", "minecraft:heart");
        if (style != null && !style.isEmpty()) {
            NamespacedKey styleKey = NamespacedKey.fromString(style);
            if (styleKey != null) {
                meta.setTooltipStyle(styleKey);
            }
        }
        String model = sec.getString("item-model");
        if (model != null && !model.isEmpty()) {
            NamespacedKey modelKey = NamespacedKey.fromString(model);
            if (modelKey != null) {
                meta.setItemModel(modelKey);
            }
        }

        meta.customName(
                Component.text(sec.getString("name", "Herz"))
                        .color(TextColor.color(0xFEFFFF))
                        .shadowColor(ShadowColor.none())
                        .decoration(TextDecoration.ITALIC, false)
        );

        List<Component> lore = new ArrayList<>();
        String title = sec.getString("title", "HERZ");
        int offsetPx = sec.getInt("title-offset", 20);
        lore.add(Component.text(padPixels(offsetPx) + title)
                .font(FONT_TITLE)
                .color(TextColor.color(0x2B1E24))
                .shadowColor(ShadowColor.none())
                .decoration(TextDecoration.ITALIC, false));
        lore.add(Component.empty());
        lore.add(Component.empty());

        lore.addAll(buildLoreBody(sec, true));

        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    public static Dialog createInfoDialog(HeartTypes heart) {
        String key = heart.name().toLowerCase();
        ConfigurationSection sec = heartsConfig != null
                ? heartsConfig.getConfigurationSection("hearts." + key)
                : null;

        Component dialogTitle = Component.text("");

        ItemStack heartItem = createHeart(heart);
        ItemMeta dialogMeta = heartItem.getItemMeta();
        dialogMeta.setItemModel(NamespacedKey.minecraft("air"));
        heartItem.setItemMeta(dialogMeta);
        return Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(dialogTitle)
                        .canCloseWithEscape(true)
                        .body(List.of(
                                DialogBody.item(heartItem)
                                        .showDecorations(false)
                                        .showTooltip(true)
                                        .width(256)
                                        .height(256)
                                        .build()
                        ))
                        .build())
                .type(DialogType.notice())
        );
    }

    private static List<Component> buildLoreBody(ConfigurationSection sec, boolean includeFooter) {
        List<Component> lore = new ArrayList<>();
        boolean inBox = false;
        List<String> currentBox = new ArrayList<>();

        for (String line : sec.getStringList("lore")) {
            String trimmed = line.trim();
            if (trimmed.equalsIgnoreCase("[box]")) {
                if (inBox && !currentBox.isEmpty()) {
                    appendBox(lore, currentBox);
                    currentBox.clear();
                }
                inBox = true;
                continue;
            }
            if (trimmed.equalsIgnoreCase("[/box]")) {
                if (inBox) {
                    appendBox(lore, currentBox);
                    currentBox.clear();
                    inBox = false;
                }
                continue;
            }

            if (inBox) {
                currentBox.add(line);
                continue;
            }

            String resolved = applyVariables(line);
            if (resolved.isEmpty()) {
                lore.add(Component.empty());
            } else {
                lore.add(Component.empty()
                        .font(FONT_LORE)
                        .decoration(TextDecoration.ITALIC, false)
                        .append(MM.deserialize(resolved)));
            }
        }

        if (inBox && !currentBox.isEmpty()) {
            appendBox(lore, currentBox);
        }

        if (includeFooter && footer != null && !footer.isEmpty()) {
            lore.add(Component.empty()
                    .font(FONT_LORE)
                    .decoration(TextDecoration.ITALIC, false)
                    .append(MM.deserialize(applyVariables(footer))));
        }

        return lore;
    }

    private static void appendBox(List<Component> lore, List<String> boxLines) {
        if (boxLines.isEmpty()) return;
        for (int i = 0; i < boxLines.size(); i++) {
            char sliceChar;
            if (i == 0) {
                sliceChar = BOX_TOP;
            } else if (i == boxLines.size() - 1) {
                sliceChar = BOX_BOT;
            } else {
                sliceChar = BOX_MID;
            }
            lore.add(buildBoxLine(sliceChar, applyVariables(boxLines.get(i))));
        }
        if (boxLines.size() == 1) {
            lore.add(buildBoxLine(BOX_BOT, ""));
        }
    }

    private static Component buildBoxLine(char boxChar, String resolvedText) {
        Component offsetPrefix = null;
        if (boxOffsetX > 0) {
            offsetPrefix = Component.text(padPixels(boxOffsetX))
                    .font(FONT_TITLE)
                    .shadowColor(ShadowColor.none())
                    .decoration(TextDecoration.ITALIC, false);
        } else if (boxOffsetX < 0) {
            offsetPrefix = Component.text(padNegPixels(-boxOffsetX))
                    .font(fontBox)
                    .shadowColor(ShadowColor.none())
                    .decoration(TextDecoration.ITALIC, false);
        }

        Component bg = Component.text(String.valueOf(boxChar))
                .font(fontBox)
                .color(NamedTextColor.WHITE)
                .shadowColor(ShadowColor.none())
                .decoration(TextDecoration.ITALIC, false);

        Component linePrefix = offsetPrefix != null
                ? Component.empty().append(offsetPrefix).append(bg)
                : bg;

        if (resolvedText == null || resolvedText.isEmpty()) {
            return linePrefix;
        }
        int backPx = boxWidth + 1 - boxPaddingLeft;
        Component negSpace = Component.text(padNegPixels(backPx))
                .font(fontBox)
                .shadowColor(ShadowColor.none())
                .decoration(TextDecoration.ITALIC, false);
        Component text = Component.empty()
                .font(FONT_LORE)
                .decoration(TextDecoration.ITALIC, false)
                .append(MM.deserialize(resolvedText));
        return Component.empty()
                .append(linePrefix)
                .append(negSpace)
                .append(text);
    }

    private static String padNegPixels(int px) {
        if (px <= 0) return "";
        StringBuilder sb = new StringBuilder();
        int[] values = {128, 64, 32, 16, 8, 4, 2, 1};
        char[] chars = {'\uE217', '\uE216', '\uE215', '\uE214', '\uE213', '\uE212', '\uE211', '\uE210'};
        for (int i = 0; i < values.length; i++) {
            while (px >= values[i]) {
                sb.append(chars[i]);
                px -= values[i];
            }
        }
        return sb.toString();
    }

    private static String applyVariables(String line) {
        if (line == null || variables.isEmpty()) return line;
        String result = line;
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            result = result.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return result;
    }

    public static ItemStack createHeart(HeartTypes heart) {
        String key = heart.name().toLowerCase();
        ConfigurationSection sec = heartsConfig != null
                ? heartsConfig.getConfigurationSection("hearts." + key)
                : null;

        ItemStack item;
        if (sec != null) {
            item = fromConfig(sec);
        } else {
            item = new ItemStack(Material.ECHO_SHARD);
            ItemMeta fallbackMeta = item.getItemMeta();
            fallbackMeta.setTooltipStyle(NamespacedKey.fromString("minecraft:heart"));
            fallbackMeta.setItemModel(new NamespacedKey("minecraft", key));
            fallbackMeta.customName(
                    Component.text(heart.getDisplayName())
                            .color(TextColor.color(0xFEFFFF))
                            .shadowColor(ShadowColor.none())
                            .decoration(TextDecoration.ITALIC, false)
            );
            List<Component> fallbackLore = List.of(
                    Component.text(padPixels(20) + heart.getDisplayName().toUpperCase())
                            .font(FONT_TITLE)
                            .color(TextColor.color(0x2B1E24))
                            .shadowColor(ShadowColor.none())
                            .decoration(TextDecoration.ITALIC, false)
            );
            fallbackMeta.lore(fallbackLore);
            item.setItemMeta(fallbackMeta);
        }

        ItemMeta meta = item.getItemMeta();
        meta.setMaxStackSize(1);
        meta.getPersistentDataContainer().set(HEART_KEY, PersistentDataType.BYTE, (byte) heart.getId());
        item.setItemMeta(meta);
        return item;
    }

    private static String padPixels(int px) {
        if (px <= 0) return "";
        StringBuilder sb = new StringBuilder();
        int[] values = {64, 32, 16, 8, 4, 2, 1};
        char[] chars = {'\uE116', '\uE115', '\uE114', '\uE113', '\uE112', '\uE111', '\uE110'};
        for (int i = 0; i < values.length; i++) {
            while (px >= values[i]) {
                sb.append(chars[i]);
                px -= values[i];
            }
        }
        return sb.toString();
    }
}
