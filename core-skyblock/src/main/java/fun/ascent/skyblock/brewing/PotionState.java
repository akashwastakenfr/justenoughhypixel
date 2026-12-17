package fun.ascent.skyblock.brewing;

/**
 * Immutable descriptor of a brewed potion.
 * level: 1 (base) or 2 (Glowstone upgraded); extended: Redstone (8:00);
 * splash: Gunpowder / Dragon's Breath variant (simplified to self-drink).
 */
public record PotionState(PotionKind kind, int level, boolean extended, boolean splash) {

    public static final int BASE_DURATION_SECONDS = 180;
    public static final int EXTENDED_DURATION_SECONDS = 480;
    public static final int UPGRADED_DURATION_SECONDS = 120;

    public PotionState {
        if (kind == null) kind = PotionKind.WATER;
        if (!kind.isEffect()) {
            level = 1;
            extended = false;
            splash = false;
        } else {
            level = Math.max(1, Math.min(2, level));
            if (level >= 2) extended = false;
        }
    }

    public static PotionState water() { return new PotionState(PotionKind.WATER, 1, false, false); }
    public static PotionState awkward() { return new PotionState(PotionKind.AWKWARD, 1, false, false); }
    public static PotionState base(PotionKind kind) { return new PotionState(kind, 1, false, false); }

    public int durationSeconds() {
        if (!kind.isEffect() || kind.isInstant()) return 0;
        if (extended) return EXTENDED_DURATION_SECONDS;
        if (level >= 2) return UPGRADED_DURATION_SECONDS;
        return BASE_DURATION_SECONDS;
    }

    public String durationText() {
        if (!kind.isEffect()) return "-";
        if (kind.isInstant()) return "Instant";
        int sec = durationSeconds();
        return (sec / 60) + ":" + String.format(java.util.Locale.ROOT, "%02d", sec % 60);
    }

    public String nameColor() {
        if (kind == PotionKind.WATER) return "<blue>";
        if (kind == PotionKind.AWKWARD) return "<aqua>";
        if (splash) return "<light_purple>";
        if (extended) return "<blue>";
        return "<aqua>";
    }

    public String displayName() {
        if (kind == PotionKind.WATER) return "Water Bottle";
        if (kind == PotionKind.AWKWARD) return "Awkward Potion";
        StringBuilder sb = new StringBuilder();
        if (splash) sb.append("Splash ");
        if (extended) sb.append("Long ");
        sb.append(kind.getDisplayName());
        if (level > 1) sb.append(' ').append(PotionKind.roman(level));
        sb.append(" Potion");
        return sb.toString();
    }

    /** Persisted in item CustomData under key "brewing". */
    public String serialize() {
        return kind.name() + ":" + level + ":" + (extended ? '1' : '0') + ":" + (splash ? '1' : '0');
    }

    /** Returns null for malformed input; never throws. */
    public static PotionState parse(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            String[] parts = raw.trim().split(":");
            if (parts.length < 1) return null;
            PotionKind kind = PotionKind.valueOf(parts[0].toUpperCase(java.util.Locale.ROOT));
            int level = parts.length > 1 ? Integer.parseInt(parts[1]) : 1;
            boolean ext = parts.length > 2 && "1".equals(parts[2]);
            boolean splash = parts.length > 3 && "1".equals(parts[3]);
            return new PotionState(kind, level, ext, splash);
        } catch (Exception ignored) {
            return null;
        }
    }

    @Override
    public String toString() {
        return serialize();
    }
}
