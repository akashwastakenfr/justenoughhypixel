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
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.entity.damage.DamageType;
import net.minestom.server.instance.Instance;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static fun.ascent.common.StringUtility.text;

/**
 * Flower of Truth (Catacombs Floor VI, LEGENDARY sword).
 *
 * <p>Stats from the Hypixel item API: +160 Damage, +300 Strength, one Jasper
 * gemstone slot. Heat-Seeking Rose costs 100 Health, has a 1s cooldown and
 * ricochets between up to 3 enemies, with damage doubling on the first bounce
 * and tripling on the final bounce.</p>
 */
public class FlowerOfTruth implements ItemDefinition {

    public static final String ID = "FLOWER_OF_TRUTH";

    private static final ItemAbility ABILITY = new ItemAbility(
            "Heat-Seeking Rose", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("Shoots a rose that ricochets between enemies,",
                    "hitting up to <green>3 <gray>of your foes! Damage multiplies",
                    "as more enemies are hit."),
            0, 0, 100, 1
    );

    @Override public String getItemId() { return ID; }

    @Override public ItemAbility ability() { return ABILITY; }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        builder.displayName("Flower of Truth");
        builder.itemType(ItemType.SWORD);
        builder.dungeon(true);
        return builder
                .stat(Stats.DAMAGE, 160)
                .stat(Stats.STRENGTH, 300)
                .ability(ABILITY);
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        Instance instance = player.getInstance();
        if (instance == null) return;
        if (player.maxStat(Stats.HEALTH) <= 100) {
            player.sendActionBar(text("<red>Not enough health!"));
            return;
        }

        Pos eye = player.getPosition().add(0, player.getEyeHeight(), 0);
        Pos origin = player.getPosition();
        SkyblockMobEntity first = DungeonWeaponSupport.findTarget(
                instance, eye, origin.direction(), 20.0, 2.0);

        player.removeHealth(100);
        player.playSound(Sound.sound(Key.key("entity.arrow.shoot"), Sound.Source.PLAYER, 1.0f, 0.8f));

        if (first == null) {
            player.sendActionBar(text("<gray>Heat-Seeking Rose <red>found no targets!"));
            return;
        }

        List<SkyblockMobEntity> chain = new ArrayList<>();
        Set<SkyblockMobEntity> used = new HashSet<>();
        SkyblockMobEntity current = first;
        while (current != null && chain.size() < 3) {
            chain.add(current);
            used.add(current);
            Pos from = current.getPosition();
            final SkyblockMobEntity last = current;
            current = instance.getNearbyEntities(from, 10.0).stream()
                    .filter(e -> e instanceof SkyblockMobEntity)
                    .map(e -> (SkyblockMobEntity) e)
                    .filter(m -> !m.isRemoved() && !m.isDead() && !used.contains(m) && !m.equals(last))
                    .min(Comparator.comparingDouble(m -> m.getPosition().distanceSquared(from)))
                    .orElse(null);
        }

        double[] multipliers = {1.0, 2.0, 3.0};
        for (int i = 0; i < chain.size(); i++) {
            SkyblockMobEntity mob = chain.get(i);
            double damage = DungeonWeaponSupport.meleeHit(player, mob) * multipliers[Math.min(i, 2)];
            mob.damage(new Damage(DamageType.MAGIC, player, player, player.getPosition(), (float) damage));
            player.playSound(Sound.sound(Key.key("entity.arrow.hit_player"), Sound.Source.PLAYER, 0.7f, 1.2f + i * 0.2f));
        }
        player.sendActionBar(text("<red>Heat-Seeking Rose <gray>hit <yellow>" + chain.size() + " <gray>enemies!"));
    }
}
