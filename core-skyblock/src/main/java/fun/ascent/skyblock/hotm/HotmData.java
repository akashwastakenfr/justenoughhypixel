package fun.ascent.skyblock.hotm;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Persistent Heart of the Mountain state for one SkyBlock profile.
 *
 * <p>All fields are serialized by Gson through the HOTM datapoint, so new fields
 * must be tolerant of missing values in old saves; {@link #postLoad()} performs
 * defaults/migration and is idempotent.</p>
 */
public class HotmData {

    // HOTM starts at tier 1 with one Token of the Mountain (Hypixel parity).
    public int level = 1;
    public int xp = 0;
    public int tokens = 1;
    public String activeAbilityId = null;
    public Map<String, Integer> upgradeLevels = new HashMap<>();
    public Map<String, Boolean> upgradeEnabled = new HashMap<>();
    public Map<String, Integer> powder = new HashMap<>();

    // Last HOTM stat bonuses applied into ProfilePlayer.stats. Storing the applied
    // totals makes stat reconciliation idempotent across reloads/relogs.
    public double appliedMiningSpeed = 0.0;
    public double appliedMiningFortune = 0.0;
    public double appliedMiningWisdom = 0.0;
    public double appliedColdResistance = 0.0;
    public double appliedPristine = 0.0;
    public double appliedGemstoneFortune = 0.0;

    // Mining Commissions state (UTC daily reset).
    public long commissionDay = -1L;
    public int commissionBonusClaims = 0;
    public int commissionsCompleted = 0;
    public List<MiningCommission> commissions = new ArrayList<>();

    public void postLoad() {
        if (upgradeLevels == null) upgradeLevels = new HashMap<>();
        if (upgradeEnabled == null) upgradeEnabled = new HashMap<>();
        if (powder == null) powder = new HashMap<>();
        if (commissions == null) commissions = new ArrayList<>();

        // Migrate legacy level-0 saves (old system required 3,000 XP for level 1).
        // New/current Hypixel behavior starts at HOTM 1 with 1 Token.
        if (level <= 0) {
            level = 1;
            if (tokens < 1) tokens = 1;
            if (xp < 0) xp = 0;
        }
        if (level > 10) level = 10;
        if (tokens < 0) tokens = 0;
        if (xp < 0) xp = 0;
        if (level >= 10) xp = 0;

        // Sanitize powder balances (defensive against old corrupted values).
        Iterator<Map.Entry<String, Integer>> powderIt = powder.entrySet().iterator();
        while (powderIt.hasNext()) {
            Map.Entry<String, Integer> entry = powderIt.next();
            if (entry.getKey() == null) {
                powderIt.remove();
            } else if (entry.getValue() == null || entry.getValue() < 0) {
                entry.setValue(0);
            }
        }

        // Drop invalid commission entries left over from older/broken saves.
        commissions.removeIf(c -> {
            if (c == null) return true;
            c.postLoad();
            return c.type() == null;
        });

        if (commissionBonusClaims < 0) commissionBonusClaims = 0;
        if (commissionBonusClaims > MiningCommissions.DAILY_BONUS_COUNT) {
            commissionBonusClaims = MiningCommissions.DAILY_BONUS_COUNT;
        }
        if (commissionsCompleted < 0) commissionsCompleted = 0;
    }
}
