package eu.endermite.commandwhitelist;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import eu.endermite.commandwhitelist.common.CWPermission;
import eu.endermite.commandwhitelist.common.CommandWhitelistConfig;
import eu.endermite.commandwhitelist.common.commands.CWCommand;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Registers {@code /commandwhitelist} and {@code /cw} Brigadier commands.
 */
public final class CommandWhitelistBrigadier {

    private CommandWhitelistBrigadier() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandWhitelistMod mod) {
        dispatcher.register(buildRoot("commandwhitelist", mod));
        dispatcher.register(buildRoot("cw", mod));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildRoot(String rootName, CommandWhitelistMod mod) {
        return Commands.literal(rootName)
                .executes(ctx -> sendHelp(ctx, rootName))
                .then(Commands.literal("help")
                        .executes(ctx -> sendHelp(ctx, rootName)))
                .then(Commands.literal("reload")
                        .executes(ctx -> executeReload(ctx, mod)))
                .then(Commands.literal("dump")
                        .executes(ctx -> executeDump(ctx, mod)))
                .then(Commands.literal("add")
                        .executes(ctx -> executeUsage(ctx, "/" + rootName + " add <group> <command>", mod))
                        .then(Commands.argument("group", StringArgumentType.word())
                                .suggests((ctx, builder) -> suggestGroups(ctx, builder, mod))
                                .executes(ctx -> executeUsage(ctx, "/" + rootName + " add <group> <command>", mod))
                                .then(Commands.argument("command", StringArgumentType.word())
                                        .suggests((ctx, builder) -> suggestAddCommands(ctx, builder, mod))
                                        .executes(ctx -> executeAdd(ctx, mod)))))
                .then(Commands.literal("remove")
                        .executes(ctx -> executeUsage(ctx, "/" + rootName + " remove <group> <command>", mod))
                        .then(Commands.argument("group", StringArgumentType.word())
                                .suggests((ctx, builder) -> suggestGroups(ctx, builder, mod))
                                .executes(ctx -> executeUsage(ctx, "/" + rootName + " remove <group> <command>", mod))
                                .then(Commands.argument("command", StringArgumentType.word())
                                        .suggests((ctx, builder) -> suggestRemoveCommands(ctx, builder, mod))
                                        .executes(ctx -> executeRemove(ctx, mod)))));
    }

    private static int sendHelp(CommandContext<CommandSourceStack> ctx, String label) {
        CommandSourceStack source = ctx.getSource();
        boolean canReload = Compat.checkOp(source, CWPermission.RELOAD.permission());
        boolean canAdmin = Compat.checkOp(source, CWPermission.ADMIN.permission());
        Compat.send(source, CWCommand.helpComponent(label, canReload, canAdmin));
        return 1;
    }

    private static int executeUsage(CommandContext<CommandSourceStack> ctx, String usage, CommandWhitelistMod mod) {
        CommandSourceStack source = ctx.getSource();
        if (!Compat.checkOp(source, CWPermission.ADMIN.permission())) {
            sendNoPermission(source, mod);
            return 0;
        }
        Compat.send(source, net.kyori.adventure.text.Component.text(usage));
        return 1;
    }

    private static int executeReload(CommandContext<CommandSourceStack> ctx, CommandWhitelistMod mod) {
        CommandSourceStack source = ctx.getSource();
        if (!Compat.checkOp(source, CWPermission.RELOAD.permission())) {
            sendNoPermission(source, mod);
            return 0;
        }
        mod.reloadAndNotify(source);
        return 1;
    }

    private static int executeAdd(CommandContext<CommandSourceStack> ctx, CommandWhitelistMod mod) {
        CommandSourceStack source = ctx.getSource();
        if (!Compat.checkOp(source, CWPermission.ADMIN.permission())) {
            sendNoPermission(source, mod);
            return 0;
        }
        String group = StringArgumentType.getString(ctx, "group");
        String cmd = StringArgumentType.getString(ctx, "command");
        CommandWhitelistConfig config = mod.getConfig();
        if (config.addToWhitelist(cmd, group)) {
            Compat.send(source, CWCommand.MINI_MESSAGE.deserialize(
                    String.format(config.prefix() + config.addedToWhitelist(), cmd, group)));
            refreshOnlinePlayers(source.getServer());
            return 1;
        }
        Compat.send(source, CWCommand.MINI_MESSAGE.deserialize(
                String.format(config.prefix() + config.groupDoesntExist(), group)));
        return 0;
    }

    private static int executeRemove(CommandContext<CommandSourceStack> ctx, CommandWhitelistMod mod) {
        CommandSourceStack source = ctx.getSource();
        if (!Compat.checkOp(source, CWPermission.ADMIN.permission())) {
            sendNoPermission(source, mod);
            return 0;
        }
        String group = StringArgumentType.getString(ctx, "group");
        String cmd = StringArgumentType.getString(ctx, "command");
        CommandWhitelistConfig config = mod.getConfig();
        if (config.removeFromWhitelist(cmd, group)) {
            Compat.send(source, CWCommand.MINI_MESSAGE.deserialize(
                    String.format(config.prefix() + config.removedFromWhitelist(), cmd, group)));
            refreshOnlinePlayers(source.getServer());
            return 1;
        }
        Compat.send(source, CWCommand.MINI_MESSAGE.deserialize(
                String.format(config.prefix() + config.groupDoesntExist(), group)));
        return 0;
    }

    private static int executeDump(CommandContext<CommandSourceStack> ctx, CommandWhitelistMod mod) {
        CommandSourceStack source = ctx.getSource();
        if (!Compat.checkOp(source, CWPermission.ADMIN.permission())) {
            sendNoPermission(source, mod);
            return 0;
        }
        Compat.send(source, net.kyori.adventure.text.Component.text("Dumping all available commands to a file..."));
        List<String> commands = CommandWhitelistMod.getServerCommands(source.getServer());
        Path dumpFile = FabricLoader.getInstance().getConfigDir().resolve("commandwhitelist-dump.json");
        if (CommandWhitelistConfig.dumpCommands(commands, dumpFile)) {
            Compat.send(source, net.kyori.adventure.text.Component.text("Commands dumped to commandwhitelist-dump.json"));
            return 1;
        }
        Compat.send(source, net.kyori.adventure.text.Component.text("Failed to save the file."));
        return 0;
    }

    private static void sendNoPermission(CommandSourceStack source, CommandWhitelistMod mod) {
        CommandWhitelistConfig config = mod.getConfig();
        Compat.send(source, CWCommand.MINI_MESSAGE.deserialize(config.prefix() + config.noPermission()));
    }

    private static void refreshOnlinePlayers(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            server.getCommands().sendCommands(player);
        }
    }

    private static CompletableFuture<Suggestions> suggestGroups(
            CommandContext<CommandSourceStack> ctx,
            SuggestionsBuilder builder,
            CommandWhitelistMod mod
    ) {
        if (!Compat.checkOp(ctx.getSource(), CWPermission.ADMIN.permission())) {
            return builder.buildFuture();
        }
        List<String> matches = CWCommand.commandSuggestions(
                mod.getConfig().groups(),
                List.of(),
                new String[]{"add", builder.getRemaining()},
                false,
                true
        );
        return SharedSuggestionProvider.suggest(matches, builder);
    }

    private static CompletableFuture<Suggestions> suggestAddCommands(
            CommandContext<CommandSourceStack> ctx,
            SuggestionsBuilder builder,
            CommandWhitelistMod mod
    ) {
        if (!Compat.checkOp(ctx.getSource(), CWPermission.ADMIN.permission())) {
            return builder.buildFuture();
        }
        String group = StringArgumentType.getString(ctx, "group");
        List<String> matches = CWCommand.commandSuggestions(
                mod.getConfig().groups(),
                CommandWhitelistMod.getServerCommands(ctx.getSource().getServer()),
                new String[]{"add", group, builder.getRemaining()},
                false,
                true
        );
        return SharedSuggestionProvider.suggest(matches, builder);
    }

    private static CompletableFuture<Suggestions> suggestRemoveCommands(
            CommandContext<CommandSourceStack> ctx,
            SuggestionsBuilder builder,
            CommandWhitelistMod mod
    ) {
        if (!Compat.checkOp(ctx.getSource(), CWPermission.ADMIN.permission())) {
            return builder.buildFuture();
        }
        String group = StringArgumentType.getString(ctx, "group");
        List<String> matches = CWCommand.commandSuggestions(
                mod.getConfig().groups(),
                List.of(),
                new String[]{"remove", group, builder.getRemaining()},
                false,
                true
        );
        return SharedSuggestionProvider.suggest(matches, builder);
    }
}
