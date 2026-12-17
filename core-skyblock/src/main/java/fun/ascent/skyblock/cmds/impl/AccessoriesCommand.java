package fun.ascent.skyblock.cmds.impl;

import fun.ascent.skyblock.accessories.Accessory;
import fun.ascent.skyblock.accessories.AccessoryBagMenu;
import fun.ascent.skyblock.accessories.AccessoryBagTier;
import fun.ascent.skyblock.accessories.AccessoryManager;
import fun.ascent.skyblock.accessories.AccessoryRegistry;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.item.ItemStack;

import static fun.ascent.common.StringUtility.text;

/**
 * Accessory Bag command: opens the bag and provides upgrade / test helpers.
 *
 * <pre>
 * /accessories                 open the Accessory Bag GUI
 * /accessories upgrade         buy the next bag tier with coins
 * /accessories list            list every implemented accessory
 * /accessories give &lt;id&gt;       give one accessory (works without the API item cache)
 * /accessories giveall         give one of every accessory
 * /accessories tier &lt;0-7&gt;      set the bag tier directly (testing/admin)
 * </pre>
 */
public class AccessoriesCommand extends Command {

    public AccessoriesCommand() {
        super("accessories", "accessorybag", "acc");

        setDefaultExecutor((sender, context) -> {
            if (sender instanceof SkyblockPlayer player) {
                AccessoryBagMenu.open(player);
            }
        });

        var upgradeArg = ArgumentType.Literal("upgrade");
        addSyntax((sender, context) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            upgrade(player);
        }, upgradeArg);

        var listArg = ArgumentType.Literal("list");
        addSyntax((sender, context) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            player.sendMessage(text("<gold>Accessories <gray>(" + AccessoryRegistry.getAll().size() + "):"));
            for (Accessory accessory : AccessoryRegistry.getAll()) {
                player.sendMessage(text(" " + accessory.rarity().getColor() + accessory.displayName()
                        + " <dark_gray>(<white>" + accessory.itemId() + "<dark_gray>) <gray>AP +"
                        + accessory.accessoryPower()));
            }
        }, listArg);

        var giveArg = ArgumentType.Literal("give");
        var idArg = ArgumentType.Word("id");
        addSyntax((sender, context) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            String raw = context.get(idArg);
            Accessory accessory = AccessoryRegistry.get(raw);
            if (accessory == null) {
                player.sendMessage(text("<red>Unknown accessory: <white>" + raw));
                player.sendMessage(text("<gray>Valid ids: <yellow>" + String.join(", ", AccessoryRegistry.ids())));
                return;
            }
            ItemStack stack = AccessoryRegistry.buildItemStack(accessory.itemId(), player);
            if (!player.getInventory().addItemStack(stack)) {
                player.sendMessage(text("<red>Your inventory is full!"));
                return;
            }
            player.playSound(Sound.sound(Key.key("entity.item.pickup"), Sound.Source.PLAYER, 0.8f, 1.2f));
            player.sendMessage(text("<green>Gave <white>" + accessory.rarity().getColor() + accessory.displayName()
                    + " <green>(<yellow>" + accessory.itemId() + "<green>)."));
        }, giveArg, idArg);

        var giveAllArg = ArgumentType.Literal("giveall");
        addSyntax((sender, context) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            int given = 0;
            for (Accessory accessory : AccessoryRegistry.getAll()) {
                if (player.getInventory().addItemStack(AccessoryRegistry.buildItemStack(accessory.itemId(), player))) {
                    given++;
                }
            }
            player.playSound(Sound.sound(Key.key("entity.item.pickup"), Sound.Source.PLAYER, 0.8f, 1.2f));
            player.sendMessage(text("<green>Gave <white>" + given + " <green>accessories. Open <yellow>/accessories<green> to manage them."));
        }, giveAllArg);

        var tierArg = ArgumentType.Literal("tier");
        var tierValueArg = ArgumentType.Integer("tier").min(0).max(AccessoryBagTier.maxTier());
        addSyntax((sender, context) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            int tier = context.get(tierValueArg);
            AccessoryManager.setTier(player, tier);
            AccessoryBagTier applied = AccessoryManager.getTier(player);
            player.sendMessage(text("<green>Accessory Bag tier set to <yellow>" + applied.displayName()
                    + " <gray>(" + applied.slots() + " slots)"));
        }, tierArg, tierValueArg);
    }

    private static void upgrade(SkyblockPlayer player) {
        AccessoryBagTier current = AccessoryManager.getTier(player);
        AccessoryBagTier next = current.next();
        if (next == null) {
            player.sendMessage(text("<green>Your Accessory Bag is already at the maximum tier!"));
            player.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 0.7f, 1.0f));
            return;
        }
        double cost = current.costToNext();
        if (player.getCoins() + 1e-6 < cost) {
            player.sendMessage(text("<red>Not enough coins! You need <gold>"
                    + String.format("%,d", Math.round(cost)) + " Coins<red>."));
            player.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 0.7f, 1.0f));
            return;
        }
        if (AccessoryManager.upgradeTier(player)) {
            player.playSound(Sound.sound(Key.key("entity.player.levelup"), Sound.Source.PLAYER, 0.8f, 1.2f));
            player.sendMessage(text("<green>Upgraded your Accessory Bag to <yellow>" + next.displayName()
                    + " <gray>(" + next.slots() + " slots)<green>!"));
        }
    }
}
