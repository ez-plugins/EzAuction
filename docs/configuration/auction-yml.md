---
title: auction.yml
nav_order: 1
parent: Configuration
---

# auction.yml

The main configuration file. Below are the shipped defaults with their comments. Apply changes with [`/auction reload`](../operations/reloading.md). Market features are described [further down](#market-features-market).

## Core settings

```yaml
# Primary configuration for the EzAuction plugin.
debug: false
# Choose any language code that has matching files under messages/*_<code>.yml (defaults to English when missing).
language: en
# Storage settings are managed in auction-storage.yml, menu layouts live in messages/menu-layout_*.yml,
# menu interaction defaults reside in messages/menu-interactions_*.yml, and item values are configured in auction-values.yml.
listings:
  default-duration-hours: 24
  max-duration-hours: 72
  # Optional custom list of durations players can choose from when creating listings or buy orders.
  # Values support minute or hour units (e.g. "30m", "90m", "1.5h", "24h"). Invalid entries are ignored.
  # Leave the list empty to fall back to the default rotation of 6h, 12h, 24h, and 48h options.
  duration-options:
    - 6h
    - 12h
    - 24h
    - 48h
  minimum-price: 10.0
  listing-deposit-percent: 5.0
  # Base number of active listings allowed per player. Island level tiers can override this value.
  max-listings-per-player: 3
holograms:
  enabled: true
  # Interval (in ticks) between hologram refreshes. 20 ticks = 1 second.
  update-interval-ticks: 100
  # Horizontal radius (in blocks) used to find and reattach existing holograms when placing new ones.
  search-radius: 2.5
  # Vertical offset applied when spawning holograms above the target block.
  height-offset: 1.75
  # Default radius (in blocks) searched by /auctionhologram list|clear|clearall.
  removal-radius: 10.0
  # Hard cap on the radius a player may pass to the removal commands.
  max-removal-radius: 64.0
  # Allow removing untagged TextDisplay entities via the --untagged flag.
  allow-untagged-removal: true
live-auctions:
  enabled: true
  # When enabled, new listings are pushed into a live announcement queue that can be consumed sequentially.
  queue-enabled: true
  # Broadcast queued live auctions to the server chat.
  display-in-chat: true
  # Interval (in ticks) between live auction broadcasts when chat display is enabled.
  announcement-interval-ticks: 200
  # If a bid is placed within this many seconds of the auction ending, the timer is reset to this value
  # to prevent last-second sniping. Set to 0 to disable anti-snipe protection.
  min-time-before-finish-seconds: 5
  countdown:
    # Whether to use EzCountdown for per-player display notifications (ACTION_BAR, BOSS_BAR, etc.).
    # Requires EzCountdown soft-dependency. When false, only chat-based reminders are used.
    ezcountdown-enabled: false
    # Automatically use EzCountdown if the plugin is installed, regardless of ezcountdown-enabled.
    # Set to false to rely solely on ezcountdown-enabled for manual control.
    ezcountdown-auto-detect: true
    # Which EzCountdown display types to use by default. Each player can override this in their preferences.
    # Valid values: ACTION_BAR, BOSS_BAR, CHAT, TITLE, SCOREBOARD
    display-types:
      - ACTION_BAR
    # Format string for the EzCountdown display. Use {formatted} for the default formatted countdown.
    format-message: "{formatted}"
    # Message to show when a countdown starts (leave blank to skip).
    start-message: ""
    # Message to show when the countdown ends.
    end-message: "Auction ended!"
    # Duration in seconds for the EzCountdown display. Should match the live auction broadcast interval.
    duration-seconds: 60
    # Interval (in seconds) for periodic chat countdown reminders (0 = disabled; use chat-reminder-at-seconds instead).
    chat-reminder-interval-seconds: 0
    # Send chat reminders at these specific seconds remaining (only used when interval is 0).
    chat-reminder-at-seconds:
      - 30
      - 10
      - 5
  bidding:
    # Minimum bid increment as a percentage of the current price (0 = no minimum).
    minimum-bid-increment-percent: 5.0
    # Minimum bid increment as a fixed amount (applied after percentage, whichever is higher).
    minimum-bid-increment-fixed: 10.0
  # When true, enables the optional per-player chat filter that mutes non-auction messages
  # while a player is actively participating in a live auction. Players must opt-in via /bid mutechat on.
  chat-filter-feature-enabled: false

history-gui:
  enabled: true # Set to false to disable the auction history GUI and related commands.

display:
  # Date/time format used when showing listing expiry times (java.time.format.DateTimeFormatter pattern).
  date-format: "dd-MM-yy HH:mm:ss"
  # Currency display template. Use {amount} as the placeholder for the formatted number.
  # Leave blank to use Vault's economy.format() output (recommended when using a Vault economy plugin).
  # Examples:  "{amount} coins"  "$&a{amount}"  "{amount}€"
  currency-format: ""
  # Number format pattern (DecimalFormat) applied to {amount} when currency-format is set.
  # Only used when currency-format is non-empty. Default produces "1,234.56".
  currency-number-format: "#,##0.00"

# Uses TeamsAPI to make Faction Auctions possible
# Download on Modrinth: https://modrinth.com/plugin/teams-api
team-auctions:
  enabled: true # Set to false to disable team-scoped auction listings.

# Settings for item claiming (items returned from expired/cancelled auctions or fulfilled buy orders).
claim:
  # Number of days before unclaimed return items expire and are removed. Set to 0 to disable expiry.
  expiry-days: 7

# Item blacklist and price limits applied when creating listings and buy orders.
# Players with ezauction.bypass.blacklist / ezauction.bypass.pricelimits are never restricted.
restrictions:
  blacklist:
    enabled: true
    # Material names to block. '*' wildcards are supported (e.g. "*_SPAWN_EGG"). Omit this key to use the
    # built-in list of admin-only items (bedrock, barrier, command blocks, structure blocks, ...).
    materials:
      - BEDROCK
      - BARRIER
      - LIGHT
      - COMMAND_BLOCK
      - CHAIN_COMMAND_BLOCK
      - REPEATING_COMMAND_BLOCK
      - COMMAND_BLOCK_MINECART
      - STRUCTURE_BLOCK
      - STRUCTURE_VOID
      - JIGSAW
      - DEBUG_STICK
      - KNOWLEDGE_BOOK
      - SPAWNER
      - REINFORCED_DEEPSLATE
    # Block items whose custom display name contains any of these fragments (case-insensitive).
    display-name-contains: []
  price-limits:
    enabled: false
    # Highest total price allowed for a single listing or order. 0 = no cap.
    maximum-price: 0.0
    # Optional per-item price range (price divided by stack size). 0 = unbounded.
    items:
      DIAMOND:
        minimum: 0.0
        maximum: 0.0
# Sales tax withheld from the seller's payout (listings, buy orders and live auctions).
sales-tax:
  enabled: false
  # Base tax percentage (0-100).
  percent: 5.0
  apply-to:
    listings: true
    orders: true
    live-auctions: true
  # Optional rank discounts as "permission: percent". The lowest matching rate wins.
  # Permission ezauction.tax.exempt removes the tax entirely. Offline sellers pay the base rate.
  tiers: []
  # tiers:
  #   - "ezauction.tax.vip: 2.5"
```

## Live auctions - countdown

`live-auctions.countdown` controls the countdown of live auctions. [EzCountdown](https://modrinth.com/plugin/ezcountdown) is only needed for displays other than chat.

## Market features (`market:`)

Every feature in this section has its own `enabled` toggle and is on by default. Missing keys fall back to the defaults shown.

```yaml
market:
  price-history:
    enabled: true
    max-samples-per-item: 100   # sales kept per item
    window-days: 7              # sales older than this are ignored
    show-in-browser: true       # average / min / max / last sale in listing lore
    show-in-sell-menu: true     # hint under the price while selling
  categories:
    enabled: true               # tab row in the browser; 36 listings per page instead of 45
  watchlist:
    enabled: true               # /auction watch
    max-entries: 27
    notify-on-listed: true
    notify-on-sold: true
    max-pending-notifications: 20   # queued per offline player
  offline-earnings:
    enabled: true               # login summary of sales made while away
    max-detail-lines: 5
  partial-buying:
    enabled: true               # quantity buttons in the purchase confirmation menu
  timed-auctions:
    enabled: true               # /auction timed
    min-duration-minutes: 10
    max-duration-minutes: 10080
    default-duration-minutes: 1440
    min-increment-percent: 5.0  # a bid must beat the top bid by this %, or the flat amount below
    min-increment-flat: 1.0
    anti-snipe-seconds: 30
    anti-snipe-extend-seconds: 30
    max-per-player: 5
  expiry-reminders:
    enabled: true
    warn-minutes: 60            # login warning for listings ending within this time
  relist:
    enabled: true               # /auction relist
    retention-days: 14
    max-per-player: 10
    duration-hours: 24          # duration of a relisted listing
  leaderboard:
    enabled: true               # /auction top and the top_* placeholders
    size: 10
  audit-log:
    enabled: true               # audit.log: listings, sales, cancellations, expiries
    max-size-kb: 5120           # rotated once to audit.log.1 above this size
  admin-inspect:
    enabled: true               # /auction inspect <player>
  gifting:
    enabled: true               # /auction gift <player> [amount]
    require-confirm: true       # needs /auction gift confirm within confirm-seconds
    confirm-seconds: 15
  featured:
    enabled: true               # /auction feature
    price: 500.0                # fee, removed from the economy
    duration-hours: 24
    max-active: 5               # featured listings at the same time
```

Notes:

- Gifts remove the item from the sender first; if the recipient's inventory is full (or they leave) the rest waits in `/auction claim`. Gifts fire the cancellable `AuctionGiftEvent` and are written to `audit.log`.
- Featured listings are pinned to the top of the browser with a star until the time is up or the listing ends; the fee is refunded if the listing cannot be featured after paying.
- Relisting takes the item from the player's inventory again (the expired item was already returned), so items cannot be duplicated; if the new listing is rejected the item is given back.
- `audit.log` is written on a background thread and player-controlled text is sanitised so lines cannot be forged.
- Sales are always paid out immediately through Vault, including to offline sellers. `offline-earnings` only controls the login summary message.
- Partial purchases charge proportionally. The remainder stays listed and the listing deposit is kept until the last item is sold.
- Timed auctions escrow the bid: the money is withdrawn when a player bids and refunded when they are outbid. Sales tax applies to the seller payout.
- Messages are in the `market:` block of `messages_<lang>.yml` (en, es, nl, zh).

### Bedrock / Geyser

All text input (search, custom prices) uses chat prompts, and there are no anvil or sign inputs, so Bedrock players can use every feature. The new menu actions (category tabs, quantity buttons, watch toggle, bidding) use plain left-clicks; commands (`/auction watch`, `/auction timed bid <id> <amount>`, `/auction price`) are available as alternatives. Right-click (cancel own listing) and shift-click (shulker preview) in the existing browser are not available on Bedrock; use `/auction cancel`.

### PlaceholderAPI

Besides the listing counters, these placeholders are available (prefix `%ezauction_`):

| Placeholder | Value |
|-------------|-------|
| `seller_sales`, `seller_revenue`, `seller_revenue_raw` | The player's lifetime sales and earnings (formatted / raw number) |
| `watchlist_count` | Items the player watches |
| `relist_available` | Expired listings the player can relist |
| `timed_active` | Active timed auctions |
| `top_<rank>_name`, `top_<rank>_sales`, `top_<rank>_revenue` | Leaderboard entry, e.g. `%ezauction_top_1_name%` (`-` if empty) |
| `average_<material>` | Recent average price, e.g. `%ezauction_average_diamond%` |
