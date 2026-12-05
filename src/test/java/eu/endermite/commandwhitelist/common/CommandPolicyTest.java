package eu.endermite.commandwhitelist.common;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandPolicyTest {

    private Map<String, CWGroup> sampleGroups() {
        Map<String, CWGroup> groups = new LinkedHashMap<>();
        groups.put("default", new CWGroup("default", List.of("help", "spawn"), List.of("help about"), ""));
        groups.put("vip", new CWGroup("vip", List.of("hat", "fly"), List.of("fly speed"), "<red>VIP only: <command>"));
        return groups;
    }

    @Test
    void computesAllowedCommandsAndBlockedSubcommandsByGroupPermissions() {
        Map<String, CWGroup> groups = sampleGroups();

        Set<String> defaultOnly = CommandPolicy.allowedCommands(groups, perm -> false);
        assertEquals(Set.of("help", "spawn"), defaultOnly);

        Set<String> withVip = CommandPolicy.allowedCommands(groups, "commandwhitelist.group.vip"::equals);
        assertEquals(Set.of("help", "spawn", "hat", "fly"), withVip);

        Set<String> blockedDefault = CommandPolicy.blockedSubCommands(groups, perm -> false);
        assertEquals(Set.of("help about"), blockedDefault);

        Set<String> blockedWithVip = CommandPolicy.blockedSubCommands(groups, "commandwhitelist.group.vip"::equals);
        assertEquals(Set.of("help about", "fly speed"), blockedWithVip);
    }

    @Test
    void evaluatesCommandExecutionWithBypassAndCustomDeniedMessage() {
        Map<String, CWGroup> groups = sampleGroups();

        CommandPolicy.ExecutionResult bypass = CommandPolicy.evaluateExecution(
                "/op Notch", true, groups, perm -> false, "No such command.", "Sub denied"
        );
        assertTrue(bypass.allowed());

        CommandPolicy.ExecutionResult allowed = CommandPolicy.evaluateExecution(
                "/HELP", false, groups, perm -> false, "No such command.", "Sub denied"
        );
        assertTrue(allowed.allowed());

        CommandPolicy.ExecutionResult deniedSub = CommandPolicy.evaluateExecution(
                "/help about", false, groups, perm -> false, "No such command.", "Sub denied"
        );
        assertFalse(deniedSub.allowed());
        assertEquals(CommandPolicy.DenyReason.SUBCOMMAND, deniedSub.reason());
        assertEquals("Sub denied", deniedSub.messageTemplate());

        CommandPolicy.ExecutionResult deniedVip = CommandPolicy.evaluateExecution(
                "/hat", false, groups, perm -> false, "No such command.", "Sub denied"
        );
        assertFalse(deniedVip.allowed());
        assertEquals(CommandPolicy.DenyReason.COMMAND, deniedVip.reason());
        assertEquals("<red>VIP only: <command>", deniedVip.messageTemplate());

        CommandPolicy.ExecutionResult deniedUnknown = CommandPolicy.evaluateExecution(
                "/plugins", false, groups, perm -> false, "No such command.", "Sub denied"
        );
        assertFalse(deniedUnknown.allowed());
        assertEquals(CommandPolicy.DenyReason.COMMAND, deniedUnknown.reason());
        assertEquals("No such command.", deniedUnknown.messageTemplate());
    }

    @Test
    void filtersDynamicTabSuggestionsAndBlocksUnallowedCommands() {
        Map<String, CWGroup> groups = sampleGroups();

        assertEquals(List.of(), CommandPolicy.filterTabSuggestions(
                "/pl", List.of("plugins", "play"), false, groups, perm -> false
        ));
        assertEquals(List.of(), CommandPolicy.filterTabSuggestions(
                "/plugins ", List.of("CommandWhitelist"), false, groups, perm -> false
        ));
        assertEquals(List.of("commands"), CommandPolicy.filterTabSuggestions(
                "/help ", List.of("about", "commands"), false, groups, perm -> false
        ));
        assertEquals(List.of("plugins", "play"), CommandPolicy.filterTabSuggestions(
                "/pl", List.of("plugins", "play"), true, groups, perm -> false
        ));
    }
}
