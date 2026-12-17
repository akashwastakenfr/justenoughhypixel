package fun.ascent.skyblock.player.scoreboard;

import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.events.EventManager;
import fun.ascent.skyblock.events.SEvent;
import fun.ascent.skyblock.calendar.Calendar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.timer.TaskSchedule;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ScoreboardManager {
    private static final Map<UUID, AdvancedScoreboard> scoreboards = new HashMap<>();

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
            Calendar.SkyBlockTime time = Calendar.getCachedTime();
            String serverName = System.getenv().getOrDefault("ASCENT_SERVER_NAME", "hub-1");
            String dateLine = time != null ? (time.getMonthName() + " " + time.getOrdinalDay()) : "";
            Component tabHeader = MiniMessage.miniMessage().deserialize(
                    "\n<yellow><bold>SKYBLOCK</bold>\n<gray>" + dateLine + " <dark_gray>| <white>" + serverName + "\n");
            Component tabFooter = MiniMessage.miniMessage().deserialize(
                    "\n<yellow>mc.hypixel.fun</yellow>\n");
            for (Player player : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
                if (player instanceof SkyblockPlayer sbPlayer) {
                    AdvancedScoreboard scoreboard = scoreboards.get(sbPlayer.getUuid());
                    if (scoreboard == null) {
                        scoreboard = new AdvancedScoreboard(sbPlayer);
                        scoreboards.put(sbPlayer.getUuid(), scoreboard);
                    }
                    scoreboard.update();
                    sbPlayer.setDisplayName(fun.ascent.common.user.UserManager.getDisplayName(sbPlayer.getUuid()));
                    sbPlayer.sendPlayerListHeaderAndFooter(tabHeader, tabFooter);
                }
            }
        }).repeat(TaskSchedule.tick(4)).schedule();
    }

    public static void remove(SkyblockPlayer player) {
        AdvancedScoreboard sb = scoreboards.remove(player.getUuid());
        if (sb != null) {
            sb.destroy();
        }
    }
}
