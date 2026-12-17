package fun.ascent.skyblock.world;

import fun.ascent.common.redis.RedisManager;
import fun.ascent.common.redis.ServerLookup;
import fun.ascent.common.util.ProxyTransfer;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.profiles.ProfileManager;
import fun.ascent.skyblock.player.profiles.SkyblockProfile;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static fun.ascent.common.StringUtility.text;

/**
 * Launch pads in the SkyBlock Hub. Coordinates match Swofty's HypixelRecreation
 * LaunchPads definitions.
 */
public final class LaunchPads {

    private record Pad(String displayName, Pos center, String targetPrefix, String targetType) {}

    private static final double TRIGGER_RANGE = 2.5;
    private static final long COOLDOWN_MS = 4000L;

    private static final List<Pad> PADS = List.of(
            new Pad("The Farming Islands", new Pos(87, 71, -154), "farming", "the_farming_islands"),
            new Pad("Spider's Den", new Pos(-145, 74, -187), "spiders", "spiders_den"),
            new Pad("Gold Mine", new Pos(-1, 63, -193), "gold-mine", "gold_mine"),
            new Pad("The Park", new Pos(-224.5, 73, -15.5), "park", "the_park")
    );

    private static final Map<UUID, Long> COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<Pad, List<Pos>> PAD_BLOCKS = new HashMap<>();

    private LaunchPads() {}

    public static void init(Instance hub) {
        PAD_BLOCKS.clear();
        if (hub == null) return;
        for (Pad pad : PADS) {
            List<Pos> blocks = new ArrayList<>();
            Pos center = pad.center();
            for (int x = -5; x <= 5; x++) {
                for (int y = -5; y <= 5; y++) {
                    for (int z = -5; z <= 5; z++) {
                        Pos check = new Pos(center.x() + x, center.y() + y, center.z() + z);
                        try {
                            hub.loadChunk(check).join();
                        } catch (Exception ignored) {
                        }
                        if (hub.getBlock(check).compare(Block.SLIME_BLOCK)) {
                            blocks.add(check);
                        }
                    }
                }
            }
            if (blocks.isEmpty()) blocks.add(center);
            PAD_BLOCKS.put(pad, blocks);
        }
    }

    public static void check(SkyblockPlayer player, Instance instance) {
        if (instance == null || instance != WorldHandler.getLobby()) return;

        Long until = COOLDOWNS.get(player.getUuid());
        if (until != null && until > System.currentTimeMillis()) return;

        Pos pos = player.getPosition();
        for (Map.Entry<Pad, List<Pos>> entry : PAD_BLOCKS.entrySet()) {
            Pad pad = entry.getKey();
            boolean onPad = false;
            for (Pos block : entry.getValue()) {
                if (block.distance(pos) <= TRIGGER_RANGE) {
                    onPad = true;
                    break;
                }
            }
            if (!onPad) continue;

            String targetServer;
            try {
                targetServer = ServerLookup.findAnyByPrefix(pad.targetPrefix());
            } catch (RuntimeException e) {
                targetServer = null;
            }
            if (targetServer == null) {
                COOLDOWNS.put(player.getUuid(), System.currentTimeMillis() + 1_500L);
                player.sendMessage(text("<red>" + pad.displayName() + " is currently offline!"));
                return;
            }

            COOLDOWNS.put(player.getUuid(), System.currentTimeMillis() + COOLDOWN_MS);
            player.playSound(Sound.sound(Key.key("entity.firework_rocket.launch"), Sound.Source.PLAYER, 1f, 1f));
            player.setVelocity(pos.direction().mul(1.5).withY(0.8));

            SkyblockProfile profile = player.getActiveProfile();
            if (profile != null) {
                ProfileManager.saveProfile(profile.profileID);
            }
            if (RedisManager.isInitialized()) {
                RedisManager.get().setTransferTarget(player.getUuid().toString(), pad.targetType());
            }
            player.sendMessage(text("<green>Launching to " + pad.displayName() + "..."));
            ProxyTransfer.send(player, targetServer);
            return;
        }
    }
}
