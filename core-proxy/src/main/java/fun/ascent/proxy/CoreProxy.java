package fun.ascent.proxy;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.player.PlayerChooseInitialServerEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import fun.ascent.common.Ascent;
import fun.ascent.common.service.SkyBlockService;
import fun.ascent.common.service.redis.ServerOutboundMessage;
import fun.ascent.database.Database;
import fun.ascent.service.friend.FriendCache;
import fun.ascent.service.friend.FriendDatabase;
import fun.ascent.service.friend.FriendService;
import fun.ascent.service.party.PartyCache;
import fun.ascent.service.party.PartyDatabase;
import fun.ascent.service.party.PartyService;
import fun.ascent.discord.DiscordSync;
import fun.ascent.discord.command.DiscordCommand;
import fun.ascent.discord.command.LinkCommand;
import fun.ascent.discord.command.UnlinkCommand;
import fun.ascent.discord.data.LinkRepository;
import fun.ascent.discord.manager.LinkManager;
import fun.ascent.proxy.command.*;
import fun.ascent.proxy.config.*;
import fun.ascent.proxy.listener.*;
import fun.ascent.proxy.manager.*;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.util.List;

@Plugin(
        id = "ascent-proxy",
        name = "Ascent Proxy",
        version = "1.0.0",
        authors = {"Ascent"}
)
public final class CoreProxy {

    private final ProxyServer proxy;
    private final Logger logger;
    private final Path dataDirectory;
    private ProxyConfig config;
    private ServerRegistryManager registryManager;
    private ServiceRegistryManager serviceRegistryManager;
    private static CoreProxy instance;

    @Inject
    public CoreProxy(ProxyServer proxy, Logger logger, @DataDirectory Path dataDirectory) {
        this.proxy = proxy;
        this.logger = logger;
        this.dataDirectory = dataDirectory;
        instance = this;
    }

    @Subscribe
    public void onProxyInitialize(ProxyInitializeEvent event) {
        reload();

        Ascent.initialize();
        startEmbeddedSocialServices();

        registerCommands();
        logger.info("Ascent proxy loaded with {} server route(s).", config.routes().size());

        // Start dynamic Redis-based server discovery
        registryManager = new ServerRegistryManager(proxy, logger);
        registryManager.start();

        // Start service registry for tracking service health
        serviceRegistryManager = new ServiceRegistryManager(logger);
        serviceRegistryManager.start();

        // Velocity automatically registers the plugin main instance's @Subscribe methods.
        // Only the separate listener object needs explicit registration.
        proxy.getEventManager().register(this, new ConnectionListener());
    }

    @Subscribe
    public void onProxyShutdown(ProxyShutdownEvent event) {
        FriendCache.stopExpirationChecker();
        PartyCache.stopExpirationChecker();
        // Flush all active playtime sessions before shutdown
        PlaytimeTracker.flushAll();

        if (registryManager != null) {
            registryManager.stop();
        }
        if (serviceRegistryManager != null) {
            serviceRegistryManager.stop();
        }
    }

    @Subscribe
    public void onPlayerChooseInitialServer(PlayerChooseInitialServerEvent event) {
        String defaultServer = config.defaultServer();
        proxy.getAllServers().stream()
                .filter(s -> {
                    String name = s.getServerInfo().getName();
                    return name.equals(defaultServer) || name.startsWith(defaultServer + "-");
                })
                .min(java.util.Comparator.comparingInt(s -> s.getPlayersConnected().size())).ifPresent(event::setInitialServer);

    }

