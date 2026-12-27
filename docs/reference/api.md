---
title: Developer API
nav_order: 4
parent: Reference
---

# Developer API

Add EzAuction as a soft dependency:

```yaml
softdepend: [EzAuction]
```

Other plugins hook in through [Bukkit events](events.md) and the listing-limit service below. There is currently no public accessor for `AuctionManager`.

## Listing limits

Register an `AuctionListingLimitResolver` to give players different listing caps (ranks, islands, progression). EzAuction looks it up while it enables, so your plugin must load first.

```java
public final class AuctionLimitPlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        AuctionListingLimitResolver resolver =
                (sellerId, baseLimit) -> baseLimit + getConfig().getInt("extra-slots." + sellerId, 0);
        getServer().getServicesManager().register(
                AuctionListingLimitResolver.class, resolver, this, ServicePriority.Normal);
    }
}
```

```yaml
# plugin.yml
name: AuctionLimitPlugin
version: 1.0.0
main: com.example.AuctionLimitPlugin
api-version: '1.21'
loadbefore: [EzAuction]
```

## Related

- [Events](events.md)
- [Contributing](https://github.com/ez-plugins/EzAuction/blob/main/CONTRIBUTING.md)
