package eu.endermite.commandwhitelist.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.brigadier.tree.RootCommandNode;
import eu.endermite.commandwhitelist.CommandWhitelistMod;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Commands.class)
public abstract class CommandsMixin {

    @Inject(
            method = "sendCommands",
            at = @At(
                    value = "NEW",
                    target = "net/minecraft/network/protocol/game/ClientboundCommandsPacket"
            )
    )
    private void commandwhitelist$filterClientCommandTree(
            ServerPlayer player,
            CallbackInfo ci,
            @Local RootCommandNode<?> root
    ) {
        CommandWhitelistMod mod = CommandWhitelistMod.getInstance();
        if (mod != null) {
            mod.pruneCommandTree(player, root);
        }
    }
}
