package fun.ascent.skyblock.pets;

import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.skyblock.item.Rarity;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.stats.Stats;
import net.kyori.adventure.text.Component;
import net.minestom.server.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static fun.ascent.common.StringUtility.text;

/**
 * Builds the Hypixel-style pet head shown in the Pets menu: "[Lvl N] Name" title,
 * rarity line, stat block, ability lore, XP progress bar and summon/despawn prompt.
 */
public final class PetLore {

    private static final int BAR_LENGTH = 20;

    private PetLore() {
    }

    public static Component displayName(OwnedPet pet) {
        Rarity rarity = pet.getRarity();
        int level = pet.getLevel();
        return text(rarity.getColor() + "[Lvl " + level + "] " + pet.getType().itemDisplayName(level));
    }

    public static List<Component> buildLore(SkyblockPlayer viewer, OwnedPet pet, boolean active) {
        List<Component> lore = new ArrayList<>();
        PetType type = pet.getType();
        Rarity rarity = pet.getRarity();
        int level = pet.getLevel();

        lore.add(text(rarity.getColor() + "<bold>" + rarity.name()));

        if (type.isEgg(level)) {
            lore.add(Component.empty());
            lore.add(text("<gray>This egg is dormant. Level it up to"));
            lore.add(text("<yellow>Level " + PetType.GOLDEN_DRAGON_HATCH_LEVEL + " <gray>to hatch it into a"));
            lore.add(text(rarity.getColor() + "Golden Dragon Pet<gray>!"));
            lore.add(Component.empty());
            lore.add(text("<gray>Hatches at Level " + PetType.GOLDEN_DRAGON_HATCH_LEVEL + " <dark_gray>(" + PetType.GOLDEN_DRAGON_HATCH_LEVEL + "➜200)"));
        } else {
            Map<Stats, Double> stats = type.baseStats(rarity, level);
            if (!stats.isEmpty()) {
                lore.add(Component.empty());
                for (Map.Entry<Stats, Double> entry : PetFormat.orderedEntries(stats)) {
                    lore.add(text(PetFormat.statLine(entry.getKey(), entry.getValue())));
                }
            }
            List<PetType.Ability> abilities = type.abilities(viewer, rarity, level);
            for (PetType.Ability ability : abilities) {
                lore.add(Component.empty());
                lore.add(text("<gold>" + ability.name() + (ability.active() ? " <green>✔" : "")));
                for (String line : ability.lines()) {
                    lore.add(text(line));
                }
            }
        }

        lore.add(Component.empty());
        if (pet.isMaxLevel()) {
            lore.add(text("<gray>Progress: <gold><bold>MAX LEVEL"));
            lore.add(text(PetFormat.progressBar(1.0, BAR_LENGTH)));
        } else {
            int nextLevel = level + 1;
            double progress = pet.getProgress();
            lore.add(text("<gray>Progress to Level " + nextLevel + ": <yellow>"
                    + String.format(Locale.ROOT, "%.1f", progress * 100.0) + "%"));
            lore.add(text(PetFormat.progressBar(progress, BAR_LENGTH)));
        }

        lore.add(Component.empty());
        if (active) {
            lore.add(text("<green>✔ Active Pet"));
            lore.add(text("<yellow>Click to despawn!"));
        } else {
            lore.add(text("<yellow>Click to summon!"));
        }
        return lore;
    }

    public static ItemStack.Builder buildItemStack(SkyblockPlayer viewer, OwnedPet pet, boolean active) {
        ItemStack.Builder builder = ItemStackCreator.getStackHead(
                displayName(pet), pet.getType().getTexture(), 1, buildLore(viewer, pet, active));
        ItemStackCreator.clearAttributes(builder);
        if (active) {
            ItemStackCreator.enchant(builder);
        }
        return builder;
    }
}
