package eu.endermite.commandwhitelist.common;

import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Represents a configured permission group with whitelisted commands and blacklisted subcommands.
 */
public class CWGroup {

    private final String id;
    private final String permission;
    private final @Nullable String commandDeniedMessage;
    private final Set<String> commands = new LinkedHashSet<>();
    private final Set<String> subCommands = new LinkedHashSet<>();

    public CWGroup(
            String id,
            Collection<String> commands,
            Collection<String> subCommands,
            @Nullable String customCommandDeniedMessage
    ) {
        this.id = id;
        this.permission = "commandwhitelist.group." + id;
        this.commands.addAll(commands);
        this.subCommands.addAll(subCommands);
        this.commandDeniedMessage = customCommandDeniedMessage;
    }

    public String getId() {
        return id;
    }

    public String getPermission() {
        return permission;
    }

    public Set<String> getCommands() {
        return commands;
    }

    public @Nullable String getCommandDeniedMessage() {
        return commandDeniedMessage;
    }

    public void addCommand(String command) {
        commands.add(command);
    }

    public void removeCommand(String command) {
        commands.remove(command);
    }

    public Set<String> getSubCommands() {
        return subCommands;
    }

    public void addSubCommand(String subCommand) {
        subCommands.add(subCommand);
    }

    public void removeSubCommand(String subCommand) {
        subCommands.remove(subCommand);
    }
}
