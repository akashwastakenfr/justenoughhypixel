package fun.ascent.skyblock.item.items.armor.dungeon;

import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;

import java.util.List;

/**
 * Mender Helmet (RARE), Mender Fedora (EPIC) and Mender Crown (EPIC).
 * Base Health from the Hypixel item API; the healing bonus applies in Dungeons.
 */
public final class MenderHelmets {

    private MenderHelmets() {}

    private static SkyblockItem.Builder base(SkyblockItem.Builder builder, String name, double health, String... desc) {
        builder.displayName(name);
        builder.itemType(ItemType.HELMET);
        builder.dungeon(true);
        builder.description(desc);
        return builder.stat(Stats.HEALTH, health);
    }

    public static List<ItemDefinition> all() {
        return List.of(new MenderHelmet(), new MenderFedora(), new MenderCrown());
    }

    public static final class MenderHelmet implements ItemDefinition {
        @Override public String getItemId() { return "MENDER_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return base(b, "Mender Helmet", 80,
                    "Grants <green>+50 Mending <gray>while in Dungeons.");
        }
    }

    public static final class MenderFedora implements ItemDefinition {
        @Override public String getItemId() { return "MENDER_FEDORA"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return base(b, "Mender Fedora", 220,
                    "Grants <green>+65 Mending <gray>and <dark_red>Vitality <gray>while in Dungeons.");
        }
    }

    public static final class MenderCrown implements ItemDefinition {
        @Override public String getItemId() { return "MENDER_CROWN"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return base(b, "Mender Crown", 270,
                    "Grants <green>+80 Mending <gray>and <dark_red>Vitality <gray>while in Dungeons.");
        }
    }
}
