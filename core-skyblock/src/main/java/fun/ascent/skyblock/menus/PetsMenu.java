package fun.ascent.skyblock.menus;

import fun.ascent.common.gui.InventoryGUI;
import fun.ascent.common.item.GUIClickableItem;
import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.skyblock.pets.OwnedPet;
import fun.ascent.skyblock.pets.PetFormat;
import fun.ascent.skyblock.pets.PetLore;
import fun.ascent.skyblock.pets.PetManager;
import fun.ascent.skyblock.pets.PetPlayerData;
import fun.ascent.skyblock.pets.PetScore;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static fun.ascent.common.StringUtility.text;

/**
 * Hypixel-style Pets menu (6 rows, title "Pets").
 *
 * <p>Pet heads sit on the standard 28-slot grid (10-16, 19-25, 28-34, 37-43) and show
 * "[Lvl N] Name", rarity, base stats, ability lore with live values, an XP progress bar
 * and a summon/despawn prompt. The active pet is highlighted with an enchant glint and a
 * green "✔ Active Pet" line. Top row: Pet Score (slot 4) and Pet Shop (slot 8); bottom
 * row: Go Back (48), Close (49) and the Pet Training helper (50).</p>
 */
public class PetsMenu extends InventoryGUI {

    /** Hypixel's pet display slots (4 rows of 7). */
    public static final int[] PET_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    public static final int SLOT_PET_SCORE = 4;
    public static final int SLOT_PET_SHOP = 8;
    public static final int SLOT_GO_BACK = 48;
    public static final int SLOT_CLOSE = 49;
    public static final int SLOT_PET_TRAINING = 50;

    public PetsMenu() {
        super("Pets", InventoryType.CHEST_6_ROW);
    }

    public static void open(SkyblockPlayer player) {
        new PetsMenu().open((Player) player);
    }

    @Override
    public void setItems(InventoryGUIOpenEvent e) {
        fill(FILLER_ITEM);
        if (!(e.player() instanceof SkyblockPlayer player)) return;

        PetPlayerData data = PetManager.getData(player);
        List<OwnedPet> pets = data.sortedPets();

        setPetGrid(player, pets);
        setPetScore(player, data);
        setPetShop();
        setNavigation();
        setPetTraining(player, data);
    }

