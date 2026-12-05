package eu.endermite.commandwhitelist.common;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.kyori.adventure.key.Key;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Gson-backed configuration model preserving all upstream CommandWhitelist keys and defaults.
 */
public final class CommandWhitelistConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger("commandwhitelist");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String DEFAULT_SOUND_KEY = "entity.villager.no";

    private final Path file;
    private final JsonObject root;
    private final Map<String, CWGroup> groups = new LinkedHashMap<>();

    private String prefix;
    private String commandDenied;
    private String subcommandDenied;
    private String noPermission;
    private String noSuchSubcommand;
    private String configReloaded;
    private String addedToWhitelist;
    private String removedFromWhitelist;
    private String groupDoesntExist;
    private MessageType messageType = MessageType.CHAT;
    private boolean soundEnabled;
    private String soundKey = DEFAULT_SOUND_KEY;
    private float soundVolume = 1.0f;
    private float soundPitch = 1.0f;
    private boolean debug;

    /** False when the file existed but could not be read/parsed and built-in defaults were used instead. */
    private boolean loadedFromFile = true;

    private CommandWhitelistConfig(Path file, JsonObject root) {
        this.file = file;
        this.root = root;
        parse();
    }

    private CommandWhitelistConfig fallback() {
        this.loadedFromFile = false;
        return this;
    }

    public boolean loadedFromFile() {
        return loadedFromFile;
    }

    /**
     * Loads config from {@code file}, creating defaults if missing and backfilling missing schema keys
     * without overwriting user-configured {@code groups}.
     */
    public static CommandWhitelistConfig load(Path file) {
        JsonObject defaults = defaultJson(true);
        if (!Files.exists(file)) {
            saveJson(file, defaults);
            return new CommandWhitelistConfig(file, defaults);
        }

        JsonObject loaded;
        try {
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            JsonElement parsed = JsonParser.parseString(raw);
            if (!parsed.isJsonObject()) {
                LOGGER.warn("Config {} is not a JSON object; using defaults without overwriting.", file);
                return new CommandWhitelistConfig(file, defaults).fallback();
            }
            loaded = parsed.getAsJsonObject();
        } catch (IOException | JsonParseException ex) {
            LOGGER.warn("Could not read {}: {}; using defaults without overwriting.", file, ex.getMessage());
            return new CommandWhitelistConfig(file, defaults).fallback();
        }

        JsonObject schemaDefaults = defaultJson(false);
        boolean changed = mergeDefaults(loaded, schemaDefaults);
        if (changed) {
            saveJson(file, loaded);
        }
        return new CommandWhitelistConfig(file, loaded);
    }

    private static boolean mergeDefaults(JsonObject target, JsonObject defaults) {
        boolean changed = false;
        for (Map.Entry<String, JsonElement> entry : defaults.entrySet()) {
            String key = entry.getKey();
            JsonElement defVal = entry.getValue();
            if (!target.has(key) || target.get(key).isJsonNull()) {
                target.add(key, defVal.deepCopy());
                changed = true;
            } else if (!"groups".equals(key) && defVal.isJsonObject() && target.get(key).isJsonObject()) {
                if (mergeDefaults(target.getAsJsonObject(key), defVal.getAsJsonObject())) {
                    changed = true;
                }
            }
        }
        return changed;
    }

    private static JsonObject defaultJson(boolean includeDefaultGroup) {
        JsonObject root = new JsonObject();

        JsonObject messages = new JsonObject();
        messages.addProperty("prefix", "CommandWhitelist > ");
        messages.addProperty("command_denied", "No such command.");
        messages.addProperty("subcommand_denied", "You cannot use this subcommand");
        messages.addProperty("no_permission", "<red>You don't have permission to do this.");
        messages.addProperty("no_such_subcommand", "<red>No subcommand by that name.");
        messages.addProperty("config_reloaded", "<yellow>Configuration reloaded.");
        messages.addProperty("added_to_whitelist", "<yellow>Whitelisted command <gold>%s <yellow>for permission <gold>%s");
        messages.addProperty("removed_from_whitelist", "<yellow>Removed command <gold>%s <yellow>from permission <gold>%s");
        messages.addProperty("group_doesnt_exist", "<red>Group doesn't exist or error occured");
        root.add("messages", messages);

        root.addProperty("message_type", MessageType.CHAT.name());

        JsonObject sound = new JsonObject();
        sound.addProperty("enabled", false);
        sound.addProperty("key", DEFAULT_SOUND_KEY);
        sound.addProperty("volume", 1.0f);
        sound.addProperty("pitch", 1.0f);
        root.add("command_denied_sound", sound);

        root.addProperty("debug", false);

        JsonObject groups = new JsonObject();
        if (includeDefaultGroup) {
            JsonObject defGroup = new JsonObject();
            JsonArray cmds = new JsonArray();
            for (String cmd : List.of("help", "spawn", "bal", "balance", "baltop", "pay", "r", "msg",
                    "tpa", "tpahere", "tpaccept", "tpdeny", "warp")) {
                cmds.add(cmd);
            }
            defGroup.add("commands", cmds);
            JsonArray subs = new JsonArray();
            subs.add("help about");
            defGroup.add("subcommands", subs);
            defGroup.addProperty("custom_command_denied_message", "");
            groups.add("default", defGroup);
        }
        root.add("groups", groups);

        return root;
    }

    private void parse() {
        JsonObject messages = getObject(root, "messages");
        prefix = getString(messages, "prefix", "CommandWhitelist > ");
        commandDenied = getString(messages, "command_denied", "No such command.");
        subcommandDenied = getString(messages, "subcommand_denied", "You cannot use this subcommand");
        noPermission = getString(messages, "no_permission", "<red>You don't have permission to do this.");
        noSuchSubcommand = getString(messages, "no_such_subcommand", "<red>No subcommand by that name.");
        configReloaded = getString(messages, "config_reloaded", "<yellow>Configuration reloaded.");
        addedToWhitelist = getString(messages, "added_to_whitelist", "<yellow>Whitelisted command <gold>%s <yellow>for permission <gold>%s");
        removedFromWhitelist = getString(messages, "removed_from_whitelist", "<yellow>Removed command <gold>%s <yellow>from permission <gold>%s");
        groupDoesntExist = getString(messages, "group_doesnt_exist", "<red>Group doesn't exist or error occured");

        String rawMessageType = getString(root, "message_type", MessageType.CHAT.name());
        try {
            messageType = MessageType.valueOf(rawMessageType.toUpperCase(Locale.ENGLISH));
        } catch (IllegalArgumentException ex) {
            LOGGER.warn("Invalid message_type '{}'. Using CHAT.", rawMessageType);
            messageType = MessageType.CHAT;
        }

        JsonObject soundObj = getObject(root, "command_denied_sound");
        soundEnabled = getBoolean(soundObj, "enabled", false);
        if (soundEnabled) {
            String rawKey = getString(soundObj, "key", DEFAULT_SOUND_KEY);
            if (rawKey == null || rawKey.isEmpty() || !Key.parseable(rawKey)) {
                LOGGER.warn("Invalid sound key '{}'. Using {}.", rawKey, DEFAULT_SOUND_KEY);
                soundKey = DEFAULT_SOUND_KEY;
            } else {
                soundKey = Key.key(rawKey).asString().toLowerCase(Locale.ENGLISH);
            }
            soundVolume = getFloat(soundObj, "volume", 1.0f);
            soundPitch = getFloat(soundObj, "pitch", 1.0f);
        }

        debug = getBoolean(root, "debug", false);

        groups.clear();
        JsonObject groupsObj = getObject(root, "groups");
        for (Map.Entry<String, JsonElement> entry : groupsObj.entrySet()) {
            if (!entry.getValue().isJsonObject()) {
                continue;
            }
            String groupId = entry.getKey();
            JsonObject groupObj = entry.getValue().getAsJsonObject();

            Set<String> commands = new LinkedHashSet<>();
            for (String rawCmd : getStringList(groupObj, "commands")) {
                if (rawCmd.contains(" ")) {
                    String firstToken = rawCmd.split(" ")[0];
                    LOGGER.warn("CommandWhitelist - \"{}\" is not a command. Loading it as \"{}\".", rawCmd, firstToken);
                    rawCmd = firstToken;
                }
                if (!rawCmd.isEmpty()) {
                    commands.add(rawCmd);
                }
            }

            List<String> subCommands = new ArrayList<>();
            for (String rawSub : getStringList(groupObj, "subcommands")) {
                if (!rawSub.contains(" ")) {
                    LOGGER.warn("CommandWhitelist - \"{}\" is not a subcommand. Skipping it.", rawSub);
                    continue;
                }
                subCommands.add(rawSub);
            }

            String customDenied = getNullableString(groupObj, "custom_command_denied_message");
            groups.put(groupId, new CWGroup(groupId, commands, subCommands, customDenied));
        }
    }

    public boolean addToWhitelist(String command, String groupId) {
        CWGroup group = groups.get(groupId);
        if (group == null) {
            return false;
        }
        group.addCommand(command);
        saveGroup(group);
        return true;
    }

    public boolean removeFromWhitelist(String command, String groupId) {
        CWGroup group = groups.get(groupId);
        if (group == null) {
            return false;
        }
        group.removeCommand(command);
        saveGroup(group);
        return true;
    }

    private void saveGroup(CWGroup group) {
        JsonObject groupsObj = root.has("groups") && root.get("groups").isJsonObject()
                ? root.getAsJsonObject("groups")
                : new JsonObject();
        root.add("groups", groupsObj);

        JsonObject groupObj = groupsObj.has(group.getId()) && groupsObj.get(group.getId()).isJsonObject()
                ? groupsObj.getAsJsonObject(group.getId())
                : new JsonObject();

        JsonArray cmds = new JsonArray();
        for (String cmd : group.getCommands()) {
            cmds.add(cmd);
        }
        groupObj.add("commands", cmds);

        JsonArray subs = new JsonArray();
        for (String sub : group.getSubCommands()) {
            subs.add(sub);
        }
        groupObj.add("subcommands", subs);

        if (group.getCommandDeniedMessage() != null) {
            groupObj.addProperty("custom_command_denied_message", group.getCommandDeniedMessage());
        }
        groupsObj.add(group.getId(), groupObj);
        saveJson(file, root);
    }

    /**
     * Dumps sorted unique server command names to a JSON file.
     */
    public static boolean dumpCommands(Collection<String> serverCommands, Path dumpFile) {
        JsonObject out = new JsonObject();
        JsonArray arr = new JsonArray();
        for (String cmd : new TreeSet<>(serverCommands)) {
            arr.add(cmd);
        }
        out.add("commands", arr);
        return saveJson(dumpFile, out);
    }

    private static boolean saveJson(Path file, JsonObject json) {
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, GSON.toJson(json) + System.lineSeparator(), StandardCharsets.UTF_8);
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException fallback) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException ex) {
            LOGGER.warn("Could not save {}: {}", file, ex.getMessage());
            return false;
        }
    }

    private static JsonObject getObject(JsonObject parent, String key) {
        if (parent != null && parent.has(key) && parent.get(key).isJsonObject()) {
            return parent.getAsJsonObject(key);
        }
        return new JsonObject();
    }

    private static String getString(JsonObject obj, String key, String fallback) {
        String val = getNullableString(obj, key);
        return val != null ? val : fallback;
    }

    private static String getNullableString(JsonObject obj, String key) {
        if (obj != null && obj.has(key) && obj.get(key).isJsonPrimitive()) {
            return obj.get(key).getAsString();
        }
        return null;
    }

    private static boolean getBoolean(JsonObject obj, String key, boolean fallback) {
        if (obj != null && obj.has(key) && obj.get(key).isJsonPrimitive() && obj.get(key).getAsJsonPrimitive().isBoolean()) {
            return obj.get(key).getAsBoolean();
        }
        return fallback;
    }

    private static float getFloat(JsonObject obj, String key, float fallback) {
        if (obj != null && obj.has(key) && obj.get(key).isJsonPrimitive() && obj.get(key).getAsJsonPrimitive().isNumber()) {
            return obj.get(key).getAsFloat();
        }
        return fallback;
    }

    private static List<String> getStringList(JsonObject obj, String key) {
        List<String> list = new ArrayList<>();
        if (obj != null && obj.has(key) && obj.get(key).isJsonArray()) {
            for (JsonElement elem : obj.getAsJsonArray(key)) {
                if (elem.isJsonPrimitive()) {
                    list.add(elem.getAsString());
                }
            }
        }
        return list;
    }

    public Map<String, CWGroup> groups() {
        return Collections.unmodifiableMap(groups);
    }

    public String prefix() {
        return prefix;
    }

    public String commandDenied() {
        return commandDenied;
    }

    public String subcommandDenied() {
        return subcommandDenied;
    }

    public String noPermission() {
        return noPermission;
    }

    public String noSuchSubcommand() {
        return noSuchSubcommand;
    }

    public String configReloaded() {
        return configReloaded;
    }

    public String addedToWhitelist() {
        return addedToWhitelist;
    }

    public String removedFromWhitelist() {
        return removedFromWhitelist;
    }

    public String groupDoesntExist() {
        return groupDoesntExist;
    }

    public MessageType messageType() {
        return messageType;
    }

    public boolean soundEnabled() {
        return soundEnabled;
    }

    public String soundKey() {
        return soundKey;
    }

    public float soundVolume() {
        return soundVolume;
    }

    public float soundPitch() {
        return soundPitch;
    }

    public boolean debug() {
        return debug;
    }

    public void debug(String message) {
        if (debug) {
            LOGGER.info("[DEBUG] {}", message);
        }
    }

    public void warn(String message) {
        LOGGER.warn(message);
    }
}
