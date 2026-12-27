---
title: Go-Live Checklist
nav_order: 5
parent: Step-by-Step Guides
---

# Go-Live Checklist

Run through this checklist before announcing EzAuction to your players.

## Installation

- [ ] `EzAuction-x.x.x.jar` is in `plugins/` and loaded (`/plugins` shows it green)
- [ ] Vault and a compatible economy plugin are installed and working
- [ ] Optional integrations (TeamsAPI, DiscordSRV, EzShops) are installed if desired

## Configuration

- [ ] `language:` in `auction.yml` matches your server's locale
- [ ] `listings.max-listings-per-player` is set to a reasonable cap
- [ ] `listings.default-duration-hours` and `listings.max-duration-hours` suit your economy
- [ ] `listings.listing-deposit-percent` is set (or `0` to disable)
- [ ] Storage backend is correct: `yaml` for small servers, `mysql` for larger ones  
  → [Configure MySQL guide](configure-mysql.md)
- [ ] Discord webhooks configured and tested (if using)  
  → [`/auctiondiscord test`](../integrations/discord.md)

## Permissions

- [ ] Default group keeps `ezauction.auction`, `ezauction.auction.sell` and `ezauction.auction.buy` (on by default)
- [ ] Staff have `ezauction.admin.reload` and `ezauction.admin.inspect`
- [ ] Team auction permissions set (`ezauction.auction.team` / `ezauction.auction.team.sell`)

## Testing

- [ ] `/auction` opens the browser with no errors
- [ ] Listing an item via `/auction sell <price>` works
- [ ] Buying an item from the browser works and money transfers correctly
- [ ] `/order` and `/orders` work (if buy orders are enabled)
- [ ] `/auction reload` completes without errors in the console

## Final

- [ ] No errors in `logs/latest.log` relating to EzAuction
- [ ] Backup of `plugins/EzAuction/` taken before opening to players

---

{: .tip }
> Keep a copy of your `plugins/EzAuction/` folder before each plugin update so you can roll back if needed.
