package fun.ascent.skyblock.player.scoreboard;

import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.stats.Stats;
import fun.ascent.skyblock.world.region.Region;
import fun.ascent.skyblock.world.region.RegionManager;

import java.util.ArrayList;
import java.util.List;

/** One per-tick snapshot of live stats/profile/dungeon data shared by sidebar and tab. */
public final class ScoreboardSnapshot {
    public final boolean hasProfile;
    public final double hp, maxHp, defense, strength, speed, critChance, critDamage, intelligence, mana, maxMana, abilityDamage;
    public final double purse, bits, bank;
    public final int level;
    public final String profileName;
    public final String area;
    public final String serverName;
    public final DungeonSidebarInfo dungeon;

    private ScoreboardSnapshot(SkyblockPlayer player) {
        this.serverName = System.getenv().getOrDefault("ASCENT_SERVER_NAME", "hub-1");
        this.hasProfile = player.getActiveProfileData() != null;
        double h = 0, mh = 0, def = 0, str = 0, spd = 0, cc = 0, cd = 0, intel = 0, m = 0, mm = 0, ab = 0;
        double p = 0, b = 0, bk = 0;
        int lvl = 0;
        String pname = "Unknown";
        try {
            if (hasProfile) {
                h = player.getCurrentHealth();
                mh = player.maxStat(Stats.HEALTH);
                def = player.playerStat(Stats.DEFENSE);
                str = player.playerStat(Stats.STRENGTH);
                spd = player.playerStat(Stats.SPEED);
                cc = player.playerStat(Stats.CRITICAL_CHANCE);
                cd = player.playerStat(Stats.CRITICAL_DAMAGE);
                intel = player.playerStat(Stats.INTELLIGENCE);
                m = player.getCurrentMana();
                mm = player.maxMana();
                ab = player.playerStat(Stats.ABILITY_DAMAGE);
            }
            if (player.getActiveProfile() != null) {
                if (player.getActiveProfile().profileName != null) pname = player.getActiveProfile().profileName;
                bk = player.getActiveProfile().bankCoins;
            }
            if (player.getActiveProfileData() != null) {
                p = player.getActiveProfileData().playerCoins;
                b = player.getActiveProfileData().playerBits;
            }
            if (player.getSkyblockLevel() != null) lvl = player.getSkyblockLevel().curLevel;
        } catch (Exception ignored) {}
        this.hp = h; this.maxHp = mh; this.defense = def; this.strength = str; this.speed = spd;
        this.critChance = cc; this.critDamage = cd; this.intelligence = intel; this.mana = m; this.maxMana = mm;
        this.abilityDamage = ab; this.purse = p; this.bits = b; this.bank = bk; this.level = lvl; this.profileName = pname;

        DungeonSidebarInfo info = null;
        String areaName = "Unknown";
        try {
            if (player.isInDungeon()) {
                info = DungeonSidebarInfo.find(player);
            }
            if (info != null) {
                areaName = "The Catacombs (" + info.floorShortName() + ")";
            } else if (player.getInstance() != null) {
                Region region = RegionManager.getRegion(player.getInstance(), player.getPosition());
                if (region != null) areaName = region.getType().getName();
            }
        } catch (Exception ignored) {}
        this.dungeon = info;
        this.area = areaName;
    }

    public static ScoreboardSnapshot capture(SkyblockPlayer player) {
        return new ScoreboardSnapshot(player);
    }

    public List<String> statsLines() {
        if (!hasProfile) return List.of();
        return List.of(
                "<red>❤ Health: <white>" + Math.round(hp) + "/" + Math.round(maxHp)
                        + "   <green>❈ Defense: <white>" + Math.round(defense),
                "<red>❁ Strength: <white>" + Math.round(strength)
                        + "   <blue>☣ Crit: <white>" + Math.round(critChance) + "%/" + Math.round(critDamage) + "%",
                "<aqua>✎ Mana: <white>" + Math.round(mana) + "/" + Math.round(maxMana)
                        + "   <white>✦ Speed: <white>" + Math.round(speed),
                "<aqua>✎ Intelligence: <white>" + Math.round(intelligence)
                        + "   <red>๑ Ability Dmg: <white>" + Math.round(abilityDamage) + "%",
                ""
        );
    }

    public List<String> economyLines() {
        List<String> lines = new ArrayList<>();
        lines.add("<white>Purse:</white> <gold>" + String.format("%.1f", purse));
        if (bits > 0) lines.add("<white>Bits:</white> <aqua>" + String.format("%,.0f", bits));
        lines.add("");
        return lines;
    }

    public List<String> locationLines() {
        return List.of("<gray> ⏣</gray> " + area);
    }
}
