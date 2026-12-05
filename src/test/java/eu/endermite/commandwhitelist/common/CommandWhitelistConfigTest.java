package eu.endermite.commandwhitelist.common;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandWhitelistConfigTest {

    @TempDir
    Path tempDir;

    @Test
    void createsDefaultConfigWhenMissingAndPreservesUpstreamKeys() throws IOException {
        Path file = tempDir.resolve("commandwhitelist.json");
        CommandWhitelistConfig config = CommandWhitelistConfig.load(file);

        assertTrue(Files.exists(file));
        assertEquals("CommandWhitelist > ", config.prefix());
        assertEquals("No such command.", config.commandDenied());
        assertEquals("You cannot use this subcommand", config.subcommandDenied());
        assertEquals(MessageType.CHAT, config.messageType());
        assertFalse(config.soundEnabled());
        assertTrue(config.groups().containsKey("default"));
        assertTrue(config.groups().get("default").getCommands().contains("help"));
        assertTrue(config.groups().get("default").getSubCommands().contains("help about"));
    }

    @Test
    void backfillsMissingSchemaKeysWithoutOverwritingCustomGroups() throws IOException {
        Path file = tempDir.resolve("commandwhitelist.json");
        Files.writeString(file, """
                {
                  "messages": {
                    "prefix": "[CW] "
                  },
                  "groups": {
                    "custom": {
                      "commands": ["spawn extra_arg", "msg"],
                      "subcommands": ["invalid", "msg secret"],
                      "custom_command_denied_message": "Custom!"
                    }
                  }
                }
                """);

        CommandWhitelistConfig config = CommandWhitelistConfig.load(file);

        assertEquals("[CW] ", config.prefix());
        assertEquals("No such command.", config.commandDenied());
        assertFalse(config.groups().containsKey("default"));
        CWGroup custom = config.groups().get("custom");
        assertTrue(custom.getCommands().containsAll(List.of("spawn", "msg")));
        assertFalse(custom.getCommands().contains("spawn extra_arg"));
        assertEquals(1, custom.getSubCommands().size());
        assertTrue(custom.getSubCommands().contains("msg secret"));
        assertEquals("Custom!", custom.getCommandDeniedMessage());

        JsonObject persisted = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        assertTrue(persisted.getAsJsonObject("messages").has("command_denied"));
    }

    @Test
    void recoversWithDefaultsWithoutClobberingMalformedJson() throws IOException {
        Path file = tempDir.resolve("commandwhitelist.json");
        String broken = "{not valid json";
        Files.writeString(file, broken);

        CommandWhitelistConfig config = CommandWhitelistConfig.load(file);

        assertEquals("CommandWhitelist > ", config.prefix());
        assertEquals(broken, Files.readString(file));
    }

    @Test
    void fallsBackSafelyOnInvalidMessageTypeAndInvalidSoundKey() throws IOException {
        Path file = tempDir.resolve("commandwhitelist.json");
        Files.writeString(file, """
                {
                  "message_type": "BOGUS",
                  "command_denied_sound": {
                    "enabled": true,
                    "key": "NOT A VALID KEY!!",
                    "volume": 0.5,
                    "pitch": 1.2
                  },
                  "groups": {}
                }
                """);

        CommandWhitelistConfig config = CommandWhitelistConfig.load(file);

        assertEquals(MessageType.CHAT, config.messageType());
        assertTrue(config.soundEnabled());
        assertEquals("entity.villager.no", config.soundKey());
    }

    @Test
    void addsAndRemovesCommandsAndPersistsChanges() throws IOException {
        Path file = tempDir.resolve("commandwhitelist.json");
        CommandWhitelistConfig config = CommandWhitelistConfig.load(file);

        assertFalse(config.addToWhitelist("fly", "nonexistent"));
        assertTrue(config.addToWhitelist("fly", "default"));

        CommandWhitelistConfig reloaded = CommandWhitelistConfig.load(file);
        assertTrue(reloaded.groups().get("default").getCommands().contains("fly"));

        assertTrue(reloaded.removeFromWhitelist("fly", "default"));
        CommandWhitelistConfig reloadedAfterRemove = CommandWhitelistConfig.load(file);
        assertFalse(reloadedAfterRemove.groups().get("default").getCommands().contains("fly"));
    }

    @Test
    void dumpsCommandsToJsonFile() throws IOException {
        Path dumpFile = tempDir.resolve("commandwhitelist-dump.json");
        assertTrue(CommandWhitelistConfig.dumpCommands(List.of("warp", "help", "help", "ban"), dumpFile));

        JsonObject json = JsonParser.parseString(Files.readString(dumpFile)).getAsJsonObject();
        assertEquals(3, json.getAsJsonArray("commands").size());
        assertEquals("ban", json.getAsJsonArray("commands").get(0).getAsString());
    }
}
