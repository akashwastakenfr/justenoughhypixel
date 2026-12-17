package fun.ascent.skyblock.hotm;

/**
 * One persisted commission board slot. Kept as a simple Gson-friendly POJO
 * with defaults tolerant of missing fields in older saves.
 */
public class MiningCommission {

    public String typeId;
    public int target;
    public int progress;
    public boolean claimed;

    public MiningCommission() {
    }

    public MiningCommission(CommissionType type) {
        this.typeId = type.id();
        this.target = type.target();
        this.progress = 0;
        this.claimed = false;
    }

    public CommissionType type() {
        return CommissionType.byId(typeId);
    }

    public void postLoad() {
        CommissionType type = type();
        if (type == null) return;
        if (target <= 0) target = type.target();
        if (progress < 0) progress = 0;
        if (progress > target) progress = target;
    }

    public boolean isComplete() {
        return target > 0 && progress >= target;
    }
}
