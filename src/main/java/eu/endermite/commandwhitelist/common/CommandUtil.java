package eu.endermite.commandwhitelist.common;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Pure string and suggestion-filtering utilities for command labels and subcommands.
 */
public final class CommandUtil {

    private CommandUtil() {
    }

    /**
     * Filters blocked subcommand suggestions from a suggestion list given the current input buffer.
     */
    public static List<String> filterSuggestions(String buffer, Collection<String> suggestions, Collection<String> blockedSubCommands) {
        if (buffer == null) {
            buffer = "";
        }
        if (buffer.startsWith("/")) {
            buffer = buffer.substring(1);
        }
        List<String> suggestionsList = new ArrayList<>(suggestions);
        if (suggestions.isEmpty() || blockedSubCommands.isEmpty()) {
            return suggestionsList;
        }
        for (String blocked : blockedSubCommands) {
            String subCommandPrefix = cutLastArgument(blocked);
            if (buffer.startsWith(subCommandPrefix)) {
                String lastArg = getLastArgument(blocked);
                suggestionsList.removeIf(lastArg::equals);
            }
        }
        return suggestionsList;
    }

    /**
     * Returns the final space-delimited argument of a command string.
     */
    public static String getLastArgument(String cmd) {
        if (cmd == null || cmd.isEmpty()) {
            return "";
        }
        String[] parts = cmd.split(" ");
        if (parts.length == 0) {
            return "";
        }
        return parts[parts.length - 1];
    }

    /**
     * Returns the command prefix excluding its final space-delimited argument, with a trailing space.
     */
    public static String cutLastArgument(String cmd) {
        if (cmd == null || cmd.isEmpty()) {
            return "";
        }
        String[] cmdSplit = cmd.split(" ");
        StringBuilder cmdBuilder = new StringBuilder();
        for (int i = 0; i <= cmdSplit.length - 2; i++) {
            cmdBuilder.append(cmdSplit[i]).append(" ");
        }
        return cmdBuilder.toString();
    }

    /**
     * Extracts the command label without any leading slash.
     */
    public static String getCommandLabel(String cmd) {
        if (cmd == null) {
            return "";
        }
        String trimmed = cmd.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        String[] parts = trimmed.split(" ");
        String label = parts[0];
        if (label.startsWith("/")) {
            label = label.substring(1);
        }
        return label;
    }
}
