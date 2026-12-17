package fun.ascent.skyblock.cmds;

import net.minestom.server.MinecraftServer;
import net.minestom.server.command.CommandManager;
import net.minestom.server.command.builder.Command;

/**
 * Registers every command from the explicit {@link CommandCatalog}.
 */
public class CommandHandler {

    public static CommandManager commandManager;

    public static void initialise() {
        commandManager = MinecraftServer.getCommandManager();
        for (Command command : CommandCatalog.all()) {
            register(command);
        }
    }

    public static void register(Command command) {
        try {
            if (commandManager.commandExists(command.getName())) {
                return;
            }
            commandManager.register(command);
        } catch (Exception e) {
            System.err.println("[Skyblock] Warning: Could not register command '" + command.getName() + "': " + e.getMessage());
        }
    }
}
