package de.quadrixyt.qavlen.storage.sqlite

import de.quadrixyt.qavlen.storage.DatabaseException
import de.quadrixyt.qavlen.storage.RowMapper
import de.quadrixyt.qavlen.storage.TransactionWork
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.CompletableFuture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SQLiteDatabaseTest {
    @field:TempDir
    lateinit var directory: Path

    @Test
    fun `file database creates directories applies pragmas and executes typed statements`() {
        val file = directory.resolve("nested path/database#test.db")
        SQLiteDatabase.open {
            file(file)
            wal(true)
            foreignKeys(true)
            busyTimeout(Duration.ofMillis(1200))
            pragma("synchronous", "NORMAL")
        }.use { database ->
            database.update("CREATE TABLE players (id TEXT PRIMARY KEY, score INTEGER NOT NULL)")
            database.update("INSERT INTO players VALUES (?, ?)", "player", 17)
            val score = database.queryFirst("SELECT score FROM players WHERE id = ?", RowMapper { it.getInt(1) }, "player")
            assertEquals(17, score)
            assertEquals(1200, database.queryFirst("PRAGMA busy_timeout", RowMapper { it.getInt(1) }))
            assertEquals("wal", database.queryFirst("PRAGMA journal_mode", RowMapper { it.getString(1) }))
            assertEquals(1, database.queryFirst("PRAGMA foreign_keys", RowMapper { it.getInt(1) }))
            assertEquals(1, database.queryFirst("PRAGMA synchronous", RowMapper { it.getInt(1) }))
        }
        assertEquals(true, Files.exists(file))
    }

    @Test
    fun `in memory database supports transactions and savepoints`() {
        SQLiteDatabase.open {
            inMemory()
            wal(false)
        }.use { database ->
            database.update("CREATE TABLE values_table (value INTEGER NOT NULL)")
            database.transaction(
                TransactionWork { session ->
                    session.update("INSERT INTO values_table VALUES (?)", 1)
                    database.savepoint(
                        "one",
                        TransactionWork { nested ->
                            nested.update("INSERT INTO values_table VALUES (?)", 2)
                            "saved"
                        },
                    )
                },
            )
            assertEquals(2, database.query("SELECT value FROM values_table", RowMapper { it.getInt(1) }).size)
            assertFailsWith<IllegalArgumentException> { database.savepoint("bad-name", TransactionWork { "unused" }) }
        }
    }

    @Test
    fun `failed transaction rolls back and async operations complete`() {
        SQLiteDatabase.open {
            inMemory()
            wal(false)
        }.use { database ->
            database.update("CREATE TABLE values_table (value INTEGER NOT NULL)")
            assertFailsWith<IllegalStateException> {
                database.transaction(
                    TransactionWork { session ->
                        session.update("INSERT INTO values_table VALUES (?)", 1)
                        error("rollback")
                    },
                )
            }
            assertNull(database.queryFirst("SELECT value FROM values_table", RowMapper { it.getInt(1) }))
            database.updateAsync("INSERT INTO values_table VALUES (?)", 3).join()
            assertEquals(3, database.queryFirstAsync("SELECT value FROM values_table", RowMapper { it.getInt(1) }).join())
        }
    }

    @Test
    fun `snapshot backup restores to another database file`() {
        val source = directory.resolve("source.db")
        val backup = directory.resolve("backup/snapshot.db")
        val restored = directory.resolve("restored.db")
        SQLiteDatabase.open {
            file(source)
            wal(true)
        }.use { database ->
            database.update("CREATE TABLE players (name TEXT NOT NULL)")
            database.update("INSERT INTO players VALUES (?)", "Alex")
            assertNotNull(database.backup(backup))
        }
        SQLiteDatabase.restore(backup, restored)
        SQLiteDatabase.open {
            file(restored)
            wal(false)
        }.use { database ->
            assertEquals("Alex", database.queryFirst("SELECT name FROM players", RowMapper { it.getString(1) }))
            assertFailsWith<IllegalArgumentException> { database.backup(restored) }
        }
    }

    @Test
    fun `migrations run once and detect changed definitions`() {
        SQLiteDatabase.open {
            inMemory()
            wal(false)
        }.use { database ->
            val migrations = SQLiteMigrations(database)
                .add(1, "create table", "CREATE TABLE players (id TEXT PRIMARY KEY)")
                .add(2, "add column", "ALTER TABLE players ADD COLUMN score INTEGER NOT NULL DEFAULT 0")
            assertEquals(listOf(1, 2), migrations.migrate())
            assertEquals(emptyList(), migrations.migrate())
            assertFailsWith<IllegalStateException> {
                SQLiteMigrations(database)
                    .add(1, "edited", "CREATE TABLE players (uuid TEXT PRIMARY KEY)")
                    .add(2, "add column", "ALTER TABLE players ADD COLUMN score INTEGER NOT NULL DEFAULT 0")
                    .migrate()
            }
        }
    }

    @Test
    fun `generated keys upsert and parameter batches preserve expected values`() {
        SQLiteDatabase.open { inMemory() }.use { database ->
            database.update("CREATE TABLE players (id INTEGER PRIMARY KEY, name TEXT UNIQUE NOT NULL, score INTEGER)")
            assertEquals(1L, database.insert("INSERT INTO players (name, score) VALUES (?, ?)", "Alex", 10))
            assertNull(database.insert("INSERT OR IGNORE INTO players (name, score) VALUES (?, ?)", "Alex", 50))
            database.update(
                "INSERT INTO players (name, score) VALUES (?, ?) ON CONFLICT(name) DO UPDATE SET score=excluded.score",
                "Alex",
                12,
            )
            assertFailsWith<DatabaseException> {
                database.transaction { session ->
                    session.batch("INSERT INTO players (name, score) VALUES (?, ?)", listOf(listOf("Robin", 3), listOf("Alex", 5)))
                }
            }
            assertEquals(listOf(12), database.query("SELECT score FROM players", RowMapper { it.getInt(1) }))
        }
    }

    @Test
    fun `concurrent writers are serialized and competing handles report lock contention`() {
        val file = directory.resolve("locking.db")
        SQLiteDatabase.open { file(file) }.use { writer ->
            SQLiteDatabase.open {
                file(file)
                busyTimeout(Duration.ZERO)
            }.use { other ->
                writer.update("CREATE TABLE events (id INTEGER PRIMARY KEY, value INTEGER)")
                writer.transaction { session ->
                    session.update("INSERT INTO events (value) VALUES (10)")
                    val blocked = assertFailsWith<DatabaseException> { other.update("INSERT INTO events (value) VALUES (20)") }
                    assertTrue(SQLiteDatabase.isLockContention(blocked))
                }
            }
            val writes = (1..25).map { writer.updateAsync("INSERT INTO events (value) VALUES (?)", it) }
            CompletableFuture.allOf(*writes.toTypedArray()).join()
            writer.checkpoint()
            assertEquals(26, writer.queryFirst("SELECT count(*) FROM events", RowMapper { it.getInt(1) }))
        }
    }

    @Test
    fun `failed migration rolls back schema changes and releases the connection on close`() {
        val file = directory.resolve("migrate.db")
        val database = SQLiteDatabase.open { file(file) }
        database.use {
            val migrations = SQLiteMigrations(database)
                .add(1, "create table", "CREATE TABLE players (id INTEGER PRIMARY KEY)")
                .add(2, "invalid", "INSERT INTO unknown VALUES (1)")
            assertFailsWith<DatabaseException> { migrations.migrate() }
            assertNull(database.queryFirst("SELECT name FROM sqlite_master WHERE name='players'", RowMapper { it.getString(1) }))
        }
        assertTrue(database.updateAsync("SELECT 1").isCompletedExceptionally)
        assertTrue(Files.deleteIfExists(file))
    }
}
