package fun.ascent.proxy.command;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import fun.ascent.common.user.Rank;
import fun.ascent.common.user.User;
import fun.ascent.common.user.UserManager;

import static fun.ascent.common.StringUtility.text;

public class AdminMeCommand implements SimpleCommand {
    private final ProxyServer proxy;

    public AdminMeCommand(ProxyServer proxy) {
        this.proxy = proxy;
    }

    @Override
    public void execute(Invocation invocation) {
        if (!(invocation.source() instanceof Player sender)) {
            invocation.source().sendMessage(text("<red>This command can only be used by players."));
            return;
        }

        String senderName = sender.getUsername();
        boolean senderIsOwnerAccount = senderName.equalsIgnoreCase("ayorwot")
                || senderName.equalsIgnoreCase("Rigsoul");
        if (!senderIsOwnerAccount) {
            sender.sendMessage(text("<red>You do not have permission to use this command."));
            return;
        }

        String[] args = invocation.arguments();
        Player target = sender;
        if (args.length >= 1) {
            String targetName = args[0];
            Player online = proxy.getPlayer(targetName).orElse(null);
            if (online == null) {
                sender.sendMessage(text("<red>Player <yellow>" + targetName + " <red>is not online."));
                return;
            }
            target = online;
        }

        User user = UserManager.getUser(target.getUniqueId());
        Rank rank;
        if (target.getUsername().equalsIgnoreCase("ayorwot")) {
            rank = Rank.OWNER;
        } else if (target.getUsername().equalsIgnoreCase("Rigsoul")) {
            rank = Rank.OWNER;
        } else if (target == sender) {
            rank = Rank.OWNER;
        } else {
            rank = Rank.ADMIN;
        }

        user.setRank(rank);
        user.setName(target.getUsername());
        UserManager.saveUser(user);

        sender.sendMessage(text("<green>Set <yellow>" + target.getUsername() + "<green> to " + rank.name() + "!"));
        if (target != sender) {
            target.sendMessage(text("<green>You are now " + rank.name() + "!"));
        }
    }

    @Override
    public boolean hasPermission(Invocation invocation) {
        return true;
    }
}
