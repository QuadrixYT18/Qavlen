package de.quadrixyt.qavlen.storage.sqlite

import de.quadrixyt.qavlen.storage.Migration
import de.quadrixyt.qavlen.storage.RowMapper
import java.util.zip.CRC32

/** Applies the existing Qavlen SQL migrations to a SQLite database. */
public class SQLiteMigrations @JvmOverloads constructor(
    private val database: SQLiteDatabase,
    private val table: String = "qavlen_schema_history",
) {
    private val migrations = sortedMapOf<Int, Migration>()

    init {
        require(TABLE_NAME.matches(table)) { "Invalid migration history table name" }
    }

    public fun add(version: Int, description: String, vararg statements: String): SQLiteMigrations = add(
        Migration(version, description, statements.toList()),
    )

    public fun add(migration: Migration): SQLiteMigrations = apply {
        require(migrations.putIfAbsent(migration.version, migration) == null) {
            "Migration ${migration.version} is defined twice"
        }
    }

    /** Runs pending migrations in order and rejects changes to migrations already applied. */
    public fun migrate(): List<Int> = database.transaction { session ->
        session.update(
            "CREATE TABLE IF NOT EXISTS $table (version INTEGER PRIMARY KEY, description TEXT NOT NULL, " +
                "checksum INTEGER NOT NULL, applied_at TEXT NOT NULL)",
        )
        val applied = session.query(
            "SELECT version, checksum FROM $table",
            RowMapper { row -> row.getInt(1) to row.getLong(2) },
        ).toMap()
        applied.forEach { (version, checksum) ->
            val migration = migrations[version]
                ?: throw IllegalStateException("Database has migration $version, which this version does not know")
            check(checksum(migration) == checksum) {
                "Migration $version '${migration.description}' was changed after it was applied"
            }
        }
        migrations.values.filter { it.version !in applied }.map { migration ->
            migration.statements.forEach { session.update(it) }
            session.update(
                "INSERT INTO $table (version, description, checksum, applied_at) VALUES (?, ?, ?, CURRENT_TIMESTAMP)",
                migration.version,
                migration.description.take(200),
                checksum(migration),
            )
            migration.version
        }
    }

    private companion object {
        val TABLE_NAME = Regex("[A-Za-z_][A-Za-z0-9_]{0,62}")

        fun checksum(migration: Migration): Long = CRC32().apply {
            migration.statements.forEach { update(it.trim().toByteArray()) }
        }.value
    }
}
