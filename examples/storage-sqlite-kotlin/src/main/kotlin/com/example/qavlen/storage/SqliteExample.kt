package com.example.qavlen.storage

import de.quadrixyt.qavlen.storage.RowMapper
import de.quadrixyt.qavlen.storage.sqlite.SQLiteDatabase
import de.quadrixyt.qavlen.storage.sqlite.SQLiteMigrations
import java.nio.file.Path

fun main() {
    SQLiteDatabase.open {
        file(Path.of("data", "players.db"))
        wal(true)
        foreignKeys(true)
        pragma("synchronous", "NORMAL")
    }.use { database ->
        SQLiteMigrations(database)
            .add(1, "create player table", "CREATE TABLE players (id TEXT PRIMARY KEY, score INTEGER NOT NULL)")
            .migrate()
        database.update("INSERT INTO players (id, score) VALUES (?, ?) ON CONFLICT(id) DO UPDATE SET score=excluded.score", "demo", 10)
        val score = database.queryFirst("SELECT score FROM players WHERE id = ?", RowMapper { it.getInt("score") }, "demo")
        println("Player score: $score")
        database.backup(Path.of("data", "backups", "players-${System.currentTimeMillis()}.db"))
    }
}
