---
title: Permissions
nav_order: 2
parent: Reference
---

# Permissions

## Permission nodes

| Permission | Default | Description |
|-----------|---------|-------------|
| `ezauction.use` | true | Open the auction browser GUI and use basic commands |
| `ezauction.sell` | true | List items for sale in the auction house |
| `ezauction.cancel` | true | Cancel own active listings |
| `ezauction.hologram` | true | Use auction hologram commands |
| `ezauction.live` | true | Use live auction features and commands |
| `ezauction.bid` | true | Use `/bid` - place bids, join/leave sessions, toggle mute-chat |
| `ezauction.auction.live.notify` | true | Toggle and configure countdown notifications via `/bid notify` |
| `ezauction.auction.live.sell` | true | Sell items into the live auction queue via `/liveauction sell` or the GUI button |
| `ezauction.auction.live.admin` | op | Force-cancel active live auctions via `/liveauction cancel <id>` |
| `ezauction.auction.order` | true | Open buy-orders menu and browser |
| `ezauction.auction.history` | true | View own transaction history |
| `ezauction.auction.history.others` | op | View another player's transaction history |
| `ezauction.auction.team` | true | Browse team-scoped auction listings |
| `ezauction.auction.team.sell` | true | Create team-scoped listings |
| `ezauction.discord` | op | Manage Discord integration via `/auctiondiscord` |
| `ezauction.bypass.limit` | op | Exceed the configured max-listings-per-player cap |
| `ezauction.bypass.fee` | op | Create listings without paying the listing fee |
| `ezauction.bypass.duration` | op | Set listing durations beyond the configured maximum |
| `ezauction.bypass.blacklist` | op | List or order items on the configured blacklist |
| `ezauction.bypass.pricelimits` | op | Ignore the configured price limits |
| `ezauction.tax.exempt` | false | Exempt from sales tax |
| `ezauction.admin.reload` | op | Reload plugin configuration via `/auction reload` |
| `ezauction.admin.*` | op | Wildcard - all admin permissions |

### Market features

| Permission | Default | Description |
|-----------|---------|-------------|
| `ezauction.auction.watch` | true | Use `/auction watch` and the watch toggle |
| `ezauction.auction.timed` | true | Browse and bid on timed auctions (`/auction timed`) |
| `ezauction.auction.timed.sell` | true | Start timed auctions |
| `ezauction.auction.timed.admin` | op | Cancel any timed auction |
| `ezauction.auction.relist` | true | Use `/auction relist` |
| `ezauction.auction.seller` | true | Use `/auction seller` |
| `ezauction.auction.top` | true | Use `/auction top` |
| `ezauction.auction.gift` | true | Use `/auction gift` |
| `ezauction.auction.feature` | true | Use `/auction feature` |
| `ezauction.admin.inspect` | op | Use `/auction inspect` (other players' history) |

## Permission groups (example)

### Default players

```
ezauction.use
ezauction.sell
ezauction.cancel
ezauction.live
ezauction.bid
ezauction.auction.live.notify
ezauction.auction.order
ezauction.auction.history
ezauction.auction.team
ezauction.auction.team.sell
```

### VIP players

```
# Everything above, plus:
ezauction.bypass.limit
ezauction.bypass.blacklist
ezauction.bypass.pricelimits
ezauction.tax.exempt
```

### Staff / admins

```
ezauction.admin.*
ezauction.discord
```

## Related

- [Commands](commands.md) - command-level permission requirements
- [Team Auctions](../features/team-auctions.md) - team permission details
