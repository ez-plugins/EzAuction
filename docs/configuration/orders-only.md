---
title: orders-only.yml
nav_order: 5
parent: Configuration
---

# orders-only.yml

Restricts the plugin to buy-orders mode only - selling, browsing and buying listings, live auctions and timed auctions are all disabled.

## Enable orders-only mode

```yaml
orders-only-mode: true
```

When enabled:
- `/orders` opens the order browser, where players fulfil orders and cancel their own.
- `/order` and `/auction order` place new orders.
- `/auction cancel`, `claim`, `history` and `inspect` keep working.
- Every other `/auction` subcommand, `/liveauction` and `/bid` answer with the `general.orders-only` message.
- Listings, live auctions and timed auctions are hidden from the menus.
- Listing holograms (`listings`, `top`, `expiring`) are blank and cannot be placed. They show again when the mode is off. Order holograms keep working.

Apply a change with `/auction reload` (restart on Folia). See [Orders-Only Setup](../guides/orders-only-setup.md) for what happens to existing listings.

## Use case

Orders-only mode is useful for servers that want a pure buy-order marketplace without public item listings.

## Related

- [Buy Orders](../features/buy-orders.md) - full buy-order feature guide
- [Commands](../reference/commands.md) - available commands in each mode
