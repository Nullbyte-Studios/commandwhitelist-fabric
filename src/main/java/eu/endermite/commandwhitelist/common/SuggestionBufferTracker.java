package eu.endermite.commandwhitelist.common;

/**
 * Tracks pending tab-completion request buffers keyed by packet id on a player connection.
 */
public interface SuggestionBufferTracker {
    void commandwhitelist$recordSuggestionBuffer(int id, String command);

    String commandwhitelist$takeSuggestionBuffer(int id);
}
