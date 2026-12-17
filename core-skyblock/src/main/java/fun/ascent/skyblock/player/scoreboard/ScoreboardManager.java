package fun.ascent.skyblock.player.scoreboard;

import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.profiles.SkyblockProfile;
import fun.ascent.skyblock.player.stats.Stats;
import fun.ascent.skyblock.events.EventManager;
import fun.ascent.skyblock.events.SEvent;
import fun.ascent.skyblock.world.region.Region;
import fun.ascent.skyblock.world.region.RegionManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.timer.TaskSchedule;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ScoreboardManager {
    private static final Map<UUID, AdvancedScoreboard> scoreboards = new HashMap<>();
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("MM/dd/yy");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("hh:mm a");

    public static void init() {
        EventManager.registerEvent(new SEvent<PlayerDisconnectEvent>() {
            @Override
            public void onEvent(PlayerDisconnectEvent event) {
                if (event.getPlayer() instanceof SkyblockPlayer sbPlayer) {
                    remove(sbPlayer);
                }
            }
        });

        MinecraftServer.getSchedulerManager().buildTask(() -> {
            String serverName = System.getenv().getOrDefault("ASCENT_SERVER_NAME", "hub-1");
            LocalDateTime now = LocalDateTime.now();
            String date = now.format(DATE_FORMAT);
            String clock = now.format(TIME_FORMAT);
            for (Player player : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
                if (!(player instanceof SkyblockPlayer sbPlayer)) continue;
                AdvancedScoreboard scoreboard = scoreboards.get(sbPlayer.getUuid());
                if (scoreboard == null) {
                    scoreboard = new AdvancedScoreboard(sbPlayer);
                    scoreboards.put(sbPlayer.getUuid(), scoreboard);
                }
                ScoreboardSnapshot snapshot = ScoreboardSnapshot.capture(sbPlayer);
                scoreboard.update(snapshot);
                sbPlayer.setDisplayName(fun.ascent.common.user.UserManager.getDisplayName(sbPlayer.getUuid()));

                Component tabHeader = MiniMessage.miniMessage().deserialize(buildWidgetHeader(snapshot, date, clock));
                Component tabFooter = MiniMessage.miniMessage().deserialize(buildWidgetFooter(snapshot));
                sbPlayer.sendPlayerListHeaderAndFooter(tabHeader, tabFooter);
            }
        }).repeat(TaskSchedule.tick(4)).schedule();
    }

    private static String buildWidgetHeader(ScoreboardSnapshot snap, String date, String clock) {
        return "\n"
                + "<yellow><bold>SKYBLOCK</bold>\n"
                + "<gray>" + date + " <dark_gray>| <white>" + clock + "\n"
                + "\n"
                + "<yellow>Info\n"
                + "<gray> Area: <white>" + snap.area + "\n"
                + "<gray> Server: <white>" + snap.serverName + "\n"
                + "\n"
                + "<yellow>Profile\n"
                + "<gray> Profile: <white>" + snap.profileName + "\n"
                + "<gray> SkyBlock Level: <white>" + snap.level + "\n"
                + "<gray> Purse: <gold>" + String.format("%,.0f", snap.purse) + " <gray>| Bits: <aqua>" + String.format("%,.0f", snap.bits) + "\n"
                + "<gray> Bank: <gold>" + String.format("%,.0f", snap.bank) + "\n"
                + "\n";
    }

    private static String buildWidgetFooter(ScoreboardSnapshot snap) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n")
                .append("<yellow>Stats\n")
                .append("<gray> Health: <red>").append(Math.round(snap.hp)).append("/").append(Math.round(snap.maxHp))
                .append(" <gray>| Defense: <green>").append(Math.round(snap.defense)).append("\n")
                .append("<gray> Strength: <red>").append(Math.round(snap.strength))
                .append(" <gray>| Speed: <white>").append(Math.round(snap.speed)).append("\n")
                .append("<gray> Crit Chance: <blue>").append(Math.round(snap.critChance)).append("%")
                .append(" <gray>| Crit Damage: <blue>").append(Math.round(snap.critDamage)).append("%\n")
                .append("<gray> Intelligence: <aqua>").append(Math.round(snap.intelligence))
                .append(" <gray>| Mana: <aqua>").append(Math.round(snap.mana)).append("/").append(Math.round(snap.maxMana)).append("\n");

        DungeonSidebarInfo info = snap.dungeon;
        if (info != null) {
            sb.append("\n")
                    .append("<yellow>Dungeon Stats\n")
                    .append("<gray> Opened Rooms: <white>").append(info.clearedRooms()).append("/").append(info.totalRooms()).append("\n")
                    .append("<gray> Blessings: <white>").append(info.blessingLevels()).append("\n");
            if (info.secrets() > 0) {
                sb.append("<gray> Secrets: <white>").append(info.secrets()).append("\n");
            }
            if (info.puzzles() > 0) {
                sb.append("<gray> Puzzles: <white>").append(info.puzzles()).append("\n");
            }
        }
        sb.append("\n<yellow>mc.hypixel.fun</yellow>\n");
        return sb.toString();
    }

    public static void remove(SkyblockPlayer player) {
        AdvancedScoreboard sb = scoreboards.remove(player.getUuid());
        if (sb != null) {
            sb.destroy();
        }
    }
}
