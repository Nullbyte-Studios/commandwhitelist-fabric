package eu.endermite.commandwhitelist.common;

import eu.endermite.commandwhitelist.common.commands.CWCommand;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CWCommandTest {

    @Test
    void injectsLiteralCommandTagWithoutParsingMiniMessageFromUserInput() {
        Component parsed = CWCommand.getParsedErrorMessage("<red>hacked", "Blocked: <command>");
        String serialized = MiniMessage.miniMessage().serialize(parsed);
        assertTrue(serialized.contains("\\<red\\>hacked") || serialized.contains("<red>hacked"));
        assertFalse(parsed.children().stream().anyMatch(c -> c.color() != null),
                "User <command> input must not be interpreted as MiniMessage formatting");
    }

    @Test
    void generatesCommandSuggestionsRespectingPermissionsAndNamespaces() {
        Map<String, CWGroup> groups = new LinkedHashMap<>();
        groups.put("default", new CWGroup("default", List.of("help"), List.of(), ""));
        groups.put("vip", new CWGroup("vip", List.of("fly"), List.of(), ""));

        assertEquals(List.of("help"), CWCommand.commandSuggestions(
                groups, List.of("help", "spawn"), new String[]{""}, false, false
        ));
        assertEquals(List.of("help", "reload", "add", "remove", "dump"), CWCommand.commandSuggestions(
                groups, List.of("help", "spawn"), new String[]{""}, true, true
        ));
        assertEquals(List.of("default", "vip"), CWCommand.commandSuggestions(
                groups, List.of(), new String[]{"add", ""}, false, true
        ));
        assertEquals(List.of("spawn", "tp"), CWCommand.commandSuggestions(
                groups, List.of("/help", "minecraft:spawn", "minecraft:tp"), new String[]{"add", "default", ""}, false, true
        ));
        assertEquals(List.of("help"), CWCommand.commandSuggestions(
                groups, List.of(), new String[]{"remove", "default", ""}, false, true
        ));
    }
}
