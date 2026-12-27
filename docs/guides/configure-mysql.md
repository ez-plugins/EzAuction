---
title: Configure MySQL
nav_order: 2
parent: Step-by-Step Guides
---

# Configure MySQL

## 1. Create a database

```sql
CREATE DATABASE ezauction CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'ezauction'@'%' IDENTIFIED BY 'strongpassword';
GRANT ALL PRIVILEGES ON ezauction.* TO 'ezauction'@'%';
FLUSH PRIVILEGES;
```

## 2. Edit `plugins/EzAuction/auction-storage.yml`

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

## 3. Restart the server

Check the log for MySQL errors.

If the database cannot be reached at startup, EzAuction logs the error and uses YAML storage.

{: .warning }
> **Do not share one database between several servers.** Each server loads the data at startup and overwrites buy orders and pending returns with its own copy.

The `use-ssl` and `pool` settings are accepted but not applied yet. Each operation opens its own connection with the MySQL driver's default SSL behaviour.

## Related

- [Storage configuration](../configuration/storage.md)
- [Troubleshooting](../operations/troubleshooting.md)
