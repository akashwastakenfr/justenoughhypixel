package fun.ascent.common;

import fun.ascent.common.redis.RedisConfig;
import fun.ascent.common.redis.RedisManager;
import fun.ascent.common.user.UserManager;
import fun.ascent.common.service.redis.ServerOutboundMessage;
import fun.ascent.database.Database;

public class Ascent {
    public static void initialize() {
        // Local SQLite datastore (WAL, one file, no database server)
        Database.connect(Database.defaultPath());

        // Redis handles only ephemeral coordination: discovery, pub/sub, locks, queues
        if (!RedisManager.isInitialized()) {
            RedisManager.connect(RedisConfig.fromEnv());
        }

        // Initialize Outbound Messages
        ServerOutboundMessage.init();

        // Initialize UserManager (uses the SQLite database)
        UserManager.init(Database.defaultPath());

        System.out.println("[Ascent] System initialized (Redis, SQLite, Outbound Messages)");
    }
}
