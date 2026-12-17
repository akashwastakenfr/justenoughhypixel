package fun.ascent.skyblock.hotm;

import fun.ascent.skyblock.events.EventManager;
import fun.ascent.skyblock.events.PlayerKillMobEvent;
import fun.ascent.skyblock.events.SEvent;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.entity.GameMode;
import net.minestom.server.event.player.PlayerBlockBreakEvent;
import net.minestom.server.event.player.PlayerSpawnEvent;
import net.minestom.server.instance.block.Block;
import net.minestom.server.item.Material;
import net.minestom.server.tag.Tag;

/**
 * Gameplay listeners for HOTM/Mining. Registered once from HotmCommand /
 * CommissionsCommand construction (after EventManager.initialise()).
 */
public final class HotmGameplayListener {

    private static final Tag<Boolean> PLAYER_PLACED = Tag.Boolean("player_placed");
    private static boolean registered = false;

    private HotmGameplayListener() {
    }

    public static synchronized void register() {
        if (registered) return;
        try {
            // Reconcile HOTM stats when a player spawns (covers relogs / old saves).
            EventManager.registerEvent(new SEvent<PlayerSpawnEvent>() {
                @Override
                public void onEvent(PlayerSpawnEvent event) {
                    if (!(event.getPlayer() instanceof SkyblockPlayer player)) return;
                    HotmTree tree = HotmTree.of(player);
                    if (tree != null) {
                        tree.applyStats(player.getActiveProfileData());
                    }
                }
            });

            // Commission block progress runs after EventCatalog/BlockManager handled
            // the break, so drops/XP/collections have already been applied.
            EventManager.registerEvent(new SEvent<PlayerBlockBreakEvent>() {
                @Override
                public void onEvent(PlayerBlockBreakEvent event) {
                    if (event.isCancelled()) return;
                    if (!(event.getPlayer() instanceof SkyblockPlayer player)) return;
                    if (player.getGameMode() == GameMode.CREATIVE) return;
                    if (player.getActiveProfileData() == null) return;

                    Block block = event.getBlock();
                    if (block == null) return;
                    if (Boolean.TRUE.equals(block.getTag(PLAYER_PLACED))) return;
                    Material material = Material.fromKey(block.key());
                    if (material == null) return;

                    MiningCommissions.handleMiningBlock(player, material);
                }
            });

            // Mob kills feed Goblin Slayer / Powder Ghast commissions.
            EventManager.registerEvent(new SEvent<PlayerKillMobEvent>() {
                @Override
                public void onEvent(PlayerKillMobEvent event) {
                    if (event.getPlayer() == null || event.getKilledMob() == null) return;
                    MiningCommissions.handleMobKill(event.getPlayer(), event.getKilledMob());
                }
            });
            registered = true;
        } catch (Throwable t) {
            System.err.println("[HOTM] Failed to register gameplay listeners: " + t);
        }
    }
}
