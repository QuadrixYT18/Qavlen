---
icon: database
---

# Storage

`qavlen-storage` gives you **pooled JDBC access** (HikariCP) with migrations. Two optional modules add embedded **SQLite** and **MongoDB**. There is no ORM: you map rows with a `RowMapper`.

| Module | Artifact | Selector |
| --- | --- | --- |
| SQL (MariaDB, PostgreSQL, H2, …) | `qavlen-storage` | `storage()` |
| Embedded SQLite | `qavlen-storage-sqlite` | `storageSqlite()` |
| MongoDB | `qavlen-storage-mongodb` | `storageMongodb()` |

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    modules {
        storage("mariadb") // default for storage()
    }
}
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
qavlen {
    modules {
        storage('mariadb')
    }
}
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-storage</artifactId>
</dependency>
<!-- Maven: add your JDBC driver yourself, for example MariaDB -->
```
{% endtab %}
{% endtabs %}

Other choices for `storage(...)`: `postgresql`, `sqlite`, `mongodb`, `h2` or `none` (SQL without a managed driver). With the Gradle plugin the JDBC driver is added automatically; with Maven you add it yourself.

## Connect and query

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val database = Database.mariadb("localhost", 3306, "game")
    .credentials(user, password)
    .poolSize(8)
    .forbidBlockingWhen(Bukkit::isPrimaryThread)
    .connect()

Migrations(database)
    .add(1, "create players", "CREATE TABLE players (uuid CHAR(36) PRIMARY KEY, coins BIGINT NOT NULL)")
    .migrate()

database.queryFirstAsync("SELECT coins FROM players WHERE uuid = ?", { it.getLong(1) }, player.uniqueId.toString())
    .thenAccept { coins -> logger.info("Player balance: $coins") }
```
{% endtab %}

{% tab title="Java" %}
```java
Database database = Database.postgresql("localhost", 5432, "game").credentials(user, password).connect();
List<String> names = database.query("SELECT name FROM players WHERE coins > ?", row -> row.getString(1), 100);

database.queryFirstAsync(
        "SELECT coins FROM players WHERE uuid = ?",
        row -> row.getLong(1),
        player.getUniqueId().toString())
    .thenAccept(coins -> logger.info("Player balance: " + coins));
```
{% endtab %}
{% endtabs %}

### Good to know

- All values are bound as **prepared statement parameters**. Nothing is concatenated into SQL.
- `query`, `queryFirst`, `update`, `insert` (returns the generated key) and `batch` exist synchronously and as `...Async` variants returning `CompletableFuture`.
- `transaction { session -> ... }` commits when the block returns and rolls back when it throws.
- `forbidBlockingWhen` makes synchronous calls **throw** while the check is true. This catches accidental queries on a game thread.
- `queryTimeout(Duration)` cancels statements that run too long.
- `close()` waits for running queries and closes the pool.

{% hint style="warning" %}
On a Minecraft server never run blocking queries on the main thread. Use the `...Async` methods and `forbidBlockingWhen`.
{% endhint %}

## Migrations

Migrations are recorded in the table `qavlen_schema_history` with a checksum. Each migration runs in its own transaction, and an already applied migration that was edited later is reported.

## Settings in configurations

`DatabaseSettings` holds everything needed to connect and can be part of a [typed configuration](config.md). Keep secrets in environment variables.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
@Configuration
data class PluginConfig(val database: DatabaseSettings = DatabaseSettings(database = "coins"))

val config = Configs.open<PluginConfig>(path) { environment("COINS") } // COINS_DATABASE_PASSWORD stays out of the file
val database = Database.connect(config.value.database)
```
{% endtab %}

{% tab title="Java" %}
```java
var settings = new DatabaseSettings(
    DatabaseType.MARIADB, "localhost", 3306, "coins",
    System.getenv().getOrDefault("DB_USER", "root"),
    System.getenv("DB_PASSWORD"));
try (var database = Database.connect(settings)) {
    // database.query / database.update
}
```
{% endtab %}
{% endtabs %}

`toString()` never prints the password.

## SQLite

Select `storageSqlite()` for an embedded database in a single file. Start with `SQLiteSettings.builder()` and call `file(path)` for persistent storage or `inMemory` for tests.

- `SQLiteDatabase` serializes operations on one connection and supports prepared queries, generated keys, batch writes, transactions and savepoints.
- `SQLiteMigrations` tracks applied migrations. WAL mode and snapshots are supported.
- With Shadow, keep the `org.sqlite` package and the native resources of the SQLite driver intact. Do not minimize the driver or exclude its service metadata.

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen { modules { storageSqlite() } }
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
qavlen { modules { storageSqlite() } }
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-storage-sqlite</artifactId>
</dependency>
```
{% endtab %}
{% endtabs %}

## MongoDB

Select `storageMongodb()`. Pass the connection string through runtime configuration, for example `MONGODB_URI`. `MongoStorage` with `MongoSettings` gives you typed collections with filters, CRUD, upserts, sorting, paging and async helpers. Use `nativeCollection` or `nativeDatabase` for driver features such as TTL indexes or sessions.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val settings = MongoSettings.builder().uri(System.getenv("MONGODB_URI")).database("qavlen").build()
MongoStorage.connect(settings).use { mongo ->
    val players = mongo.collection("players", BsonDocument::class.java)
    players.findOneAndUpdate(Filters.eq("uuid", playerId), Updates.inc("coins", 10), true)
    val topPlayers = players.page(Filters.gte("coins", 100), Sorts.descending("coins"), 0, 10)
}
```
{% endtab %}

{% tab title="Java" %}
```java
String uri = System.getenv("MONGODB_URI");
var settings = MongoSettings.builder().uri(uri).database("qavlen").build();
try (var mongo = MongoStorage.connect(settings)) {
    var players = mongo.collection("players", BsonDocument.class);
    players.findOneAndUpdate(Filters.eq("uuid", playerId), Updates.inc("coins", 10), true);
    var topPlayers = players.page(Filters.gte("coins", 100), Sorts.descending("coins"), 0, 10);
}
```
{% endtab %}
{% endtabs %}

{% hint style="info" %}
MongoDB transactions and change streams require a replica set or a sharded deployment.
{% endhint %}

## Switching databases

`DatabaseMigrationManager` copies all data when the configured database changes, for example from SQLite to MariaDB. A state file records which database is active.

- The target database must be **empty**.
- The copy runs in one transaction and is committed only when the row counts of all tables match.
- If anything fails, the old database stays active.
- Tables with auto-increment columns, foreign keys or secondary and unique indexes are rejected before anything is written.
