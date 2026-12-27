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
- Listings, orders, returns, history and market data are saved and read back before anything is closed.

The reload is refused and nothing changes when:

- a configuration file is not valid YAML,
- the data cannot be saved and read back (for example, MySQL is down or the disk is full),
- the storage settings in `auction-storage.yml` changed, which needs a server restart,
- MySQL is configured but the plugin fell back to YAML files, which needs a server restart.

If the plugin cannot start again after these checks, it is disabled. Check the console and restart the server.

On Folia a reload only applies `restrictions`, `sales-tax` and their messages. Restart the server for other changes.

## Related

- [Commands](../reference/commands.md)
- [Troubleshooting](troubleshooting.md)
