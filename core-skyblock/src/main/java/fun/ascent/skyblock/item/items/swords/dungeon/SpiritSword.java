package fun.ascent.skyblock.item.items.swords.dungeon;

import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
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
 * Spirit Sword (Catacombs Floor IV, EPIC sword).
 *
 * <p>Stats from the Hypixel item API: +210 Damage, +50 Strength. Deals +2%
 * more damage to Undead mobs per 1% missing Health. Spirit Bomb fires a
 * spirit that deals 8,000 damage on impact (10s cooldown).</p>
 */
public class SpiritSword implements ItemDefinition {

    public static final String ID = "SPIRIT_SWORD";

    private static final ItemAbility ABILITY = new ItemAbility(
            "Spirit Bomb", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("Shoots a spirit that deals <red>8,000 <gray>damage on impact."),
            0, 0, 0, 10
    );

    @Override public String getItemId() { return ID; }

    @Override public ItemAbility ability() { return ABILITY; }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        builder.displayName("Spirit Sword");
        builder.itemType(ItemType.SWORD);
        builder.dungeon(true);
        builder.description(
                "Deals +<red>2% <gray>damage to Undead Mobs",
                "for every 1% of your missing health.",
                "Spirit Item: When turned into a ghost,",
                "this item becomes a Ghost Ability.");
        return builder
                .stat(Stats.DAMAGE, 210)
                .stat(Stats.STRENGTH, 50)
                .ability(ABILITY);
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        Instance instance = player.getInstance();
        if (instance == null) return;

        Pos eye = player.getPosition().add(0, player.getEyeHeight(), 0);
        Vec dir = player.getPosition().direction().normalize();
        SkyblockMobEntity target = DungeonWeaponSupport.findTarget(instance, eye, dir, 28.0, 1.8);
        Pos impact = target != null ? target.getPosition().add(0, 0.8, 0) : eye.add(dir.mul(10.0));

        player.playSound(Sound.sound(Key.key("entity.blaze.shoot"), Sound.Source.PLAYER, 0.8f, 1.6f));
        player.playSound(Sound.sound(Key.key("entity.generic.explode"), Sound.Source.PLAYER, 0.8f, 1.4f));

        int hit = DungeonWeaponSupport.damageNearby(instance, player, impact, 3.0, 8000.0);
        player.sendActionBar(text(hit > 0
                ? "<aqua>Spirit Bomb <gray>hit <yellow>" + hit + " <gray>enemies!"
                : "<gray>Spirit Bomb <red>missed!"));
    }
}
