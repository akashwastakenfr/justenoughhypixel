package fun.ascent.skyblock.cmds;

import fun.ascent.common.command.RestartCommand;
import fun.ascent.skyblock.bazaar.cmd.BZCommand;
import fun.ascent.skyblock.cmds.impl.*;
import fun.ascent.skyblock.menus.command.GuiCommand;
import fun.ascent.skyblock.player.level.XpCommand;
import fun.ascent.skyblock.shop.command.ShopCommand;
import net.minestom.server.command.builder.Command;

import java.util.ArrayList;
import java.util.List;

/**
 * Explicit list of every game command. Faster than scanning the fat jar with
 * Reflections and makes commands easy to find and modify (add one line here).
 */
public final class CommandCatalog {

    private CommandCatalog() {}

    public static List<Command> all() {
        List<Command> commands = new ArrayList<>();

        // Economy / progression
        commands.add(new BankCommand());
        commands.add(new CoinCommand());
        commands.add(new CollectionCommand());
        commands.add(new CraftCommand());
        commands.add(new BoosterCookieCommand());
        commands.add(new SkillsCommand());
        commands.add(new LevelsCommand());
        commands.add(new SetSbLevelCommand());
        commands.add(new SetXpCommand());
        commands.add(new XpCommand());
        commands.add(new HotmCommand());
        commands.add(new CommissionsCommand());
        commands.add(new StatCommand());
        commands.add(new ClearCommand());
        commands.add(new ToggleDropAlertCommand());

        // Items / inventories / enchanting
        commands.add(new ItemCommand());
        commands.add(new ItemListCommand());
        commands.add(new GetItemDataCommand());
        commands.add(new SetReforgeCommand());
        commands.add(new AnvilCommand());
        commands.add(new EnchantTableCommand());
        commands.add(new EnchantCommand());
        commands.add(new EffectsCommand());
        commands.add(new BrewingCommand());
        commands.add(new AccessoriesCommand());
        commands.add(new PetsCommand());
        commands.add(new GuiCommand());
        commands.add(new MinionCommand());
        commands.add(new RecipesCommand());
        commands.add(new ProfilesCommand());

        // Dungeons
        commands.add(new DungeonCommand());
        commands.add(new DroomCommand());
        commands.add(new CryptSpotCommand());

        // Teleports / servers
        commands.add(new WarpCommand());
        commands.add(new HubCommand());
        commands.add(new IslandCommand());
        commands.add(new LobbyCommand());

        // Social / utility
        commands.add(new AuctionCommand());
        commands.add(new TradeCommand());
        commands.add(new TradeAcceptCommand());
        commands.add(new SkinCommand());
        commands.add(new SpawnMobCommand());
        commands.add(new GamemodeCommand());

        // Shops / admin
        commands.add(new BZCommand());
        commands.add(new ShopCommand());
        commands.add(new StopCommand());
        commands.add(new WipeSbCommand());
        commands.add(new RestartCommand());

        return commands;
    }
}