    /**
     * Friend and party services used to be two extra JVMs. They are Redis queue
     * workers, so they can run inside the proxy process on memory-tight hosts
     * without changing a single command or endpoint.
     */
    private void startEmbeddedSocialServices() {
        try {
            Database.connect(Database.defaultPath());
            new FriendDatabase(null).connect(null);
            new PartyDatabase(null).connect(null);
            FriendCache.startExpirationChecker();
            PartyCache.startExpirationChecker();
            Thread.startVirtualThread(() -> SkyBlockService.init(new FriendService()));
            Thread.startVirtualThread(() -> SkyBlockService.init(new PartyService()));
            logger.info("Friend and party services started inside the proxy process.");
        } catch (Throwable t) {
            logger.error("Failed to start embedded friend/party services", t);
        }
    }

    public void reload() {
        config = ProxyConfig.load(dataDirectory, logger);
    }

    private void registerCommands() {
        proxy.getCommandManager().register(
                proxy.getCommandManager().metaBuilder("server")
                        .aliases("network")
                        .plugin(this)
                        .build(),
                new ProxyAdminCommand(this, proxy)
        );

        proxy.getCommandManager().register(
                proxy.getCommandManager().metaBuilder("friend")
                        .aliases("f")
                        .plugin(this)
                        .build(),
                new FriendCommand(proxy)
        );

        proxy.getCommandManager().register(
                proxy.getCommandManager().metaBuilder("rank")
                        .plugin(this)
                        .build(),
                new RankCommand(proxy)
        );

        proxy.getCommandManager().register(
                proxy.getCommandManager().metaBuilder("adminme")
                        .plugin(this)
                        .build(),
                new AdminMeCommand(proxy)
        );

        ServerOutboundMessage.registerClientListener(new RedisPropagateFriendEvent(proxy));
        ServerOutboundMessage.registerClientListener(new RedisPropagatePartyEvent(proxy));
        ServerOutboundMessage.registerClientListener(new RedisSendMessageListener(proxy));

        proxy.getCommandManager().register(
                proxy.getCommandManager().metaBuilder("party")
                        .aliases("p")
                        .plugin(this)
                        .build(),
                new PartyCommand(proxy)
        );

        proxy.getCommandManager().register(
                proxy.getCommandManager().metaBuilder("playtime")
                        .aliases("pt")
                        .plugin(this)
                        .build(),
                new PlaytimeCommand()
        );

        // Discord link commands, formerly a separate DiscordSync Velocity plugin
        // (same plugin instance, same Jar, same SQLite tables as the Rust bot).
        new DiscordSync(proxy, logger);
        LinkManager linkManager = new LinkManager(new LinkRepository());
        proxy.getCommandManager().register(
                proxy.getCommandManager().metaBuilder("discord").plugin(this).build(),
                new DiscordCommand(linkManager)
        );
        proxy.getCommandManager().register(
                proxy.getCommandManager().metaBuilder("link").plugin(this).build(),
                new LinkCommand(linkManager)
        );
        proxy.getCommandManager().register(
                proxy.getCommandManager().metaBuilder("unlink").plugin(this).build(),
                new UnlinkCommand(linkManager)
        );

        for (ProxyRoute route : config.routes()) {
            List<String> commands = route.commands();
            if (commands.isEmpty()) {
                continue;
            }

            String primary = commands.getFirst();
            String[] aliases = commands.stream().skip(1).toArray(String[]::new);

            proxy.getCommandManager().register(
                    proxy.getCommandManager().metaBuilder(primary)
                            .aliases(aliases)
                            .plugin(this)
                            .build(),
                    new ServerSwitchCommand(proxy, route.targetServer(), route.displayName())
            );
        }
    }

    public ProxyConfig config() {
        return config;
    }

    public boolean hasServer(String serverName) {
        return proxy.getServer(serverName).isPresent();
    }

    public List<String> configuredServers() {
        return config.routes().stream()
                .map(ProxyRoute::targetServer)
                .distinct()
                .toList();
    }

    public RegisteredServer requireServer(String serverName) {
        return proxy.getServer(serverName).orElseThrow();
    }

    public static ServiceRegistryManager getServiceRegistry() {
        return instance != null ? instance.serviceRegistryManager : null;
    }
}
