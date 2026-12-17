package fun.ascent.skyblock.item.items.misc;

import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.item.ItemStack;

import java.util.List;

import static fun.ascent.common.StringUtility.text;

/** Dungeon Orb given by Mort in the dungeon starting room. */
public class DungeonOrb implements ItemDefinition {

    private static final ItemAbility ABILITY = new ItemAbility(
            "Dungeon Orb", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("View your current dungeon status", "and party information."),
            0, 0, 0, 0
    );

    @Override
    public String getItemId() {
        return "DUNGEON_ORB";
    }

    @Override
    public ItemAbility ability() {
        return ABILITY;
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder
                .displayName("Dungeon Orb")
                .ability(ABILITY)
                .description("A magical orb that keeps track of", "your Catacombs run.");
    }

    public static ItemStack create() {
        return SkyblockItem.builder("DUNGEON_ORB", net.minestom.server.item.Material.ENDER_PEARL,
                        fun.ascent.skyblock.item.Rarity.RARE)
                .displayName("Dungeon Orb")
                .ability(ABILITY)
                .description("A magical orb that keeps track of", "your Catacombs run.")
                .build()
                .buildItemStack();
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        var inst = player.getInstance();
        if (inst != null) {
            String world = inst.getTag(fun.ascent.skyblock.world.WorldHandler.worldID);
            if (world != null && world.startsWith("dungeon_")) {
                player.sendMessage(text("<purple>Dungeon Orb <gray>- <white>Use <yellow>/dungeon leave <gray>to abandon the run."));
                player.sendMessage(text("<gray>Clear the rooms and defeat the boss to complete the dungeon."));
            } else {
                fun.ascent.skyblock.dungeon.gui.DungeonFloorMenu.open(player);
            }
        }
        player.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.PLAYER, 0.7f, 1.5f));
    }
}
