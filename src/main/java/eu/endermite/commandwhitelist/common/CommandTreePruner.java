package eu.endermite.commandwhitelist.common;

import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import eu.endermite.commandwhitelist.mixin.CommandNodeAccessor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Prunes disallowed top-level commands and blocked literal subcommands from a player's
 * outgoing Brigadier command tree.
 */
public final class CommandTreePruner {

    private CommandTreePruner() {
    }

    public static <S> void prune(
            RootCommandNode<S> root,
            Set<String> allowedCommands,
            Set<String> blockedSubCommands
    ) {
        List<String> toRemove = new ArrayList<>();
        for (CommandNode<S> child : root.getChildren()) {
            if (!allowedCommands.contains(child.getName().toLowerCase(Locale.ROOT))) {
                toRemove.add(child.getName());
            }
        }
        for (String name : toRemove) {
            removeChild(root, name);
        }

        for (String blockedSub : blockedSubCommands) {
            String trimmed = blockedSub.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String[] parts = trimmed.split("\\s+");
            if (parts.length < 2) {
                continue;
            }
            CommandNode<S> current = root;
            for (int i = 0; i < parts.length - 1; i++) {
                CommandNode<S> next = findChild(current, parts[i]);
                if (next == null) {
                    current = null;
                    break;
                }
                current = next;
            }
            if (current != null) {
                removeChild(current, parts[parts.length - 1]);
            }
        }
    }

    private static <S> CommandNode<S> findChild(CommandNode<S> parent, String name) {
        CommandNode<S> direct = parent.getChild(name);
        if (direct != null) {
            return direct;
        }
        if (parent.getRedirect() != null) {
            return parent.getRedirect().getChild(name);
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static <S> void removeChild(CommandNode<S> parent, String childName) {
        CommandNodeAccessor<S> accessor = (CommandNodeAccessor<S>) (Object) parent;
        accessor.commandwhitelist$children().remove(childName);
        accessor.commandwhitelist$literals().remove(childName);
        accessor.commandwhitelist$arguments().remove(childName);
    }
}
