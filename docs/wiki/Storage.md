# Datenbanken und Cache

**Deutsch** · [English](Storage-EN.md)

`qavlen-storage` bietet gepoolte JDBC-Verbindungen mit HikariCP. Wähle im Gradle-Plugin den Treiber, etwa `storage("mariadb")` oder `storage("postgresql")`. Qavlen ergänzt den Laufzeittreiber. Bei manueller Installation musst du ihn selbst hinzufügen. `storage("none")` lässt die Treiberauswahl offen.

```kotlin
qavlen {
    modules {
        storage("mariadb") // default for storage()
    }
}
```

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

```java
database.queryFirstAsync(
        "SELECT coins FROM players WHERE uuid = ?",
        row -> row.getLong(1),
        player.getUniqueId().toString())
    .thenAccept(coins -> logger.info("Player balance: " + coins));
```

Weitere Treiber sind über `storage("postgresql")`, `storageSqlite()`, `storageMongodb()` und `storage("h2")` auswählbar. Bei H2 lässt sich die JDBC-URL über `Database.builder` setzen.

## Abfragen und Verbindungen

`query` liefert eine Liste, `queryFirst` liest höchstens eine Zeile. Mit `update` änderst du Datensätze, `insert` liefert den erzeugten Schlüssel und `batch` fasst Schreibvorgänge zusammen. Für diese Methoden gibt es asynchrone Varianten mit dem Suffix `Async`, die ein `CompletableFuture` zurückgeben.

Parameter werden an ein vorbereitetes SQL-Statement gebunden. Enums werden über ihren Namen und `Instant` als Zeitstempel übergeben. So bleiben Werte von der SQL-Anweisung getrennt. Innerhalb von `transaction { session -> ... }` werden Änderungen bei erfolgreichem Abschluss bestätigt. Bei einer Ausnahme wird zurückgerollt.

Der asynchrone Threadpool orientiert sich an der Größe des Verbindungspools. `forbidBlockingWhen` verhindert synchrone Zugriffe auf einem Thread, für den die übergebene Prüfung zutrifft. Mit `queryTimeout(Duration)` begrenzt du die Laufzeit von Statements. `driver(className)` lädt einen JDBC-Treiber bei Bedarf ausdrücklich, etwa bei getrennten Plugin-Classloadern.

`close()` schließt den Pool und wartet auf laufende Abfragen. Spätere asynchrone Aufrufe werden mit einem Fehler abgeschlossen.

## Migrationen

Migrationen werden mit Prüfsumme in `qavlen_schema_history` verzeichnet. Jede läuft in einer Transaktion. Geänderte, bereits angewendete Migrationen werden gemeldet. MariaDB bestätigt bestimmte DDL-Anweisungen implizit, daher sollten einzelne Schritte klein bleiben.

## Einstellungen in Konfigurationen

`DatabaseSettings` lässt sich in eine typisierte Konfiguration einbinden. Der Typ bestimmt Standardport und JDBC-URL. Eine eigene URL unterstützt beispielsweise H2. Passwörter werden in der Textdarstellung ausgeblendet. Lade Geheimnisse aus der Umgebung oder einem Secret Store.

```kotlin
@Configuration
data class PluginConfig(val database: DatabaseSettings = DatabaseSettings(database = "coins"))

val config = Configs.open<PluginConfig>(path) { environment("COINS") } // COINS_DATABASE_PASSWORD stays out of the file
val database = Database.connect(config.value.database)
```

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

## SQLite

Mit `DatabaseType.SQLITE` ist der Datenbankname ein Dateipfad. Host und Zugangsdaten werden ignoriert. Der Pool nutzt eine Verbindung. Füge bei manueller Einbindung den SQLite-JDBC-Treiber hinzu.

### Eigenes SQLite-Modul

