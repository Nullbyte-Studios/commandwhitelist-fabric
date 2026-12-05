package eu.endermite.commandwhitelist;

import me.lucko.fabric.api.permissions.v0.Permissions;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Centralizes Minecraft, Adventure-Platform-Fabric, and Permissions API differences across
 * Stonecutter target versions (1.21.1, 1.21.11, 26.3).
 */
public final class Compat {

    private Compat() {
    }

    /** Sends an Adventure component to a command source (player or console). */
    public static void send(CommandSourceStack source, Component component) {
        //? if >=1.21.11 {
        net.kyori.adventure.platform.modcommon.MinecraftServerAudiences.of(source.getServer())
                .audience(source)
                .sendMessage(component);
        //?} else
        /*net.kyori.adventure.platform.fabric.FabricServerAudiences.of(source.getServer())
                .audience(source)
                .sendMessage(component);*/
    }

    /** Sends an Adventure component to a player. */
    public static void send(ServerPlayer player, Component component) {
        send(player.createCommandSourceStack(), component);
    }

    /** Sends an Adventure action bar message to a player. */
    public static void sendActionBar(ServerPlayer player, Component component) {
        //? if >=1.21.11 {
        net.kyori.adventure.platform.modcommon.MinecraftServerAudiences.of(serverOf(player))
                .audience(player)
                .sendActionBar(component);
        //?} else
        /*net.kyori.adventure.platform.fabric.FabricServerAudiences.of(serverOf(player))
                .audience(player.createCommandSourceStack())
                .sendActionBar(component);*/
    }

    /** Plays a UI-channel sound to a player if the Adventure key is parseable. */
    public static boolean playUiSound(ServerPlayer player, String soundKey, float volume, float pitch) {
        if (soundKey == null || soundKey.isEmpty() || !Key.parseable(soundKey)) {
            return false;
        }
        //? if >=1.21.11 {
        Sound sound = Sound.sound(Key.key(soundKey), Sound.Source.UI, volume, pitch);
        net.kyori.adventure.platform.modcommon.MinecraftServerAudiences.of(serverOf(player))
                .audience(player)
                .playSound(sound);
        //?} else {
        /*Sound sound = Sound.sound(Key.key(soundKey), Sound.Source.MASTER, volume, pitch);
        net.kyori.adventure.platform.fabric.FabricServerAudiences.of(serverOf(player))
                .audience(player.createCommandSourceStack())
                .playSound(sound);*/
        //?}
        return true;
    }

    /** Returns the player's current {@link ServerLevel}. */
    public static ServerLevel level(ServerPlayer player) {
        //? if >=1.21.2 {
        return player.level();
        //?} else
        /*return player.serverLevel();*/
    }

    /** Returns the player's {@link MinecraftServer}. */
    public static MinecraftServer serverOf(ServerPlayer player) {
        return level(player).getServer();
    }

    /** Checks a permission node on a command source with op level 2 (gamemaster) fallback. */
    public static boolean checkOp(CommandSourceStack source, String node) {
        //? if >=1.21.11 {
        return Permissions.check(source, node, net.minecraft.server.permissions.PermissionLevel.GAMEMASTERS);
        //?} else
        /*return Permissions.check(source, node, 2);*/
    }

    /** Checks a permission node on a player with op level 2 (gamemaster) fallback. */
    public static boolean checkOp(ServerPlayer player, String node) {
        //? if >=1.21.11 {
        return Permissions.check(player, node, net.minecraft.server.permissions.PermissionLevel.GAMEMASTERS);
        //?} else
        /*return Permissions.check(player, node, 2);*/
    }

    /** Checks a permission node on a player with a boolean default fallback. */
    public static boolean check(ServerPlayer player, String node, boolean defaultValue) {
        return Permissions.check(player, node, defaultValue);
    }

    /** Extracts the request id from {@link ServerboundCommandSuggestionPacket}. */
    public static int suggestionId(ServerboundCommandSuggestionPacket packet) {
        //? if >=26.1 {
        return packet.id();
        //?} else
        /*return packet.getId();*/
    }

    /** Extracts the raw command buffer from {@link ServerboundCommandSuggestionPacket}. */
    public static String suggestionCommand(ServerboundCommandSuggestionPacket packet) {
        //? if >=26.1 {
        return packet.command();
        //?} else
        /*return packet.getCommand();*/
    }
}
