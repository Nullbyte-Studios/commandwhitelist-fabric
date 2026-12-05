package eu.endermite.commandwhitelist.test;

import com.mojang.brigadier.suggestion.Suggestion;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundCommandSuggestionsPacket;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TestCapture {

    private static final Map<UUID, List<String>> CHAT = new ConcurrentHashMap<>();
    private static final Map<UUID, List<String>> ACTION_BAR = new ConcurrentHashMap<>();
    private static final Map<UUID, List<ClientboundSoundPacket>> SOUNDS = new ConcurrentHashMap<>();
    private static final Map<UUID, List<ClientboundCommandsPacket>> COMMAND_TREES = new ConcurrentHashMap<>();
    private static final Map<UUID, List<ClientboundCommandSuggestionsPacket>> SUGGESTIONS = new ConcurrentHashMap<>();

    private TestCapture() {
    }

    public static void recordPacket(ServerPlayer player, Packet<?> packet) {
        UUID id = player.getUUID();
        if (packet instanceof ClientboundSystemChatPacket chat) {
            if (chat.overlay()) {
                ACTION_BAR.computeIfAbsent(id, k -> new ArrayList<>()).add(chat.content().getString());
            } else {
                CHAT.computeIfAbsent(id, k -> new ArrayList<>()).add(chat.content().getString());
            }
        } else if (packet instanceof ClientboundSetActionBarTextPacket bar) {
            ACTION_BAR.computeIfAbsent(id, k -> new ArrayList<>()).add(bar.text().getString());
        } else if (packet instanceof ClientboundSoundPacket sound) {
            SOUNDS.computeIfAbsent(id, k -> new ArrayList<>()).add(sound);
        } else if (packet instanceof ClientboundCommandsPacket tree) {
            COMMAND_TREES.computeIfAbsent(id, k -> new ArrayList<>()).add(tree);
        } else if (packet instanceof ClientboundCommandSuggestionsPacket suggestions) {
            SUGGESTIONS.computeIfAbsent(id, k -> new ArrayList<>()).add(suggestions);
        }
    }

    public static void clear() {
        CHAT.clear();
        ACTION_BAR.clear();
        SOUNDS.clear();
        COMMAND_TREES.clear();
        SUGGESTIONS.clear();
    }

    public static List<String> chatFor(ServerPlayer player) {
        return List.copyOf(CHAT.getOrDefault(player.getUUID(), List.of()));
    }

    public static List<String> actionBarFor(ServerPlayer player) {
        return List.copyOf(ACTION_BAR.getOrDefault(player.getUUID(), List.of()));
    }

    public static List<ClientboundSoundPacket> soundsFor(ServerPlayer player) {
        return List.copyOf(SOUNDS.getOrDefault(player.getUUID(), List.of()));
    }

    public static ClientboundCommandsPacket lastCommandTreeFor(ServerPlayer player) {
        List<ClientboundCommandsPacket> trees = COMMAND_TREES.getOrDefault(player.getUUID(), List.of());
        return trees.isEmpty() ? null : trees.getLast();
    }

    public static List<String> lastSuggestionsFor(ServerPlayer player) {
        List<ClientboundCommandSuggestionsPacket> packets = SUGGESTIONS.getOrDefault(player.getUUID(), List.of());
        if (packets.isEmpty()) {
            return List.of();
        }
        return packets.getLast().toSuggestions().getList().stream()
                .map(Suggestion::getText)
                .toList();
    }

    public static int suggestionPacketCountFor(ServerPlayer player) {
        return SUGGESTIONS.getOrDefault(player.getUUID(), List.of()).size();
    }
}
