package fun.ascent.skyblock.pets;

import fun.ascent.skyblock.item.ItemNBT;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.profiles.SkyblockProfile;
import fun.ascent.skyblock.world.WorldHandler;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.EquipmentSlot;
import net.minestom.server.instance.Instance;
import net.minestom.server.item.ItemStack;

import java.util.Locale;

/** Live world/player probes used by conditional pet perks (all null-safe). */
public final class PetConditions {

    public static final String AOTD_ITEM_ID = "ASPECT_OF_THE_DRAGON";
    public static final String GOLD_COLLECTION_ID = "GOLD_INGOT";
    public static final long GOLD_COLLECTION_CAP = 100_000_000L;
    public static final double BANK_CAP = 1_000_000_000.0;
    public static final int MAX_PACK_WOLVES = 10;
    public static final double PACK_RADIUS = 15.0;

    private PetConditions() {
    }

    /** True while the player's main hand holds an Aspect of the Dragons (One with the Dragons). */
    public static boolean holdingAotd(SkyblockPlayer player) {
        if (player == null) return false;
        ItemStack hand = player.getEquipment(EquipmentSlot.MAIN_HAND);
        return hand != null && !hand.isAir() && AOTD_ITEM_ID.equals(ItemNBT.getItemId(hand));
    }

    /** True while on Jerry's Workshop (Cold Breeze / Family Gathering). */
    public static boolean inJerrysWorkshop(SkyblockPlayer player) {
        if (player == null) return false;
        String serverType = System.getenv().getOrDefault("ASCENT_SERVER_TYPE", "HUB");
        if (serverType != null && serverType.toUpperCase(Locale.ROOT).contains("JERRY")) return true;
        Instance instance = player.getInstance();
        if (instance == null) return false;
        String worldId = instance.getTag(WorldHandler.worldID);
        return worldId != null && worldId.toLowerCase(Locale.ROOT).contains("jerry");
    }

    /** Number of nearby wolves (capped at 10) for Wolf's Pack Leader. */
    public static int nearbyWolves(SkyblockPlayer player, double radius) {
        if (player == null) return 0;
        Instance instance = player.getInstance();
        if (instance == null) return 0;
        int count = 0;
        try {
            for (Entity entity : instance.getNearbyEntities(player.getPosition(), radius)) {
                if (entity == null || entity == player) continue;
                if (entity.getEntityType() == EntityType.WOLF) {
                    count++;
                    if (count >= MAX_PACK_WOLVES) break;
                }
            }
        } catch (Exception ignored) {
            return Math.min(count, MAX_PACK_WOLVES);
        }
        return Math.min(count, MAX_PACK_WOLVES);
    }

    /** Gold collection progress of the active profile (0 when unavailable). */
    public static long goldCollection(SkyblockPlayer player) {
        if (player == null) return 0L;
        SkyblockProfile profile = player.getActiveProfile();
        if (profile == null || profile.unlockedCollections == null) return 0L;
        Integer amount = profile.unlockedCollections.get(GOLD_COLLECTION_ID);
        return amount == null ? 0L : Math.max(0L, amount.longValue());
    }

    /** Number of digits in the capped Gold Collection (0 when collection is 0). */
    public static int goldDigits(SkyblockPlayer player) {
        long gold = Math.min(goldCollection(player), GOLD_COLLECTION_CAP);
        if (gold <= 0) return 0;
        return String.valueOf(gold).length();
    }

    /** Co-op bank balance used by Golden Dragon's Legendary Treasure. */
    public static double bankCoins(SkyblockPlayer player) {
        if (player == null) return 0.0;
        SkyblockProfile profile = player.getActiveProfile();
        if (profile == null) return 0.0;
        return Math.max(0.0, profile.bankCoins);
    }
}
