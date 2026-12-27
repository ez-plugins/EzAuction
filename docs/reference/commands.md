---
title: Commands
nav_order: 1
parent: Reference
---

# Commands

## `/auction`

The main auction house command.

| Sub-command | Usage | Permission | Description |
|-------------|-------|-----------|-------------|
| *(none)* | `/auction` | `ezauction.auction` | Open the auction browser GUI |
| `sell <price>` | `/auction sell 100` | `ezauction.auction.sell` | List the held item for sale |
| `cancel [id]` | `/auction cancel` | `ezauction.auction` | List your listings and orders, or cancel one |
| `order <price> <amount> [duration]` | `/auction order 100 16` | `ezauction.auction.order` | Create a buy order for the held item |
| `claim` | `/auction claim` | `ezauction.auction` | Collect returned items |
| `search <word>` | `/auction search diamond` | `ezauction.auction.search` | Open the browser filtered |
| `history [player]` | `/auction history` | `ezauction.auction.history` | View your transaction history |
| `history <player>` | `/auction history Steve` | `ezauction.auction.history.others` | View another player's history |
| `team` | `/auction team` | `ezauction.auction.team` | Browse your team's listings |
| `team sell` | `/auction team sell` | `ezauction.auction.team.sell` | Create a team-scoped listing |
| `watch [add\|remove\|list] [item]` | `/auction watch diamond` | `ezauction.auction.watch` | Get notified when an item is listed or sold |
| `price [item]` | `/auction price diamond` | `ezauction.auction` | Recent sale prices of an item |
| `timed ...` | `/auction timed sell 100 6h` | `ezauction.auction.timed` | Timed (bidding) auctions |
| `relist [list\|<n>]` | `/auction relist 1` | `ezauction.auction.relist` | Put an expired listing back on sale (item must be in your inventory) |
| `seller <player>` | `/auction seller Steve` | `ezauction.auction.seller` | Show a player's active listings |
| `top [revenue\|sales]` | `/auction top sales` | `ezauction.auction.top` | Seller leaderboard |
| `inspect <player> [page]` | `/auction inspect Steve` | `ezauction.admin.inspect` | Staff: a player's history and active listing count |
| `gift <player> [amount]` | `/auction gift Steve` | `ezauction.auction.gift` | Give the held item to an online player (confirm with `/auction gift confirm`) |
| `feature [number]` | `/auction feature 1` | `ezauction.auction.feature` | Pay to pin one of your listings to the top of the browser |
| `reload` | `/auction reload` | `ezauction.admin.reload` | Reload all configuration files ([details](../operations/reloading.md)) |

---

## `/order`

Create and manage buy orders.

| Sub-command | Usage | Permission | Description |
|-------------|-------|-----------|-------------|
| *(none)* | `/order` | `ezauction.auction.order` | Open the buy orders menu |

---

## `/orders`

Browse all active buy orders.

| Sub-command | Usage | Permission | Description |
|-------------|-------|-----------|-------------|
| *(none)* | `/orders` | `ezauction.auction.order` | Open the buy orders browser |

---

## `/liveauction`

Browse live auctions, sell items into the queue, and manage your entries.

| Sub-command | Usage | Permission | Description |
|-------------|-------|-----------|-------------|
| *(none)* | `/liveauction` | `ezauction.auction.live` | Open the live auction viewer |
| `sell` | `/liveauction sell` | `ezauction.auction.live.sell` | Open the sell menu to queue an item for the live auction |
| `cancel` | `/liveauction cancel` | `ezauction.auction.live.sell` | Remove your own item from the live queue |
| `cancel <id>` | `/liveauction cancel <id>` | `ezauction.auction.live.admin` | Force-cancel an active live auction by ID |

---

## `/bid`

Interact with an active live auction you are participating in.

**Aliases:** `/livebid`

| Sub-command | Usage | Permission | Description |
|-------------|-------|-----------|-------------|
| *(none)* | `/bid` | `ezauction.bid` | Show your current session status or list active auctions |
| `<amount>` | `/bid 500` | `ezauction.bid` | Place a bid in your active live auction |
| `select <id>` | `/bid select abc123` | `ezauction.bid` | Join a specific live auction by its ID |
| `leave` | `/bid leave` | `ezauction.bid` | Leave the current live auction session |
| `notify [on\|off]` | `/bid notify off` | `ezauction.auction.live.notify` | Toggle live auction countdown notifications |
| `notify display <types…>` | `/bid notify display ACTION_BAR` | `ezauction.auction.live.notify` | Set which EzCountdown display types to use |
| `mutechat [on\|off]` | `/bid mutechat on` | `ezauction.bid` | Silence all other chat while in a live auction |

> **EzCountdown required** - `notify display` only takes effect when EzCountdown is installed and `ezcountdown-enabled: true` is set in `auction.yml`.

---

## `/auctiondiscord`

Manage the Discord integration at runtime.

| Sub-command | Usage | Permission | Description |
|-------------|-------|-----------|-------------|
| `test [msg]` | `/auctiondiscord test Hi` | `ezauction.discord` | Send a test message |
| `set channel <id>` | `/auctiondiscord set channel 123…` | `ezauction.discord` | Set the Discord channel ID |
| `enable` | `/auctiondiscord enable` | `ezauction.discord` | Enable the integration |
| `disable` | `/auctiondiscord disable` | `ezauction.discord` | Disable the integration |
| `reload` | `/auctiondiscord reload` | `ezauction.discord` | Reload `discord.yml` |
| `role show` | `/auctiondiscord role show` | `ezauction.discord` | Display current role settings |
| `role set id <id>` | `/auctiondiscord role set id 456…` | `ezauction.discord` | Set required role ID |
| `role set name <n>` | `/auctiondiscord role set name Admin` | `ezauction.discord` | Set required role name |
| `role clear` | `/auctiondiscord role clear` | `ezauction.discord` | Clear role settings |
| `role require <bool>` | `/auctiondiscord role require true` | `ezauction.discord` | Toggle role requirement |

---

## `/auctionhologram`

Place and manage in-world auction holograms. Requires `ezauction.hologram` and Minecraft 1.19+ (TextDisplay entities).

| Sub-command | Usage | Permission | Description |
|-------------|-------|-----------|-------------|
| `<type>` | `/auctionhologram listings` | `ezauction.hologram` | Place a hologram at the block you are looking at (`listings` or `orders`) |
| `list [radius] [--untagged]` | `/auctionhologram list 20 --untagged` | `ezauction.hologram` | List nearby holograms, nearest-first |
| `clear [radius] [--untagged]` | `/auctionhologram clear --untagged` | `ezauction.hologram` | Remove the nearest matching hologram (two-step confirm when `--untagged`) |
| `clearall [radius] [--untagged]` | `/auctionhologram clearall 32` | `ezauction.hologram` | Remove all matching holograms in range (two-step confirmation) |

> **Two-step confirmation** - `clear --untagged` and `clearall` require a second run within 15 seconds to actually remove anything. The first run only reports what is in range, so staff can verify the blast radius before deleting (especially with `--untagged`, which also matches other plugins' `TextDisplay` entities).

See [Auction Holograms](../features/auction-holograms.md) for the full guide.

---

## Related

- [Permissions](permissions.md) - default values and descriptions
- [Discord Integration](../integrations/discord.md) - full discord.yml reference
