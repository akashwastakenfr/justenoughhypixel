package fun.ascent.skyblock.item.items;

import fun.ascent.skyblock.item.items.armor.EndArmor;
import fun.ascent.skyblock.item.items.armor.NecronArmor;
import fun.ascent.skyblock.item.items.armor.WitherArmor;
import fun.ascent.skyblock.item.items.bait.FishBait;
import fun.ascent.skyblock.item.items.bait.MinnowBait;
import fun.ascent.skyblock.item.items.bait.SharkBait;
import fun.ascent.skyblock.item.items.belt.AdaptiveBelt;
import fun.ascent.skyblock.item.items.belt.EnderBelt;
import fun.ascent.skyblock.item.items.belt.StarredAdaptiveBelt;
import fun.ascent.skyblock.item.items.bows.JujuShortbow;
import fun.ascent.skyblock.item.items.bows.Terminator;
import fun.ascent.skyblock.item.items.cloak.EnderCloak;
import fun.ascent.skyblock.item.items.cloak.ShadowAssassinCloak;
import fun.ascent.skyblock.item.items.cloak.StarredShadowAssassinCloak;
import fun.ascent.skyblock.item.items.consumables.BoosterCookie;
import fun.ascent.skyblock.item.items.consumables.DungeonPotionItem;
import fun.ascent.skyblock.item.items.consumables.FarmingTalisman;
import fun.ascent.skyblock.item.items.consumables.GodPotion;
import fun.ascent.skyblock.item.items.consumables.GodPotion2;
import fun.ascent.skyblock.item.items.consumables.McgrubberBurger;
import fun.ascent.skyblock.item.items.consumables.MetaphysicalSerum;
import fun.ascent.skyblock.item.items.consumables.RawSoulflow;
import fun.ascent.skyblock.item.items.consumables.ReaperPepper;
import fun.ascent.skyblock.item.items.consumables.Soulflow;
import fun.ascent.skyblock.item.items.consumables.WrigglingLarva;
import fun.ascent.skyblock.item.items.equipment.EnderGauntlet;
import fun.ascent.skyblock.item.items.equipment.SoulweaverGloves;
import fun.ascent.skyblock.item.items.helmet.DiamondNecronHead;
import fun.ascent.skyblock.item.items.misc.DungeonOrb;
import fun.ascent.skyblock.item.items.modifiers.HotPotatoBook;
import fun.ascent.skyblock.item.items.modifiers.Recombobulator3000;
import fun.ascent.skyblock.item.items.necklace.EnderNecklace;
import fun.ascent.skyblock.item.items.swords.AspectOfTheDragon;
import fun.ascent.skyblock.item.items.swords.AspectOfTheEnd;
import fun.ascent.skyblock.item.items.swords.AspectOfTheJerry;
import fun.ascent.skyblock.item.items.swords.AspectOfTheVoid;
import fun.ascent.skyblock.item.items.swords.GiantsSword;
import fun.ascent.skyblock.item.items.swords.Hyperion;
import fun.ascent.skyblock.item.items.swords.RogueSword;
import fun.ascent.skyblock.item.items.tools.VanillaFishingRod;

import java.util.ArrayList;
import java.util.List;

/**
 * Single manifest of every custom item behaviour.
 *
 * <p>Add new custom items here (one line) after placing the class in the
 * matching folder under {@code fun.ascent.skyblock.item.items}. Grouping is by
 * category so related items are easy to find and modify.</p>
 */
public final class ItemCatalog {

    private ItemCatalog() {}

    public static List<ItemDefinition> all() {
        List<ItemDefinition> items = new ArrayList<>();

        // ── Swords & abilities ──────────────────────────────────────────
        items.add(new AspectOfTheDragon());
        items.add(new AspectOfTheEnd());
        items.add(new AspectOfTheJerry());
        items.add(new AspectOfTheVoid());
        items.add(new GiantsSword());
        items.add(new Hyperion());
        items.add(new RogueSword());

        // ── Bows ────────────────────────────────────────────────────────
        items.add(new JujuShortbow());
        items.add(new Terminator());

        // ── Armor ───────────────────────────────────────────────────────
        items.add(new EndArmor.EndHelmet());
        items.add(new EndArmor.EndChestplate());
        items.add(new EndArmor.EndLeggings());
        items.add(new EndArmor.EndBoots());
        items.add(new NecronArmor.NecronHelmet());
        items.add(new NecronArmor.NecronChestplate());
        items.add(new NecronArmor.NecronLeggings());
        items.add(new NecronArmor.NecronBoots());
        items.add(new WitherArmor.WitherHelmet());
        items.add(new WitherArmor.WitherChestplate());
        items.add(new WitherArmor.WitherLeggings());
        items.add(new WitherArmor.WitherBoots());
        items.add(new DiamondNecronHead());

        // ── Accessories & equipment ─────────────────────────────────────
        items.add(new AdaptiveBelt());
        items.add(new EnderBelt());
        items.add(new StarredAdaptiveBelt());
        items.add(new EnderCloak());
        items.add(new ShadowAssassinCloak());
        items.add(new StarredShadowAssassinCloak());
        items.add(new EnderGauntlet());
        items.add(new SoulweaverGloves());
        items.add(new EnderNecklace());

        // ── Consumables & potions ───────────────────────────────────────
        items.add(new BoosterCookie());
        items.add(new FarmingTalisman());
        items.add(new GodPotion());
        items.add(new GodPotion2());
        for (int tier = 1; tier <= 7; tier++) {
            items.add(new DungeonPotionItem(tier));
        }
        items.add(new McgrubberBurger());
        items.add(new MetaphysicalSerum());
        items.add(new RawSoulflow());
        items.add(new ReaperPepper());
        items.add(new Soulflow());
        items.add(new WrigglingLarva());

        // ── Bait & tools ────────────────────────────────────────────────
        items.add(new FishBait());
        items.add(new MinnowBait());
        items.add(new SharkBait());
        items.add(new VanillaFishingRod());

        // ── Modifiers & misc ────────────────────────────────────────────
        items.add(new HotPotatoBook());
        items.add(new Recombobulator3000());
        items.add(new DungeonOrb());

        return items;
    }
}
