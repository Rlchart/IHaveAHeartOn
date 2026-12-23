package me.rlchart.iHaveAHeartOn.Ability;

import me.rlchart.iHaveAHeartOn.Framework.HeartManager;
import me.rlchart.iHaveAHeartOn.Framework.HeartTypes;
import me.rlchart.iHaveAHeartOn.HeartFunctions.HeartBase;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public class AbilityHandler implements Listener {
    private final Plugin plugin;
    private final Map<HeartTypes, HeartBase> hearts = new EnumMap<>(HeartTypes.class);
    private final Map<UUID, Map<AbilitySlot, AbilityState>> states = new HashMap<>();
    private final Map<UUID, Map<AbilitySlot, List<BukkitTask>>> tasks = new HashMap<>();

    public AbilityHandler(Plugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    public Plugin getPlugin() {
        return plugin;
    }

    public void register(HeartBase heart) {
        hearts.put(heart.getType(), heart);
        plugin.getServer().getPluginManager().registerEvents(heart, plugin);
    }

    public AbilityState getState(UUID uuid, AbilitySlot slot) {
        return states
                .computeIfAbsent(uuid, k -> new EnumMap<>(AbilitySlot.class))
                .computeIfAbsent(slot, k -> new AbilityState());
    }

    public boolean areAllAbilitiesReady(UUID uuid) {
        Map<AbilitySlot, AbilityState> playerStates = states.get(uuid);
        if (playerStates == null || playerStates.isEmpty()) {
            return true;
        }
        for (AbilitySlot slot : AbilitySlot.values()) {
            AbilityState state = playerStates.get(slot);
            if (state != null && (state.getPhase() != AbilityPhase.READY || state.isOnCooldown())) {
                return false;
            }
        }
        return true;
    }

    public boolean trigger(Player player, AbilitySlot slot) {
        HeartTypes activeType = HeartManager.getHeart(player);
        if (activeType == null) return false;

        HeartBase heart = hearts.get(activeType);
        if (heart == null) return false;

        AbilityState state = getState(player.getUniqueId(), slot);

        if (player.getGameMode() == GameMode.CREATIVE
                && (state.getPhase() == AbilityPhase.COOLDOWN || state.isOnCooldown())) {
            state.setCooldownSeconds(0);
        }

        if (state.getPhase() == AbilityPhase.COOLDOWN && state.isOnCooldown()) {
            heart.onCooldownBlocked(player, slot, state);
            return false;
        }

        switch (slot) {
            case ACTIVE_1 -> heart.onActive1(player, state);
            case ACTIVE_2 -> heart.onActive2(player, state);
            case PASSIVE -> {}
        }
        return true;
    }

    public void startDefaultCooldown(Player player, HeartTypes type, AbilitySlot slot) {
        double cd = switch (slot) {
            case ACTIVE_1 -> type.getActive1Cooldown();
            case ACTIVE_2 -> type.getActive2Cooldown();
            case PASSIVE -> type.getPassiveCooldown();
        };
        startCooldown(player, slot, cd);
    }

    public void startCooldown(Player player, AbilitySlot slot, double seconds) {
        AbilityState state = getState(player.getUniqueId(), slot);
        state.clearSessionData();
        if (player.getGameMode() == GameMode.CREATIVE) {
            state.setCooldownSeconds(0);
            return;
        }
        state.setCooldownSeconds(seconds);
    }

    public BukkitTask runLater(Player player, AbilitySlot slot, long delayTicks, Runnable action) {
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, action, delayTicks);
        trackTask(player.getUniqueId(), slot, task);
        return task;
    }

    public BukkitTask runTimer(Player player, AbilitySlot slot, long delayTicks, long periodTicks, Runnable action) {
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, action, delayTicks, periodTicks);
        trackTask(player.getUniqueId(), slot, task);
        return task;
    }

    public boolean startTimedAbility(Player player, HeartTypes type, AbilitySlot slot, double durationSeconds, Runnable onEnd) {
        AbilityState state = getState(player.getUniqueId(), slot);
        if (state.isActive()) {
            return false;
        }
        state.setActiveDurationSeconds(durationSeconds);
        runLater(player, slot, (long) (durationSeconds * 20L), () -> {
            if (state.getPhase() == AbilityPhase.ACTIVE) {
                onEnd.run();
                startDefaultCooldown(player, type, slot);
            }
        });
        return true;
    }

    public void cancelTasks(UUID uuid, AbilitySlot slot) {
        Map<AbilitySlot, List<BukkitTask>> playerTasks = tasks.get(uuid);
        if (playerTasks == null) return;
        List<BukkitTask> list = playerTasks.remove(slot);
        if (list != null) list.forEach(BukkitTask::cancel);
    }

    public void cleanupPlayer(Player player) {
        UUID uuid = player.getUniqueId();
        HeartTypes type = HeartManager.getHeart(player);
        HeartBase heart = type != null ? hearts.get(type) : null;

        for (AbilitySlot slot : AbilitySlot.values()) {
            cancelTasks(uuid, slot);
            AbilityState state = getState(uuid, slot);
            if (heart != null && state.getPhase() != AbilityPhase.READY) {
                heart.onCleanup(player, slot, state);
            }
            state.clearSessionData();
            state.setPhase(AbilityPhase.READY);
        }
        if (heart != null) heart.onUnequip(player);
        states.remove(uuid);
        tasks.remove(uuid);
    }

    public void notifyEquip(Player player, HeartTypes type) {
        HeartBase heart = hearts.get(type);
        if (heart != null) heart.onEquip(player);
    }

    public void reequipOnlinePlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            HeartTypes type = HeartManager.getHeart(player);
            if (type != null) {
                notifyEquip(player, type);
            }
        }
    }

    public void cleanupAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            cleanupPlayer(player);
        }
        for (HeartBase heart : hearts.values()) {
            heart.onDisable();
        }
        for (Map<AbilitySlot, List<BukkitTask>> slotMap : tasks.values()) {
            for (List<BukkitTask> list : slotMap.values()) {
                list.forEach(BukkitTask::cancel);
            }
        }
        tasks.clear();
        states.clear();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        HeartManager.syncPlayer(player);
        HeartTypes type = HeartManager.getHeart(player);
        if (type != null) {
            notifyEquip(player, type);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        if (event.getNewGameMode() != GameMode.CREATIVE) return;
        Map<AbilitySlot, AbilityState> playerStates = states.get(event.getPlayer().getUniqueId());
        if (playerStates == null) return;
        for (AbilityState state : playerStates.values()) {
            if (state.getPhase() == AbilityPhase.COOLDOWN || state.isOnCooldown()) {
                state.setCooldownSeconds(0);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cleanupPlayer(event.getPlayer());
    }

    private void trackTask(UUID uuid, AbilitySlot slot, BukkitTask task) {
        tasks.computeIfAbsent(uuid, k -> new EnumMap<>(AbilitySlot.class))
                .computeIfAbsent(slot, k -> new ArrayList<>())
                .add(task);
    }
}