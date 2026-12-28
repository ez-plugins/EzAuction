---
title: Buy Orders
nav_order: 3
parent: Features
---

# Buy Orders

Buy orders let players post purchase offers for items they want. Other players can browse open orders and fulfil them by providing the requested items.

## Creating a buy order

Hold the item you want to buy, then either open the order menu:

```
/order
/auction order
```

or create the order directly:

```
/auction order <price-per-item> <quantity>
/auction order <price-per-item> <quantity> <duration>
/order <price-per-item> <quantity> [duration]
```

Requires `ezauction.auction.order`.

<img src="../assets/images/create-buy-order.png" alt="Create Buy Order menu with the Confirm Order tooltip" width="500">

*The confirm button summarises the item, quantity, price and duration.*

## Fulfilling an order

Open the order browser (`/auction`, then click the **Orders** toggle). Click an order to see the fulfillment confirmation screen.

<img src="../assets/images/buy-orders.png" alt="Orders view with a tooltip for an Ender Pearl order by Steve" width="420">

*Each order shows its buyer, offer and expiry.*

<img src="../assets/images/fulfil-order.png" alt="Confirmation screen with the button showing Receive 1,600.00 $" width="420">

*The confirm button shows what you will be paid.*

Requires `ezauction.auction.fulfill`.

## Orders-only mode

If the server uses orders-only mode, the auction house is hidden and `/orders` (alias `/order`) is the sole command available to players. See [orders-only.yml](../configuration/orders-only.md).

## Order menu GUI layout

The order menu GUI follows the same layout pattern as the sell menu:

- Row 1 - Price-adjust buttons (lime/red concrete)
- Row 2 - Quantity-adjust buttons (glass panes)
- Row 3+ - Item template, price display, quantity display, duration, confirm, cancel

## Cancelling an order

```
/auction cancel <order-id>
```

Tab-completion lists your active order IDs.

## Related

- [Auction House](auction-house.md) - the browser where orders are displayed
- [Permissions](../reference/permissions.md)
- [Commands](../reference/commands.md)
