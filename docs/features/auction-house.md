---
title: Auction House
nav_order: 1
parent: Features
---

# Auction House

The core feature of EzAuction: a paginated GUI browser where players can search, sort, and buy active listings.

## Opening the browser

```
/auction
```

No arguments. Players with `ezauction.auction` can open the GUI.

<img src="../assets/images/auction-browser.png" alt="Auction House menu with seven listings and two rows of buttons" width="420">

*Listings fill the top rows. Category, filter, sort and navigation buttons sit underneath.*

## Browser GUI controls

| Button | Description |
|--------|-------------|
| Previous / Next | Navigate listing pages |
| Search | Enter a search query in chat. Supports item name, enchantment name, enchantment level, and material ID. |
| Sort | Cycle through sort modes (price, time, name) |
| Listings toggle | Filter to active auction listings |
| Orders toggle | Switch to the buy-orders view |
| Team Auctions toggle | View team-scoped listings (requires TeamsAPI) |
| Live Auctions | Quick-access shortcut to open the Live Auction picker directly (same as `/liveauction`) |
| Claims / Returns | Open the Claim GUI showing pending return items with expiry dates and a one-click Claim All button |
| My Activity | View your own listings and orders |

<img src="../assets/images/listing-details.png" alt="Tooltip of a Diamond Sword listing showing enchantments, seller, price and expiry" width="420">

*Hover a listing to see its enchantments, seller, price and expiry.*

## Search patterns

| Pattern | Example | Matches |
|---------|---------|---------|
| Item name | `fortune` | Any item with "fortune" in its display name or enchantments |
| With level | `fortune 3` | Items with Fortune III specifically |
| Roman numerals | `sharpness v` | Items with Sharpness V |
| Material ID | `minecraft:diamond_sword` | Exact material match |

## Buying a listing

1. Click any listing in the browser to open the confirmation screen.
2. Review the item, price, and seller.
3. Click **Confirm** to purchase or **Cancel** to return.

<img src="../assets/images/purchase-confirm.png" alt="Confirm Purchase screen with the Confirm button showing Buy for 2,500.00 $" width="420">

*The green button shows the price before you buy.*

Requires `ezauction.auction.buy`.

## Sorting listings

Click the sort button to cycle through available sort modes. The active sort is remembered per-player for the session.

<img src="../assets/images/sort-options.png" alt="Sort button tooltip listing all sort modes" width="520">

*Left-click the sort button to move forward through the modes, right-click to move back.*

## Related

- [Sell Menu](sell-menu.md) - listing items for sale
- [Commands reference](../reference/commands.md)
- [Permissions reference](../reference/permissions.md)
