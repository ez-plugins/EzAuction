---
title: Reloading
nav_order: 1
parent: Operations
---

# Reloading

`/auction reload` (permission `ezauction.admin.reload`) re-reads every configuration file and applies it without a server restart: `auction.yml`, `auction-storage.yml`, `orders-only.yml`, `auction-values.yml`, `discord.yml` and the message and menu files.

What happens during a reload:

- Open EzAuction menus are closed.
- Running live auctions are cancelled and their bids refunded. The items stay listed.
- Stored data is written out and loaded again. Listings, orders, returns, history and timed auctions are kept.

If a file is not valid YAML, nothing changes and the message names the file.

On Folia a reload only applies `restrictions`, `sales-tax` and their messages. Restart the server for other changes.

## Related

- [Commands](../reference/commands.md)
- [Troubleshooting](troubleshooting.md)
