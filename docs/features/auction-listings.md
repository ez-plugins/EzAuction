---
title: Auction Listings
nav_order: 6
parent: Features
---

# Auction Listings

Everything owners and players need to know about the lifecycle of a standard auction listing - from creating it, through fees and limits, to selling, cancelling, and reclaiming expired or returned items. For the live real-time bidding mode, see [Live Auctions](live-auctions.md). For purchase offers, see [Buy Orders](buy-orders.md).

## Creating a listing

Hold the item to sell, then open the [Sell Menu](sell-menu.md):

```
/auction sell
/auction sell <price>
/auction sell <price> <duration>
```

Players need `ezauction.auction.sell`. The menu lets the player set the price, quantity, and duration, then confirms the listing fee before finalising.

## Durations

Listings accept durations such as `30m` or `12h`. Longer durations than `listings.max-duration-hours` are reduced to that maximum.

## Deposits and limits

All keys are under `listings:` in `auction.yml`.

| Rule | Config key | Default |
|------|-----------|---------|
| Default duration | `default-duration-hours` | `24` |
| Maximum duration | `max-duration-hours` | `72` |
| Minimum price | `minimum-price` | `10.0` |
| Deposit (percentage of the price) | `listing-deposit-percent` | `5.0` |
| Active listings per player | `max-listings-per-player` | `3` |

The deposit is charged when the listing is created and refunded when it sells, is cancelled or expires. Other plugins can change the listing limit with an [`AuctionListingLimitResolver`](../reference/api.md).

## Buying a listing

1. Open the browser with `/auction`.
2. Click a listing to view the confirmation screen.
3. Click **Confirm** to purchase, or **Cancel** to go back.

Requires `ezauction.auction.buy`. Buyers pay the listed price; the seller is credited (minus any platform fee configured by your economy setup).

## Cancelling a listing

```
/auction cancel
/auction cancel <id>
```

- With no ID, the command lists your own active listings and orders so you can cancel them.
- With an ID, it cancels that specific listing and returns the item to you.

Cancelling returns the item and the deposit.

## Expiry

When `auto-remove-expired` is enabled, unsold listings are removed when their duration ends. The item does not disappear - it becomes a pending return that the player must collect.

## Claiming returns

Returned and expired items, plus any items recovered after a failed transaction, are held for the player in the Claim system.

```
/auction claim
```

or click the **Claims / Returns** button in the browser GUI. The Claim GUI shows each pending item with its expiry date and offers a one-click **Claim All** button.

<img src="../assets/images/pending-claims.png" alt="Pending Claims menu with a returned stack of oak logs and its expiry date" width="420">

*Each returned item shows how long it will be kept.*

Pending returns are held for `claim.expiry-days` (default `7`, minimum `1`). After that they are considered expired and removed. The remaining time is shown in each item's lore.

## Transaction history

When `history-enabled` is `true` (default), every buy and sell is recorded and viewable:

```
/auction history
/auction history buy
/auction history sell
```

`/auctionhistory` opens the same records as a menu, with tabs for sales and purchases.

<img src="../assets/images/purchase-history.png" alt="Auction History menu showing a sword bought from Steve" width="420">

*Purchases show the seller, price and date.*

Players see only their own activity. This is useful for disputes and for players tracking their earnings.

## Related

- [Auction House](auction-house.md) - browsing and buying
- [Sell Menu](sell-menu.md) - creating listings
- [Buy Orders](buy-orders.md) - purchase offers
- [Live Auctions](live-auctions.md) - real-time bidding
- [Configuration - auction.yml](../configuration/auction-yml.md)
- [Reference - commands](../reference/commands.md)
- [Reference - permissions](../reference/permissions.md)
