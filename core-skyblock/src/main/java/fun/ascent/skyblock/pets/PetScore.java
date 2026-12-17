package fun.ascent.skyblock.pets;

import fun.ascent.skyblock.item.Rarity;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;

/**
 * Hypixel Pet Score: every unique pet awards +1..+6 based on its highest owned rarity
 * (Common..Mythic); a pet at its max level awards +1 extra. Pet Score grants Magic Find
 * at the wiki thresholds (10 -> +1, 25 -> +2, 50 -> +3, ...).
 */
public final class PetScore {

    private static final int[] MAGIC_FIND_THRESHOLDS = {
            10, 25, 50, 75, 100, 130, 175, 225, 275, 325, 375, 450, 500
    };

    private PetScore() {
    }

    public static int rarityPoints(Rarity rarity) {
        if (rarity == null) return 0;
        return switch (rarity) {
            case COMMON -> 1;
            case UNCOMMON -> 2;
            case RARE -> 3;
            case EPIC -> 4;
            case LEGENDARY -> 5;
            case MYTHIC -> 6;
            default -> 0;
        };
    }

    public static int calculate(Collection<OwnedPet> pets) {
        if (pets == null || pets.isEmpty()) return 0;
        Map<PetType, OwnedPet> best = new EnumMap<>(PetType.class);
        for (OwnedPet pet : pets) {
            if (pet == null || pet.getType() == null || pet.getRarity() == null) continue;
            OwnedPet current = best.get(pet.getType());
            if (current == null
                    || pet.getRarity().ordinal() > current.getRarity().ordinal()
                    || (pet.getRarity() == current.getRarity() && pet.getXp() > current.getXp())) {
                best.put(pet.getType(), pet);
            }
        }
        int score = 0;
        for (OwnedPet pet : best.values()) {
            score += rarityPoints(pet.getRarity());
            if (pet.isMaxLevel()) score += 1;
        }
        return score;
    }

    public static int magicFind(int score) {
        int result = 0;
        for (int threshold : MAGIC_FIND_THRESHOLDS) {
            if (score >= threshold) result++;
            else break;
        }
        return result;
    }

    public static int magicFindFor(Collection<OwnedPet> pets) {
        return magicFind(calculate(pets));
    }
}
