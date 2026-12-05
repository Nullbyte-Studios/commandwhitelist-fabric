package eu.endermite.commandwhitelist.mixin;

import com.mojang.brigadier.suggestion.Suggestions;
import eu.endermite.commandwhitelist.CommandWhitelistMod;
import eu.endermite.commandwhitelist.common.SuggestionBufferTracker;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundCommandSuggestionsPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class ServerCommonPacketListenerImplMixin {

    @ModifyVariable(
            method = "send(Lnet/minecraft/network/protocol/Packet;)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private Packet<?> commandwhitelist$filterSuggestionPacket(Packet<?> packet) {
        if (!((Object) this instanceof ServerGamePacketListenerImpl gameListener)) {
            return packet;
        }
        if (!(packet instanceof ClientboundCommandSuggestionsPacket suggestionsPacket)) {
            return packet;
        }
        CommandWhitelistMod mod = CommandWhitelistMod.getInstance();
        if (mod == null) {
            return packet;
        }
        String buffer = ((SuggestionBufferTracker) gameListener).commandwhitelist$takeSuggestionBuffer(suggestionsPacket.id());
        if (buffer == null) {
            return packet;
        }
        Suggestions original = suggestionsPacket.toSuggestions();
        Suggestions filtered = mod.filterSuggestions(gameListener.player, buffer, original);
        if (filtered.getList().size() == original.getList().size()) {
            return packet;
        }
        return new ClientboundCommandSuggestionsPacket(suggestionsPacket.id(), filtered);
    }
}
