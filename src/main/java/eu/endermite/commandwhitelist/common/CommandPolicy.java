package eu.endermite.commandwhitelist.common;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Pure policy evaluation for command whitelisting, subcommand blacklisting, and tab-suggestion filtering.
 */
public final class CommandPolicy {

    public enum DenyReason {
        COMMAND,
        SUBCOMMAND
    }

    public record ExecutionResult(boolean allowed, DenyReason reason, String messageTemplate, String commandWithoutSlash) {
        public static ExecutionResult allow() {
            return new ExecutionResult(true, null, "", "");
        }

        public static ExecutionResult deny(DenyReason reason, String messageTemplate, String commandWithoutSlash) {
            return new ExecutionResult(false, reason, messageTemplate, commandWithoutSlash);
        }
    }

    private CommandPolicy() {
    }

    /**
     * Collects all lowercase command names accessible under the given permission predicate.
     */
    public static Set<String> allowedCommands(Map<String, CWGroup> groups, Predicate<String> hasPermission) {
        Set<String> allowed = new LinkedHashSet<>();
        for (Map.Entry<String, CWGroup> entry : groups.entrySet()) {
            CWGroup group = entry.getValue();
            if ("default".equalsIgnoreCase(entry.getKey()) || hasPermission.test(group.getPermission())) {
                for (String cmd : group.getCommands()) {
                    allowed.add(cmd.toLowerCase(Locale.ROOT));
                }
            }
        }
        return allowed;
    }

    /**
     * Collects all blocked subcommand strings applicable under the given permission predicate.
     */
    public static Set<String> blockedSubCommands(Map<String, CWGroup> groups, Predicate<String> hasPermission) {
        Set<String> blocked = new LinkedHashSet<>();
        for (Map.Entry<String, CWGroup> entry : groups.entrySet()) {
            CWGroup group = entry.getValue();
            if ("default".equalsIgnoreCase(entry.getKey()) || hasPermission.test(group.getPermission())) {
                blocked.addAll(group.getSubCommands());
            }
        }
        return blocked;
    }

    /**
     * Resolves the denied-command message template, preferring a group-specific message if configured.
     */
    public static String resolveCommandDeniedMessage(
            String lowercaseLabel,
            Map<String, CWGroup> groups,
            String defaultDeniedMessage
    ) {
        for (CWGroup group : groups.values()) {
            boolean matches = group.getCommands().stream()
                    .anyMatch(cmd -> cmd.equalsIgnoreCase(lowercaseLabel));
            if (matches) {
                String custom = group.getCommandDeniedMessage();
                if (custom != null && !custom.isEmpty()) {
                    return custom;
                }
            }
        }
        return defaultDeniedMessage;
    }

    /**
     * Evaluates whether a command execution should be permitted or denied.
     */
    public static ExecutionResult evaluateExecution(
            String rawCommand,
            boolean hasBypass,
            Map<String, CWGroup> groups,
            Predicate<String> hasPermission,
            String defaultDeniedMessage,
            String subcommandDeniedMessage
    ) {
        if (hasBypass) {
            return ExecutionResult.allow();
        }
        String label = CommandUtil.getCommandLabel(rawCommand).toLowerCase(Locale.ROOT);
        String withoutSlash = rawCommand.startsWith("/") ? rawCommand.substring(1) : rawCommand;

        Set<String> allowed = allowedCommands(groups, hasPermission);
        if (!allowed.contains(label)) {
            String message = resolveCommandDeniedMessage(label, groups, defaultDeniedMessage);
            return ExecutionResult.deny(DenyReason.COMMAND, message, withoutSlash);
        }

        Set<String> blockedSubs = blockedSubCommands(groups, hasPermission);
        for (String banned : blockedSubs) {
            if (withoutSlash.startsWith(banned)) {
                return ExecutionResult.deny(DenyReason.SUBCOMMAND, subcommandDeniedMessage, withoutSlash);
            }
        }
        return ExecutionResult.allow();
    }

    /**
     * Filters server tab-completion suggestions for the provided raw input buffer.
     */
    public static List<String> filterTabSuggestions(
            String buffer,
            List<String> suggestions,
            boolean hasBypass,
            Map<String, CWGroup> groups,
            Predicate<String> hasPermission
    ) {
        if (hasBypass) {
            return List.copyOf(suggestions);
        }
        if (buffer == null || buffer.isEmpty()) {
            return List.of();
        }
        String normalized = buffer.startsWith("/") ? buffer : "/" + buffer;
        int commandEnd = normalized.indexOf(' ');
        if (commandEnd < 0) {
            return List.of();
        }
        String label = normalized.substring(1, commandEnd).toLowerCase(Locale.ROOT);
        Set<String> allowed = allowedCommands(groups, hasPermission);
        if (!allowed.contains(label)) {
            return List.of();
        }
        if (suggestions.isEmpty()) {
            return List.of();
        }
        return CommandUtil.filterSuggestions(normalized, suggestions, blockedSubCommands(groups, hasPermission));
    }
}
