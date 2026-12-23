package me.rlchart.iHaveAHeartOn.Framework;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class HeartManager {

    private static final NamespacedKey ANIMATED_KEY = new NamespacedKey("ihaveahearton", "heart_animated");
    private static final NamespacedKey ACTIONBAR_FIX_KEY = new NamespacedKey("ihaveahearton", "actionbar_fix");
    private static final NamespacedKey RIFT_BORDER_FANCY_KEY = new NamespacedKey("ihaveahearton", "rift_border_fancy");
    private static final NamespacedKey ACTIVE_HEART_KEY = new NamespacedKey("ihaveahearton", "active_heart");
    private static final Map<UUID, HeartTypes> activeHearts = new HashMap<>();
    private static final Set<UUID> riftBorderFancyPlayers = ConcurrentHashMap.newKeySet();
    private static JavaPlugin plugin;
    private static File playersFile;
    private static FileConfiguration playersConfig;

    public static void init(JavaPlugin pluginInstance) {
        plugin = pluginInstance;
        plugin.getDataFolder().mkdirs();
        playersFile = new File(plugin.getDataFolder(), "players.yml");
        playersConfig = playersFile.exists()
                ? YamlConfiguration.loadConfiguration(playersFile)
                : new YamlConfiguration();
        for (Player player : Bukkit.getOnlinePlayers()) {
            writePlayerToConfig(player);
        }
        if (!playersFile.exists() || !Bukkit.getOnlinePlayers().isEmpty()) {
            savePlayersConfig();
        }
    }

    public static void shutdown() {
        if (playersConfig != null && playersFile != null) {
            savePlayersConfig();
        }
        clearCache();
        plugin = null;
        playersFile = null;
        playersConfig = null;
    }

    public static void syncPlayer(Player player) {
        writePlayerToConfig(player);
        savePlayersConfig();
    }

    private static void writePlayerToConfig(Player player) {
        if (playersConfig == null || player == null) {
            return;
        }
        String base = "players." + player.getUniqueId() + ".";
        HeartTypes heart = getHeart(player);
        playersConfig.set(base + "name", player.getName());
        playersConfig.set(base + "heart", heart != null ? heart.name() : null);
        playersConfig.set(base + "helpme.animated", isAnimated(player));
        playersConfig.set(base + "helpme.my_heart_is_gone", isActionbarFix(player));
        playersConfig.set(base + "helpme.make_rift_border_fancy", isRiftBorderFancy(player));
    }

    private static void savePlayersConfig() {
        if (playersConfig == null || playersFile == null) {
            return;
        }
        File parent = playersFile.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        try {
            playersConfig.save(playersFile);
        } catch (IOException e) {
            if (plugin != null) {
                plugin.getLogger().warning("Could not save players.yml: " + e.getMessage());
            }
        }
    }

    public static void setHeart(Player player, HeartTypes heart) {
        activeHearts.put(player.getUniqueId(), heart);
        player.getPersistentDataContainer().set(ACTIVE_HEART_KEY, PersistentDataType.BYTE, (byte) heart.getId());
        syncPlayer(player);
    }

    public static void removeHeart(Player player) {
        activeHearts.remove(player.getUniqueId());
        player.getPersistentDataContainer().remove(ACTIVE_HEART_KEY);
        syncPlayer(player);
    }

    public static HeartTypes getHeart(Player player) {
        HeartTypes cached = activeHearts.get(player.getUniqueId());
        if (cached != null) {
            return cached;
        }
        Byte id = player.getPersistentDataContainer().get(ACTIVE_HEART_KEY, PersistentDataType.BYTE);
        if (id == null) {
            return null;
        }
        HeartTypes resolved = HeartTypes.fromId(id);
        if (resolved != null) {
            activeHearts.put(player.getUniqueId(), resolved);
        }
        return resolved;
    }

    public static boolean hasHeart(Player player) {
        return getHeart(player) != null;
    }

    public static void clearCache() {
        activeHearts.clear();
        riftBorderFancyPlayers.clear();
    }

    public static void setAnimated(Player player, boolean animated) {
        player.getPersistentDataContainer().set(ANIMATED_KEY, PersistentDataType.BOOLEAN, animated);
        syncPlayer(player);
    }

    public static boolean isAnimated(Player player) {
        return player.getPersistentDataContainer().getOrDefault(ANIMATED_KEY, PersistentDataType.BOOLEAN, true);
    }

    public static void setActionbarFix(Player player, boolean enabled) {
        player.getPersistentDataContainer().set(ACTIONBAR_FIX_KEY, PersistentDataType.BOOLEAN, enabled);
        syncPlayer(player);
    }

    public static boolean isActionbarFix(Player player) {
        return player.getPersistentDataContainer().getOrDefault(ACTIONBAR_FIX_KEY, PersistentDataType.BOOLEAN, false);
    }

    public static void setRiftBorderFancy(Player player, boolean enabled) {
        player.getPersistentDataContainer().set(RIFT_BORDER_FANCY_KEY, PersistentDataType.BOOLEAN, enabled);
        if (enabled) {
            riftBorderFancyPlayers.add(player.getUniqueId());
        } else {
            riftBorderFancyPlayers.remove(player.getUniqueId());
        }
        syncPlayer(player);
    }

    public static boolean isRiftBorderFancy(Player player) {
        boolean enabled = player.getPersistentDataContainer().getOrDefault(RIFT_BORDER_FANCY_KEY, PersistentDataType.BOOLEAN, false);
        if (enabled) {
            riftBorderFancyPlayers.add(player.getUniqueId());
        } else {
            riftBorderFancyPlayers.remove(player.getUniqueId());
        }
        return enabled;
    }

    public static boolean isRiftBorderFancy(UUID playerId) {
        return riftBorderFancyPlayers.contains(playerId);
    }

    public static void syncRiftBorderFancy(Player player) {
        isRiftBorderFancy(player);
    }

    public static void unloadPlayer(UUID playerId) {
        riftBorderFancyPlayers.remove(playerId);
    }

    public static ItemStack giveHeart(HeartTypes heart) {
        return HeartItemFactory.createHeart(heart);
    }

    public static void giveItem(Player player, ItemStack item) {
        HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(item);

        for (ItemStack drop : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), drop);
        }
    }
}
