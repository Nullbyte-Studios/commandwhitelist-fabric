# CommandWhitelist (Fabric)

Unofficial Fabric port of [CommandWhitelist](https://github.com/YouHaveTrouble/CommandWhitelist) by **YouHaveTrouble** ([Modrinth](https://modrinth.com/plugin/commandwhitelist)).

Server-side mod that controls exactly which commands and subcommands players can see, tab-complete, and execute, with MiniMessage feedback and optional sound alerts. Vanilla clients can join without installing the mod.

## Supported Versions

- **Minecraft:** `1.21 – 1.21.1`, `1.21.11`, `26.3`
- **Loader:** Fabric (`>=0.20`)
- **Environment:** Server-side (`*` — works on dedicated servers and integrated singleplayer/LAN; not required on clients)

## Requirements

- [Fabric API](https://modrinth.com/mod/fabric-api) *(Required)*
- Bundled inside the mod jar: `fabric-permissions-api`, `adventure-platform-fabric`

## Features

- Lock commands behind group-based permissions (`commandwhitelist.group.<group>`)
- Filter the client command tree (`ClientboundCommandsPacket`) and dynamic tab-completion suggestions (`ClientboundCommandSuggestionsPacket`)
- Block execution of non-whitelisted commands and blacklisted subcommands at packet handling time
- Customize the "no such command" message with MiniMessage formatting, `<command>` placeholder, `CHAT` / `ACTIONBAR` / `CHAT_AND_ACTIONBAR` delivery, and per-group `custom_command_denied_message`
- Play a configurable sound when a command is denied

## Differences from the plugin

- No Velocity / Waterfall (BungeeCord) / ProtocolLib modules: this is a single Fabric server mod. Install it on each backend server.
- Only commands typed by players are filtered. Console, command blocks, functions and `/execute` run by other sources are not restricted.
- If `/cw reload` hits a broken `config/commandwhitelist.json`, the previous whitelist stays active and the error is logged.

## Commands

| Command | Permission | Description |
|---|---|---|
| `/commandwhitelist` / `/cw` / `/cw help` | — | Display available subcommands |
| `/cw reload` | `commandwhitelist.reload` (op) | Reload `config/commandwhitelist.json` and refresh online player command trees |
| `/cw add <group> <command>` | `commandwhitelist.admin` (op) | Add a command to a permission group |
| `/cw remove <group> <command>` | `commandwhitelist.admin` (op) | Remove a command from a permission group |
| `/cw dump` | `commandwhitelist.admin` (op) | Dump all registered server commands to `config/commandwhitelist-dump.json` |

## Permissions

| Permission | Default | Description |
|---|---|---|
| `commandwhitelist.admin` | op | Use `/cw add`, `/cw remove`, and `/cw dump` |
| `commandwhitelist.reload` | op | Use `/cw reload` |
| `commandwhitelist.bypass` | op | Bypass all command, subcommand, and tab-completion filtering |
| `commandwhitelist.group.<group>` | false | Grant access to the configured group's `commands` and apply its `subcommands` blacklist (`default` applies to all players) |

## Configuration (`config/commandwhitelist.json`)

Generated automatically at `config/commandwhitelist.json` on first startup with all upstream keys preserved in JSON format:

- `messages`: `prefix`, `command_denied` (supports `<command>`), `subcommand_denied`, `no_permission`, `no_such_subcommand`, `config_reloaded`, `added_to_whitelist`, `removed_from_whitelist`, `group_doesnt_exist`
- `message_type`: `CHAT`, `ACTIONBAR`, or `CHAT_AND_ACTIONBAR`
- `command_denied_sound`: `enabled`, `key`, `volume`, `pitch`
- `debug`: boolean debug logging toggle
- `groups.<id>`: `commands` (whitelist of root command names), `subcommands` (blacklist of space-separated subcommand prefixes), `custom_command_denied_message` (optional MiniMessage override for commands in that group)

## Building & Testing

Requires Java 25:

```bash
./gradlew build
./gradlew :1.21.11:runGameTest :26.3:runGameTest
```

Outputs are written to `versions/<mc>/build/libs/`.

## License

Released under the [GNU General Public License v2.0](LICENSE). Please report Fabric-port issues to this repository rather than the upstream plugin author.
