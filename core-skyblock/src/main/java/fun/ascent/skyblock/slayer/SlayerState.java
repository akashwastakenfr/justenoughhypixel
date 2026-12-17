package fun.ascent.skyblock.slayer;

/** Per-player Slayer progression and active quest. */
public final class SlayerState {

    private final long[] xp = new long[3];
    private final int[] highestTier = new int[3];
    private ActiveQuest activeQuest;

    public long getXp(SlayerType type) {
        return xp[type.ordinal()];
    }

    public void setXp(SlayerType type, long value) {
        xp[type.ordinal()] = Math.max(0L, Math.min(1_000_000_000L, value));
    }

    public int getLevel(SlayerType type) {
        return type.levelFor(getXp(type));
    }

    public int getHighestTier(SlayerType type) {
        return highestTier[type.ordinal()];
    }

    public void setHighestTier(SlayerType type, int tier) {
        highestTier[type.ordinal()] = Math.clamp(tier, 0, SlayerType.MAX_TIER);
    }

    public void recordTierClear(SlayerType type, int tier) {
        setHighestTier(type, Math.max(getHighestTier(type), tier));
    }

    public ActiveQuest getActiveQuest() {
        return activeQuest;
    }

    public void setActiveQuest(ActiveQuest activeQuest) {
        this.activeQuest = activeQuest;
    }

    public ActiveQuest activeQuestFor(SlayerType type) {
        return activeQuest != null && activeQuest.getType() == type ? activeQuest : null;
    }

    public static final class ActiveQuest {
        private final SlayerType type;
        private final int tier;
        private long progress;
        private int kills;
        private boolean bossSpawned;
        private final long startedAt;

        public ActiveQuest(SlayerType type, int tier, long progress, int kills, long startedAt) {
            this.type = type;
            this.tier = Math.clamp(tier, 1, SlayerType.MAX_TIER);
            this.progress = Math.max(0L, progress);
            this.kills = Math.max(0, kills);
            this.startedAt = Math.max(0L, startedAt);
        }

        public SlayerType getType() { return type; }
        public int getTier() { return tier; }
        public long getProgress() { return progress; }
        public void setProgress(long progress) { this.progress = Math.max(0L, progress); }
        public int getKills() { return kills; }
        public void incrementKills() { this.kills++; }
        public void setKills(int kills) { this.kills = Math.max(0, kills); }
        public boolean isBossSpawned() { return bossSpawned; }
        public void setBossSpawned(boolean bossSpawned) { this.bossSpawned = bossSpawned; }
        public long getStartedAt() { return startedAt; }

        public SlayerTier data() {
            return type.tier(tier);
        }

        public long requiredCombatXp() {
            return data().requiredCombatXp();
        }

        public boolean isReady() {
            return progress >= requiredCombatXp();
        }
    }
}
