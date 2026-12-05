# Changelog

## 2.13.1-fabric.1

Initial Fabric port of CommandWhitelist 2.13.1 for Minecraft `1.21.1`, `1.21.11`, and `26.3` (Stonecutter).

### Added

- Mixin-backed client command tree pruning (`CommandsMixin` + `CommandNodeAccessor`) for both root commands and blocked literal subcommand paths.
- Mixin-backed execution filtering (`ServerGamePacketListenerImplMixin`) for unsigned and signed chat commands while preserving `LastSeenMessages` chat signing integrity.
- Mixin-backed dynamic tab-completion suggestion filtering (`ServerCommonPacketListenerImplMixin`) across `ServerCommandSuggestionsProvider` (26.3+) and `ServerGamePacketListenerImpl` (1.21.1–1.21.11).
- MiniMessage formatting with safe `<command>` literal tag resolution, `CHAT` / `ACTIONBAR` / `CHAT_AND_ACTIONBAR` delivery, per-group `custom_command_denied_message`, and configurable denied-command sound via bundled `adventure-platform-fabric`.
- `fabric-permissions-api` integration preserving `commandwhitelist.admin`, `commandwhitelist.reload`, `commandwhitelist.bypass`, and `commandwhitelist.group.<group>` nodes.
- Gson configuration at `config/commandwhitelist.json` and Brigadier `/commandwhitelist` (`/cw`) `help`, `reload`, `add`, `remove`, and `dump` commands.
- JUnit 5 unit test suite (`1.21.1`, `1.21.11`, `26.3`) and Fabric GameTest integration suite (`1.21.11`, `26.3`).
