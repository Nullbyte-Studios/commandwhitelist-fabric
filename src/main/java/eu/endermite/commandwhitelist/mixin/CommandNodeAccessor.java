package eu.endermite.commandwhitelist.mixin;

import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(CommandNode.class)
public interface CommandNodeAccessor<S> {

    @Accessor(value = "children", remap = false)
    Map<String, CommandNode<S>> commandwhitelist$children();

    @Accessor(value = "literals", remap = false)
    Map<String, LiteralCommandNode<S>> commandwhitelist$literals();

    @Accessor(value = "arguments", remap = false)
    Map<String, ArgumentCommandNode<S, ?>> commandwhitelist$arguments();
}
