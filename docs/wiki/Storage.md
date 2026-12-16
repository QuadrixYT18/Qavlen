# Storage

**English** · [Deutsch am Ende der Seite](#deutsch)

`qavlen-storage` provides pooled JDBC access with HikariCP. With the Qavlen Gradle
plugin, select the database and its driver is added to the runtime classpath.

```kotlin
qavlen {
    modules {
        storage("mariadb") // default for storage()
    }
}
```

Other choices are `postgresql`, `sqlite`, `mongodb` and `h2`. Use `storage("none")`
for SQL without a managed driver. H2 accepts a JDBC URL through `Database.builder`.
Manual Maven/JitPack installations still need the corresponding JDBC driver.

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

```java
Database database = Database.postgresql("localhost", 5432, "game").credentials(user, password).connect();
List<String> names = database.query("SELECT name FROM players WHERE coins > ?", row -> row.getString(1), 100);
```

For asynchronous reads, Java receives a `CompletableFuture`:

```java
database.queryFirstAsync(
        "SELECT coins FROM players WHERE uuid = ?",
        row -> row.getLong(1),
        player.getUniqueId().toString())
    .thenAccept(coins -> logger.info("Player balance: " + coins));
```

- All values are bound as prepared statement parameters; nothing is concatenated into SQL. Enums are bound by name and `Instant` as timestamp.
- `query`, `queryFirst`, `update`, `insert` (returns the generated key) and `batch` exist synchronously and as `...Async` variants returning `CompletableFuture`. `queryFirst` stops after mapping the first row.
- `transaction { session -> ... }` commits when the block returns and rolls back when it throws.
- Asynchronous calls run on a thread pool sized like the connection pool, so waiting work queues in memory instead of occupying threads.
- `forbidBlockingWhen` makes synchronous calls throw while the check is true, which catches accidental queries on a game thread.
- `queryTimeout(Duration)` cancels statements that run longer; without it, statements have no time limit.
- `close()` waits for running queries and closes the pool. Asynchronous calls after that complete exceptionally.
- `driver(className)` loads a driver explicitly, which helps in plugin class loaders.

## Migrations

Migrations are recorded in `qavlen_schema_history` with a checksum. Each runs in its own transaction; an edited migration that was already applied is reported. PostgreSQL rolls back failed DDL, MariaDB commits DDL implicitly, so keep MariaDB migrations small.

## Settings in configurations

`DatabaseSettings` holds everything needed to connect and can be part of a [typed configuration](Configuration.md#binding-a-section-to-a-class):

```kotlin
@Configuration
data class PluginConfig(val database: DatabaseSettings = DatabaseSettings(database = "coins"))

val config = Configs.open<PluginConfig>(path) { environment("COINS") } // COINS_DATABASE_PASSWORD stays out of the file
val database = Database.connect(config.value.database)
```

Java can build settings directly or bind them through the Java configuration
API. Keep secrets in environment variables or your deployment's secret store:

```java
var settings = new DatabaseSettings(
    DatabaseType.MARIADB,
    "localhost",
    3306,
    "coins",
    System.getenv().getOrDefault("DB_USER", "root"),
    System.getenv("DB_PASSWORD"));
try (var database = Database.connect(settings)) {
    // Use database.query/update here.
}
```

`type` selects MariaDB, PostgreSQL or SQLite and the default port; `url` replaces the generated JDBC URL, for example for H2. `toString()` never prints the password. `Database.builder(settings)` returns a builder for further options.

## SQLite

With `DatabaseType.SQLITE`, `database` is the path of the database file; host, port, username and password are ignored. The pool uses a single connection, because SQLite allows only one writer at a time. Add `org.xerial:sqlite-jdbc` as driver.

### Dedicated SQLite module

Select `storageSqlite()` in the Qavlen plugin or add `qavlen-storage-sqlite` to a project using the BOM. Start with `SQLiteSettings.builder()` and call `file(path)` for persistent storage or `inMemory()` for a connection-local database. Open either via `SQLiteDatabase.open(settings)` and close it with Kotlin `use` or Java try-with-resources.

`SQLiteDatabase` serializes operations on one connection. It supports prepared queries, generated keys, batch writes, transactions and savepoints. `SQLiteMigrations` tracks applied SQL migrations. WAL is for file databases. Use `checkpoint()` to flush WAL pages and `backup(path)` for a consistent snapshot. Close all connections and stop other writers before restoring a database file.

For Shadow, preserve the `org.sqlite` package and the native resources bundled in the SQLite JDBC driver. Avoid minimizing the driver or excluding its service metadata. Ship the runtime dependencies together if you use a distribution instead of a shaded JAR.

### MongoDB

Select `storageMongodb()` or add `qavlen-storage-mongodb`. Pass the connection string through runtime configuration, for example `MONGODB_URI`. Use `MongoStorage` with `MongoSettings` to get typed collections and close the client after use. The official driver handles Atlas SRV records, TLS, authentication and replica-set discovery through the connection string.

Qavlen provides filters, CRUD, upserts, sorting, paging and async helpers. Use `nativeCollection` or `nativeDatabase` for driver features such as compound and TTL indexes, sessions and cursor options. Select a codec registry for custom document classes. Close cursors and change streams when done. Transactions and change streams require a replica set or sharded cluster. Operations inside a transaction must pass its `ClientSession` to the driver. MongoDB credentials belong in environment variables or your deployment's secret store.

The same MongoDB flow in Java uses `MongoSettings.Builder` and a typed BSON
collection:

```java
String uri = System.getenv("MONGODB_URI");
var settings = MongoSettings.builder().uri(uri).database("qavlen").build();
try (var mongo = MongoStorage.connect(settings)) {
    var players = mongo.collection("players", BsonDocument.class);
    players.findOneAndUpdate(
        Filters.eq("uuid", playerId),
        Updates.inc("coins", 10),
        true);
    var topPlayers = players.page(
        Filters.gte("coins", 100),
        Sorts.descending("coins"),
        0,
        10);
}
```

The Java example needs the MongoDB driver types shown in the imports (`Filters`,
`Updates`, `Sorts`, and `BsonDocument`). The Gradle plugin adds the selected
Qavlen module; it does not add MongoDB configuration secrets to your project.

```kotlin
val database = Database.connect(DatabaseSettings(type = DatabaseType.SQLITE, database = dataFolder.resolve("data.db").toString()))
```

## Switching databases

`DatabaseMigrationManager` copies all data when the configured database changes, for example from SQLite to MariaDB. A `DatabaseMigrationStateStore` file records which database is active; it holds a hash of URL and user, never credentials.

```kotlin
val manager = DatabaseMigrationManager(DatabaseMigrationStateStore(dataFolder.resolve("storage-state.properties")))
manager.initializeActive(oldSettings) // once, for the database that is in use today

manager.prepare(newSettings, oldConnection = { oldDataSource.connection }, newConnection = { newDataSource.connection }, oldConfig = oldSettings)
```

- `prepare` does nothing when the new settings are the recorded database. Otherwise it creates every table with its columns and primary key in the new database and copies the rows in batches.
- The target must be empty. The copy runs in one transaction on the target and is committed only when the row counts of all tables match.
- While copying, the state is `IN_PROGRESS`. If anything fails, the old database stays the active one and `prepare` refuses to run again until the state file is fixed, so a half-filled target is never used by accident.
- Tables with auto-increment columns, foreign keys or secondary and unique indexes are rejected before anything is written. Column types are mapped through `DatabaseDialect` (`MySQLDialect`, `PostgreSQLDialect`, `SQLiteDialect`).

There is no ORM; map rows with `RowMapper`.

## Optional caching

Caching is optional. Select `cache()` for the local Caffeine cache; add
`redis()` only when values need to be shared between processes.

```kotlin
val profiles = LocalCache.builder()
    .maximumSize(10_000)
    .expireAfterWrite(Duration.ofMinutes(10))
    .build<UUID, Profile>()
val profile = profiles.get(uuid) { loadProfile(it) }
```

```java
LocalCache<UUID, Profile> profiles = LocalCache.builder()
    .maximumSize(10_000)
    .expireAfterWrite(Duration.ofMinutes(10))
    .build();
Profile profile = profiles.get(uuid, this::loadProfile);
```

`getAsync` shares one load for concurrent callers. Null results and failures
are not cached. Expiration can use write or access time, and `stats()` reports
hits, misses and evictions.

For Redis, create and close the client with the application, then use a
namespace per cache:

```kotlin
val redis = RedisClient.create("redis://localhost:6379")
val sessions = RedisCache.builder<UUID, Session>(redis, "sessions", Session::class.java)
    .expireAfterWrite(Duration.ofMinutes(30))
    .build()
```

```java
RedisClient redis = RedisClient.create("redis://localhost:6379");
RedisCache<UUID, Session> sessions = RedisCache.<UUID, Session>builder(
        redis, "sessions", Session.class)
    .expireAfterWrite(Duration.ofMinutes(30))
    .build();
```

Values are JSON-encoded, TTLs are applied atomically, and `invalidateAll()`
uses Redis `SCAN`. The cache owns neither the Redis client nor its lifecycle.

## Deutsch

Storage enthält SQL-Verbindungen mit Connection-Pool, Migrationen, SQLite und MongoDB. Wähle den Treiber im Gradle-Plugin, zum Beispiel `storage("mariadb")`, `storageSqlite()` oder `storageMongodb()`; so wird der passende Treiber zur Laufzeit ergänzt. Bei manueller Installation fügst du den jeweiligen Treiber selbst hinzu. SQL-Werte werden als Parameter gebunden; nutze asynchrone Methoden, wenn Abfragen nicht den Serverthread blockieren dürfen. Zugangsdaten gehören in Umgebungsvariablen oder einen Secret Store. Lokaler Cache und Redis sind optionale Unterfunktionen und keine Pflicht für Storage.
