package fun.ascent.skyblock.player.actionbar;

import fun.ascent.skyblock.events.EventManager;
import fun.ascent.skyblock.events.SEvent;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.GameMode;
import net.minestom.server.entity.Player;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.timer.ExecutionType;
import net.minestom.server.timer.Scheduler;
import net.minestom.server.timer.TaskSchedule;

import static fun.ascent.common.StringUtility.text;
import static fun.ascent.skyblock.player.stats.Stats.*;

public final class ActionBarManager {

    private ActionBarManager() {}

    public static void init() {
        EventManager.registerEvent(new SEvent<PlayerDisconnectEvent>() {
            @Override public void onEvent(PlayerDisconnectEvent e) {
                ActionBar.remove(e.getPlayer().getUuid());
            }
        });

        barLoop();
        healthLoop();
        manaLoop();
        bitsLoop();
    }

    private static void barLoop() {
        Scheduler scheduler = MinecraftServer.getSchedulerManager();
        scheduler.submitTask(() -> {
            for (Player online : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
                if (!(online instanceof SkyblockPlayer player)) continue;
                if (player.getActiveProfileData() == null) continue;

                // Dungeon Potion effects are cleared when leaving The Catacombs.
                if (player.getActiveStatEffects().containsKey("dungeon_potion") && !player.isInDungeon()) {
                    player.clearEffect("dungeon_potion");
                }
                player.updatePlayer();
            }
            return TaskSchedule.tick(4);
        }, ExecutionType.TICK_END);
    }

    /**
     * Rebuilds and sends the action bar immediately using live stats (base +
     * level rewards + equipment + God Potion/effects). Called from
     * {@link SkyblockPlayer#updatePlayer()} so stat changes show up instantly.
     */
    public static void refreshDisplay(SkyblockPlayer player) {
        if (player == null || player.getActiveProfileData() == null) return;
        // Do not write play-state packets while the connection is still in
        // configuration/login (profile load runs before the player spawns).
        if (!player.isOnline() || player.getInstance() == null) return;
        try {
            double maxHp = player.maxStat(HEALTH);
            double def = player.playerStat(DEFENSE);
            double maxMana = player.maxMana();
            sendDisplay(player, maxHp, def, maxMana);
        } catch (Exception ignored) {
            // Connection may be switching server state; the next scheduled tick retries.
        }
    }

    /** Cached-stat variant used by updatePlayer so stats are computed once per tick. */
    public static void refreshDisplay(SkyblockPlayer player, double maxHp, double def, double maxMana) {
        if (player == null || player.getActiveProfileData() == null) return;
        if (!player.isOnline() || player.getInstance() == null) return;
        try {
            sendDisplay(player, maxHp, def, maxMana);
        } catch (Exception ignored) {
        }
    }

    private static void sendDisplay(SkyblockPlayer player, double maxHp, double def, double maxMana) {
        ActionBar bar = ActionBar.of(player.getUuid());
        double hp = player.getCurrentHealth();
        double mana = player.getCurrentMana();

        bar.setDefault(ActionBar.Section.HEALTH,
                "<red>" + Math.round(hp) + "/" + Math.round(maxHp) + "❤");
        bar.setDefault(ActionBar.Section.DEFENSE,
                def == 0 ? "" : "<green>" + Math.round(def) + "❈ Defense");
        bar.setDefault(ActionBar.Section.MANA,
                "<aqua>" + Math.round(mana) + "/" + Math.round(maxMana) + "✎ Mana");

        player.sendActionBar(text(bar.build()));
    }

    private static void healthLoop() {
        Scheduler scheduler = MinecraftServer.getSchedulerManager();
        scheduler.submitTask(() -> {
            for (Player online : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
                if (!(online instanceof SkyblockPlayer player)) continue;
                if (player.getActiveProfileData() == null) continue;

                double max = player.maxStat(HEALTH);
                boolean godActive = player.isGodPotionActive() && !player.isGodPotionSuspended();
                if (player.getCurrentHealth() >= max && !godActive) continue;

                double regenMult = Math.max(0.0, player.playerStat(HEALTH_REGEN) / 100.0);
                double vitalityMult = Math.max(0.0, player.playerStat(VITALITY) / 100.0);
                // Hypixel natural regen: (MaxHealth/100 + 1.5) * HealthRegen/100 * Vitality/100 per second.
                double heal = (1.5 + (max * 0.01)) * regenMult * vitalityMult;
                if (godActive) {
                    heal += 45.0; // God Potion Healing IX: +45 HP/s
                }
                player.addHealth(heal);
            }
            return TaskSchedule.tick(20);
        }, ExecutionType.TICK_END);
    }

    private static void manaLoop() {
        Scheduler scheduler = MinecraftServer.getSchedulerManager();
        scheduler.submitTask(() -> {
            for (Player online : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
                if (!(online instanceof SkyblockPlayer player)) continue;
                if (player.getActiveProfileData() == null) continue;

                double max = player.maxMana();
                if (player.getCurrentMana() >= max) continue;

                double regen = max / 50.0;
                if (player.isGodPotionActive() && !player.isGodPotionSuspended()) {
                    regen += 8.0; // God Potion: +8 Mana/s
                }
                player.addMana(regen);
            }
            return TaskSchedule.seconds(1);
        }, ExecutionType.TICK_END);
    }

    private static void bitsLoop() {
        Scheduler scheduler = MinecraftServer.getSchedulerManager();
        scheduler.submitTask(() -> {
            for (Player online : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
                if (!(online instanceof SkyblockPlayer player)) continue;
                var activeProfile = player.getActiveProfileData();
                if (activeProfile == null) continue;

                boolean hasActiveCookie = activeProfile.boosterCookieExpires > System.currentTimeMillis();
                boolean isIslandServer = System.getenv().getOrDefault("ASCENT_SERVER_TYPE", "HUB").equalsIgnoreCase("ISLAND");

                if (isIslandServer && hasActiveCookie) {
                    if (!player.isAllowFlying()) {
                        player.setAllowFlying(true);
                    }
                } else {
                    if (player.getGameMode() == GameMode.SURVIVAL && player.isAllowFlying()) {
                        player.setAllowFlying(false);
                        player.setFlying(false);
                    }
                }

                if (activeProfile.cookieBits > 0 && activeProfile.boosterCookieExpires > System.currentTimeMillis()) {
                    activeProfile.bitsTimerSeconds++;
                    if (activeProfile.bitsTimerSeconds >= 1800) {
                        activeProfile.bitsTimerSeconds = 0;
                        double baseEarn = 250.0;
                        double toEarn = Math.min(baseEarn * activeProfile.bitsMultiplier, activeProfile.cookieBits);
                        if (toEarn > 0) {
                            activeProfile.playerBits += toEarn;
                            activeProfile.cookieBits -= toEarn;
                        }
                    }
                } else {
                    activeProfile.bitsTimerSeconds = 0;
                }
            }
            return TaskSchedule.seconds(1);
        }, ExecutionType.TICK_END);
    }
}
