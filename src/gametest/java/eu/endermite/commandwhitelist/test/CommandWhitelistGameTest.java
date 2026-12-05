package eu.endermite.commandwhitelist.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import eu.endermite.commandwhitelist.CommandWhitelistMod;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public class CommandWhitelistGameTest {

    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("commandwhitelist.json");
    private static final Path DUMP = FabricLoader.getInstance().getConfigDir().resolve("commandwhitelist-dump.json");
    private static boolean testCmdRegistered = false;

    private static void ensureTestCommandRegistered() {
        if (testCmdRegistered) {
            return;
        }
        testCmdRegistered = true;
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                dispatcher.register(Commands.literal("testcmd")
                        .then(Commands.literal("allowed")
                                .executes(ctx -> {
                                    ctx.getSource().sendSuccess(() -> Component.literal("TESTCMD_ALLOWED_OK"), false);
                                    return 1;
                                }))
                        .then(Commands.literal("blocked")
                                .executes(ctx -> {
                                    ctx.getSource().sendSuccess(() -> Component.literal("TESTCMD_BLOCKED_RAN"), false);
                                    return 1;
                                }))
                        .then(Commands.literal("arg")
                                .then(Commands.argument("val", StringArgumentType.word())
                                        .suggests((ctx, builder) -> {
                                            builder.suggest("public_opt");
                                            builder.suggest("secret_opt");
                                            return builder.buildFuture();
                                        })
                                        .executes(ctx -> {
                                            ctx.getSource().sendSuccess(() -> Component.literal("ARG_OK"), false);
                                            return 1;
                                        })))));
    }

    static {
        ensureTestCommandRegistered();
    }

    private static void writeTestConfig(String messageType, boolean soundEnabled) {
        try {
            JsonObject root = new JsonObject();
            JsonObject messages = new JsonObject();
            messages.addProperty("prefix", "CW > ");
            messages.addProperty("command_denied", "Blocked: <command>");
            messages.addProperty("subcommand_denied", "Subcommand blocked");
            messages.addProperty("no_permission", "No perm");
            messages.addProperty("no_such_subcommand", "No sub");
            messages.addProperty("config_reloaded", "Reloaded!");
            messages.addProperty("added_to_whitelist", "Added %s to %s");
            messages.addProperty("removed_from_whitelist", "Removed %s from %s");
            messages.addProperty("group_doesnt_exist", "Missing group");
            root.add("messages", messages);
            root.addProperty("message_type", messageType);

            JsonObject sound = new JsonObject();
            sound.addProperty("enabled", soundEnabled);
            sound.addProperty("key", "entity.villager.no");
            sound.addProperty("volume", 1.0f);
            sound.addProperty("pitch", 1.0f);
            root.add("command_denied_sound", sound);
            root.addProperty("debug", false);

            JsonObject groups = new JsonObject();
            JsonObject def = new JsonObject();
            JsonArray cmds = new JsonArray();
            cmds.add("help");
            cmds.add("testcmd");
            def.add("commands", cmds);
            JsonArray subs = new JsonArray();
            subs.add("testcmd blocked");
            subs.add("testcmd arg secret_opt");
            def.add("subcommands", subs);
            def.addProperty("custom_command_denied_message", "");
            groups.add("default", def);

            JsonObject vip = new JsonObject();
            JsonArray vipCmds = new JsonArray();
            vipCmds.add("seed");
            vip.add("commands", vipCmds);
            vip.add("subcommands", new JsonArray());
            vip.addProperty("custom_command_denied_message", "VIP required for <command>");
            groups.add("vip", vip);

            root.add("groups", groups);
            Files.createDirectories(CONFIG.getParent());
            Files.writeString(CONFIG, root.toString());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static RootCommandNode<SharedSuggestionProvider> unpackTree(MinecraftServer server, ClientboundCommandsPacket packet) {
        CommandBuildContext buildCtx = Commands.createValidationContext(server.registryAccess());
        return packet.getRoot(buildCtx, new ClientboundCommandsPacket.NodeBuilder<>() {
            @Override
            public ArgumentBuilder<SharedSuggestionProvider, ?> createLiteral(String name) {
                return LiteralArgumentBuilder.literal(name);
            }

            @Override
            public ArgumentBuilder<SharedSuggestionProvider, ?> createArgument(
                    String name, ArgumentType<?> type, Identifier suggestionId) {
                return RequiredArgumentBuilder.argument(name, type);
            }

            @Override
            public ArgumentBuilder<SharedSuggestionProvider, ?> configure(
                    ArgumentBuilder<SharedSuggestionProvider, ?> builder, boolean executable, boolean restricted) {
                return builder;
            }
        });
    }

    private static void runCw(GameTestHelper helper, ServerPlayer player, String cmd, boolean op) {
        var source = player.createCommandSourceStack();
        if (op) {
            source = source.withPermission(LevelBasedPermissionSet.GAMEMASTER);
        }
        helper.getLevel().getServer().getCommands().performPrefixedCommand(source, cmd);
    }

    @GameTest(maxTicks = 400)
    public void commandWhitelistEndToEnd(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        writeTestConfig("CHAT", false);
        CommandWhitelistMod.getInstance().reload();

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ServerPlayer admin = helper.makeMockServerPlayerInLevel();
        server.getPlayerList().op(admin.nameAndId(), Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());

        // 1. Command tree pruning (top-level + literal subcommand)
        TestCapture.clear();
        server.getCommands().sendCommands(player);
        ClientboundCommandsPacket playerPacket = TestCapture.lastCommandTreeFor(player);
        helper.assertTrue(playerPacket != null, "Expected ClientboundCommandsPacket for player");
        RootCommandNode<SharedSuggestionProvider> playerRoot = unpackTree(server, playerPacket);
        Set<String> playerRootNames = playerRoot.getChildren().stream().map(CommandNode::getName).collect(Collectors.toSet());
        helper.assertTrue(playerRootNames.contains("testcmd"), "Allowed command 'testcmd' missing from tree: " + playerRootNames);
        helper.assertTrue(playerRootNames.contains("help"), "Allowed command 'help' missing from tree: " + playerRootNames);
        helper.assertFalse(playerRootNames.contains("list"), "Disallowed command 'list' leaked into tree");
        helper.assertFalse(playerRootNames.contains("cw"), "Disallowed command 'cw' leaked into tree");

        CommandNode<SharedSuggestionProvider> testCmdNode = playerRoot.getChild("testcmd");
        helper.assertTrue(testCmdNode.getChild("allowed") != null, "Allowed subcommand missing from tree");
        helper.assertTrue(testCmdNode.getChild("blocked") == null, "Blocked literal subcommand leaked into tree");

        // Bypass player sees full tree
        TestCapture.clear();
        server.getCommands().sendCommands(admin);
        RootCommandNode<SharedSuggestionProvider> adminRoot = unpackTree(server, TestCapture.lastCommandTreeFor(admin));
        helper.assertTrue(adminRoot.getChild("list") != null, "Bypass player should see /list");
        helper.assertTrue(adminRoot.getChild("testcmd").getChild("blocked") != null, "Bypass player should see blocked subcommand");

        // 2. Execution blocking & custom denied message via real packet handler
        TestCapture.clear();
        player.connection.handleChatCommand(new ServerboundChatCommandPacket("list"));

        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(TestCapture.chatFor(player).stream().anyMatch(s -> s.equals("CW > Blocked: list")),
                            "Expected default denied message with <command>, got: " + TestCapture.chatFor(player));

                    TestCapture.clear();
                    player.connection.handleChatCommand(new ServerboundChatCommandPacket("seed"));
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(TestCapture.chatFor(player).stream().anyMatch(s -> s.equals("CW > VIP required for seed")),
                            "Expected custom group denied message, got: " + TestCapture.chatFor(player));

                    TestCapture.clear();
                    player.connection.handleChatCommand(new ServerboundChatCommandPacket("testcmd blocked"));
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertFalse(TestCapture.chatFor(player).stream().anyMatch(s -> s.contains("TESTCMD_BLOCKED_RAN")),
                            "Blocked subcommand must not execute");
                    helper.assertTrue(TestCapture.chatFor(player).stream().anyMatch(s -> s.equals("CW > Subcommand blocked")),
                            "Expected subcommand denied message, got: " + TestCapture.chatFor(player));

                    TestCapture.clear();
                    player.connection.handleChatCommand(new ServerboundChatCommandPacket("testcmd allowed"));
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(TestCapture.chatFor(player).stream().anyMatch(s -> s.contains("TESTCMD_ALLOWED_OK")),
                            "Allowed command/subcommand should execute: " + TestCapture.chatFor(player));

                    // 3a. Disallowed command suggestions -> empty
                    TestCapture.clear();
                    player.connection.handleCustomCommandSuggestions(new ServerboundCommandSuggestionPacket(1, "/list "));
                    player.connection.tick();
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(TestCapture.suggestionPacketCountFor(player) == 1,
                            "Expected 1 suggestion packet for /list, got " + TestCapture.suggestionPacketCountFor(player));
                    helper.assertTrue(TestCapture.lastSuggestionsFor(player).isEmpty(),
                            "Disallowed command should have 0 suggestions, got: " + TestCapture.lastSuggestionsFor(player));

                    // 3b. Allowed command with blocked subcommand suggestion filtered
                    TestCapture.clear();
                    player.connection.handleCustomCommandSuggestions(new ServerboundCommandSuggestionPacket(2, "/testcmd arg "));
                    admin.connection.handleCustomCommandSuggestions(new ServerboundCommandSuggestionPacket(3, "/testcmd arg "));
                    player.connection.tick();
                    admin.connection.tick();
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(TestCapture.suggestionPacketCountFor(player) == 1,
                            "Expected 1 suggestion packet for /testcmd arg, got " + TestCapture.suggestionPacketCountFor(player));
                    List<String> playerArgSuggestions = TestCapture.lastSuggestionsFor(player);
                    helper.assertTrue(playerArgSuggestions.contains("public_opt"),
                            "Expected public_opt suggestion, got: " + playerArgSuggestions);
                    helper.assertFalse(playerArgSuggestions.contains("secret_opt"),
                            "secret_opt must be filtered out: " + playerArgSuggestions);

                    List<String> adminArgSuggestions = TestCapture.lastSuggestionsFor(admin);
                    helper.assertTrue(adminArgSuggestions.contains("secret_opt"),
                            "Bypass player should receive secret_opt: " + adminArgSuggestions);

                    // 4. Actionbar + sound feedback on reload
                    writeTestConfig("CHAT_AND_ACTIONBAR", true);
                    TestCapture.clear();
                    runCw(helper, admin, "cw reload", true);
                    helper.assertTrue(TestCapture.chatFor(admin).stream().anyMatch(s -> s.contains("Reloaded!")),
                            "Reload confirmation missing: " + TestCapture.chatFor(admin));

                    TestCapture.clear();
                    player.connection.handleChatCommand(new ServerboundChatCommandPacket("list"));
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(TestCapture.actionBarFor(player).stream().anyMatch(s -> s.equals("CW > Blocked: list")),
                            "Expected actionbar denied message, got: " + TestCapture.actionBarFor(player));
                    helper.assertFalse(TestCapture.soundsFor(player).isEmpty(),
                            "Expected denied sound packet when command_denied_sound.enabled=true");

                    // 5. /cw add allows /list
                    runCw(helper, admin, "cw add default list", true);
                    TestCapture.clear();
                    player.connection.handleChatCommand(new ServerboundChatCommandPacket("list"));
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertFalse(TestCapture.actionBarFor(player).stream().anyMatch(s -> s.contains("Blocked:")),
                            "Newly whitelisted /list should not be blocked");

                    // 6. /cw remove blocks /list again + /cw dump
                    runCw(helper, admin, "cw remove default list", true);
                    TestCapture.clear();
                    player.connection.handleChatCommand(new ServerboundChatCommandPacket("list"));
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(TestCapture.actionBarFor(player).stream().anyMatch(s -> s.contains("Blocked:")),
                            "Removed /list should be blocked again");

                    runCw(helper, admin, "cw dump", true);
                    helper.assertTrue(Files.exists(DUMP), "Expected command dump file at " + DUMP);
                    try {
                        JsonObject dumpJson = JsonParser.parseString(Files.readString(DUMP)).getAsJsonObject();
                        helper.assertTrue(dumpJson.getAsJsonArray("commands").size() > 0, "Dump should list commands");
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }

                    // 7. Suggestion response with no recorded buffer (reused id / flooded past the cap) must fail closed.
                    //    Send a response for an id that was never requested (1.21.x answers synchronously, so a real
                    //    request can't have its buffer dropped in between).
                    TestCapture.clear();
                    com.mojang.brigadier.context.StringRange range = com.mojang.brigadier.context.StringRange.at(13);
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundCommandSuggestionsPacket(77,
                            new com.mojang.brigadier.suggestion.Suggestions(range,
                                    List.of(new com.mojang.brigadier.suggestion.Suggestion(range, "secret_opt")))));
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(TestCapture.suggestionPacketCountFor(player) == 1,
                            "Expected 1 suggestion packet for the buffer-less request, got " + TestCapture.suggestionPacketCountFor(player));
                    List<String> leaked = TestCapture.lastSuggestionsFor(player);
                    helper.assertTrue(leaked.isEmpty(), "Buffer-less suggestion response leaked unfiltered suggestions: " + leaked);

                    // 8. /cw reload with a broken file keeps the previous whitelist instead of switching to defaults
                    try {
                        Files.writeString(CONFIG, "{ this is not json");
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                    TestCapture.clear();
                    runCw(helper, admin, "cw reload", true);
                    helper.assertTrue(TestCapture.chatFor(admin).stream().anyMatch(s -> s.contains("previous whitelist is still active")),
                            "Expected failed-reload warning, got: " + TestCapture.chatFor(admin));
                    helper.assertTrue(CommandWhitelistMod.getInstance().getConfig().loadedFromFile(),
                            "Failed reload replaced the live config with built-in defaults");
                    TestCapture.clear();
                    player.connection.handleChatCommand(new ServerboundChatCommandPacket("list"));
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(TestCapture.actionBarFor(player).stream().anyMatch(s -> s.contains("Blocked:")),
                            "After a failed reload /list must still be blocked by the previous whitelist");
                })
                .thenSucceed();
    }
}
