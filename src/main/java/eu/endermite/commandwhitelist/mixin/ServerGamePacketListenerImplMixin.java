package eu.endermite.commandwhitelist.mixin;

import eu.endermite.commandwhitelist.CommandWhitelistMod;
import eu.endermite.commandwhitelist.Compat;
import eu.endermite.commandwhitelist.common.SuggestionBufferTracker;
import net.minecraft.network.chat.LastSeenMessages;
import net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket;
import net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin implements SuggestionBufferTracker {

    @Shadow
    public ServerPlayer player;

    @Unique
    private final Map<Integer, String> commandwhitelist$suggestionBuffers =
            Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, false) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Integer, String> eldest) {
                    return size() > 32;
                }
            });

    @Override
    public void commandwhitelist$recordSuggestionBuffer(int id, String command) {
        commandwhitelist$suggestionBuffers.put(id, command);
    }

    @Override
    public String commandwhitelist$takeSuggestionBuffer(int id) {
        return commandwhitelist$suggestionBuffers.remove(id);
    }

    @Inject(method = "performUnsignedChatCommand", at = @At("HEAD"), cancellable = true)
    private void commandwhitelist$filterUnsignedCommand(String command, CallbackInfo ci) {
        CommandWhitelistMod mod = CommandWhitelistMod.getInstance();
        if (mod != null && !mod.allowPlayerCommand(this.player, command)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "performSignedChatCommand",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/commands/Commands;performCommand(Lcom/mojang/brigadier/ParseResults;Ljava/lang/String;)V"
            ),
            cancellable = true
    )
    private void commandwhitelist$filterSignedCommand(
            ServerboundChatCommandSignedPacket packet,
            LastSeenMessages lastSeenMessages,
            CallbackInfo ci
    ) {
        CommandWhitelistMod mod = CommandWhitelistMod.getInstance();
        if (mod != null && !mod.allowPlayerCommand(this.player, packet.command())) {
            ci.cancel();
        }
    }

    @Inject(method = "handleCustomCommandSuggestions", at = @At("HEAD"))
    private void commandwhitelist$trackSuggestionBuffer(ServerboundCommandSuggestionPacket packet, CallbackInfo ci) {
        commandwhitelist$recordSuggestionBuffer(Compat.suggestionId(packet), Compat.suggestionCommand(packet));
    }
}
