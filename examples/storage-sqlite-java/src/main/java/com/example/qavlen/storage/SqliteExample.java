package com.example.qavlen.storage;

import de.quadrixyt.qavlen.storage.RowMapper;
import de.quadrixyt.qavlen.storage.sqlite.SQLiteDatabase;
import de.quadrixyt.qavlen.storage.sqlite.SQLiteMigrations;
import de.quadrixyt.qavlen.storage.sqlite.SQLiteSettings;
import java.nio.file.Path;

public final class SqliteExample {
    private SqliteExample() {}

    public static void main(String[] args) {
        var settings = SQLiteSettings.builder()
            .file(Path.of("data", "players.db"))
            .wal(true)
            .foreignKeys(true)
            .busyTimeout(java.time.Duration.ofSeconds(5))
            .build();
        try (var database = SQLiteDatabase.open(settings)) {
            new SQLiteMigrations(database)
                .add(1, "create player table", "CREATE TABLE players (id TEXT PRIMARY KEY, score INTEGER NOT NULL)")
                .migrate();
            database.update(
                "INSERT INTO players (id, score) VALUES (?, ?) ON CONFLICT(id) DO UPDATE SET score=excluded.score",
                "demo",
                10
            );
            Integer score = database.queryFirst(
                "SELECT score FROM players WHERE id = ?",
                (RowMapper<Integer>) row -> row.getInt("score"),
                "demo"
            );
            System.out.println("Player score: " + score);
            database.backup(Path.of("data", "backups", "players-" + System.currentTimeMillis() + ".db"));
        }
    }
}
