package fun.ascent.skyblock.dungeon.server;

import fun.ascent.common.redis.PingService;
import fun.ascent.skyblock.Main;
import fun.ascent.skyblock.config.ServerConfig;
import fun.ascent.skyblock.dungeon.DungeonManager;
import fun.ascent.skyblock.dungeon.DungeonServiceImpl;
import fun.ascent.skyblock.dungeon.DungeonServiceRegistry;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.MinecraftServer;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DungeonServer {
    private static final Logger LOGGER = LoggerFactory.getLogger(DungeonServer.class);
    private static final String ADVERTISE_HOST = System.getenv().getOrDefault("ASCENT_ADVERTISE_HOST", "127.0.0.1");

    public static void main(String[] args) {
        ServerConfig config = ServerConfig.load();

        // Initialize Minestom
        MinecraftServer server = MinecraftServer.init(config.auth());

        // Initialize Core SkyBlock
        Main.initCore();

        // Initialize and Register Dungeon system implementation
        DungeonServiceRegistry.register(new DungeonServiceImpl());
        DungeonServiceRegistry.get().initialize();

        MinecraftServer.getGlobalEventHandler().addListener(PlayerDisconnectEvent.class, event -> {
            if (event.getPlayer() instanceof SkyblockPlayer sp) {
                DungeonManager.get().removePlayer(sp);
            }
        });

        LOGGER.info("Starting Dungeon server on {}:{}", config.host(), config.port());
        server.start(config.host(), config.port());

        // Registration
        String serverName = System.getenv().getOrDefault("ASCENT_SERVER_NAME", "dungeon");
        PingService.start(serverName, ADVERTISE_HOST, config.port());
    }
}