Wähle `storageSqlite()` und erstelle Einstellungen mit `SQLiteSettings.builder()`. `file(path)` speichert dauerhaft, `inMemory()` nutzt eine flüchtige Datenbank. Öffne sie mit `SQLiteDatabase.open(settings)` und schließe sie nach Gebrauch. Die API unterstützt Transaktionen, Savepoints, Batch-Aufrufe und Sicherungen. `SQLiteMigrations` verwaltet die Schemaänderungen. Zugriffe auf die einzelne Verbindung werden serialisiert.

WAL ist für Dateien verfügbar. `checkpoint()` schreibt WAL-Seiten zurück, `backup(path)` erstellt eine konsistente Sicherung. Schließe vor einer Wiederherstellung alle Verbindungen und stoppe andere Schreibzugriffe. Halte `org.sqlite` und seine nativen Ressourcen bei Shadow unverändert und lasse den Treiber bei der Minimierung vollständig enthalten.

### MongoDB

Wähle `storageMongodb()` und öffne `MongoStorage` mit `MongoSettings`. Lade die URI aus der Umgebung. Der Treiber wertet auch Atlas-SRV-Adressen, TLS und Authentifizierung aus der URI aus. Nutze typisierte Collections, Filter, CRUD, Sortierung und Paging. Für zusammengesetzte oder TTL-Indizes, Sessions und Cursoroptionen stehen `nativeCollection` und `nativeDatabase` bereit. Eigene Dokumentklassen benötigen gegebenenfalls eine Codec-Registry.

Schließe Cursor, Change Streams und Client. Transaktionen und Change Streams benötigen ein Replica Set oder einen Shard-Verbund. Übergib die Session an alle Operationen innerhalb einer Transaktion.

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

```kotlin
val database = Database.connect(DatabaseSettings(type = DatabaseType.SQLITE, database = dataFolder.resolve("data.db").toString()))
```

## Datenbank wechseln

`DatabaseMigrationManager` kopiert Tabellen bei einem Wechsel der Datenbank. Der Zustandspeicher enthält nur einen Hash der Verbindung und des Benutzers. Das Ziel muss leer sein. Die Kopie wird erst nach passenden Zeilenzahlen bestätigt. Nach einem Fehler bleibt die alte Datenbank aktiv und der Zustand muss geprüft werden. Tabellen mit Fremdschlüsseln, Auto-Inkrement oder zusätzlichen Indizes werden vor dem Schreiben abgelehnt. Qavlen bietet kein ORM, verwende `RowMapper`.

`initializeActive` hält die bisherige Datenbank einmalig fest. `prepare` überspringt die Kopie, wenn die Einstellungen bereits zur aktiven Datenbank gehören. Andernfalls kopiert es Tabellen und Primärschlüssel in Batches. Währenddessen steht der Zustand auf `IN_PROGRESS`. Nach einem Fehler verweigert `prepare` einen weiteren Versuch, bis du den Zustand geprüft und bereinigt hast. Auch zusätzliche eindeutige Indizes werden vor dem Schreiben abgelehnt.

```kotlin
val manager = DatabaseMigrationManager(DatabaseMigrationStateStore(dataFolder.resolve("storage-state.properties")))
manager.initializeActive(oldSettings) // once, for the database that is in use today

manager.prepare(newSettings, oldConnection = { oldDataSource.connection }, newConnection = { newDataSource.connection }, oldConfig = oldSettings)
```

## Optionaler Cache

`cache()` ergänzt lokalen Caffeine-Cache, `redis()` teilt Werte über Prozesse. `getAsync` bündelt gleichzeitige Ladeversuche. Fehler und null werden nicht gespeichert. Ablauf kann sich nach Zugriff oder Schreiben richten. `stats()` liefert Treffer und Verdrängungen. Redis-Werte werden als JSON gespeichert, TTLs atomar gesetzt. Erstelle und schließe den Redis-Client selbst und verwende einen eigenen Namensraum.

`stats()` enthält auch Fehlzugriffe. Bei Redis verwendet `invalidateAll()` den Befehl `SCAN` für den gewählten Namensraum. Der Cache schließt den übergebenen Redis-Client beim Beenden nicht.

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
