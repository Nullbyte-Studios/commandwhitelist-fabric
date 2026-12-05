package eu.endermite.commandwhitelist;

import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import eu.endermite.commandwhitelist.common.CWPermission;
import eu.endermite.commandwhitelist.common.CommandPolicy;
import eu.endermite.commandwhitelist.common.CommandTreePruner;
import eu.endermite.commandwhitelist.common.CommandWhitelistConfig;
import eu.endermite.commandwhitelist.common.commands.CWCommand;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.kyori.adventure.text.Component;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Main Fabric entrypoint for CommandWhitelist.
 */
public class CommandWhitelistMod implements ModInitializer {
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("commandwhitelist");

    public static final String MOD_ID = "commandwhitelist";

    private static CommandWhitelistMod instance;
    private volatile CommandWhitelistConfig config;
    private volatile MinecraftServer server;

    @Override
    public void onInitialize() {
        instance = this;
        reload();

        ServerLifecycleEvents.SERVER_STARTED.register(srv -> this.server = srv);
        ServerLifecycleEvents.SERVER_STOPPING.register(srv -> this.server = null);
        CommandRegistrationCallback.EVENT.register((dispatcher, buildCtx, selection) ->
                CommandWhitelistBrigadier.register(dispatcher, this));
    }

    public static CommandWhitelistMod getInstance() {
        return instance;
    }

    public CommandWhitelistConfig getConfig() {
        return config;
    }

    public Path getConfigPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("commandwhitelist.json");
    }

    public void reload() {
        this.config = CommandWhitelistConfig.load(getConfigPath());
    }

    /**
     * Reload for a running server: a broken file keeps the CURRENT policy instead of silently switching
     * to the (possibly more permissive) built-in defaults. First boot still falls back to defaults.
     * @return false if the file was unreadable and the old config was kept
     */
    public boolean reloadKeepingOnFailure() {
        CommandWhitelistConfig next = CommandWhitelistConfig.load(getConfigPath());
        if (!next.loadedFromFile() && this.config != null) {
            LOGGER.error("Not applying unreadable {}; keeping the previous whitelist.", getConfigPath());
            return false;
        }
        this.config = next;
        return true;
    }

    public void reloadAndNotify(CommandSourceStack source) {
        if (!reloadKeepingOnFailure()) {
            Compat.send(source, CWCommand.MINI_MESSAGE.deserialize(
                    "<red>config/commandwhitelist.json could not be read; the previous whitelist is still active. Check the server log."));
            return;
        }
        MinecraftServer srv = source.getServer();
        for (ServerPlayer player : srv.getPlayerList().getPlayers()) {
            srv.getCommands().sendCommands(player);
        }
        CommandWhitelistConfig cfg = this.config;
        Compat.send(source, CWCommand.MINI_MESSAGE.deserialize(cfg.prefix() + cfg.configReloaded()));
    }

    public boolean hasBypass(ServerPlayer player) {
        return Compat.checkOp(player, CWPermission.BYPASS.permission());
    }

    public Set<String> getAllowedCommands(ServerPlayer player) {
        return CommandPolicy.allowedCommands(config.groups(), groupPermissionCheck(player));
    }

    public Set<String> getBlockedSubCommands(ServerPlayer player) {
        return CommandPolicy.blockedSubCommands(config.groups(), groupPermissionCheck(player));
    }

    /**
     * Evaluates a player-executed command. Returns {@code true} if allowed, or sends the configured
     * denial feedback and returns {@code false} if blocked.
     */
    public boolean allowPlayerCommand(ServerPlayer player, String rawCommand) {
        CommandWhitelistConfig cfg = this.config;
        CommandPolicy.ExecutionResult result = CommandPolicy.evaluateExecution(
                rawCommand,
                hasBypass(player),
                cfg.groups(),
                groupPermissionCheck(player),
                cfg.commandDenied(),
                cfg.subcommandDenied()
        );
        if (result.allowed()) {
            return true;
        }

        if (result.reason() == CommandPolicy.DenyReason.SUBCOMMAND) {
            Compat.send(player, CWCommand.MINI_MESSAGE.deserialize(cfg.prefix() + result.messageTemplate()));
            return false;
        }

        Component denied = CWCommand.getParsedErrorMessage(
                result.commandWithoutSlash(),
                cfg.prefix() + result.messageTemplate()
        );
        switch (cfg.messageType()) {
            case CHAT -> Compat.send(player, denied);
            case ACTIONBAR -> Compat.sendActionBar(player, denied);
            case CHAT_AND_ACTIONBAR -> {
                Compat.send(player, denied);
                Compat.sendActionBar(player, denied);
            }
        }
        if (cfg.soundEnabled()) {
            if (!Compat.playUiSound(player, cfg.soundKey(), cfg.soundVolume(), cfg.soundPitch())) {
                cfg.warn("Invalid sound. Unable to play sound!");
            }
        }
        return false;
    }

    /**
     * Prunes the outgoing Brigadier command tree for a non-bypassing player.
     */
    public <S> void pruneCommandTree(ServerPlayer player, RootCommandNode<S> root) {
        if (hasBypass(player)) {
            return;
        }
        CommandTreePruner.prune(root, getAllowedCommands(player), getBlockedSubCommands(player));
    }

    /**
     * Filters outgoing dynamic tab-completion suggestions for a player.
     */
    public Suggestions filterSuggestions(ServerPlayer player, String buffer, Suggestions original) {
        if (hasBypass(player)) {
            return original;
        }
        List<String> texts = original.getList().stream().map(Suggestion::getText).toList();
        List<String> filteredTexts = CommandPolicy.filterTabSuggestions(
                buffer,
                texts,
                false,
                config.groups(),
                groupPermissionCheck(player)
        );
        if (filteredTexts.isEmpty()) {
            return new Suggestions(original.getRange(), List.of());
        }
        Set<String> allowed = new HashSet<>(filteredTexts);
        List<Suggestion> kept = new ArrayList<>(filteredTexts.size());
        for (Suggestion suggestion : original.getList()) {
            if (allowed.contains(suggestion.getText())) {
                kept.add(suggestion);
            }
        }
        return new Suggestions(original.getRange(), kept);
    }

    public static List<String> getServerCommands(MinecraftServer server) {
        if (server == null) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        for (CommandNode<CommandSourceStack> node : server.getCommands().getDispatcher().getRoot().getChildren()) {
            names.add(node.getName());
        }
        return names;
    }

    private static Predicate<String> groupPermissionCheck(ServerPlayer player) {
        return node -> Compat.check(player, node, false);
    }
}
