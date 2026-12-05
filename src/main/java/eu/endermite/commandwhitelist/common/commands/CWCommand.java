package eu.endermite.commandwhitelist.common.commands;

import eu.endermite.commandwhitelist.common.CWGroup;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Pure formatting and suggestion helpers for the {@code /commandwhitelist} administration command.
 */
public final class CWCommand {

    public static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    private CWCommand() {
    }

    public static Component helpComponent(String baseCommand, boolean showReloadCommand, boolean showAdminCommands) {
        final TextComponent.Builder builder = Component.text();
        builder.append(MINI_MESSAGE.deserialize("<rainbow><bold>CommandWhitelist by YouHaveTrouble</bold></rainbow>"), Component.newline());
        builder.append(Component.text(baseCommand + " help", NamedTextColor.AQUA), Component.text(" - Displays this message", NamedTextColor.BLUE));
        if (showReloadCommand) {
            builder.append(Component.newline());
            builder.append(Component.text(baseCommand + " reload", NamedTextColor.AQUA), Component.text(" - Reloads plugin configuration", NamedTextColor.BLUE));
        }
        if (showAdminCommands) {
            builder.append(Component.newline());
            builder.append(Component.text(baseCommand + " add <group> <command>", NamedTextColor.AQUA), Component.text(" - Add a command to selected permission group", NamedTextColor.BLUE));
            builder.append(Component.newline());
            builder.append(Component.text(baseCommand + " remove <group> <command>", NamedTextColor.AQUA), Component.text(" - Removes a command from selected permission group", NamedTextColor.BLUE));
            builder.append(Component.newline());
            builder.append(Component.text(baseCommand + " dump", NamedTextColor.AQUA), Component.text(" - Dumps all available commands to a file", NamedTextColor.BLUE));
        }
        return builder.build();
    }

    public static List<String> commandSuggestions(
            Map<String, CWGroup> groups,
            Collection<String> serverCommands,
            String[] args,
            boolean reloadPerm,
            boolean adminPerm
    ) {
        List<String> list = new ArrayList<>();
        switch (args.length) {
            case 1 -> {
                if ("help".startsWith(args[0])) {
                    list.add("help");
                }
                if ("reload".startsWith(args[0]) && reloadPerm) {
                    list.add("reload");
                }
                if ("add".startsWith(args[0]) && adminPerm) {
                    list.add("add");
                }
                if ("remove".startsWith(args[0]) && adminPerm) {
                    list.add("remove");
                }
                if ("dump".startsWith(args[0]) && adminPerm) {
                    list.add("dump");
                }
            }
            case 2 -> {
                if (adminPerm && ("add".equalsIgnoreCase(args[0]) || "remove".equalsIgnoreCase(args[0]))) {
                    for (String groupId : groups.keySet()) {
                        if (groupId.startsWith(args[1])) {
                            list.add(groupId);
                        }
                    }
                }
            }
            case 3 -> {
                if (!adminPerm) {
                    return list;
                }
                CWGroup group = groups.get(args[1]);
                if (group == null) {
                    return list;
                }
                if ("remove".equalsIgnoreCase(args[0])) {
                    for (String cmd : group.getCommands()) {
                        if (cmd.startsWith(args[2])) {
                            list.add(cmd);
                        }
                    }
                } else if ("add".equalsIgnoreCase(args[0])) {
                    for (String rawCmd : serverCommands) {
                        String cmd = rawCmd.startsWith("/") ? rawCmd.substring(1) : rawCmd;
                        if (cmd.contains(":")) {
                            String[] split = cmd.split(":");
                            if (split.length < 2) {
                                continue;
                            }
                            cmd = split[1];
                        }
                        if (group.getCommands().contains(cmd) || list.contains(cmd)) {
                            continue;
                        }
                        if (cmd.startsWith(args[2])) {
                            list.add(cmd);
                        }
                    }
                }
            }
            default -> {
            }
        }
        return list;
    }

    /**
     * Parses a MiniMessage error template, safely substituting the literal {@code <command>} placeholder.
     */
    public static Component getParsedErrorMessage(String inputCommandString, String message) {
        MiniMessage parser = MiniMessage.builder()
                .tags(TagResolver.builder()
                        .resolvers(StandardTags.defaults(), commandContentResolver(inputCommandString))
                        .build())
                .build();
        return parser.deserialize(message);
    }

    private static TagResolver commandContentResolver(String rawCommand) {
        return TagResolver.resolver("command", (context, builder) -> Tag.selfClosingInserting(Component.text(rawCommand)));
    }
}
