# JustEnoughHypixel Discord Bot

Small Rust bot for account linking and admin lookup. Uses [Poise](https://github.com/serenity-rs/poise) 0.7.1 on top of [Serenity](https://github.com/serenity-rs/serenity) 0.12.5 with `rustls`, plus `rusqlite` with a bundled SQLite so there is no Node.js or system library dependency.

## Commands

- `/discord link` - generate a 2-minute verification code (only in `LINK_CHANNEL_ID`)
- `/howtoverify` - post the verification guide embed in the current channel
- `/discordsearch ign:<name>` - [admin] find the Discord account linked to an IGN
- `/isverified identifier:<id-or-ign>` - [admin] show verification status
- `/historydc id:<discord-id>` - [admin] show Minecraft link history for a Discord account
- `/historymc ign:<name>` - [admin] show Discord link history for a Minecraft account

A background task polls the `discord_links` table every 5 seconds and syncs the Discord nickname of verified members to their Minecraft IGN.

## Database tables

The bot reads and writes the same SQLite file as the Java server:

- `discord_codes(code, discord_id, used, used_by, used_at, created_at)`
- `discord_links(discord_id, minecraft_uuid, minecraft_ign, minecraft_name_lower, is_verified, linked_at, last_verified, unlinked_at, nickname_synced_at)`
- `discord_link_history(id, discord_id, minecraft_ign, linked_at, status)`

The Java side (`discord-sync` plugin) handles `/discord link`, `/link`, `/unlink` in game against the same tables.

## Build

Built automatically on GitHub Actions (`windows-latest`) and attached to the rolling `nightly` release as `jeh-discord-bot.exe`.

```powershell
cargo build --release --manifest-path discord-bot/Cargo.toml
```
