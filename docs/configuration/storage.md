---
title: auction-storage.yml
nav_order: 2
parent: Configuration
---

# Storage (`auction-storage.yml`)

YAML storage is the default and needs no setup. To use MySQL:

```yaml
type: mysql            # yaml or mysql
mysql:
  host: localhost
  port: 3306
  database: ezauction
  username: ezauction
  password: strongpassword
  table-prefix: ezauction_
```

If the database cannot be reached at startup, EzAuction logs the error and uses YAML storage.

{: .warning }
> **Do not share one database between several servers.** Each server loads the data at startup and overwrites buy orders and pending returns with its own copy.

The `use-ssl` and `pool` settings are accepted but not applied yet. Each operation opens its own connection with the MySQL driver's default SSL behaviour.

Switching backends does not move existing data. Restart the server after changing this file.

## Related

- [Configure MySQL](../guides/configure-mysql.md)
