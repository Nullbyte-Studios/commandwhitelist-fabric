package eu.endermite.commandwhitelist.common;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CommandUtilTest {

    @Test
    void extractsLowercaseOrRawCommandLabelWithOrWithoutLeadingSlash() {
        assertEquals("help", CommandUtil.getCommandLabel("/help"));
        assertEquals("HELP", CommandUtil.getCommandLabel("/HELP about"));
        assertEquals("spawn", CommandUtil.getCommandLabel("spawn"));
        assertEquals("", CommandUtil.getCommandLabel("   "));
    }

    @Test
    void cutsAndGetsLastArgumentConsistently() {
        assertEquals("help ", CommandUtil.cutLastArgument("help about"));
        assertEquals("about", CommandUtil.getLastArgument("help about"));
        assertEquals("", CommandUtil.cutLastArgument("help"));
        assertEquals("help", CommandUtil.getLastArgument("help"));
        assertEquals("cw add default ", CommandUtil.cutLastArgument("cw add default spawn"));
        assertEquals("spawn", CommandUtil.getLastArgument("cw add default spawn"));
    }

    @Test
    void filtersBlockedSubcommandSuggestionsWhenBufferMatchesPrefix() {
        List<String> filtered = CommandUtil.filterSuggestions(
                "/help ",
                List.of("about", "plugins", "commands"),
                List.of("help about", "warp secret")
        );
        assertEquals(List.of("plugins", "commands"), filtered);

        List<String> untouched = CommandUtil.filterSuggestions(
                "/warp ",
                List.of("spawn", "arena"),
                List.of("help about")
        );
        assertEquals(List.of("spawn", "arena"), untouched);
    }
}
