---
title: auction.yml
nav_order: 1
parent: Configuration
---

# auction.yml

The main configuration file. Controls language, listing rules, durations, deposit fees, and feature toggles.

## Language

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| `language` | string | `en` | Language code for messages. Supported: `en`, `es`, `nl`, `zh`. |

## Listing rules

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| `listing-max-duration` | integer | `72` | Maximum listing duration in hours. |
| `listing-fee` | string | `"0"` | Flat amount (e.g. `100`) or percentage (e.g. `5%`) charged when creating a listing. |
| `max-listings-per-player` | integer | `5` | Maximum active listings per player. Override per-player with permission groups via the API. |
| `auto-remove-expired` | boolean | `true` | Automatically expire and remove old listings. |
| `history-enabled` | boolean | `true` | Track and display transaction history. |
| `notification-sound` | string | `ENTITY_EXPERIENCE_ORB_PICKUP` | Sound played when a listing sells. Use Bukkit sound names. |

## GUI

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| `gui-title` | string | `"Auction House"` | Title shown on the browser GUI. |
| `holograms-enabled` | boolean | `false` | Enable hologram displays (requires Minecraft 1.19+). |

## Holograms

Requires Minecraft 1.19+ (TextDisplay entities). Holograms are configured under the top-level `holograms:` block.

See [Auction Holograms](../features/auction-holograms.md) for placement, listing, and safe removal.

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| `holograms.enabled` | boolean | `true` | Enable in-world auction hologram displays. |
| `holograms.update-interval-ticks` | long | `100` | Interval between hologram refreshes (20 ticks = 1 second). |
| `holograms.search-radius` | double | `2.5` | Horizontal radius used to re-attach existing holograms when placing a new one. |
| `holograms.height-offset` | double | `1.75` | Vertical offset applied above the targeted block when spawning. |
| `holograms.removal-radius` | double | `10.0` | Default radius searched by `/auctionhologram list`, `clear`, and `clearall`. |
| `holograms.max-removal-radius` | double | `64.0` | Hard cap on the radius a player may pass to those commands. |
| `holograms.allow-untagged-removal` | boolean | `true` | Allow the `--untagged` flag, which also matches other plugins' TextDisplays. Use with care. |
| `holograms.max-holograms` | int | `100` | Maximum number of tracked holograms; placement is denied beyond this. |

## Restrictions - item blacklist

Applied when creating listings and buy orders (including the sell menu and live auction queue). Holders of `ezauction.bypass.blacklist` are exempt.

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| `restrictions.blacklist.enabled` | boolean | `true` | Master toggle for the blacklist. |
| `restrictions.blacklist.materials` | list | admin-only items | Material names to block. `*` wildcards are supported (e.g. `*_SPAWN_EGG`). The default list covers bedrock, barrier, light, command/structure blocks, jigsaw, debug stick, knowledge book, spawner and reinforced deepslate. |
| `restrictions.blacklist.display-name-contains` | list | `[]` | Block items whose custom display name contains any fragment (case-insensitive). |

## Restrictions - price limits

Holders of `ezauction.bypass.pricelimits` are exempt. The per-item price is the total price divided by the stack size.

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| `restrictions.price-limits.enabled` | boolean | `false` | Master toggle for price limits. |
| `restrictions.price-limits.maximum-price` | double | `0.0` | Highest total price for one listing or order. `0` = no cap. |
| `restrictions.price-limits.items.<MATERIAL>.minimum` | double | `0.0` | Lowest allowed per-item price for that material. `0` = unbounded. |
| `restrictions.price-limits.items.<MATERIAL>.maximum` | double | `0.0` | Highest allowed per-item price for that material. `0` = unbounded. |

The existing `listings.minimum-price` still applies on top of these limits.

## Sales tax

