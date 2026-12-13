package de.quadrixyt.qavlen.storage.sqlite

import de.quadrixyt.qavlen.storage.DatabaseException
import de.quadrixyt.qavlen.storage.RowMapper
import de.quadrixyt.qavlen.storage.SqlSession
import de.quadrixyt.qavlen.storage.TransactionWork
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.SQLException
import java.sql.Statement
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** SQLite-specific options. SQLite uses one connection and serializes access to it. */
public class SQLiteSettings private constructor(builder: Builder) {
    public val file: Path? = builder.file
    public val wal: Boolean = builder.wal
    public val foreignKeys: Boolean = builder.foreignKeys
    public val busyTimeout: Duration = builder.busyTimeout
    public val pragmas: Map<String, String> = builder.pragmas.toMap()

    /** Java-friendly settings builder. */
    public class Builder {
        internal var file: Path? = null
        internal var wal: Boolean = true
        internal var foreignKeys: Boolean = true
        internal var busyTimeout: Duration = Duration.ofSeconds(5)
        internal val pragmas = linkedMapOf<String, String>()

        /** Selects a persistent database file. Parent directories are created when the database opens. */
        public fun file(path: Path): Builder = apply { file = path.toAbsolutePath().normalize() }

        /** Uses a private in-memory database for this handle. */
        public fun inMemory(): Builder = apply { file = null }

        public fun wal(enabled: Boolean): Builder = apply { wal = enabled }

        public fun foreignKeys(enabled: Boolean): Builder = apply { foreignKeys = enabled }

        /** SQLite's lock wait. A zero duration fails immediately on a locked database. */
        public fun busyTimeout(timeout: Duration): Builder = apply {
            require(!timeout.isNegative && timeout <= Duration.ofMillis(Int.MAX_VALUE.toLong())) {
                "Busy timeout must be between 0 and ${Int.MAX_VALUE} milliseconds"
            }
            busyTimeout = timeout
        }

        /** Sets an additional PRAGMA. Names are restricted to safe SQLite identifiers. */
        public fun pragma(name: String, value: String): Builder = apply {
            require(PRAGMA_NAME.matches(name)) { "Invalid PRAGMA name '$name'" }
            require(value.isNotBlank() && '\u0000' !in value) { "PRAGMA value must not be blank or contain NUL" }
            val key = name.lowercase()
            require(key !in MANAGED_PRAGMAS) { "Use the corresponding settings option for '$name'" }
            pragmas[key] = value
        }

        public fun build(): SQLiteSettings = SQLiteSettings(this)

        private companion object {
            val PRAGMA_NAME = Regex("[A-Za-z_][A-Za-z0-9_]*")
            val MANAGED_PRAGMAS = setOf("busy_timeout", "foreign_keys", "journal_mode")
        }
    }

    public companion object {
        @JvmStatic
        public fun builder(): Builder = Builder()

        /** Kotlin DSL for a configured SQLite database. */
        @JvmStatic
        public fun open(configure: Builder.() -> Unit): SQLiteDatabase = open(Builder().apply(configure).build())

        @JvmStatic
        public fun open(settings: SQLiteSettings): SQLiteDatabase = SQLiteDatabase.connect(settings)
    }
}

