package fun.ascent.skyblock.item.items;

import fun.ascent.skyblock.item.items.accessories.BatPersonTalisman;
import fun.ascent.skyblock.item.items.accessories.FireTalisman;
import fun.ascent.skyblock.item.items.accessories.HealingAccessories;
import fun.ascent.skyblock.item.items.accessories.IntimidationAccessories;
import fun.ascent.skyblock.item.items.accessories.LavaTalisman;
import fun.ascent.skyblock.item.items.accessories.NightVisionCharm;
import fun.ascent.skyblock.item.items.accessories.SpeedAccessories;
import fun.ascent.skyblock.item.items.accessories.ZombieAccessories;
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
import fun.ascent.skyblock.item.items.bows.LastBreath;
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
import fun.ascent.skyblock.item.items.swords.Conjuring;
import fun.ascent.skyblock.item.items.swords.DarkClaymore;
import fun.ascent.skyblock.item.items.swords.DreadlordSword;
import fun.ascent.skyblock.item.items.swords.GiantsSword;
import fun.ascent.skyblock.item.items.swords.Hyperion;
import fun.ascent.skyblock.item.items.swords.LividDagger;
import fun.ascent.skyblock.item.items.swords.RogueSword;
import fun.ascent.skyblock.item.items.swords.ShadowFury;
import fun.ascent.skyblock.item.items.swords.SilentDeath;
import fun.ascent.skyblock.item.items.swords.SpiritSceptre;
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
        items.add(new Conjuring());
        items.add(new DarkClaymore());
        items.add(new DreadlordSword());
        items.add(new GiantsSword());
        items.add(new Hyperion());
        items.add(new LividDagger());
        items.add(new RogueSword());
        items.add(new ShadowFury());
        items.add(new SilentDeath());
        items.add(new SpiritSceptre());

        // ── Bows ────────────────────────────────────────────────────────
        items.add(new JujuShortbow());
        items.add(new LastBreath());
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

        // ── Dungeon armor sets (registered after legacy Necron/Wither so full-stat definitions win) ──
        items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.ShadowAssassinArmor.all());
        items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.WitherArmorSets.all());
        items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.AdaptiveArmor.all());
        items.add(new fun.ascent.skyblock.item.items.armor.dungeon.BonzoMask());
        items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.SpiritGear.all());
        items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.SkeletonArmor.all());
        items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.ZombieArmor.all());
        items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.HeavyArmor.all());
        items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.BouncyArmor.all());
        items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.SkeletorArmor.all());
        items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.MenderHelmets.all());
        items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.DungeonGoggles.all());
        items.add(new fun.ascent.skyblock.item.items.armor.dungeon.SniperHelmet());

        // ── Dungeon weapons ─────────────────────────────────────────────
        items.addAll(fun.ascent.skyblock.item.items.swords.dungeon.WitherBlades.all());
        items.add(new fun.ascent.skyblock.item.items.swords.dungeon.FlowerOfTruth());
        items.add(new fun.ascent.skyblock.item.items.swords.dungeon.FelSword());
        items.add(new fun.ascent.skyblock.item.items.swords.dungeon.AdaptiveBlade());
        items.add(new fun.ascent.skyblock.item.items.swords.dungeon.BonzoStaff());
        items.add(new fun.ascent.skyblock.item.items.swords.dungeon.SpiritSword());
        items.add(new fun.ascent.skyblock.item.items.swords.dungeon.NecromancerSword());
        items.add(new fun.ascent.skyblock.item.items.swords.dungeon.ZombieCommanderWhip());
        items.add(new fun.ascent.skyblock.item.items.swords.dungeon.SoulstealerBow());
        items.add(new fun.ascent.skyblock.item.items.swords.dungeon.MachineGunShortbow());
        items.add(new fun.ascent.skyblock.item.items.swords.dungeon.SniperBow());
        items.add(new fun.ascent.skyblock.item.items.swords.dungeon.EarthenBlade());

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

        // ── Talismans / Accessory Bag (accessories package) ─────────────
        items.add(new ZombieAccessories.Talisman());
        items.add(new ZombieAccessories.Ring());
        items.add(new ZombieAccessories.Artifact());
        items.add(new SpeedAccessories.Talisman());
        items.add(new SpeedAccessories.Ring());
        items.add(new SpeedAccessories.Artifact());
        items.add(new IntimidationAccessories.Talisman());
        items.add(new IntimidationAccessories.Ring());
        items.add(new IntimidationAccessories.Artifact());
        items.add(new HealingAccessories.Talisman());
        items.add(new HealingAccessories.Ring());
        items.add(new FireTalisman());
        items.add(new LavaTalisman());
        items.add(new NightVisionCharm());
        items.add(new BatPersonTalisman());

        // ── Consumables & potions ───────────────────────────────────────
        items.add(new BoosterCookie());
        items.add(new FarmingTalisman());
        items.add(new GodPotion());
        items.add(new GodPotion2());
        for (int tier = 1; tier <= 7; tier++) {
            items.add(new DungeonPotionItem(tier));
        }
        items.add(new fun.ascent.skyblock.item.items.brewing.BrewingPotionItem());
        items.add(new fun.ascent.skyblock.item.items.brewing.EnchantedRedstone());
        items.add(new fun.ascent.skyblock.item.items.brewing.EnchantedGlowstoneDust());
        items.add(new fun.ascent.skyblock.item.items.brewing.EnchantedRedstoneLamp());
        items.add(new fun.ascent.skyblock.item.items.brewing.EnchantedGlowstone());
        items.add(new fun.ascent.skyblock.item.items.brewing.BookOfStats());
        items.add(new fun.ascent.skyblock.item.items.brewing.TheArtOfPeace());
        items.add(new fun.ascent.skyblock.item.items.brewing.FumingPotatoBook());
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
