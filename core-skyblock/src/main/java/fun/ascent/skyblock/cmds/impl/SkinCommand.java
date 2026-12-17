package fun.ascent.skyblock.cmds.impl;

import fun.ascent.database.PlayerRepository;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.MinecraftServer;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.entity.PlayerSkin;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import static fun.ascent.common.StringUtility.text;

/** Changes your player skin by fetching a Mojang account skin by username. */
public class SkinCommand extends Command {

    private static final Map<String, PlayerSkin> CACHE = new ConcurrentHashMap<>();

    public SkinCommand() {
        super("skin");

        var nameArg = ArgumentType.Word("username");

        setDefaultExecutor((sender, _) -> {
            if (sender instanceof SkyblockPlayer player) {
                player.sendMessage(text("<yellow>Usage: <white>/skin <username> <gray>or <white>/skin reset"));
            }
        });

        addSyntax((sender, context) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            String target = context.get(nameArg);
            if (target.equalsIgnoreCase("reset") || target.equalsIgnoreCase("clear") || target.equalsIgnoreCase("off")) {
                PlayerRepository.removeField(player.getUuid(), "skyblock.skin_username");
                fetchAndApply(player, player.getUsername(), true);
                return;
            }
            if (!target.matches("[A-Za-z0-9_]{1,16}")) {
                player.sendMessage(text("<red>Invalid username. Use 1-16 letters, numbers or underscores."));
                return;
            }
            fetchAndApply(player, target, false);
        }, nameArg);
    }

    public static void applySavedSkin(SkyblockPlayer player) {
        try {
            String saved = PlayerRepository.getField(player.getUuid(), "skyblock.skin_username", null);
            if (saved != null && !saved.isBlank() && !saved.equalsIgnoreCase(player.getUsername())) {
                fetchAndApply(player, saved, false);
            }
        } catch (Exception ignored) {}
    }

    private static void fetchAndApply(SkyblockPlayer player, String username, boolean reset) {
        player.sendMessage(text("<gray>Fetching skin for <yellow>" + username + "<gray>..."));
        CompletableFuture.supplyAsync(() -> {
            PlayerSkin cached = CACHE.get(username.toLowerCase());
            if (cached != null) return cached;
            try {
                PlayerSkin skin = PlayerSkin.fromUsername(username);
                if (skin != null && skin.textures() != null) {
                    CACHE.put(username.toLowerCase(), skin);
                    return skin;
                }
            } catch (Exception ignored) {}
            return null;
        }).thenAccept(skin -> MinecraftServer.getSchedulerManager().scheduleNextTick(() -> {
            if (!player.isOnline()) return;
            if (skin == null || skin.textures() == null) {
                player.sendMessage(text("<red>Could not find a skin for <yellow>" + username + "<red>."));
                return;
            }
            player.setSkin(skin);
            if (!reset) {
                PlayerRepository.setField(player.getUuid(), "skyblock.skin_username", username);
            } else {
                PlayerRepository.removeField(player.getUuid(), "skyblock.skin_username");
            }
            player.sendMessage(reset
                    ? text("<green>Skin reset to your own skin.")
                    : text("<green>Your skin is now <yellow>" + username + "<green>!"));
        }));
    }
}
