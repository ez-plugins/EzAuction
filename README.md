# EzAuction

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Build](https://github.com/ez-plugins/ezauction/actions/workflows/ci.yml/badge.svg)](https://github.com/ez-plugins/ezauction/actions/workflows/ci.yml)
[![codecov](https://codecov.io/gh/ez-plugins/ezauction/graph/badge.svg)](https://codecov.io/gh/ez-plugins/ezauction)
[![Java](https://img.shields.io/badge/java-21%2B-blue)](https://adoptium.net/)

**EzAuction** is a GUI auction house plugin for Paper, Purpur and Spigot servers (Minecraft 1.21 to 26.4), with buy orders, live and timed auctions, and an event API.

## Features

- **Auction house** - searchable, sortable browser with categories, partial buying, shulker previews and price history.
- **Buy orders** - players reserve money for items they want; anyone holding them can deliver.
- **Live and timed auctions** - chat-broadcast bidding with `/bid`, or longer bidding with `/auction timed`.
- **Player extras** - watchlist, gifting, relisting, featured listings, seller stats and leaderboard.
- **Economy controls** - item blacklist, price limits, deposits and sales tax.
- **Server tools** - history, audit log, staff inspect, holograms, Discord notifications, PlaceholderAPI.
- **Storage and languages** - YAML or MySQL; English, Dutch, Spanish and Chinese.
- **Optional integrations** - [TeamsAPI](https://modrinth.com/plugin/teams-api) team auctions, [EzShops](https://modrinth.com/plugin/ezshops) price hints, [EzCountdown](https://modrinth.com/plugin/ezcountdown) countdowns.

Folia support is experimental and holograms are disabled there.

## Requirements

- Java 21 or higher
- Paper, Purpur or Spigot 1.21+
- [Vault](https://www.spigotmc.org/resources/vault.34315/) and an economy plugin, such as [EzEconomy](https://modrinth.com/plugin/ezeconomy)

## Installation

1. Download the latest JAR from the [releases page](https://github.com/ez-plugins/ezauction/releases).
2. Put it in your server's `plugins/` folder and restart.
3. Edit the files in `plugins/EzAuction/` if needed.

## Commands

| Command | Purpose |
|---------|---------|
| `/auction` (`/ah`) | Open the auction house |
| `/auction sell [price] [duration]` | Sell the held item |
| `/order`, `/orders` | Create and browse buy orders |
| `/liveauction`, `/bid <amount>` | Live auctions |
| `/auctionhistory` | Your transaction history |

See every [command](https://ez-plugins.github.io/EzAuction/reference/commands) and [permission](https://ez-plugins.github.io/EzAuction/reference/permissions).

## Documentation

- [Getting started](https://ez-plugins.github.io/EzAuction/getting-started)
- [Features](https://ez-plugins.github.io/EzAuction/features)
- [Configuration](https://ez-plugins.github.io/EzAuction/configuration)
- [Integrations](https://ez-plugins.github.io/EzAuction/integrations)
- [Developer API and events](https://ez-plugins.github.io/EzAuction/reference/api)
- [Changelog](CHANGELOG.md)

## Building

```bash
mvn verify
```

Contributions are welcome; see [CONTRIBUTING.md](CONTRIBUTING.md).

## Support

Ask on the [EzPlugins Discord](https://discord.gg/yWP95XfmBS) or open a [GitHub issue](https://github.com/ez-plugins/EzAuction/issues).

## License

[MIT](LICENSE). Copyright (c) 2026 Gyvex (63536625).
