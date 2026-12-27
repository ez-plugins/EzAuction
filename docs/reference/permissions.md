---
title: Permissions
nav_order: 2
parent: Reference
---

# Permissions

| Permission | Description | Default |
|-----------|-------------|---------|
| `ezauction.auction` | Allows players to access the /auction command. | true |
| `ezauction.auction.buy` | Allows players to purchase listings from the auction house. | true |
| `ezauction.auction.sell` | Allows players to create auction listings. | true |
| `ezauction.auction.order` | Allows players to create auction buy orders. | true |
| `ezauction.auction.fulfill` | Allows players to fulfill buy orders. | true |
| `ezauction.auction.history` | Allows players to review their auction transaction history. | true |
| `ezauction.auction.history.others` | Allows players to view other players' auction history via the GUI. | op |
| `ezauction.auction.live` | Allows players to view the live auction queue. | true |
| `ezauction.auction.team` | Allows players to browse team-scoped auction listings. | true |
| `ezauction.auction.team.sell` | Allows players to create team-scoped auction listings. | true |
| `ezauction.hologram` | Allows administrators to place and remove EzAuction holograms. | op |
| `ezauction.auction.live.sell` | Allows players to open the live auction sell menu. | true |
| `ezauction.bid` | Allows players to use the /bid command to interact with live auctions. | true |
| `ezauction.auction.live.notify` | Allows players to configure their live auction notification preferences. | true |
| `ezauction.auction.live.admin` | Allows force-cancelling active live auctions. | op |
| `ezauction.bypass.blacklist` | Allows listing and ordering items on the auction blacklist. | op |
| `ezauction.bypass.pricelimits` | Allows ignoring the configured auction price limits. | op |
| `ezauction.tax.exempt` | Exempts the player from auction sales tax. | false |
| `ezauction.auction.watch` | Allows players to use the auction watchlist. | true |
| `ezauction.auction.timed` | Allows players to browse and bid on timed auctions. | true |
| `ezauction.auction.timed.sell` | Allows players to start timed auctions. | true |
| `ezauction.auction.relist` | Allows relisting expired listings. | true |
| `ezauction.auction.seller` | Allows viewing the active listings of a seller. | true |
| `ezauction.auction.top` | Allows viewing the seller leaderboard. | true |
| `ezauction.admin.inspect` | Allows viewing the auction history of other players. | op |
| `ezauction.auction.gift` | Allows gifting items to other players. | true |
| `ezauction.auction.feature` | Allows paying to feature a listing. | true |
| `ezauction.auction.timed.admin` | Allows cancelling any timed auction (bids are refunded). | op |
| `ezauction.auction.search` | Use `/auction search`. | op |
| `ezauction.discord` | Manage Discord integration with `/auctiondiscord`. | op |
| `ezauction.admin.reload` | Use `/auction reload`. | op |

Permissions that are not declared in `plugin.yml` default to operators only.

## Related

- [Commands](commands.md)
