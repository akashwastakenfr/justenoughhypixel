package fun.ascent.skyblock.world;

import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.item.ItemNBT;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EquipmentSlot;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.entity.damage.DamageType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.timer.TaskSchedule;

import static fun.ascent.common.StringUtility.text;

/**
 * Necron's Armor full set bonus: Witherborn.
 */
public final class NecronArmorEffect {

    private static final String[] SET_IDS = {
            "POWER_WITHER_HELMET", "POWER_WITHER_CHESTPLATE",
            "POWER_WITHER_LEGGINGS", "POWER_WITHER_BOOTS"
    };

    private NecronArmorEffect() {}

    public static void start() {
        MinecraftServer.getSchedulerManager().buildTask(() -> {
            for (Player online : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
                if (!(online instanceof SkyblockPlayer player)) continue;
                if (player.getInstance() == null || !wearsFullSet(player)) continue;

                player.playSound(Sound.sound(Key.key("entity.wither.spawn"), Sound.Source.PLAYER, 0.5f, 1.2f));

                SkyblockMobEntity nearest = null;
                double best = 64.0;
                for (Entity entity : player.getInstance().getNearbyEntities(player.getPosition(), 8)) {
                    if (!(entity instanceof SkyblockMobEntity mob) || mob.isRemoved()) continue;
                    double dist = mob.getPosition().distance(player.getPosition());
                    if (dist < best) {
                        best = dist;
                        nearest = mob;
                    }
                }
                if (nearest == null) continue;

                nearest.damage(new Damage(DamageType.MAGIC, player, player, player.getPosition(), 10000f));
                player.playSound(Sound.sound(Key.key("entity.generic.explode"), Sound.Source.PLAYER, 1f, 1f));
                player.sendActionBar(text("<dark_purple>Witherborn <gray>exploded on <red>" + nearest.displayName()));
            }
        }).repeat(TaskSchedule.seconds(30)).schedule();
    }

    public static boolean wearsFullSet(SkyblockPlayer player) {
        EquipmentSlot[] slots = {
                EquipmentSlot.HELMET, EquipmentSlot.CHESTPLATE,
                EquipmentSlot.LEGGINGS, EquipmentSlot.BOOTS
        };
        for (int i = 0; i < slots.length; i++) {
            ItemStack piece = player.getEquipment(slots[i]);
            if (piece == null || piece.isAir()) return false;
            if (!SET_IDS[i].equals(ItemNBT.getItemId(piece))) return false;
        }
        return true;
    }
}
