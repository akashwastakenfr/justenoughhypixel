package fun.ascent.skyblock.cmds.impl;

import fun.ascent.skyblock.brewing.BrewingItems;
import fun.ascent.skyblock.brewing.BrewingManager;
import fun.ascent.skyblock.brewing.BrewingMenu;
import fun.ascent.skyblock.brewing.BrewingRecipes;
import fun.ascent.skyblock.brewing.BrewingSelfTest;
import fun.ascent.skyblock.brewing.PotionState;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.item.ItemStack;

import java.util.List;

import static fun.ascent.common.StringUtility.text;

/**
 * /brewing                     -> open Brewing Stand menu
 * /brewing menu | bag          -> open Brewing Stand / Potion Bag
 * /brewing kit | water | awkward -> give test items
 * /brewing list | guide        -> chat recipe guide
 * /brewing give <potion>       -> give a potion: speed, speed2, long_speed, splash_speed2, awkward, water...
 * /brewing give <universal>    -> enchanted_redstone, enchanted_glowstone_dust, book_of_stats...
 * /brewing test                -> run built-in recipe/item/persistence probes
 */
public class BrewingCommand extends Command {

    public BrewingCommand() {
        super("brewing", "brew");

        var action = ArgumentType.Word("action").from("menu", "bag", "kit", "water", "awkward", "list", "guide", "test");
        var give = ArgumentType.Literal("give");
        var potionArg = ArgumentType.Word("potion");

        setDefaultExecutor((sender, ctx) -> {
            BrewingManager.ensureInit();
            if (sender instanceof SkyblockPlayer player) {
                BrewingManager.openMenu(player);
            } else {
                sender.sendMessage(text("<red>Only players can open the Brewing Stand."));
            }
        });

        addSyntax((sender, ctx) -> {
            BrewingManager.ensureInit();
            if (!(sender instanceof SkyblockPlayer player)) {
                sender.sendMessage(text("<red>Only players can use /brewing."));
                return;
            }
            switch (ctx.get(action).toLowerCase()) {
                case "menu" -> BrewingManager.openMenu(player);
                case "bag" -> BrewingManager.openPotionBag(player);
                case "kit" -> BrewingManager.giveBrewingKit(player);
                case "water" -> {
                    BrewingManager.giveWaterBottles(player);
                    player.sendMessage(text("<green>Gave <white>3 Water Bottles<green>."));
                }
                case "awkward" -> {
                    BrewingManager.giveAwkwardPotions(player);
                    player.sendMessage(text("<green>Gave <white>3 Awkward Potions<green>."));
                }
                case "list", "guide" -> BrewingManager.sendRecipeGuide(player);
                case "test" -> {
                    List<String> failures = BrewingSelfTest.run();
                    if (failures.isEmpty()) {
                        player.sendMessage(text("<green>[Brewing] Self-test passed: all checks OK."));
                    } else {
                        player.sendMessage(text("<red>[Brewing] Self-test failures (" + failures.size() + "):"));
                        for (String failure : failures) player.sendMessage(text("<red> - <white>" + failure));
                    }
                }
                default -> {}
            }
        }, action);

        addSyntax((sender, ctx) -> {
            BrewingManager.ensureInit();
            if (!(sender instanceof SkyblockPlayer player)) {
                sender.sendMessage(text("<red>Only players can use /brewing."));
                return;
            }
            String token = ctx.get(potionArg);
            PotionState state = BrewingItems.parseGiveToken(token);
            if (state != null) {
                BrewingManager.giveOrDrop(player, BrewingItems.createStack(state));
                player.sendMessage(text("<green>Gave " + state.nameColor() + state.displayName() + "<green>."));
                return;
            }
            ItemStack universal = BrewingItems.createUniversalStack(token);
            if (universal != null) {
                BrewingManager.giveOrDrop(player, universal);
                player.sendMessage(text("<green>Gave <white>" + token + "<green>."));
                return;
            }
            player.sendMessage(text("<red>Unknown potion or item: <white>" + token));
            player.sendMessage(text("<gray>Potions: <white>speed, speed2, long_speed, splash_speed, strength, critical, archery,"));
            player.sendMessage(text("<white>regeneration, healing, mana, resistance, fire_resistance, night_vision,"));
            player.sendMessage(text("<white>water_breathing, stamina, awkward, water"));
            player.sendMessage(text("<gray>Universal: <white>" + String.join(", ", BrewingItems.universalTokens())));
        }, give, potionArg);

        addSyntax((sender, ctx) -> {
            sender.sendMessage(text("<yellow>Usage: <white>/brewing give <potion>"));
            sender.sendMessage(text("<gray>Examples: <white>/brewing give speed2<gray>, <white>/brewing give long_speed<gray>,"));
            sender.sendMessage(text("<white>/brewing give splash_critical<gray>, <white>/brewing give enchanted_redstone"));
        }, give);
    }
}
