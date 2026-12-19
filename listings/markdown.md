**EzAuction** is a complete, GUI-driven auction house plugin for Paper, Spigot, Purpur, and Bukkit Minecraft servers. Players list items for timed sale, create reserve-balance buy orders, and compete in real-time live broadcast auctions - all through smooth, paginated menus backed by Vault economy, MySQL or YAML persistence, PlaceholderAPI support, and optional Discord webhook notifications.

Whether you run survival, skyblock, SMP, or factions, EzAuction handles your server economy: timed listings, offline-safe item returns, enchantment-aware search, live auction sessions with one-click bidding, and team-scoped auctions via [TeamsAPI](https://modrinth.com/plugin/teams-api).

| | |
|---|---|
| **Platforms** | Paper, Purpur, Spigot · Minecraft 1.21 to 26.4 |
| **Java** | 21+ |
| **Storage** | YAML (built-in) · MySQL |
| **Languages** | English · Dutch · Spanish · Chinese |
| **Dependencies** | Vault + any economy plugin |

> **Requires Vault and a compatible economy plugin to process currency.** New to this? Pair EzAuction with **[EzEconomy](https://modrinth.com/plugin/ezeconomy)** (modern Vault economy) and **[EzShops](https://modrinth.com/plugin/ezshops)** (dynamic shops and price overlays) for a complete, matching server economy - see [More from EzPlugins](#more-from-ezplugins).

## What's New - v2.5.0

![EzAuction: price history, categories, timed bidding and more](https://i.ibb.co/4ww7g2xW/banner.png)

- **Price history** - Listings show the per-item price, the recent average and how far a price is from it. `/auction price [item]` looks up any item.
- **Browser categories** - Filter the Auction House by blocks, tools, food, books, potions or other.
- **Watchlist** - Get notified when an item you watch is listed or sold, including on login.
- **Timed bidding auctions** - `/auction timed` lists items for a set time with escrowed bids and anti-snipe protection.
- **Partial buying** - Buy part of a stacked listing; the rest stays on sale.
- **Featured listings** - Pin a listing to the top of the browser for a fee.
- **Gifting, relist, seller stats, leaderboard, staff inspect and an audit log**, plus experimental Folia support and Bedrock-friendly menus.

![Price history hints](https://i.ibb.co/rVCvy5f/price-hints.png)

![Browser categories](https://i.ibb.co/zWX8bBQf/browser-categories.png)

![Timed bidding auctions](https://i.ibb.co/zT1QkXMw/timed-auctions.png)

## What's New - v2.4.0

### Economy Controls
Keep your economy healthy with three new tools, all configured in `auction.yml` and ready to use out of the box.

- **Item blacklist** - Block materials (with `*` wildcards such as `*_SPAWN_EGG`) or custom display names from being listed or requested. Applies to `/auction sell`, the sell menu, buy orders and the live auction queue. Enabled by default with a list of admin-only items (bedrock, barrier, command blocks, structure blocks, spawners, …). Staff can bypass it with `ezauction.bypass.blacklist`.
- **Price limits** - Cap the maximum price of a listing or order and set a minimum/maximum **per-item** price for individual materials (for example, keep diamonds between 5 and 500 each). Stops price dumping and alt-account money transfers. Off by default; bypass with `ezauction.bypass.pricelimits`.
- **Sales tax** - Withhold a percentage of the seller's payout on listings, buy orders and live auctions: a built-in money sink for your economy. Buyers always pay the listed price and sellers see exactly how much was deducted. Add rank discounts with permission tiers (for example `ezauction.tax.vip: 2.5`) or exempt players entirely with `ezauction.tax.exempt`. Off by default.
- All new messages are translated into English, Dutch, Spanish and Chinese.

<details>
<summary>Economy Controls configuration</summary>

```yml
# auction.yml
restrictions:
  blacklist:
    enabled: true
    materials: [BEDROCK, BARRIER, COMMAND_BLOCK, "*_SPAWN_EGG"]
    display-name-contains: ["[Event]"]
  price-limits:
    enabled: true
    maximum-price: 1000000
    items:
      DIAMOND:
        minimum: 5.0
        maximum: 500.0
sales-tax:
  enabled: true
  percent: 5.0
  apply-to:
    listings: true
    orders: true
    live-auctions: true
  tiers:
    - "ezauction.tax.vip: 2.5"
```

**Upgrading:** existing configs keep working. Without the new sections the blacklist is on (admin-only items), while price limits and sales tax stay off. Copy the sections above into your `auction.yml` and run `/auction reload` to customise them.
</details>

### Also since v2.3.1
- **Folia groundwork** - All scheduler calls now go through a Folia-aware compatibility layer (see v2.5.0 for experimental Folia support).
- **Minecraft 26.4 support** - Built against Paper 26.4 while still running on Paper 1.21+.
- **Security fix** - Players could drag items out of the Buy Orders overview. This is fixed; update if you run 2.3.1 or older.
- **Hologram fixes** - Holograms are now tagged correctly, re-attach after restarts and can be removed with `/auctionhologram clear`, with a safer two-step `--untagged` confirmation.
- **Live auction escrow safety** - If the economy plugin fails to credit a seller when a live auction ends, the winner is refunded and the item is returned to the seller.

### Highlights from v2.3.0

- **Live auction seller management** - Players with `ezauction.auction.live.sell` can now queue items directly from the Live Auction browser (sell button in the GUI) or via `/liveauction sell`. On enqueue, a chat message confirms the queue position. `/liveauction cancel` removes the entry and refunds the deposit; a cancel button also appears in the GUI while the player has a queued entry. Admins with `ezauction.auction.live.admin` can force-cancel any active auction with `/liveauction cancel <id>`.
- **`/bid` command** (alias `/livebid`) - Dedicated command for live auction interactions: place bids (`/bid <amount>`), view session status, and manage per-player countdown preferences. Bids can also be placed by clicking the suggestion in the live auction chat message.
- **Per-player notification preferences** - Toggle countdowns with `/bid notify [on|off]` and select display type with `/bid notify display <types…>`. Preferences persist across restarts in `live-preferences.yml` (or a MySQL table).
- **[EzCountdown](https://modrinth.com/plugin/ezcountdown) integration** (optional soft-dependency) - Display live auction countdowns via `ACTION_BAR`, `BOSS_BAR`, `TITLE`, `SCOREBOARD`, or `CHAT`.
- **Clickable bid messages & item hover previews** - The bid announcement in chat links directly to `/bid <next-minimum>`; hovering the item name shows enchantments, potion effects, and shulker box contents on hover.
- **Five new Bukkit events** - `LiveAuctionStartedEvent` (cancellable), `LiveAuctionBidPlacedEvent` (cancellable), `LiveAuctionEndedEvent`, `LiveAuctionPlayerJoinedEvent`, `LiveAuctionPlayerLeftEvent`.
- **Live Auctions shortcut in Auction House** - A quick-access beacon button (slot 47) in the main `/auction` browser opens the Live Auction picker directly, without having to type `/liveauction`.

![Live Auction Queue GUI: browse, join, and manage live auctions](https://i.ibb.co/3mgZ7nKC/image.png)

![Clickable bid messages in chat with auto-fill bid link](https://i.ibb.co/8LjtSrdM/image.png)

![Shulker box contents shown on hover in live auction chat](https://i.ibb.co/3mDfTnKc/image.png)

### Fixes & Other Additions

- **Claim GUI** - `/auction claim` and the Claims button in the browser now open a 54-slot GUI showing each pending return item with its expiry date displayed in the item lore. A single **Claim All** button collects everything at once; a **Back** button returns to the auction browser.
- **Configurable claim expiry** - Set `claim.expiry-days` in `auction.yml` (default `7`) to control how many days pending return items are held before expiry is shown in the Claim GUI.
- **First-bid minimum fix** - The opening bid on a live auction now only requires the starting price; the increment is applied to subsequent bids only. Sending an empty `/bid` response automatically places the minimum bid.

## Why Use EzAuction?

![Auction House browser: paginated, searchable listings with price overlays](https://i.ibb.co/ks3WjqQ2/ez-auction-auction-house.png)

- **Menu-first trading** - Paginated browsers, sell/order editors, and confirmation popups keep every transaction guided and click-friendly.
- **Listings + buy orders** - Run timed sales, reserve balance for buy requests, and fulfill either side straight from the GUI or command flow.

![Buy orders GUI](https://i.ibb.co/27hNgZgx/ez-auction-buy-orders.png)

![Listing editor with price and quantity controls](https://i.ibb.co/KxyrpHQk/ez-auction-listing.png)

- **Team auctions** - [TeamsAPI](https://modrinth.com/plugin/teams-api) integration lets team members co-list and co-claim auctions, perfect for faction and skyblock economies.

![Team Auction GUI](https://i.ibb.co/vCYzR3R6/image.png)

- **Async persistence & fallbacks** - Listings and history write through dedicated executors, automatically falling back to YAML storage if MySQL is unreachable.
- **Offline-safe returns** - Expired or undeliverable items go to a claimable stash with login reminders and `/auction claim` recovery.
- **Rank-aware limits** - Plug in a custom `AuctionListingLimitResolver` service to scale slot caps with ranks, islands, or progression data.
- **Smart value overlays** - Surface configured price hints or pipe in [EzShops](https://modrinth.com/plugin/ezshops) buy/sell estimates directly into menu lore.
- **Economy controls** - Item blacklist, price limits and sales tax keep your server economy balanced (new in 2.4.0).

![EzShops price overlay in listing lore](https://i.ibb.co/fzcXWVjq/ez-auction-shop-pricing.png)

## Feature Highlights
- **Configurable menus & translations** - Override browser/confirm layouts, filler glass, and button text across the bundled English, Dutch, Spanish, and Chinese menu files.
- **Flexible storage** - Start on lightweight YAML or flip to production-ready MySQL with connection pooling, SSL flags, and table prefixes.
- **Asynchronous history** - Background save queues batch player history writes to keep gameplay responsive, even during heavy auction traffic.
- **Player protections** - Deposit refunds, balance checks, expiry sweeps, and inventory-aware delivery prevent dupes and lost currency.
- **PlaceholderAPI support** - Drop `%ezauction_*%` placeholders into scoreboards, holograms, or chat to surface active listings, orders, limits, and pending returns.
- **Integration-ready API** - Register Bukkit services to override listing caps or provide custom value providers without forking the plugin.
- **Enchant-aware search** - Search `sharpness v`, `fortune 3`, or `minecraft:looting` to find listings and buy orders carrying exact enchantment stacks - supports roman numerals, numeric levels, namespaced keys, and underscore/space variants.
- **Shulker box previews** - Buyers can inspect shulker contents directly from the auction browser before purchasing.

![Shulker box contents preview in the auction browser](https://i.ibb.co/5xS8T77Q/image.png)

## Discord Integration
- **Standalone webhook** - Post colour-coded embed notifications to any Discord channel by pasting a webhook URL into `discord.yml`. No DiscordSRV or bot setup required.
- **DiscordSRV support** - Optionally route notifications through an existing DiscordSRV installation with optional account-linking and role-gating per event.
- **Four event types** - Receive a message whenever an auction is listed, sold, bid on, or cancelled, each styled with its own accent colour (green / blue / yellow / red).
- **Live admin commands** - Configure, enable, disable, and test the webhook in-game with `/auctiondiscord webhook` - changes take effect instantly without a restart.
- **Async & non-blocking** - All HTTP calls run on a background thread; a failed delivery is logged at WARNING level and never interrupts gameplay.

<details>
<summary>Discord Webhook Quick Setup</summary>

1. Open the target Discord channel → **Edit Channel** → **Integrations** → **Webhooks** → **New Webhook** → **Copy Webhook URL**.
2. In-game or via console, run:
   ```
   /auctiondiscord webhook set url https://discord.com/api/webhooks/YOUR_ID/YOUR_TOKEN
   ```
3. Verify with `/auctiondiscord webhook test` - a test embed will appear in your channel immediately.

```yml
# discord.yml - webhook section
webhook:
  enabled: true
  url: "https://discord.com/api/webhooks/123456789/YOURTOKEN"
  username: "EzAuction"
  use-embeds: true
  events:
    auction_start: true
    auction_end: true
    auction_bid: true
    auction_cancel: true
```

For the full DiscordSRV integration guide and all options, see the [Discord integration docs](https://ez-plugins.github.io/ezauction/integrations/discord/).
</details>

## Hologram Features
- **Auction holograms** - Place interactive holograms in the world to display live auction stats, top listings, or buy order summaries. Supports click/touch interaction for quick info and future actions.
- **Performance optimized** - Configurable max hologram count and batch update options ensure smooth gameplay even with many holograms active.
- **Permission and proximity controls** - Optionally restrict hologram visibility and interaction by permission node or player proximity (distance).
- **Configurable types** - Choose which auction stats or listings to display via hologram type selection.

<details>
<summary>Hologram Configuration</summary>

```yml
holograms:
  enabled: true
  update-interval-ticks: 100
  search-radius: 2.5
  height-offset: 1.75
  max-holograms: 100
  batch-update: true
  require-permission: false # Set true to require a permission node
  view-permission: ezauction.hologram.view # Permission node for viewing/interacting
  proximity-limit: false # Set true to restrict by distance
  proximity-distance: 32.0 # Max distance for interaction
```
</details>

## Quick Start
1. Upload `EzAuction.jar`, restart your Paper or Purpur server, and confirm Vault plus an economy plugin are active.
2. Edit `plugins/EzAuction/auction.yml` for pricing rules, durations, and GUI slots, adjust `auction-storage.yml` for YAML/MySQL persistence, and update `auction-values.yml` or `messages/menu-interactions_*.yml` as needed.
3. Choose between YAML or MySQL storage, then grant players `ezauction.auction` (and optional sell/order/history nodes) so they can browse and trade.
4. Encourage `/auction history` so buyers and sellers can audit their latest activity right from chat.

## Live Auctions

![Live Auction Queue GUI: browse, join, or queue your own item](https://i.ibb.co/3mgZ7nKC/image.png)

- **Queue the spotlight listings** - Flip `live-auctions.enabled` on (and `queue-enabled` if you want a rolling lineup) so fresh sales are staged for broadcast and visible through `/liveauction`.
- **Sell from the GUI** - The Live Auction browser shows a sell button for players with `ezauction.auction.live.sell`. One click opens the sell menu pre-configured for the live queue - no command needed.
- **Queue position feedback** - After queuing an item, the seller receives a chat confirmation with their position number. If the queue is disabled, the auction starts immediately and a different confirmation is shown.
- **Cancel anytime** - A cancel button appears in the GUI while the player has a queued entry; clicking it (or running `/liveauction cancel`) dequeues the item and refunds the deposit.
- **Admin force-cancel** - OPs and players with `ezauction.auction.live.admin` can stop an active auction immediately via `/liveauction cancel <auction-id>`. All bids are refunded and the item is returned to the seller.
- **`/bid` command** - Bidders place bids with `/bid <amount>` or by clicking the clickable suggestion in chat. `/bid notify` and `/bid notify display` manage per-player countdown preferences.
- **Hype them in chat** - Keep `display-in-chat` enabled to broadcast live listings every `announcement-interval-ticks` ticks with clickable bid links and hover previews on the item name.

![Live auction chat messages with clickable bid links](https://i.ibb.co/8LjtSrdM/image.png)

![Item hover preview showing enchantments and shulker contents](https://i.ibb.co/3mDfTnKc/image.png)

- **Curate from the live menu** - The Live Auctions GUI shows queue position, seller names, price summaries, and highlights your own entry with a badge and enchant glow.

## Commands & Permissions
| Command | Description | Permission |
|---------|-------------|------------|
| `/auction` | Open the auction browser, claim items, and cancel listings. | ezauction.auction |
| `/auction sell <price> [duration]` | List the held item instantly or open the sell GUI. | ezauction.auction.sell |
| `/auction order <price> <amount> [duration]` | Create a buy order with reserved funds. | ezauction.auction.order |
| `/auction cancel [id]` | Review and cancel active listings or buy orders. | ezauction.auction |
| `/auction history [buy/sell]` | Show the latest transactions for each category. | ezauction.auction.history |
| `/auction live` | Preview upcoming live auction broadcasts and refresh the queue. | ezauction.auction.live |
| `/liveauction` | Open the live auction viewer. | ezauction.live |
| `/liveauction sell` | Queue the held item for the live auction. | ezauction.auction.live.sell |
| `/liveauction cancel` | Cancel your own queued live auction entry and receive a deposit refund. | ezauction.auction.live.sell |
| `/liveauction cancel <id>` | Force-cancel an active live auction by ID. Refunds all bidders and returns the item. (Admin) | ezauction.auction.live.admin |
| `/bid [amount]` | Place a bid or view session status in an active live auction. | ezauction.bid |
| `/auction claim` | Withdraw stored return items. | ezauction.auction |
| `/auction search <query>` | Open the auction browser filtered by item name, enchantment, or keyword. | ezauction.auction.search |
| `/auctionhologram <type>` | Place a hologram showing the selected auction stats. | ezauction.hologram |
| `/auctionhologram list [radius] [--untagged]` | List nearby auction holograms. | ezauction.hologram |
| `/auctionhologram clear [radius]` | Remove the closest EzAuction hologram immediately. | ezauction.hologram |
| `/auctionhologram clear [radius] --untagged` | Remove the closest **untagged** TextDisplay (may be another plugin's). Requires a second run within 15s to confirm. | ezauction.hologram |
| `/auctionhologram clearall [radius] [--untagged]` | Remove all nearby holograms (requires confirmation). | ezauction.hologram |

## Setup Guide

<details>
<summary>Installation & Configuration</summary>

**Need more details?** See the [full documentation](https://ez-plugins.github.io/ezauction/) for all YAML, MySQL, menu, and advanced settings options.

### Requirements
| Requirement | Notes |
|-------------|-------|
| Java 21+ | Matches the Paper 1.21+ API target used by EzAuction. |
| Paper / Purpur / Spigot 1.21+ | Tested on Paper 1.21.1 and 26.4 and Spigot 1.21.1. |
| Vault | Provides the economy bridge for deposits, buy orders, and payouts. |
| Economy plugin (recommended: [EzEconomy](https://modrinth.com/plugin/ezeconomy)) | A Vault-compatible provider is required. EzEconomy is recommended for best compatibility and modern features. |
| Optional: [EzShops](https://modrinth.com/plugin/ezshops) | Unlock live value overlays via `values.mode = ezshops-buy` or `ezshops-sell`. |
| Optional: Custom limit resolver | Expose `AuctionListingLimitResolver` as a Bukkit service to scale listing caps. |
| Optional: Menu localisation overrides | Duplicate the bundled `_nl`, `_es`, or `_zh` menu files to keep translations in sync with your branding. |

### Configuration Overview
- **Storage selection** - Toggle `storage.type` between `yaml` and `mysql`; MySQL connections support SSL flags and pool tuning.
- **Menus** - `menu.browser` and `menu.confirm` control inventory sizes, filler panes, and navigation slots across all language variants.
- **Sell & order editors** - Configure default price suggestions and click adjustments for both listing and buy-order editors.
- **Listing rules** - Clamp durations, enforce minimum pricing, schedule custom duration options, and reserve refundable deposits, with automatic executor-based expiry sweeps.
- **Menu interactions** - Tweak click increments, confirmation buttons, and chat prompts through `messages/menu-interactions_*.yml` per locale.
- **Live auctions** - Manage `live-auctions.enabled`, `queue-enabled`, `display-in-chat`, and `announcement-interval-ticks` to stage listings for announcements or GUI previews.
- **Value display** - Display configured material prices or EzShops-sourced estimates, templated through `values.format`.

### Optional Integrations
- Expose a custom `AuctionListingLimitResolver` service to scale listing caps with ranks, islands, or other progression data.
- Install EzShops so the auction browser can display buy or sell prices directly in listing lore when configured.
- Install PlaceholderAPI to unlock `%ezauction_*%` placeholders for leaderboards, scoreboards, or Discord relays.

### Network Setup (Bungee/Velocity)
1. Switch `storage.type` to `mysql` and point each Paper/Purpur backend to the same credentials so listings, buy orders, and returns are stored centrally. The bundled MySQL driver implements `DistributedAuctionListingStorage` so inserts and claims remain atomic across servers.
2. Drop the same `EzAuction.jar` on every gameplay server behind your proxy, then copy a single set of tuned configs (`auction.yml`, `auction-storage.yml`, `messages/*.yml`) to keep menus, limits, and language consistent network-wide.
3. Restart each backend (avoid /reload) after editing the configs so every instance warms its cache from MySQL before players join. The manager only serves listings once storage is marked ready.
4. If a lobby should not show auctions, leave EzAuction off that node or point it at a different `table-prefix` so it maintains a separate pool.
5. Confirm every server shares the same Vault economy provider or synchronised balance backend. Currency withdrawals happen locally, so mismatched economy data across nodes can desync deposits and reserved funds.
</details>

<details>
<summary>Bundled menu translations</summary>

- EzAuction ships with `menu-layout_*.yml` and `menu-interactions_*.yml` bundles for English, Dutch, Spanish, and Chinese (`_en`, `_nl`, `_es`, `_zh`).
- Copy any bundle to another locale tag (for example `_de`) to introduce custom language support without touching code.
- Keep button text consistent across languages so navigation slots and confirmation buttons remain aligned with the GUI configuration.
</details>

<details>
<summary>Custom listing limit resolver example</summary>

```java
package com.example.auctionlimits;

import com.skyblockexp.ezauction.api.AuctionListingLimitResolver;
import org.bukkit.Bukkit;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

public final class AuctionLimitPlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        saveDefaultConfig();

        AuctionListingLimitResolver resolver = (sellerId, baseLimit) -> {
            int bonus = getConfig().getInt("extra-slots." + sellerId.toString(), 0);
            return Math.max(0, baseLimit + bonus);
        };

        Bukkit.getServicesManager().register(
                AuctionListingLimitResolver.class,
                resolver,
                this,
                ServicePriority.Normal
        );
    }

    @Override
    public void onDisable() {
        Bukkit.getServicesManager().unregisterAll(this);
    }
}
```

```yml
name: AuctionLimitPlugin
version: 1.0.0
main: com.example.auctionlimits.AuctionLimitPlugin
loadbefore: [EzAuction]
```

```yml
# plugins/AuctionLimitPlugin/config.yml
extra-slots:
  123e4567-e89b-12d3-a456-426614174000: 2
  2a2f4982-0c7a-4f13-86a1-4f85c4a94cf7: 4
```

This companion plugin registers before EzAuction enables and adds any configured bonus slots per player UUID on top of EzAuction's base limit. Update the UUID keys or compute the bonus however you like to reflect your network's progression rules.
</details>

<details>
<summary>Configuration at a Glance</summary>

#### auction.yml
```yml
storage:
  type: yaml # or mysql
  mysql:
    host: localhost
    port: 3306
    database: skyblock
    username: root
    password: secret
    use-ssl: true
    table-prefix: ezauction_
    pool:
      maximum-pool-size: 10
      minimum-idle: 2
      connection-timeout-millis: 10000
      idle-timeout-millis: 600000
      max-lifetime-millis: 1800000
menu:
  browser:
    title: "&2Auction House &7({page}/{total_pages})"
    size: 54
    filler:
      material: GRAY_STAINED_GLASS_PANE
      display-name: "&8 "
    navigation:
      previous-slot: 45
      close-slot: 49
      next-slot: 53
    empty-listing-slot: 22
  confirm:
    title: "&2Confirm Purchase"
    size: 27
    filler:
      material: GRAY_STAINED_GLASS_PANE
      display-name: "&8 "
    confirm-slot: 11
    listing-slot: 13
    cancel-slot: 15
listings:
  default-duration-hours: 24
  max-duration-hours: 72
  minimum-price: 10.0
  listing-deposit-percent: 5.0
  max-listings-per-player: 3
live-auctions:
  enabled: false
  queue-enabled: true
  display-in-chat: true
  announcement-interval-ticks: 200
values:
  enabled: false
  format: "&7Value: &6{value}"
  materials:
    diamond: 2500.0
```

#### auction-storage.yml
```yml
type: yaml # or mysql
mysql:
  host: localhost
  port: 3306
  database: skyblock
  username: root
  password: secret
  use-ssl: true
  table-prefix: ezauction_
  pool:
    maximum-pool-size: 10
    minimum-idle: 2
    connection-timeout-millis: 10000
    idle-timeout-millis: 600000
    max-lifetime-millis: 1800000
```

#### auction-values.yml
```yml
enabled: false
mode: configured # or ezshops-buy / ezshops-sell
format: "&7Value: &6{value}"
materials:
  diamond: 2500.0
```
</details>

## More from EzPlugins

EzAuction works with any Vault economy, but it is built to shine next to its sibling plugins:

- **[EzEconomy](https://modrinth.com/plugin/ezeconomy)** - A modern Vault economy provider. Recommended for best compatibility with EzAuction deposits, escrow, buy orders and sales tax.
- **[EzShops](https://modrinth.com/plugin/ezshops)** - Dynamic shop menus, sign trading and player shops. Install it next to EzAuction to show live shop buy/sell prices in listing lore (`values.mode: ezshops-buy` or `ezshops-sell`) so players price items fairly.
- **[TeamsAPI](https://modrinth.com/plugin/teams-api)** - Unlocks team-scoped auctions for faction and skyblock servers.
- **[EzCountdown](https://modrinth.com/plugin/ezcountdown)** - Adds action bar, boss bar and title countdowns to live auctions.

Running one of them already? The others plug in with zero extra configuration.

## Support & Links
- **Discord:** [Join the EzPlugins server](https://discord.gg/yWP95XfmBS) for help, bug reports, and release announcements.
- **Documentation:** [ez-plugins.github.io/ezauction](https://ez-plugins.github.io/ezauction/)
- **[EzEconomy](https://modrinth.com/plugin/ezeconomy)** - Modern Vault economy plugin, recommended for best compatibility.
- **[EzShops](https://modrinth.com/plugin/ezshops)** - Dynamic player shops and GUI, integrates with EzAuction value overlays.
- **Source & issues:** [github.com/ez-plugins/EzAuction](https://github.com/ez-plugins/EzAuction)

---

**Ready to add an auction house to your Minecraft server?**

Deploy EzAuction today - a polished, GUI-driven auction house plugin for Paper, Spigot, Purpur, and Bukkit. Download, drop in the jar, configure Vault, and your players are trading in minutes. Pair it with [EzEconomy](https://modrinth.com/plugin/ezeconomy) and [EzShops](https://modrinth.com/plugin/ezshops) for a complete server economy.