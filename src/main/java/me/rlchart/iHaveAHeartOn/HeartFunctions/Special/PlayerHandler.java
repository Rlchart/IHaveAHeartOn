package me.rlchart.iHaveAHeartOn.HeartFunctions.Special;

import com.destroystokyo.paper.event.server.AsyncTabCompleteEvent;
import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.protocol.vector.positionpath.LinearPositionPath;
import com.github.retrooper.packetevents.protocol.vector.positionpath.PositionPath;
import com.github.retrooper.packetevents.protocol.vector.positionpath.SteppedPositionPath;
import com.github.retrooper.packetevents.protocol.world.waypoint.EmptyWaypointInfo;
import com.github.retrooper.packetevents.protocol.world.waypoint.TrackedWaypoint;
import com.github.retrooper.packetevents.protocol.world.waypoint.WaypointIcon;
import com.github.retrooper.packetevents.util.Either;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientSpectate;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientSpectateEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerActionBar;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerCamera;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerCustomChatCompletions;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEffect;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityPositionSync;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntitySoundEffect;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoRemove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSystemChatMessage;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTabComplete;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWaypoint;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.TabCompleteEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class PlayerHandler implements Listener {

    private static final String TARGET_NAME = "Tqpez";
    private static final String HIDDEN_TAG_TEAM = "hidden_nametag";
    private static final String VANISH_SKIN_VALUE = "ewogICJ0aW1lc3RhbXAiIDogMTc5NjMzMDYyOTM4NywKICAicHJvZmlsZUlkIiA6ICJjNGRiNjkxZDNkYmU0ZWI5YThiNjgzM2I4ODNkYmM0NCIsCiAgInByb2ZpbGVOYW1lIiA6ICJpbW5reXkiLAogICJzaWduYXR1cmVSZXF1aXJlZCIgOiB0cnVlLAogICJ0ZXh0dXJlcyIgOiB7CiAgICAiU0tJTiIgOiB7CiAgICAgICJ1cmwiIDogImh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNzM3YjY1MGJhNGI0OWMwNTQ5MzU2NzlhYzVjMzQwODk0MDVjZjIzODRhMzNjODVhOGI3MTNjNDg1ZGUwMjlkOSIsCiAgICAgICJtZXRhZGF0YSIgOiB7CiAgICAgICAgIm1vZGVsIiA6ICJzbGltIgogICAgICB9CiAgICB9CiAgfQp9";
    private static final String VANISH_SKIN_SIGNATURE = "D23Qhq+U3qf5INd5rO41ZQLqxUHsB16x4+GuHLmABQzFLaT8+8l9hLJp1V/2TURZNEIgGrcQnJCc92BQzp8v1JA1suubdKr23qwpb547iTN/aybdJ20YW8/61cwMAAVbOcl8Q7kTR3LX2uz2rPlyir1fhryUSSdazLbyZhWQu2OqqCrRisHkckHr8zpJypn6VjgDhpSOkW4lgP03XrfY0ETwRHUdjZzg8HfXr1FZSGXET3nu+qLKVTHtjjS86xbom7cAvYqaj4PoQwCk1tpRraMhOfjLz9eAFjhMc0gQ77W+0fErQpQ7JImAAdNIO3gQJ80kM/2ufbBEnphf9lIxzjo4WEs6eGTiK8yhNnfCKEjFqIRClPWXl9naiG16mqTKHhuRa13XsecBlA2goPio0huKOWKQIR2LKSMafApaDe0IdVcKT9rh/Eo3w3deLtGauJL0U2/To9zDGt1HP6kaPTM1lo3ESQcOByEp583ZuqTFKUbc6bBVxwQ9yzgsfJcFh6EgiJ5Ex6kwl4e0QvvpBBQ21PmId7XUaw6shlPuxoQaVmTcsGeJZtHLNlfxztjMHy0k/UnRfnYFbfOr24u4FtqHJ09iT0RibfvM7G8t4up1UgHoCWgi9wiUki7o3M0CyhSfrhrN+dqcxe0XFcnUC81HvFYYsDrHVlLV5psWpGo=";
    private static final double BOX_ANGLE_DEGREES = 40.0;
    private static final double TAN_HALF_BOX = Math.tan(Math.toRadians(BOX_ANGLE_DEGREES));
    private static final double SHADOW_Y_OFFSET = 1.05;
    private static final double SPRINT_STEP_DISTANCE = 0.45;
    private static final double STEP_PARTICLE_RANGE_SQUARED = 48.0 * 48.0;
    private static final Vector WORLD_UP = new Vector(0, 1, 0);
    private static final Pattern SELECTOR_PATTERN = Pattern.compile("(?<=\\s)@([apre])(\\[([^\\]]*)\\])?(?=\\s|$)");
    private static final Set<String> MSG_COMMANDS = Set.of("msg", "tell", "w", "whisper", "minecraft:msg", "minecraft:tell", "minecraft:w");

    private static volatile PlayerHandler instance;

    private final JavaPlugin plugin;
    private final Set<UUID> hiddenForViewers = ConcurrentHashMap.newKeySet();
    private final ConcurrentHashMap<UUID, AtomicInteger> infoRemoveTokens = new ConcurrentHashMap<>();
    private final BukkitTask visibilityTask;
    private volatile boolean vanishEnabled = false;
    private volatile int targetEntityId = -1;
    private volatile UUID targetUuid = null;
    private volatile String targetName = TARGET_NAME;
    private PacketListenerCommon packetListener;
    private ProfileProperty originalTexturesProperty;
    private Location lastStepLocation = null;
    private double stepDistanceAccumulated = 0.0;

    public PlayerHandler(JavaPlugin plugin) {
        instance = this;
        this.plugin = plugin;
        registerScheduleSubcommand();
        registerPacketListener();
        if (vanishEnabled) {
            Player target = getTargetPlayer();
            syncTargetIdentity(target);
            if (target != null) {
                applyTargetProperties(target);
                applyVanishSkin(target);
                unlistFromAll(target);
                sendEmptyEquipmentToAll(target);
                schedulePlayerInfoRemoveToAll(target);
                sendWaypointUntrackToAll(target);
            }
        }
        this.visibilityTask = Bukkit.getScheduler().runTaskTimer(plugin, this::updateVisibility, 0L, 1L);
    }

    private void syncTargetIdentity(Player target) {
        if (target != null && target.isOnline()) {
            targetEntityId = target.getEntityId();
            targetUuid = target.getUniqueId();
            targetName = target.getName();
        } else {
            targetEntityId = -1;
            targetUuid = null;
            targetName = TARGET_NAME;
        }
    }

    private void registerPacketListener() {
        if (!Bukkit.getPluginManager().isPluginEnabled("packetevents")) {
            return;
        }
        this.packetListener = PacketEvents.getAPI().getEventManager().registerListener(
                new PacketListenerAbstract(PacketListenerPriority.NORMAL) {
                    @Override
                    public void onPacketSend(PacketSendEvent event) {
                        if (!vanishEnabled || event.getUser() == null) {
                            return;
                        }
                        UUID viewerUuid = event.getUser().getUUID();
                        int tid = targetEntityId;
                        UUID tUuid = targetUuid;
                        if (viewerUuid != null && viewerUuid.equals(tUuid)) {
                            return;
                        }

                        PacketTypeCommon type = event.getPacketType();
                        if (type == PacketType.Play.Server.SPAWN_ENTITY) {
                            if (tid == -1) {
                                return;
                            }
                            WrapperPlayServerSpawnEntity wrapper = new WrapperPlayServerSpawnEntity(event);
                            if (wrapper.getEntityId() == tid) {
                                Vector3d pos = wrapper.getPosition();
                                wrapper.setPosition(new Vector3d(pos.getX(), pos.getY() - SHADOW_Y_OFFSET, pos.getZ()));
                                event.markForReEncode(true);
                                if (tUuid != null && viewerUuid != null) {
                                    UserProfile profile = new UserProfile(tUuid, targetName, vanishTextureProperties());
                                    WrapperPlayServerPlayerInfoUpdate.PlayerInfo info = new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(
                                            profile,
                                            false,
                                            0,
                                            GameMode.SURVIVAL,
                                            null,
                                            null
                                    );
                                    event.getUser().sendPacketSilently(new WrapperPlayServerPlayerInfoUpdate(
                                            EnumSet.of(WrapperPlayServerPlayerInfoUpdate.Action.ADD_PLAYER),
                                            info
                                    ));
                                    schedulePlayerInfoRemove(viewerUuid, tUuid);
                                }
                            }
                        } else if (type == PacketType.Play.Server.ENTITY_TELEPORT) {
                            if (tid == -1) {
                                return;
                            }
                            WrapperPlayServerEntityTeleport wrapper = new WrapperPlayServerEntityTeleport(event);
                            if (wrapper.getEntityId() == tid) {
                                Vector3d pos = wrapper.getPosition();
                                wrapper.setPosition(new Vector3d(pos.getX(), pos.getY() - SHADOW_Y_OFFSET, pos.getZ()));
                                event.markForReEncode(true);
                            }
                        } else if (type == PacketType.Play.Server.ENTITY_POSITION_SYNC) {
                            if (tid == -1) {
                                return;
                            }
                            WrapperPlayServerEntityPositionSync wrapper = new WrapperPlayServerEntityPositionSync(event);
                            if (wrapper.getId() == tid) {
                                PositionPath path = wrapper.getPosition();
                                if (path instanceof LinearPositionPath linear) {
                                    Vector3d end = linear.getEndPosition();
                                    wrapper.setPosition(new LinearPositionPath(new Vector3d(end.getX(), end.getY() - SHADOW_Y_OFFSET, end.getZ())));
                                    event.markForReEncode(true);
                                } else if (path instanceof SteppedPositionPath stepped) {
                                    List<SteppedPositionPath.Step> shifted = new ArrayList<>(stepped.getSteps().size());
                                    for (SteppedPositionPath.Step step : stepped.getSteps()) {
                                        shifted.add(new SteppedPositionPath.Step(step.x(), step.y() - SHADOW_Y_OFFSET, step.z(), step.tickOffset()));
                                    }
                                    wrapper.setPosition(new SteppedPositionPath(shifted));
                                    event.markForReEncode(true);
                                } else if (wrapper.getValues() != null) {
                                    Vector3d pos = wrapper.getValues().getPosition();
                                    wrapper.getValues().setPosition(new Vector3d(pos.getX(), pos.getY() - SHADOW_Y_OFFSET, pos.getZ()));
                                    event.markForReEncode(true);
                                }
                            }
                        } else if (type == PacketType.Play.Server.ENTITY_EQUIPMENT) {
                            if (tid == -1) {
                                return;
                            }
                            WrapperPlayServerEntityEquipment wrapper = new WrapperPlayServerEntityEquipment(event);
                            if (wrapper.getEntityId() == tid) {
                                List<Equipment> original = wrapper.getEquipment();
                                List<Equipment> empty = new ArrayList<>(original.size());
                                for (Equipment eq : original) {
                                    empty.add(new Equipment(eq.getSlot(), com.github.retrooper.packetevents.protocol.item.ItemStack.EMPTY));
                                }
                                wrapper.setEquipment(empty);
                                event.markForReEncode(true);
                            }
                        } else if (type == PacketType.Play.Server.PLAYER_INFO_UPDATE) {
                            if (tUuid == null) {
                                return;
                            }
                            WrapperPlayServerPlayerInfoUpdate wrapper = new WrapperPlayServerPlayerInfoUpdate(event);
                            List<WrapperPlayServerPlayerInfoUpdate.PlayerInfo> entries = wrapper.getEntries();
                            List<WrapperPlayServerPlayerInfoUpdate.PlayerInfo> filtered = new ArrayList<>(entries.size());
                            boolean removed = false;
                            for (WrapperPlayServerPlayerInfoUpdate.PlayerInfo entry : entries) {
                                if (tUuid.equals(entry.getProfileId())) {
                                    removed = true;
                                } else {
                                    filtered.add(entry);
                                }
                            }
                            if (removed) {
                                if (filtered.isEmpty()) {
                                    event.setCancelled(true);
                                } else {
                                    wrapper.setEntries(filtered);
                                    event.markForReEncode(true);
                                }
                            }
                        } else if (type == PacketType.Play.Server.TAB_COMPLETE) {
                            WrapperPlayServerTabComplete wrapper = new WrapperPlayServerTabComplete(event);
                            List<WrapperPlayServerTabComplete.CommandMatch> matches = wrapper.getCommandMatches();
                            List<WrapperPlayServerTabComplete.CommandMatch> filtered = new ArrayList<>(matches.size());
                            boolean removed = false;
                            for (WrapperPlayServerTabComplete.CommandMatch match : matches) {
                                String text = match.getText();
                                if (text != null && (text.equalsIgnoreCase(TARGET_NAME) || text.equalsIgnoreCase(targetName))) {
                                    removed = true;
                                } else {
                                    filtered.add(match);
                                }
                            }
                            if (removed) {
                                wrapper.setCommandMatches(filtered);
                                event.markForReEncode(true);
                            }
                        } else if (type == PacketType.Play.Server.CUSTOM_CHAT_COMPLETIONS) {
                            WrapperPlayServerCustomChatCompletions wrapper = new WrapperPlayServerCustomChatCompletions(event);
                            List<String> entries = wrapper.getEntries();
                            List<String> filtered = new ArrayList<>(entries.size());
                            boolean removed = false;
                            for (String entry : entries) {
                                if (entry != null && (entry.equalsIgnoreCase(TARGET_NAME) || entry.equalsIgnoreCase(targetName))) {
                                    removed = true;
                                } else {
                                    filtered.add(entry);
                                }
                            }
                            if (removed) {
                                if (filtered.isEmpty()) {
                                    event.setCancelled(true);
                                } else {
                                    wrapper.setEntries(filtered);
                                    event.markForReEncode(true);
                                }
                            }
                        } else if (type == PacketType.Play.Server.ACTION_BAR) {
                            WrapperPlayServerActionBar wrapper = new WrapperPlayServerActionBar(event);
                            if (containsTargetName(wrapper.getActionBarText())) {
                                event.setCancelled(true);
                            }
                        } else if (type == PacketType.Play.Server.SYSTEM_CHAT_MESSAGE) {
                            WrapperPlayServerSystemChatMessage wrapper = new WrapperPlayServerSystemChatMessage(event);
                            if (wrapper.isOverlay() && containsTargetName(wrapper.getMessage())) {
                                event.setCancelled(true);
                            }
                        } else if (type == PacketType.Play.Server.WAYPOINT) {
                            WrapperPlayServerWaypoint wrapper = new WrapperPlayServerWaypoint(event);
                            if (wrapper.getOperation() != WrapperPlayServerWaypoint.Operation.UNTRACK
                                    && matchesTargetWaypoint(wrapper.getWaypoint(), tUuid)) {
                                event.setCancelled(true);
                            }
                        } else if (type == PacketType.Play.Server.CAMERA) {
                            if (tid != -1 && new WrapperPlayServerCamera(event).getCameraId() == tid) {
                                event.setCancelled(true);
                            }
                        } else if (type == PacketType.Play.Server.ENTITY_SOUND_EFFECT) {
                            if (tid != -1 && new WrapperPlayServerEntitySoundEffect(event).getEntityId() == tid) {
                                event.setCancelled(true);
                            }
                        } else if (type == PacketType.Play.Server.ENTITY_EFFECT) {
                            if (tid != -1 && new WrapperPlayServerEntityEffect(event).getEntityId() == tid) {
                                event.setCancelled(true);
                            }
                        }
                    }

                    @Override
                    public void onPacketReceive(PacketReceiveEvent event) {
                        if (!vanishEnabled || event.getUser() == null) {
                            return;
                        }
                        UUID senderUuid = event.getUser().getUUID();
                        UUID tUuid = targetUuid;
                        int tid = targetEntityId;
                        if (senderUuid != null && senderUuid.equals(tUuid)) {
                            return;
                        }

                        PacketTypeCommon type = event.getPacketType();
                        if (type == PacketType.Play.Client.SPECTATE) {
                            if (tUuid != null && tUuid.equals(new WrapperPlayClientSpectate(event).getTargetUUID())) {
                                event.setCancelled(true);
                            }
                        } else if (type == PacketType.Play.Client.SPECTATE_ENTITY) {
                            if (tid != -1) {
                                WrapperPlayClientSpectateEntity wrapper = new WrapperPlayClientSpectateEntity(event);
                                if (wrapper.hasEntityId() && wrapper.getEntityId() == tid) {
                                    event.setCancelled(true);
                                }
                            }
                        }
                    }
                }
        );
    }

    private void sendEmptyEquipmentToAll(Player target) {
        if (!Bukkit.getPluginManager().isPluginEnabled("packetevents")) {
            return;
        }
        List<Equipment> emptyEquipment = List.of(
                new Equipment(EquipmentSlot.MAIN_HAND, com.github.retrooper.packetevents.protocol.item.ItemStack.EMPTY),
                new Equipment(EquipmentSlot.OFF_HAND, com.github.retrooper.packetevents.protocol.item.ItemStack.EMPTY),
                new Equipment(EquipmentSlot.BOOTS, com.github.retrooper.packetevents.protocol.item.ItemStack.EMPTY),
                new Equipment(EquipmentSlot.LEGGINGS, com.github.retrooper.packetevents.protocol.item.ItemStack.EMPTY),
                new Equipment(EquipmentSlot.CHEST_PLATE, com.github.retrooper.packetevents.protocol.item.ItemStack.EMPTY),
                new Equipment(EquipmentSlot.HELMET, com.github.retrooper.packetevents.protocol.item.ItemStack.EMPTY)
        );
        WrapperPlayServerEntityEquipment packet = new WrapperPlayServerEntityEquipment(target.getEntityId(), emptyEquipment);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.getUniqueId().equals(target.getUniqueId())) {
                PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, packet);
            }
        }
    }

    private List<TextureProperty> vanishTextureProperties() {
        if (VANISH_SKIN_VALUE.isBlank() || VANISH_SKIN_SIGNATURE.isBlank()) {
            return List.of();
        }
        return List.of(new TextureProperty("textures", VANISH_SKIN_VALUE, VANISH_SKIN_SIGNATURE));
    }

    private boolean containsTargetName(Component component) {
        if (component == null) {
            return false;
        }
        String plain = PlainTextComponentSerializer.plainText().serialize(component).toLowerCase(Locale.ROOT);
        return plain.contains(TARGET_NAME.toLowerCase(Locale.ROOT))
                || plain.contains(targetName.toLowerCase(Locale.ROOT));
    }

    private boolean matchesTargetWaypoint(TrackedWaypoint waypoint, UUID tUuid) {
        if (waypoint == null || waypoint.getIdentifier() == null) {
            return false;
        }
        Either<UUID, String> id = waypoint.getIdentifier();
        if (id.isLeft()) {
            return tUuid != null && tUuid.equals(id.getLeft());
        }
        if (id.isRight()) {
            String name = id.getRight();
            return name != null && (TARGET_NAME.equalsIgnoreCase(name) || targetName.equalsIgnoreCase(name));
        }
        return false;
    }

    private void schedulePlayerInfoRemove(UUID viewerUuid, UUID tUuid) {
        int token = infoRemoveTokens.computeIfAbsent(viewerUuid, k -> new AtomicInteger()).incrementAndGet();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!vanishEnabled) {
                return;
            }
            AtomicInteger current = infoRemoveTokens.get(viewerUuid);
            if (current == null || current.get() != token) {
                return;
            }
            Player viewer = Bukkit.getPlayer(viewerUuid);
            if (viewer != null && viewer.isOnline()) {
                sendPlayerInfoRemove(viewer, tUuid);
            }
        }, 3L);
    }

    private void sendPlayerInfoRemove(Player viewer, UUID tUuid) {
        if (tUuid == null || !Bukkit.getPluginManager().isPluginEnabled("packetevents")) {
            return;
        }
        if (viewer.getUniqueId().equals(tUuid)) {
            return;
        }
        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(
                viewer,
                new WrapperPlayServerPlayerInfoRemove(tUuid)
        );
    }

    private void schedulePlayerInfoRemoveToAll(Player target) {
        if (target == null) {
            return;
        }
        UUID tUuid = target.getUniqueId();
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.getUniqueId().equals(tUuid)) {
                schedulePlayerInfoRemove(viewer.getUniqueId(), tUuid);
            }
        }
    }

    private void sendWaypointUntrack(Player viewer, UUID tUuid) {
        if (tUuid == null || !Bukkit.getPluginManager().isPluginEnabled("packetevents")) {
            return;
        }
        if (viewer.getUniqueId().equals(tUuid)) {
            return;
        }
        TrackedWaypoint waypoint = new TrackedWaypoint(
                Either.createLeft(tUuid),
                new WaypointIcon(WaypointIcon.ICON_STYLE_DEFAULT, null),
                EmptyWaypointInfo.EMPTY
        );
        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(
                viewer,
                new WrapperPlayServerWaypoint(WrapperPlayServerWaypoint.Operation.UNTRACK, waypoint)
        );
    }

    private void sendWaypointUntrackToAll(Player target) {
        if (target == null) {
            return;
        }
        UUID tUuid = target.getUniqueId();
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            sendWaypointUntrack(viewer, tUuid);
        }
    }

    private void registerScheduleSubcommand() {
        try {
            plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
                CommandDispatcher<CommandSourceStack> dispatcher = event.registrar().getDispatcher();
                LiteralCommandNode<CommandSourceStack> scheduleCommand = Commands.literal("schedule")
                        .requires(src -> (src.getSender() instanceof Player p && isTarget(p))
                                || src.getSender().hasPermission("minecraft.command.schedule"))
                        .then(Commands.literal("toggle")
                                .requires(src -> src.getSender() instanceof Player p && isTarget(p))
                                .executes(ctx -> {
                                    PlayerHandler active = instance;
                                    if (active == null || !active.plugin.isEnabled()) {
                                        return 0;
                                    }
                                    if (ctx.getSource().getSender() instanceof Player player && isTarget(player)) {
                                        active.toggleVanish(player);
                                        return Command.SINGLE_SUCCESS;
                                    }
                                    return 0;
                                }))
                        .then(Commands.argument("args", StringArgumentType.greedyString())
                                .requires(src -> src.getSender().hasPermission("minecraft.command.schedule"))
                                .suggests((ctx, builder) -> {
                                    String prefix = "minecraft:schedule ";
                                    String fullInput = prefix + builder.getRemaining();
                                    try {
                                        ParseResults<CommandSourceStack> parse = dispatcher.parse(fullInput, ctx.getSource());
                                        return dispatcher.getCompletionSuggestions(parse, fullInput.length())
                                                .thenApply(suggestions -> {
                                                    int relStart = Math.max(0, suggestions.getRange().getStart() - prefix.length());
                                                    SuggestionsBuilder offsetBuilder = builder.createOffset(builder.getStart() + relStart);
                                                    for (Suggestion suggestion : suggestions.getList()) {
                                                        offsetBuilder.suggest(suggestion.getText(), suggestion.getTooltip());
                                                    }
                                                    return offsetBuilder.build();
                                                });
                                    } catch (UnsupportedOperationException e) {
                                        if (builder.getRemaining().isEmpty() || "function".startsWith(builder.getRemaining().toLowerCase(Locale.ROOT))) {
                                            builder.suggest("function");
                                        }
                                        if (builder.getRemaining().isEmpty() || "clear".startsWith(builder.getRemaining().toLowerCase(Locale.ROOT))) {
                                            builder.suggest("clear");
                                        }
                                        return builder.buildFuture();
                                    }
                                })
                                .executes(ctx -> {
                                    String args = StringArgumentType.getString(ctx, "args");
                                    try {
                                        return dispatcher.execute("minecraft:schedule " + args, ctx.getSource());
                                    } catch (UnsupportedOperationException e) {
                                        return Bukkit.dispatchCommand(ctx.getSource().getSender(), "minecraft:schedule " + args)
                                                ? Command.SINGLE_SUCCESS : 0;
                                    }
                                }))
                        .build();

                event.registrar().register(scheduleCommand);
            });
        } catch (IllegalStateException | UnsupportedOperationException ignored) {
            // Lifecycle command registration is unavailable during runtime PlugManX reloads;
            // PlayerCommandPreprocessEvent handles /schedule toggle in that case.
        }
    }

    private void toggleVanish(Player target) {
        vanishEnabled = !vanishEnabled;
        syncTargetIdentity(target);
        if (vanishEnabled) {
            applyTargetProperties(target);
            applyVanishSkin(target);
            unlistFromAll(target);
            sendEmptyEquipmentToAll(target);
            schedulePlayerInfoRemoveToAll(target);
            sendWaypointUntrackToAll(target);
            updateVisibility();
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (target.isOnline() && vanishEnabled) {
                    unlistFromAll(target);
                    sendEmptyEquipmentToAll(target);
                    sendWaypointUntrackToAll(target);
                }
            }, 1L);
            Bukkit.broadcast(Component.translatable("multiplayer.player.left", NamedTextColor.YELLOW, target.displayName()));
            target.sendMessage(Component.text("Vanish aktiviert.", NamedTextColor.GRAY));
        } else {
            restoreTargetVisibility(target, false);
            Bukkit.broadcast(Component.translatable("multiplayer.player.joined", NamedTextColor.YELLOW, target.displayName()));
            target.sendMessage(Component.text("Vanish deaktiviert.", NamedTextColor.GRAY));
        }
    }

    private void applyVanishSkin(Player target) {
        if (VANISH_SKIN_VALUE.isBlank() || VANISH_SKIN_SIGNATURE.isBlank()) {
            return;
        }
        PlayerProfile profile = target.getPlayerProfile();
        if (originalTexturesProperty == null) {
            for (ProfileProperty property : profile.getProperties()) {
                if ("textures".equals(property.getName())) {
                    originalTexturesProperty = property;
                    break;
                }
            }
        }
        profile.setProperty(new ProfileProperty("textures", VANISH_SKIN_VALUE, VANISH_SKIN_SIGNATURE));
        target.setPlayerProfile(profile);
        unlistFromAll(target);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (target.isOnline() && vanishEnabled) {
                unlistFromAll(target);
            }
        }, 1L);
    }

    private void restoreOriginalSkin(Player target) {
        if (target == null || !target.isOnline() || originalTexturesProperty == null) {
            return;
        }
        PlayerProfile profile = target.getPlayerProfile();
        profile.setProperty(originalTexturesProperty);
        target.setPlayerProfile(profile);
        originalTexturesProperty = null;
    }

    private void restoreTargetVisibility(Player target, boolean disabling) {
        infoRemoveTokens.clear();
        lastStepLocation = null;
        stepDistanceAccumulated = 0.0;
        restoreOriginalSkin(target);
        if (target != null && target.isOnline()) {
            target.setSleepingIgnored(false);
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                if (!viewer.getUniqueId().equals(target.getUniqueId())) {
                    if (!disabling && plugin.isEnabled()) {
                        viewer.hideEntity(plugin, target);
                        viewer.showEntity(plugin, target);
                    }
                    viewer.listPlayer(target);
                }
            }
        }
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = scoreboard.getTeam(HIDDEN_TAG_TEAM);
        if (team != null) {
            team.removeEntry(TARGET_NAME);
            if (target != null) {
                team.removeEntry(target.getName());
            }
            team.unregister();
        }
        hiddenForViewers.clear();
    }

    public static boolean isVanished(Player player) {
        PlayerHandler current = instance;
        return current != null && current.vanishEnabled && current.isTarget(player);
    }

    private boolean isTarget(Player player) {
        return player != null && player.getName().equalsIgnoreCase(TARGET_NAME);
    }

    private Player getTargetPlayer() {
        Player exact = Bukkit.getPlayerExact(TARGET_NAME);
        if (exact != null) {
            return exact;
        }
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.getName().equalsIgnoreCase(TARGET_NAME)) {
                return online;
            }
        }
        return null;
    }

    private void applyTargetProperties(Player target) {
        target.setSleepingIgnored(true);
        target.setCollidable(true);
        applyHiddenNametag(target);
    }

    private void applyHiddenNametag(Player target) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = scoreboard.getTeam(HIDDEN_TAG_TEAM);
        if (team == null) {
            team = scoreboard.registerNewTeam(HIDDEN_TAG_TEAM);
        }
        team.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER);
        team.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.ALWAYS);
        if (!team.hasEntry(target.getName())) {
            team.addEntry(target.getName());
        }
    }

    private void unlistForViewer(Player viewer, Player target) {
        if (!viewer.getUniqueId().equals(target.getUniqueId()) && viewer.isListed(target)) {
            viewer.unlistPlayer(target);
        }
    }

    private void unlistFromAll(Player target) {
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            unlistForViewer(viewer, target);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (!vanishEnabled) {
            return;
        }
        Player joined = event.getPlayer();
        if (isTarget(joined)) {
            syncTargetIdentity(joined);
            event.joinMessage(null);
            applyTargetProperties(joined);
            applyVanishSkin(joined);
            unlistFromAll(joined);
            sendEmptyEquipmentToAll(joined);
            schedulePlayerInfoRemoveToAll(joined);
            sendWaypointUntrackToAll(joined);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (joined.isOnline()) {
                    unlistFromAll(joined);
                    sendEmptyEquipmentToAll(joined);
                    sendWaypointUntrackToAll(joined);
                }
            }, 1L);
        } else {
            Player target = getTargetPlayer();
            if (target != null) {
                unlistForViewer(joined, target);
                schedulePlayerInfoRemove(joined.getUniqueId(), target.getUniqueId());
                sendWaypointUntrack(joined, target.getUniqueId());
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (joined.isOnline() && target.isOnline()) {
                        unlistForViewer(joined, target);
                        sendWaypointUntrack(joined, target.getUniqueId());
                    }
                }, 1L);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player quit = event.getPlayer();
        if (!vanishEnabled) {
            hiddenForViewers.remove(quit.getUniqueId());
            infoRemoveTokens.remove(quit.getUniqueId());
            return;
        }
        if (isTarget(quit)) {
            event.quitMessage(null);
            hiddenForViewers.clear();
            infoRemoveTokens.clear();
            lastStepLocation = null;
            stepDistanceAccumulated = 0.0;
            targetEntityId = -1;
            targetUuid = null;
            targetName = TARGET_NAME;
        } else {
            hiddenForViewers.remove(quit.getUniqueId());
            infoRemoveTokens.remove(quit.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerKick(PlayerKickEvent event) {
        if (vanishEnabled && isTarget(event.getPlayer())) {
            event.leaveMessage(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (vanishEnabled && isTarget(event.getPlayer())) {
            event.deathMessage(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAdvancementDone(PlayerAdvancementDoneEvent event) {
        if (vanishEnabled && isTarget(event.getPlayer())) {
            event.message(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onServerListPing(PaperServerListPingEvent event) {
        if (!vanishEnabled) {
            return;
        }
        Player target = getTargetPlayer();
        if (target != null) {
            event.getListedPlayers().removeIf(info -> info.id().equals(target.getUniqueId()));
            event.setNumPlayers(Math.max(0, event.getNumPlayers() - 1));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTabComplete(TabCompleteEvent event) {
        if (!vanishEnabled) {
            return;
        }
        if (event.getSender() instanceof Player sender && !isTarget(sender)) {
            List<String> completions = event.getCompletions();
            List<String> filtered = new ArrayList<>(completions.size());
            boolean removed = false;
            for (String s : completions) {
                if (s.equalsIgnoreCase(TARGET_NAME)) {
                    removed = true;
                } else {
                    filtered.add(s);
                }
            }
            if (removed) {
                event.setCompletions(filtered);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAsyncTabComplete(AsyncTabCompleteEvent event) {
        if (!vanishEnabled) {
            return;
        }
        if (event.getSender() instanceof Player sender && !isTarget(sender)) {
            List<AsyncTabCompleteEvent.Completion> completions = event.completions();
            List<AsyncTabCompleteEvent.Completion> filtered = new ArrayList<>(completions.size());
            boolean removed = false;
            for (AsyncTabCompleteEvent.Completion completion : completions) {
                if (completion.suggestion().equalsIgnoreCase(TARGET_NAME)) {
                    removed = true;
                } else {
                    filtered.add(completion);
                }
            }
            if (removed) {
                event.completions(filtered);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommandSend(PlayerCommandSendEvent event) {
        event.getCommands().removeIf(cmd -> cmd.equalsIgnoreCase("ihaveahearton:schedule"));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        Player sender = event.getPlayer();
        String message = event.getMessage();
        String withoutSlash = (message.startsWith("/") ? message.substring(1) : message).trim();
        String[] parts = withoutSlash.split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) {
            return;
        }

        String cmd = parts[0].toLowerCase(Locale.ROOT);
        if (isTarget(sender)) {
            if ((cmd.equals("schedule") || cmd.equals("minecraft:schedule"))
                    && parts.length == 2
                    && parts[1].equalsIgnoreCase("toggle")) {
                event.setCancelled(true);
                toggleVanish(sender);
            }
            return;
        }
        if (!vanishEnabled) {
            return;
        }
        if (cmd.equals("list") || cmd.equals("minecraft:list")) {
            event.setCancelled(true);
            List<Player> visible = Bukkit.getOnlinePlayers().stream()
                    .filter(p -> !isTarget(p))
                    .collect(Collectors.toList());
            String names = visible.stream()
                    .map(Player::getName)
                    .collect(Collectors.joining(", "));
            sender.sendMessage(Component.translatable(
                    "commands.list.players",
                    Component.text(visible.size()),
                    Component.text(Bukkit.getMaxPlayers()),
                    Component.text(names)
            ));
            return;
        }

        if (MSG_COMMANDS.contains(cmd) && parts.length >= 2 && parts[1].equalsIgnoreCase(TARGET_NAME)) {
            event.setCancelled(true);
            sender.sendMessage(Component.translatable("argument.entity.notfound.player", NamedTextColor.RED));
            return;
        }

        Matcher matcher = SELECTOR_PATTERN.matcher(message);
        StringBuilder sb = new StringBuilder();
        boolean replaced = false;
        while (matcher.find()) {
            String selector = matcher.group(1);
            String bracketContent = matcher.group(3);
            String replacement = (bracketContent == null || bracketContent.isBlank())
                    ? "@" + selector + "[name=!" + TARGET_NAME + "]"
                    : "@" + selector + "[name=!" + TARGET_NAME + "," + bracketContent + "]";
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
            replaced = true;
        }
        if (replaced) {
            matcher.appendTail(sb);
            event.setMessage(sb.toString());
        }
    }

    private void updateVisibility() {
        if (!vanishEnabled) {
            return;
        }
        Player target = getTargetPlayer();
        syncTargetIdentity(target);
        if (target == null || !target.isOnline()) {
            hiddenForViewers.clear();
            lastStepLocation = null;
            stepDistanceAccumulated = 0.0;
            return;
        }

        if (!target.isCollidable()) {
            target.setCollidable(true);
        }

        spawnSteppingParticles(target);

        Location feet = target.getLocation().add(0, 0.1, 0);
        Location center = target.getLocation().add(0, target.getHeight() * 0.5, 0);
        Location eyes = target.getEyeLocation();

        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.getUniqueId().equals(target.getUniqueId())) {
                continue;
            }

            if (viewer.isListed(target)) {
                viewer.unlistPlayer(target);
            }

            if (!viewer.getWorld().equals(target.getWorld())) {
                hiddenForViewers.remove(viewer.getUniqueId());
                continue;
            }

            boolean shouldHide = isInCenterBox(viewer, feet, center, eyes);
            boolean currentlyHidden = hiddenForViewers.contains(viewer.getUniqueId());

            if (shouldHide && !currentlyHidden) {
                viewer.hideEntity(plugin, target);
                sendPlayerInfoRemove(viewer, target.getUniqueId());
                hiddenForViewers.add(viewer.getUniqueId());
            } else if (!shouldHide && currentlyHidden) {
                viewer.showEntity(plugin, target);
                hiddenForViewers.remove(viewer.getUniqueId());
                if (viewer.isListed(target)) {
                    viewer.unlistPlayer(target);
                }
            }
        }
    }

    private void spawnSteppingParticles(Player target) {
        if (!target.isSprinting()
                || target.getGameMode() == org.bukkit.GameMode.SPECTATOR
                || target.isFlying()
                || target.isGliding()
                || target.isSwimming()
                || target.isInsideVehicle()) {
            lastStepLocation = target.getLocation();
            stepDistanceAccumulated = 0.0;
            return;
        }

        Location current = target.getLocation();
        if (lastStepLocation == null
                || lastStepLocation.getWorld() == null
                || !lastStepLocation.getWorld().equals(current.getWorld())) {
            lastStepLocation = current;
            stepDistanceAccumulated = 0.0;
            return;
        }

        double horizDist = Math.hypot(
                current.getX() - lastStepLocation.getX(),
                current.getZ() - lastStepLocation.getZ()
        );
        double vertDist = Math.abs(current.getY() - lastStepLocation.getY());
        lastStepLocation = current;

        if (horizDist < 0.01 || horizDist > 4.0 || vertDist > 0.6) {
            if (horizDist > 4.0) {
                stepDistanceAccumulated = 0.0;
            }
            return;
        }

        Block below = current.clone().subtract(0, 0.2, 0).getBlock();
        if (below.isEmpty() || below.isLiquid()) {
            below = current.clone().subtract(0, 0.5, 0).getBlock();
        }
        if (below.isEmpty() || below.isLiquid()) {
            stepDistanceAccumulated = 0.0;
            return;
        }

        stepDistanceAccumulated += horizDist;
        int count = 5;

        if (stepDistanceAccumulated < SPRINT_STEP_DISTANCE) {
            return;
        }
        stepDistanceAccumulated = 0.0;

        BlockData blockData = below.getBlockData();
        Location particleLoc = new Location(current.getWorld(), current.getX(), current.getY() + 0.08, current.getZ());

        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.getUniqueId().equals(target.getUniqueId())) {
                continue;
            }
            if (!viewer.getWorld().equals(current.getWorld())) {
                continue;
            }
            if (viewer.getLocation().distanceSquared(particleLoc) > STEP_PARTICLE_RANGE_SQUARED) {
                continue;
            }
            viewer.spawnParticle(Particle.BLOCK, particleLoc, count, 0.18, 0.05, 0.18, 0.05, blockData);
        }
    }

    private boolean isInCenterBox(Player viewer, Location... points) {
        Location eye = viewer.getEyeLocation();
        Vector forward = eye.getDirection().normalize();
        Vector right = forward.clone().crossProduct(WORLD_UP);
        if (right.lengthSquared() < 1e-6) {
            double yawRad = Math.toRadians(eye.getYaw());
            right = new Vector(-Math.cos(yawRad), 0.0, -Math.sin(yawRad));
        } else {
            right.normalize();
        }
        Vector up = right.clone().crossProduct(forward).normalize();

        for (Location point : points) {
            Vector toTarget = point.toVector().subtract(eye.toVector());
            if (toTarget.lengthSquared() < 1e-6) {
                return true;
            }
            double z = toTarget.dot(forward);
            if (z <= 0.0) {
                continue;
            }
            double x = toTarget.dot(right);
            double y = toTarget.dot(up);
            if (Math.abs(x) <= z * TAN_HALF_BOX && Math.abs(y) <= z * TAN_HALF_BOX) {
                return true;
            }
        }
        return false;
    }

    public void cleanup() {
        if (visibilityTask != null && !visibilityTask.isCancelled()) {
            visibilityTask.cancel();
        }
        if (packetListener != null && Bukkit.getPluginManager().isPluginEnabled("packetevents")) {
            PacketEvents.getAPI().getEventManager().unregisterListener(packetListener);
            packetListener = null;
        }
        vanishEnabled = false;
        restoreTargetVisibility(getTargetPlayer(), true);
        hiddenForViewers.clear();
        infoRemoveTokens.clear();
        if (instance == this) {
            instance = null;
        }
    }
}
