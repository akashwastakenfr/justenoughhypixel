package fun.ascent.skyblock.item.items.swords.dungeon;

import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.gemstone.GemstoneSlot;
import fun.ascent.skyblock.item.gemstone.GemstoneSlotType;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.stats.Stats;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.instance.Instance;

import java.util.List;

import static fun.ascent.common.StringUtility.text;

/**
 * Bonzo's Staff (Catacombs Floor I, RARE sword).
 *
 * <p>Stats from the Hypixel item API: +160 Damage, +1,000 Weapon Ability
 * Damage, +250 Intelligence, one Sapphire gemstone slot. Showtime shoots
 * balloons that create a large explosion on impact for up to 1,000 damage,
 * costing 90 Mana.</p>
 */
public class BonzoStaff implements ItemDefinition {

    public static final String ID = "BONZO_STAFF";

    private static final ItemAbility ABILITY = new ItemAbility(
            "Showtime", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("Shoots balloons that create a large explosion on impact,",
                    "dealing up to <red>1,000 <gray>damage.",
                    "<dark_gray>Intelligence Scaling: <red>0.2"),
            90, 0, 0, 0
    );

    @Override public String getItemId() { return ID; }

    @Override public ItemAbility ability() { return ABILITY; }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        builder.displayName("Bonzo's Staff");
        builder.itemType(ItemType.SWORD);
        builder.dungeon(true);
        builder.description("Weapon Ability Damage: <red>+1,000");
        return builder
                .stat(Stats.DAMAGE, 160)
                .stat(Stats.INTELLIGENCE, 250)
                .ability(ABILITY);
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        Instance instance = player.getInstance();
        if (instance == null) return;

        Pos eye = player.getPosition().add(0, player.getEyeHeight(), 0);
        Vec dir = player.getPosition().direction().normalize();
        SkyblockMobEntity target = DungeonWeaponSupport.findTarget(instance, eye, dir, 28.0, 2.2);
        Pos explosion = target != null ? target.getPosition().add(0, 0.8, 0) : eye.add(dir.mul(10.0));

        player.playSound(Sound.sound(Key.key("entity.firework_rocket.launch"), Sound.Source.PLAYER, 0.8f, 1.4f));
        player.playSound(Sound.sound(Key.key("entity.generic.explode"), Sound.Source.PLAYER, 1.0f, 1.2f));

        double base = 1000.0 + 0.2 * Math.max(0.0, player.playerStat(Stats.INTELLIGENCE));
        int hit = DungeonWeaponSupport.damageNearby(instance, player, explosion, 2.0, base);
        player.sendActionBar(text(hit > 0
                ? "<gold>Showtime <gray>exploded on <yellow>" + hit + " <gray>enemies!"
                : "<gray>Showtime <red>exploded in mid-air!"));
    }
}