A percentage withheld from the seller's payout when a sale completes (the money is removed from the economy). The buyer always pays the listed price. Sellers are told how much was deducted.

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| `sales-tax.enabled` | boolean | `false` | Master toggle for sales tax. |
| `sales-tax.percent` | double | `5.0` | Base tax percentage (0-100). |
| `sales-tax.apply-to.listings` | boolean | `true` | Tax completed listing purchases. |
| `sales-tax.apply-to.orders` | boolean | `true` | Tax fulfilled buy orders (paid by the fulfilling seller). |
| `sales-tax.apply-to.live-auctions` | boolean | `true` | Tax live auction payouts. |
| `sales-tax.tiers` | list | `[]` | Rank discounts as `"permission: percent"`, e.g. `"ezauction.tax.vip: 2.5"`. The lowest matching rate wins. |

`ezauction.tax.exempt` removes the tax entirely. Permissions are only evaluated for online sellers; offline sellers pay the base rate. Related messages live under `backend.restrictions` in `messages_*.yml`.

## Currency

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| `currency-type` | string | `vault` | Economy backend: `vault`, `xp`, or a custom provider. |

## Team auctions

Requires the [TeamsAPI](https://modrinth.com/plugin/teams-api) soft-dependency.

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| `team-auctions.enabled` | boolean | `true` | Master toggle for team-scoped listings. The GUI toggle button is hidden when TeamsAPI is absent. |

When enabled and TeamsAPI is present:
- A **Team Auctions** toggle appears in the browser GUI (configurable in `menu-layout_*.yml`).
- `/auction team` browses the team's listings.
- `/auction team sell` lists the held item as a team listing.

See [Team Auctions](../features/team-auctions.md) for the full feature guide.

## Live auctions - countdown

Controls the countdown timer displayed during live auctions. Requires the [EzCountdown](https://modrinth.com/plugin/ezcountdown) soft-dependency for non-chat displays.

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| `live-auctions.countdown.ezcountdown-enabled` | boolean | `false` | Use EzCountdown for rich countdown displays. Requires EzCountdown to be installed. When `false`, only chat reminders are sent. |
| `live-auctions.countdown.display-types` | list | `[ACTION_BAR]` | EzCountdown display types. Valid values: `ACTION_BAR`, `BOSS_BAR`, `CHAT`, `TITLE`, `SCOREBOARD`. |
| `live-auctions.countdown.format-message` | string | `"{formatted}"` | Countdown text format. `{formatted}` is replaced with the default HH:MM:SS string from EzCountdown. |
| `live-auctions.countdown.start-message` | string | `""` | Message shown when the countdown starts (blank = none). |
| `live-auctions.countdown.end-message` | string | `"Auction ended!"` | Message shown when the countdown reaches zero. |
| `live-auctions.countdown.duration-seconds` | integer | `60` | How long (seconds) each live auction runs. |
| `live-auctions.countdown.chat-reminder-interval-seconds` | integer | `0` | Send a chat reminder every N seconds. `0` = disabled. |
| `live-auctions.countdown.chat-reminder-at-seconds` | list | `[30, 10, 5]` | Send a chat reminder when this many seconds remain. Empty list = disabled. |

## Live auctions - bidding

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| `live-auctions.bidding.minimum-bid-increment-percent` | double | `5.0` | Minimum bid must be at least this % above the current bid. |
| `live-auctions.bidding.minimum-bid-increment-fixed` | double | `10.0` | Minimum bid must be at least this amount above the current bid. Both percent and fixed are evaluated; the higher result wins. |

## Live auctions - chat filter

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| `live-auctions.chat-filter-feature-enabled` | boolean | `false` | Enable the opt-in chat filter feature. When `true`, players can use `/bid mutechat on` to suppress non-auction chat while in a live auction session. |

## Claim expiry

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| `claim.expiry-days` | integer | `7` | Number of days a pending return item is held before it is considered expired. Shown in the item lore inside the Claim GUI. Minimum effective value is `1`. |

## Example minimal `auction.yml`

```yaml
language: en

listing-max-duration: 48
listing-fee: "2%"
max-listings-per-player: 3
auto-remove-expired: true
history-enabled: true
notification-sound: ENTITY_EXPERIENCE_ORB_PICKUP

gui-title: "Auction House"
holograms-enabled: false

currency-type: vault

team-auctions:
  enabled: true
```
