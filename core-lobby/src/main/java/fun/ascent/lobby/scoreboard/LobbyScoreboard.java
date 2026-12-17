package fun.ascent.lobby.scoreboard;

import fun.ascent.common.user.Rank;
import fun.ascent.common.user.UserManager;
import fun.ascent.database.FriendLookup;
import net.minestom.server.entity.Player;
import net.minestom.server.scoreboard.Sidebar;
import net.minestom.server.MinecraftServer;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static fun.ascent.common.StringUtility.text;

public class LobbyScoreboard {

    private final Player player;
    private final Sidebar sidebar;
    private int lastLineCount = 0;
    private int tickCount = 0;

    // Cached friend UUIDs – refreshed every ~10 seconds to avoid constant SQLite queries
    private List<UUID> cachedFriendUuids = List.of();
    private long friendCacheExpiry = 0;
    private static final long FRIEND_CACHE_MS = 10_000;

    private static final String[] TITLE_ANIMATION = {
            "<yellow><bold>HYPIXEL",
            "<yellow><bold>HYPIXEL",
            "<yellow><bold>HYPIXEL",
            "<yellow><bold>HYPIXEL",
            "<yellow><bold>HYPIXEL",
            "<white><bold>H</bold></white><yellow><bold>YPIXEL",
            "<yellow><bold>H</bold></yellow><white><bold>Y</bold></white><yellow><bold>PIXEL",
            "<yellow><bold>HY</bold></yellow><white><bold>P</bold></white><yellow><bold>IXEL",
            "<yellow><bold>HYP</bold></yellow><white><bold>I</bold></white><yellow><bold>XEL",
            "<yellow><bold>HYPI</bold></yellow><white><bold>X</bold></white><yellow><bold>EL",
            "<yellow><bold>HYPIX</bold></yellow><white><bold>E</bold></white><yellow><bold>L",
            "<yellow><bold>HYPIXE</bold></yellow><white><bold>L</bold></white>",
            "<yellow><bold>HYPIXEL",
            "<yellow><bold>HYPIXEL",
            "<yellow><bold>HYPIXEL"
    };

    public LobbyScoreboard(Player player) {
        this.player = player;
        this.sidebar = new Sidebar(text(TITLE_ANIMATION[0]));
        this.sidebar.addViewer(player);
    }

    public void update() {
        tickCount++;
        sidebar.setTitle(text(TITLE_ANIMATION[tickCount % TITLE_ANIMATION.length]));

        List<String> renderedLines = new ArrayList<>();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM/dd/yy");

        renderedLines.add("<gray>" + LocalDate.now().format(formatter) + " <dark_gray>L1");
        renderedLines.add("");
        Rank rank = UserManager.getUser(player.getUuid()).getRank();
        String rankPrefix = rank.getPrefix().trim();
        if (rankPrefix.isEmpty() || rank == Rank.DEFAULT) {
            renderedLines.add("<white>Rank: <gray>Default");
        } else {
            String cleanPrefix = rankPrefix.replace("[", "").replace("]", "").trim();
            renderedLines.add("<white>Rank: " + cleanPrefix);
        }
        renderedLines.add("<white>Achievements: <yellow>" + UserManager.getUser(player.getUuid()).getAchievementPoints());
        renderedLines.add("<white>Hypixel Level: <aqua>" + UserManager.getUser(player.getUuid()).getLevel());
        renderedLines.add(" ");
        renderedLines.add("<white>Lobby: <green>1");
        renderedLines.add("<white>Players: <green>" + MinecraftServer.getConnectionManager().getOnlinePlayers().size());
        renderedLines.add("  ");

        // Refresh cached friend list every 10 seconds
        long now = System.currentTimeMillis();
        if (now >= friendCacheExpiry) {
            cachedFriendUuids = FriendLookup.getFriendUuids(player.getUuid());
            friendCacheExpiry = now + FRIEND_CACHE_MS;
        }

        Set<UUID> onlineUuids = MinecraftServer.getConnectionManager().getOnlinePlayers()
                .stream().map(Player::getUuid).collect(Collectors.toSet());
        long friendsOnline = cachedFriendUuids.stream().filter(onlineUuids::contains).count();

        renderedLines.add("<white>Friends Online: <green>" + friendsOnline);
        renderedLines.add("<white>Guild Online: <gray>No guild!");
        renderedLines.add("   ");
        renderedLines.add("<yellow>mc.hypixel.fun");

        int score = renderedLines.size();

        for (int i = 0; i < renderedLines.size(); i++) {
            String lineId = "<gray>" + Integer.toHexString(i) + "<reset>";
            String content = renderedLines.get(i);

            if (i < lastLineCount) {
                sidebar.updateLineContent(lineId, text(content));
            } else {
                sidebar.createLine(
                        new Sidebar.ScoreboardLine(lineId, text(content), score));
            }
            score--;
        }

        for (int i = renderedLines.size(); i < lastLineCount; i++) {
            String lineId = "<gray>" + Integer.toHexString(i) + "<reset>";
            sidebar.removeLine(lineId);
        }

        lastLineCount = renderedLines.size();
    }

    public void destroy() {
        sidebar.removeViewer(player);
    }
}


