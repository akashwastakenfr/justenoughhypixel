package fun.ascent.skyblock.pets;

import fun.ascent.skyblock.player.stats.Stats;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Formatting helpers shared by pet lore, tooltips, chat messages and probes. */
public final class PetFormat {

    /** Preferred lore order for pet stats (matches Hypixel's pet tooltip layout). */
    private static final Stats[] STAT_ORDER = {
            Stats.HEALTH, Stats.DEFENSE, Stats.TRUE_DEFENSE, Stats.STRENGTH,
            Stats.CRITICAL_CHANCE, Stats.CRITICAL_DAMAGE, Stats.ATTACK_SPEED, Stats.FEROCITY,
            Stats.SPEED, Stats.INTELLIGENCE, Stats.ABILITY_DAMAGE,
            Stats.FISHING_SPEED, Stats.SEA_CREATURE_CHANCE, Stats.COLD_RESISTANCE,
            Stats.FARMING_FORTUNE, Stats.COMBAT_WISDOM, Stats.TRACKING, Stats.MAGIC_FIND
    };

    private PetFormat() {
    }

    /** Trims a number to at most two decimals without trailing zeros (e.g. 50, 0.5, 25.25). */
    public static String fmt(double value) {
        double rounded = Math.round(value * 100.0) / 100.0;
        if (Math.abs(rounded - Math.rint(rounded)) < 1e-9) {
            return String.valueOf((long) Math.rint(rounded));
        }
        String s = String.format(Locale.ROOT, "%.2f", rounded);
        while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s;
    }

    public static String signed(double value) {
        return (value >= 0 ? "+" : "") + fmt(value);
    }

    /** 250000 -> "250,000". */
    public static String comma(long value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    /**
     * Hypixel pet tooltip stat line. Per the wiki, the number shown in pet tooltips is
     * always rounded down while the real stat keeps its exact fractional value.
     */
    public static String statLine(Stats stat, double value) {
        long shown = (long) Math.floor(value + 1e-9);
        String sign = shown >= 0 ? "+" : "";
        return stat.getStatSymbol() + " <gray>" + stat.getStatFormattedDisplay() + ": "
                + stat.getStatColor() + sign + shown + (stat.getStatIntType() ? "%" : "");
    }

    public static String progressBar(double progress, int length) {
        int filled = (int) Math.floor(Math.max(0.0, Math.min(1.0, progress)) * length + 1e-9);
        filled = Math.max(0, Math.min(length, filled));
        return "<green>" + "█".repeat(filled) + "<dark_gray>" + "█".repeat(length - filled);
    }

    /** Returns the map entries ordered for lore display. */
    public static List<Map.Entry<Stats, Double>> orderedEntries(Map<Stats, Double> stats) {
        Map<Stats, Double> remaining = new EnumMap<>(Stats.class);
        remaining.putAll(stats);
        List<Map.Entry<Stats, Double>> result = new ArrayList<>();
        for (Stats stat : STAT_ORDER) {
            Double value = remaining.remove(stat);
            if (value != null) result.add(Map.entry(stat, value));
        }
        for (Map.Entry<Stats, Double> entry : remaining.entrySet()) {
            result.add(Map.entry(entry.getKey(), entry.getValue()));
        }
        return result;
    }
}
