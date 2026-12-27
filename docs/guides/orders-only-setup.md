---
title: Orders-Only Setup
nav_order: 4
parent: Step-by-Step Guides
---

# Orders-Only Setup

Orders-only mode disables the auction house and leaves the buy-orders system active. Useful for economy servers that want a want-list / marketplace without live item listings.

## What changes

| Feature | Normal mode | Orders-only mode |
|---------|-------------|-----------------|
| Auction browser (`/auction`) | ✅ Active | ❌ Disabled |
| Sell listings | ✅ Active | ❌ Disabled |
| Buy orders (`/order`) | ✅ Active | ✅ Active |
| Place orders with `/auction order` | ✅ Active | ✅ Active |
| `/orders` | Order overview | Order browser: fulfil and cancel orders |
| `/auction cancel`, `claim`, `history`, `inspect` | ✅ Active | ✅ Active |
| `/auction search`, `team`, `price`, `watch`, `seller`, `top` | ✅ Active | ❌ Disabled |
| `/auction relist`, `gift`, `feature` | ✅ Active | ❌ Disabled |
| Live auctions (`/liveauction`, `/bid`) | ✅ Active | ❌ Disabled |
| Timed auctions (`/auction timed`) | ✅ Active | ❌ Disabled |

## Step 1 - Edit `orders-only.yml`

```yaml
orders-only-mode: true
```

## Step 2 - Reload or restart

```
/auction reload
```

Disabled commands answer with the `general.orders-only` message from `messages/messages_<language>.yml`, and the order browser has no listing, team, live or timed auction buttons.

### What happens to existing listings

Nothing is deleted. Active listings can no longer be browsed or bought; they expire as usual, and sellers can take them back early with `/auction cancel`, then `/auction claim` if anything is waiting. Running live auctions are cancelled and their bids refunded by the reload. Timed auctions that are already running take no new bids and end at their normal time.

## Step 3 - Set permissions

In orders-only mode, you typically want to grant:

```
ezauction.auction.order     # place orders, open /orders
ezauction.auction.fulfill   # fulfil other players' orders
ezauction.auction           # /auction order, cancel and claim
```

You can revoke:
```
ezauction.auction.sell      # selling is disabled by the mode anyway
```

## Reverting

Set `orders-only-mode: false` and run `/auction reload` (restart on Folia). Existing buy orders and listings are preserved.

## Related

- [Buy Orders feature](../features/buy-orders.md)
- [orders-only.yml reference](../configuration/orders-only.md)