/** A single-connection SQLite database with serialized operations and snapshot-safe backups. */
public class SQLiteDatabase private constructor(
    private val connection: Connection,
    private val settings: SQLiteSettings,
) : SqlSession, AutoCloseable {
    private val lock = ReentrantLock()
    private val closing = AtomicBoolean()
    private val onExecutor = ThreadLocal<Boolean>()
    private val pending = ConcurrentHashMap.newKeySet<CompletableFuture<*>>()
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { task ->
        Thread(task, "qavlen-sqlite-${THREAD_IDS.incrementAndGet()}").apply { isDaemon = true }
    }

    override fun <T> query(sql: String, mapper: RowMapper<T>, vararg parameters: Any?): List<T> = locked {
        prepare(sql).use { statement ->
            statement.bind(parameters.asList())
            statement.executeQuery().use { rows -> buildList { while (rows.next()) add(mapper.map(rows)) } }
        }
    }

    override fun <T> queryFirst(sql: String, mapper: RowMapper<T>, vararg parameters: Any?): T? = locked {
        prepare(sql).use { statement ->
            statement.bind(parameters.asList())
            statement.executeQuery().use { rows -> if (rows.next()) mapper.map(rows) else null }
        }
    }

    /** Executes a prepared statement and returns the affected row count. */
    override fun update(sql: String, vararg parameters: Any?): Int = locked {
        prepare(sql).use { statement ->
            statement.bind(parameters.asList())
            statement.executeUpdate()
        }
    }

    /** Executes an insert and returns its generated row id when SQLite provides one. */
    override fun insert(sql: String, vararg parameters: Any?): Long? = locked {
        prepare(sql, Statement.RETURN_GENERATED_KEYS).use { statement ->
            statement.bind(parameters.asList())
            if (statement.executeUpdate() == 0) {
                null
            } else {
                statement.generatedKeys.use { keys -> if (keys.next()) keys.getLong(1) else null }
            }
        }
    }

    /** Executes each parameter row as a single JDBC batch. */
    override fun batch(sql: String, rows: List<List<Any?>>): IntArray = locked {
        val work = TransactionWork {
            prepare(sql).use { statement ->
                rows.forEach { row ->
                    statement.clearParameters()
                    statement.bind(row)
                    statement.addBatch()
                }
                statement.executeBatch()
            }
        }
        if (connection.autoCommit) transaction(work) else inSavepoint(connection.setSavepoint(), work)
    }

    /** Runs [work] atomically. Exceptions roll back the transaction and are rethrown. */
    public fun <T> transaction(work: TransactionWork<T>): T = locked {
        check(connection.autoCommit) { "Nested transactions are not supported; use savepoint()" }
        connection.autoCommit = false
        val result = try {
            work.run(this).also { connection.commit() }
        } catch (failure: Throwable) {
            runCatching {
                connection.rollback()
                connection.autoCommit = true
            }.onFailure { rollbackFailure ->
                failure.addSuppressed(rollbackFailure)
                runCatching(connection::close).exceptionOrNull()?.let(failure::addSuppressed)
            }
            throw failure
        }
        connection.autoCommit = true
        result
    }

    /** Runs [work] within a named SQLite savepoint; on failure only work since that savepoint is rolled back. */
    public fun <T> savepoint(name: String, work: TransactionWork<T>): T = locked {
        require(SAVEPOINT_NAME.matches(name)) { "Invalid savepoint name '$name'" }
        if (connection.autoCommit) {
            transaction { inSavepoint(connection.setSavepoint(name), work) }
        } else {
            inSavepoint(connection.setSavepoint(name), work)
        }
    }

    private fun <T> inSavepoint(savepoint: java.sql.Savepoint, work: TransactionWork<T>): T {
        try {
            return work.run(this).also { connection.releaseSavepoint(savepoint) }
        } catch (failure: Throwable) {
            runCatching {
                connection.rollback(savepoint)
                connection.releaseSavepoint(savepoint)
            }.exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
    }

    public fun <T> queryAsync(sql: String, mapper: RowMapper<T>, vararg parameters: Any?): CompletableFuture<List<T>> =
        submit { query(sql, mapper, *parameters) }

    public fun <T> queryFirstAsync(sql: String, mapper: RowMapper<T>, vararg parameters: Any?): CompletableFuture<T?> =
        submit { queryFirst(sql, mapper, *parameters) }

    public fun updateAsync(sql: String, vararg parameters: Any?): CompletableFuture<Int> =
        submit { update(sql, *parameters) }

    public fun insertAsync(sql: String, vararg parameters: Any?): CompletableFuture<Long?> =
        submit { insert(sql, *parameters) }

    public fun batchAsync(sql: String, rows: List<List<Any?>>): CompletableFuture<IntArray> = submit { batch(sql, rows) }

    public fun <T> transactionAsync(work: TransactionWork<T>): CompletableFuture<T> = submit { transaction(work) }

    /** Creates a consistent database snapshot with SQLite's `VACUUM INTO` operation. */
    public fun backup(destination: Path): Path = locked {
        val target = destination.toAbsolutePath().normalize()
        val parent = checkNotNull(target.parent)
        Files.createDirectories(parent)
        require(Files.notExists(target, LinkOption.NOFOLLOW_LINKS)) { "Backup destination already exists: $target" }
        val temporary = Files.createTempFile(parent, "qavlen-sqlite-backup-", ".db")
        try {
            connection.createStatement().use { statement ->
                statement.execute("VACUUM INTO '${temporary.toString().replace("'", "''")}'")
            }
            Files.move(temporary, target)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    /** Checkpoints the write-ahead log. It is a no-op when WAL is disabled. */
    public fun checkpoint(): Unit = locked {
        if (settings.wal && settings.file != null) connection.createStatement().use { it.execute("PRAGMA wal_checkpoint(PASSIVE)") }
    }

    override fun close() {
        check(!lock.isHeldByCurrentThread) { "Cannot close SQLite from inside a database operation" }
        if (!closing.compareAndSet(false, true)) return
        executor.shutdown()
        try {
            if (onExecutor.get() == true || !executor.awaitTermination(5, TimeUnit.SECONDS)) cancelPending()
        } catch (interrupted: InterruptedException) {
            cancelPending()
            Thread.currentThread().interrupt()
        } finally {
            lock.withLock { connection.close() }
        }
    }

    private fun cancelPending() {
        if (onExecutor.get() != true) executor.shutdownNow()
        pending.forEach { it.completeExceptionally(IllegalStateException("SQLite database is closed")) }
    }

    private fun <T> locked(block: () -> T): T = lock.withLock {
        check(!connection.isClosed && (!closing.get() || onExecutor.get() == true || lock.holdCount > 1)) {
            "SQLite database is closed"
        }
        try {
            block()
        } catch (failure: SQLException) {
            throw DatabaseException(failure.message ?: "SQLite operation failed", failure)
        }
    }

    private fun prepare(sql: String, keys: Int = Statement.NO_GENERATED_KEYS): PreparedStatement =
        connection.prepareStatement(sql, keys)

    private fun <T> submit(block: () -> T): CompletableFuture<T> {
        if (lock.isHeldByCurrentThread) {
            return CompletableFuture.failedFuture(IllegalStateException("Use synchronous operations inside SQLite callbacks"))
        }
        if (closing.get()) return CompletableFuture.failedFuture(IllegalStateException("SQLite database is closed"))
        val result = CompletableFuture<T>()
        pending += result
        result.whenComplete { _, _ -> pending.remove(result) }
        val task = try {
            executor.submit {
                if (!result.isDone) {
                    onExecutor.set(true)
                    try {
                        result.complete(block())
                    } catch (failure: Throwable) {
                        result.completeExceptionally(failure)
                    } finally {
                        onExecutor.remove()
                    }
                }
            }
        } catch (failure: RejectedExecutionException) {
            result.completeExceptionally(IllegalStateException("SQLite database is closed", failure))
            return result
        }
        result.whenComplete { _, _ -> if (result.isCancelled) task.cancel(true) }
        return result
    }

    public companion object {
        private val SAVEPOINT_NAME = Regex("[A-Za-z_][A-Za-z0-9_]*")
        private val THREAD_IDS = AtomicInteger()

        @JvmStatic
        public fun open(configure: SQLiteSettings.Builder.() -> Unit): SQLiteDatabase = SQLiteSettings.open(configure)

        @JvmStatic
        public fun open(settings: SQLiteSettings): SQLiteDatabase = SQLiteSettings.open(settings)

        /** SQLite primary/extended error codes for lock contention, through a Qavlen database exception. */
        @JvmStatic
        public fun isLockContention(failure: DatabaseException): Boolean {
            val primaryCode = (failure.cause as SQLException).errorCode and 0xff
            return primaryCode == SQLITE_BUSY || primaryCode == SQLITE_LOCKED
        }

        private const val SQLITE_BUSY = 5
        private const val SQLITE_LOCKED = 6

        internal fun connect(settings: SQLiteSettings): SQLiteDatabase {
            try {
                val file = settings.file
                file?.parent?.let(Files::createDirectories)
                val url = file?.let { "jdbc:sqlite:${it.toUri()}" } ?: "jdbc:sqlite::memory:"
                val connection = DriverManager.getConnection(url)
                try {
                    configure(connection, settings)
                    return SQLiteDatabase(connection, settings)
                } catch (failure: Throwable) {
                    runCatching(connection::close).exceptionOrNull()?.let(failure::addSuppressed)
                    throw failure
                }
            } catch (failure: SQLException) {
                throw DatabaseException(failure.message ?: "Could not open SQLite database", failure)
            } catch (failure: IOException) {
                throw IllegalStateException("Could not create SQLite database directory", failure)
            }
        }

        private fun configure(connection: Connection, settings: SQLiteSettings) {
            connection.createStatement().use { statement ->
                statement.execute("PRAGMA busy_timeout=${settings.busyTimeout.toMillis()}")
                statement.execute("PRAGMA foreign_keys=${if (settings.foreignKeys) "ON" else "OFF"}")
                if (settings.file != null) {
                    val journalMode = if (settings.wal) "wal" else "delete"
                    statement.executeQuery("PRAGMA journal_mode=$journalMode").use { rows ->
                        check(rows.next() && rows.getString(1).equals(journalMode, ignoreCase = true)) {
                            "SQLite could not enable journal mode $journalMode"
                        }
                    }
                }
                settings.pragmas.forEach { (name, value) -> statement.execute("PRAGMA $name=${quotePragma(value)}") }
            }
        }

        /** Restores a closed file database from a validated backup. */
        @JvmStatic
        public fun restore(backup: Path, destination: Path): Path {
            val source = backup.toAbsolutePath().normalize()
            val target = destination.toAbsolutePath().normalize()
            require(source != target) { "Restore source and destination must differ" }
            require(Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS) && Files.size(source) > 0) { "Invalid backup: $source" }
            require(Files.notExists(target, LinkOption.NOFOLLOW_LINKS) || Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) {
                "Restore destination must be a database file: $target"
            }
            for (file in listOf(source, target)) {
                for (suffix in listOf("-wal", "-shm", "-journal")) {
                    require(Files.notExists(file.resolveSibling("${file.fileName}$suffix"), LinkOption.NOFOLLOW_LINKS)) {
                        "Close and checkpoint the SQLite database before restoring: $file"
                    }
                }
            }
            val parent = checkNotNull(target.parent)
            Files.createDirectories(parent)
            val temporary = Files.createTempFile(parent, "qavlen-sqlite-restore-", ".db")
            try {
                Files.copy(source, temporary, StandardCopyOption.REPLACE_EXISTING)
                DriverManager.getConnection("jdbc:sqlite:${temporary.toUri()}?mode=ro&immutable=1").use { verification ->
                    verification.createStatement().use { statement ->
                        statement.executeQuery("PRAGMA quick_check").use { rows ->
                            require(rows.next() && rows.getString(1) == "ok") { "SQLite backup failed integrity verification" }
                        }
                    }
                }
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } finally {
                Files.deleteIfExists(temporary)
            }
            return target
        }

        private fun quotePragma(value: String): String = "'${value.replace("'", "''")}'"
    }
}

private fun PreparedStatement.bind(values: List<Any?>) {
    values.forEachIndexed { index, value ->
        when (value) {
            is Boolean -> setInt(index + 1, if (value) 1 else 0)
            is Instant -> setString(index + 1, value.toString())
            is UUID -> setString(index + 1, value.toString())
            else -> setObject(index + 1, value)
        }
    }
}