    private void setPetGrid(SkyblockPlayer player, List<OwnedPet> pets) {
        if (pets.isEmpty()) {
            set(new GUIClickableItem(22) {
                @Override
                public void run(InventoryPreClickEvent click, Player p) {
                    p.sendMessage(text("<gray>You don't own any pets yet!"));
                }

                @Override
                public ItemStack.Builder getItem(Player p) {
                    return ItemStackCreator.getStack("<gray>No Pets", Material.BONE, 1,
                            "<gray>You don't own any pets yet.",
                            "",
                            "<gray>Obtain pets from crafting, events,",
                            "<gray>and the Pet Shop.");
                }
            });
            return;
        }

        int shown = Math.min(pets.size(), PET_SLOTS.length);
        for (int i = 0; i < shown; i++) {
            OwnedPet pet = pets.get(i);
            int slot = PET_SLOTS[i];
            set(new GUIClickableItem(slot) {
                @Override
                public void run(InventoryPreClickEvent click, Player p) {
                    if (!(p instanceof SkyblockPlayer sp)) return;
                    boolean nowActive = PetManager.toggleActive(sp, pet.key());
                    int level = pet.getLevel();
                    String display = pet.getRarity().getColor() + "[Lvl " + level + "] "
                            + pet.getType().itemDisplayName(level);
                    if (nowActive) {
                        sp.sendMessage(text("<gray>You summoned your " + display + "<gray>!"));
                        if (pet.isEgg()) {
                            sp.sendMessage(text("<gray>This Golden Dragon Egg is dormant. Level it to <yellow>"
                                    + fun.ascent.skyblock.pets.PetType.GOLDEN_DRAGON_HATCH_LEVEL + " <gray>to hatch it!"));
                        }
                        sp.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"),
                                Sound.Source.PLAYER, 0.7f, 1.4f), Sound.Emitter.self());
                    } else {
                        sp.sendMessage(text("<gray>You despawned your " + display + "<gray>!"));
                        sp.playSound(Sound.sound(Key.key("ui.button.click"),
                                Sound.Source.PLAYER, 0.8f, 0.9f), Sound.Emitter.self());
                    }
                    updateItemStacks(getInventory(), sp);
                }

                @Override
                public ItemStack.Builder getItem(Player p) {
                    SkyblockPlayer viewer = p instanceof SkyblockPlayer sp ? sp : player;
                    boolean active = PetManager.isActive(viewer, pet);
                    return PetLore.buildItemStack(viewer, pet, active);
                }
            });
        }
    }

    private void setPetScore(SkyblockPlayer player, PetPlayerData data) {
        set(new GUIClickableItem(SLOT_PET_SCORE) {
            @Override
            public void run(InventoryPreClickEvent click, Player p) {
                if (!(p instanceof SkyblockPlayer sp)) return;
                PetPlayerData live = PetManager.getData(sp);
                int score = PetScore.calculate(live.allPets());
                int mf = PetScore.magicFind(score);
                sp.sendMessage(text("<gold>Pet Score <gray>- <yellow>" + score
                        + " <gray>(<aqua>+" + mf + " ✯ Magic Find<gray>)"));
                sp.sendMessage(text("<gray>Each unique pet awards <yellow>+1➜6 Pet Score <gray>based on rarity;"));
                sp.sendMessage(text("<gray>a pet at its max level awards <gold>+1 <gray>extra Pet Score."));
                sp.sendMessage(text("<gray>Pet Score thresholds grant <aqua>Magic Find<gray>."));
                sp.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 0.6f, 1.2f),
                        Sound.Emitter.self());
            }

            @Override
            public ItemStack.Builder getItem(Player p) {
                PetPlayerData live = p instanceof SkyblockPlayer sp ? PetManager.getData(sp) : data;
                List<OwnedPet> pets = live.sortedPets();
                int score = PetScore.calculate(pets);
                int mf = PetScore.magicFind(score);
                int maxed = 0;
                for (OwnedPet pet : pets) if (pet.isMaxLevel()) maxed++;

                List<Component> lore = new ArrayList<>();
                lore.add(text("<gray>Unique pets award <yellow>+1➜6 Pet Score"));
                lore.add(text("<gray>based on rarity. Pets at max level"));
                lore.add(text("<gray>award <gold>+1 <gray>additional Pet Score."));
                lore.add(Component.empty());
                lore.add(text("<gray>Pet Score: <gold>" + score));
                lore.add(text("<gray>Pets Collected: <yellow>" + pets.size()));
                lore.add(text("<gray>Max Level Pets: <gold>" + maxed));
                lore.add(text("<gray>Magic Find Bonus: <aqua>+" + mf + " ✯"));
                lore.add(Component.empty());
                lore.add(text("<dark_gray>Thresholds: <gray>10, 25, 50, 75, 100..."));
                lore.add(Component.empty());
                lore.add(text("<yellow>Click for details!"));
                return ItemStackCreator.getStack(text("<gold>Pet Score"), Material.BONE, 1, lore);
            }
        });
    }

    private void setPetShop() {
        set(new GUIClickableItem(SLOT_PET_SHOP) {
            @Override
            public void run(InventoryPreClickEvent click, Player p) {
                p.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 0.8f, 1.2f),
                        Sound.Emitter.self());
                p.sendMessage(text("<aqua>Pet Shop <gray>- Buy pets from <gold>Oringo <gray>during the <yellow>Traveling Zoo<gray>,"));
                p.sendMessage(text("<gray>or upgrade pet rarity with <gold>Kat <gray>in the Hub!"));
            }

            @Override
            public ItemStack.Builder getItem(Player p) {
                return ItemStackCreator.getStack("<aqua>Pet Shop", Material.EMERALD, 1,
                        "<gray>Buy new pets and pet items.",
                        "",
                        "<gray>Available from <gold>Oringo <gray>during the",
                        "<yellow>Traveling Zoo <gray>event.",
                        "",
                        "<yellow>Click for info!");
            }
        });
    }

    private void setNavigation() {
        set(new GUIClickableItem(SLOT_GO_BACK) {
            @Override
            public void run(InventoryPreClickEvent click, Player p) {
                if (p instanceof SkyblockPlayer sp) {
                    SkyblockMenu.open(sp);
                }
            }

            @Override
            public ItemStack.Builder getItem(Player p) {
                return ItemStackCreator.getStack("<green>Go Back", Material.ARROW, 1,
                        "<gray>To SkyBlock Menu");
            }
        });
        set(GUIClickableItem.getCloseItem(SLOT_CLOSE));
    }

    private void setPetTraining(SkyblockPlayer player, PetPlayerData data) {
        set(new GUIClickableItem(SLOT_PET_TRAINING) {
            @Override
            public void run(InventoryPreClickEvent click, Player p) {
                if (!(p instanceof SkyblockPlayer sp)) return;
                OwnedPet active = PetManager.getActivePet(sp);
                if (active == null) {
                    sp.sendMessage(text("<red>You don't have an active pet to train!"));
                    sp.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 0.7f, 1f),
                            Sound.Emitter.self());
                    return;
                }
                if (active.isMaxLevel()) {
                    sp.sendMessage(text("<gold>Your active pet is already at max level!"));
                    sp.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 0.7f, 1f),
                            Sound.Emitter.self());
                    return;
                }
                if (PetManager.trainActive(sp, PetManager.TRAINING_XP)) {
                    OwnedPet updated = PetManager.getActivePet(sp);
                    String name = updated == null ? "Pet"
                            : updated.getRarity().getColor() + updated.getItemDisplayName();
                    sp.sendMessage(text("<gray>Your " + name + " <gray>gained <aqua>+"
                            + PetFormat.comma((long) PetManager.TRAINING_XP) + " Pet XP<gray>!"));
                    sp.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"),
                            Sound.Source.PLAYER, 0.8f, 1.3f), Sound.Emitter.self());
                    updateItemStacks(getInventory(), sp);
                }
            }

            @Override
            public ItemStack.Builder getItem(Player p) {
                SkyblockPlayer viewer = p instanceof SkyblockPlayer sp ? sp : player;
                PetPlayerData live = PetManager.getData(viewer);
                OwnedPet active = live.getActivePet();

                List<Component> lore = new ArrayList<>();
                lore.add(text("<gray>Give your active pet <aqua>+"
                        + PetFormat.comma((long) PetManager.TRAINING_XP) + " Pet XP<gray>."));
                lore.add(Component.empty());
                if (active == null) {
                    lore.add(text("<red>No active pet selected!"));
                    lore.add(text("<gray>Summon a pet first by clicking it."));
                } else {
                    lore.add(text("<gray>Active Pet: " + active.getRarity().getColor() + "[Lvl "
                            + active.getLevel() + "] " + active.getType().itemDisplayName(active.getLevel())));
                    if (active.isMaxLevel()) {
                        lore.add(text("<gray>Progress: <gold><bold>MAX LEVEL"));
                    } else {
                        lore.add(text("<gray>Progress to Level " + (active.getLevel() + 1) + ": <yellow>"
                                + String.format(Locale.ROOT, "%.1f", active.getProgress() * 100.0) + "%"));
                        lore.add(text(PetFormat.progressBar(active.getProgress(), 20)));
                    }
                }
                lore.add(Component.empty());
                lore.add(text("<dark_gray>Pets also gain XP from skill XP while active."));
                lore.add(text("<yellow>Click to train!"));
                return ItemStackCreator.getStack(text("<yellow>Pet Training"), Material.EXPERIENCE_BOTTLE, 1, lore);
            }
        });
    }

    @Override
    public boolean allowHotkeying() {
        return false;
    }

    @Override
    public void onBottomClick(InventoryPreClickEvent e) {
        e.setCancelled(true);
    }
}
