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
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.entity.damage.DamageType;
import net.minestom.server.instance.Instance;
import net.minestom.server.timer.TaskSchedule;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static fun.ascent.common.StringUtility.text;

/**
 * Machine Gun Shortbow (item id {@code MACHINE_GUN_BOW}, Catacombs level 2,
 * RARE bow). Base stats from the Hypixel item API: +75 Damage, +20 Strength,
 * +12% Crit Damage.
 *
 * <p>Rapid Fire (LEFT CLICK) shoots 5 arrows per second for 8 seconds; each
 * arrow deals 70% of normal damage. Cooldown: 100s.</p>
 */
public class MachineGunShortbow implements ItemDefinition {

    public static final String ID = "MACHINE_GUN_BOW";
    private static final long COOLDOWN_MS = 100_000L;
    private static final Map<UUID, Long> COOLDOWN_UNTIL = new ConcurrentHashMap<>();

    private static final ItemAbility ABILITY = new ItemAbility(
            "Rapid Fire", ItemAbility.AbilityType.LEFT_CLICK,
            List.of("Shoots <green>5 <gray>arrows per second for <green>8 <gray>seconds!",
                    "Arrows deal <green>70% <gray>of what they would normally deal."),
            0, 0, 0, 100
    );

    @Override public String getItemId() { return ID; }

    @Override public ItemAbility ability() { return ABILITY; }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        builder.displayName("Machine Gun Shortbow");
        builder.itemType(ItemType.BOW);
        builder.dungeon(true);
        builder.description("<gold>Shortbow: Instantly Shoots!");
        return builder
                .stat(Stats.DAMAGE, 75)
                .stat(Stats.STRENGTH, 20)
                .stat(Stats.CRITICAL_DAMAGE, 12)
                .ability(ABILITY);
    }

    @Override
    public void onLeftClick(SkyblockPlayer player) {
        UUID uuid = player.getUuid();
        long now = System.currentTimeMillis();
        Long until = COOLDOWN_UNTIL.get(uuid);
        if (until != null && now < until) {
            player.sendActionBar(text("<red>Rapid Fire <gray>is on cooldown for <yellow>"
                    + ((until - now + 999) / 1000) + "s<gray>!"));
            return;
        }
        Instance instance = player.getInstance();
        if (instance == null) return;

        Pos eye = player.getPosition().add(0, player.getEyeHeight(), 0);
        Vec dir = player.getPosition().direction().normalize();
        SkyblockMobEntity target = DungeonWeaponSupport.findTarget(instance, eye, dir, 30.0, 1.8);
        if (target == null) {
            player.sendActionBar(text("<gray>Rapid Fire <red>found no target!"));
            return;
        }

        COOLDOWN_UNTIL.put(uuid, now + COOLDOWN_MS);
        player.sendActionBar(text("<gold>Rapid Fire <gray>activated for <yellow>8s<gray>!"));
        player.playSound(Sound.sound(Key.key("entity.arrow.shoot"), Sound.Source.PLAYER, 1.0f, 1.7f));

        // 8 seconds, 5 arrows per second: one volley of 5 arrows every 20 ticks.
        for (int tick = 0; tick < 8; tick++) {
            final int volley = tick;
            MinecraftServer.getSchedulerManager().buildTask(() -> {
                if (!player.isOnline() || player.getInstance() == null) return;
                if (target.isRemoved() || target.isDead()) return;
                double perArrow = DungeonWeaponSupport.meleeHit(player, target) * 0.7;
                for (int arrow = 0; arrow < 5; arrow++) {
                    target.damage(new Damage(DamageType.ARROW, player, player, player.getPosition(), (float) perArrow));
                }
                player.playSound(Sound.sound(Key.key("entity.arrow.shoot"), Sound.Source.PLAYER, 0.7f, 1.7f + volley * 0.02f));
            }).delay(TaskSchedule.tick(volley * 20)).schedule();
        }
    }
}
