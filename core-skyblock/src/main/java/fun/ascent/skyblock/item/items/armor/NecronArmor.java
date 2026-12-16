package fun.ascent.skyblock.item.items.armor;

import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;

public class NecronArmor {

    private static SkyblockItem.Builder applyDesc(SkyblockItem.Builder builder) {
        return builder.description(
                "Full Set Bonus: Witherborn",
                "Spawns a wither minion every 30 seconds",
                "that seeks and explodes on nearby enemies."
        );
    }

    public static class NecronHelmet implements ItemDefinition {
        @Override public String getItemId() { return "POWER_WITHER_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) { return applyDesc(builder); }
    }

    public static class NecronChestplate implements ItemDefinition {
        @Override public String getItemId() { return "POWER_WITHER_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) { return applyDesc(builder); }
    }

    public static class NecronLeggings implements ItemDefinition {
        @Override public String getItemId() { return "POWER_WITHER_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) { return applyDesc(builder); }
    }

    public static class NecronBoots implements ItemDefinition {
        @Override public String getItemId() { return "POWER_WITHER_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) { return applyDesc(builder); }
    }
}
