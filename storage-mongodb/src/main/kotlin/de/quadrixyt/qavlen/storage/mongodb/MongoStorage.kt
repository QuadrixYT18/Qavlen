package de.quadrixyt.qavlen.storage.mongodb

import com.mongodb.ConnectionString
import com.mongodb.MongoClientSettings
import com.mongodb.bulk.BulkWriteResult
import com.mongodb.client.ChangeStreamIterable
import com.mongodb.client.ClientSession
import com.mongodb.client.MongoClient
import com.mongodb.client.MongoClients
import com.mongodb.client.MongoCollection
import com.mongodb.client.MongoCursor
import com.mongodb.client.MongoDatabase
import com.mongodb.client.gridfs.GridFSBucket
import com.mongodb.client.gridfs.GridFSBuckets
import com.mongodb.client.model.Accumulators
import com.mongodb.client.model.Aggregates
import com.mongodb.client.model.BulkWriteOptions
import com.mongodb.client.model.Filters
import com.mongodb.client.model.FindOneAndUpdateOptions
import com.mongodb.client.model.IndexOptions
import com.mongodb.client.model.Indexes
import com.mongodb.client.model.ReplaceOptions
import com.mongodb.client.model.ReturnDocument
import com.mongodb.client.model.Sorts
import com.mongodb.client.model.UpdateOptions
import com.mongodb.client.model.Updates
import com.mongodb.client.model.WriteModel
import com.mongodb.client.result.UpdateResult
import org.bson.BsonValue
import org.bson.codecs.Codec
import org.bson.codecs.configuration.CodecRegistries
import org.bson.codecs.configuration.CodecRegistry
import org.bson.codecs.pojo.PojoCodecProvider
import org.bson.conversions.Bson
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** Connection and codec configuration. Authentication, TLS and replica-set options can also be supplied in [uri]. */
public class MongoSettings private constructor(builder: Builder) {
    public val uri: String = builder.uri
    internal val connectionString: ConnectionString = ConnectionString(uri)
    public val database: String = builder.database ?: connectionString.database ?: "qavlen"
    public val serverSelectionTimeout: Duration = builder.serverSelectionTimeout
        ?: connectionString.serverSelectionTimeout?.toLong()?.let(Duration::ofMillis)
        ?: Duration.ofSeconds(10)
    public val maxPoolSize: Int = builder.maxPoolSize ?: connectionString.maxConnectionPoolSize ?: 100
    public val codecRegistry: CodecRegistry = builder.codecRegistry

    public class Builder {
        internal var uri: String = "mongodb://localhost:27017"
        internal var database: String? = null
        internal var serverSelectionTimeout: Duration? = null
        internal var maxPoolSize: Int? = null
        internal var codecRegistry: CodecRegistry = DEFAULT_CODECS

        /** Accepts a MongoDB connection string, including Atlas `mongodb+srv` URLs. */
        public fun uri(uri: String): Builder = apply {
            this.uri = uri
        }

        public fun database(name: String): Builder = apply {
            require(name.isNotBlank() && '\u0000' !in name) { "Database name must not be blank or contain NUL" }
            database = name
        }

        public fun serverSelectionTimeout(timeout: Duration): Builder = apply {
            require(timeout >= Duration.ofMillis(1) && timeout <= Duration.ofMillis(Int.MAX_VALUE.toLong())) {
                "Server selection timeout must be between 1 and ${Int.MAX_VALUE} milliseconds"
            }
            serverSelectionTimeout = timeout
        }

        public fun maxPoolSize(size: Int): Builder = apply {
            require(size in 1..1000) { "MongoDB max pool size must be between 1 and 1000" }
            maxPoolSize = size
        }

        /** Adds caller-defined BSON codecs ahead of the default and POJO codecs. */
        public fun codecs(vararg codecs: Codec<*>): Builder = apply {
            codecRegistry = CodecRegistries.fromRegistries(
                CodecRegistries.fromCodecs(*codecs),
                DEFAULT_CODECS,
            )
        }

        /** Replaces the codec registry with one assembled by the caller. */
        public fun codecRegistry(registry: CodecRegistry): Builder = apply { codecRegistry = registry }

        public fun build(): MongoSettings = MongoSettings(this)

        private companion object {
            val DEFAULT_CODECS = CodecRegistries.fromRegistries(
                MongoClientSettings.getDefaultCodecRegistry(),
                CodecRegistries.fromProviders(PojoCodecProvider.builder().automatic(true).build()),
            )
        }
    }

    public companion object {
        @JvmStatic
        public fun builder(): Builder = Builder()

        @JvmStatic
        public fun connect(configure: Builder.() -> Unit): MongoStorage = connect(Builder().apply(configure).build())

        @JvmStatic
        public fun connect(settings: MongoSettings): MongoStorage = MongoStorage.open(settings)
    }
}

/** Owns a MongoDB client. Close it once during application shutdown. */
public class MongoStorage private constructor(
    public val client: MongoClient,
    public val nativeDatabase: MongoDatabase,
) : AutoCloseable {
    private val executor = MongoExecutor()

    /** A typed collection using the configured POJO and BSON codecs. */
    public fun <T : Any> collection(name: String, documentClass: Class<T>): DocumentCollection<T> {
        require(name.isNotBlank()) { "Collection name must not be blank" }
        return DocumentCollection(nativeDatabase.getCollection(name, documentClass), executor)
    }

    /** Runs a callback in a MongoDB session transaction. Requires a replica set or sharded cluster. */
    public fun <T> transaction(work: (ClientSession, MongoDatabase) -> T): T = client.startSession().use { session ->
        session.withTransaction { TransactionValue(work(session, nativeDatabase)) }.value
    }

    private class TransactionValue<T>(val value: T)

    /** Driver retries may call [work] more than once. Keep external side effects out of the callback. */
    public fun <T> transactionAsync(work: (ClientSession, MongoDatabase) -> T): CompletableFuture<T> =
        executor.submit { transaction(work) }

    /** Applies ordered, idempotent migrations. Run this during startup on one application instance at a time. */
    @Synchronized
    public fun migrate(migrations: List<MongoMigration>): List<String> {
        require(migrations.map { it.id }.distinct().size == migrations.size) { "MongoDB migration ids must be unique" }
        val history = nativeDatabase.getCollection("qavlen_schema_history", org.bson.BsonDocument::class.java)
        val known = history.find().into(mutableListOf<org.bson.BsonDocument>())
            .map { it.getString("_id").value }
            .toSet()
        val pending = migrations.filter { it.id !in known }
        pending.forEach { migration ->
            migration.apply(nativeDatabase)
            history.insertOne(
                org.bson.BsonDocument("_id", org.bson.BsonString(migration.id))
                    .append("description", org.bson.BsonString(migration.description)),
            )
        }
        return pending.map { it.id }
    }

    /** Atomically applies each migration and its marker. Requires a replica set or sharded cluster. */
    public fun migrateTransactionally(migrations: List<MongoTransactionalMigration>): List<String> {
        require(migrations.map { it.id }.distinct().size == migrations.size) { "MongoDB migration ids must be unique" }
        val history = nativeDatabase.getCollection("qavlen_schema_history", org.bson.BsonDocument::class.java)
        return migrations.mapNotNull { migration ->
            transaction { session, database ->
                if (history.find(session, Filters.eq("_id", migration.id)).first() == null) {
                    history.insertOne(
                        session,
                        org.bson.BsonDocument("_id", org.bson.BsonString(migration.id))
                            .append("description", org.bson.BsonString(migration.description)),
                    )
                    migration.apply.run(session, database)
                    migration.id
                } else {
                    null
                }
            }
        }
    }

    /** Enables direct use of MongoDB APIs such as change streams and GridFS. */
    public fun <T> withDatabase(block: (MongoDatabase) -> T): T = block(nativeDatabase)

    /** Opens the native GridFS bucket API. The returned bucket shares this storage client's lifecycle. */
    @JvmOverloads
    public fun gridFs(bucketName: String = "fs"): GridFSBucket = GridFSBuckets.create(nativeDatabase, bucketName)

    override fun close() {
        if (executor.close()) client.close()
    }

    public companion object {
        @JvmStatic
        public fun connect(configure: MongoSettings.Builder.() -> Unit): MongoStorage = MongoSettings.connect(configure)

        @JvmStatic
        public fun connect(settings: MongoSettings): MongoStorage = MongoSettings.connect(settings)

        internal fun open(settings: MongoSettings): MongoStorage {
            val client = MongoClients.create(
                MongoClientSettings.builder()
                    .applyConnectionString(settings.connectionString)
                    .applyToClusterSettings {
                        it.serverSelectionTimeout(settings.serverSelectionTimeout.toMillis(), TimeUnit.MILLISECONDS)
                    }
                    .applyToConnectionPoolSettings { it.maxSize(settings.maxPoolSize) }
                    .codecRegistry(settings.codecRegistry)
                    .build(),
            )
            try {
                return MongoStorage(client, client.getDatabase(settings.database))
            } catch (failure: RuntimeException) {
                runCatching(client::close).exceptionOrNull()?.let(failure::addSuppressed)
                throw failure
            }
        }
    }
}

/** Typed, synchronous collection operations with opt-in asynchronous equivalents. */
public class DocumentCollection<T : Any> internal constructor(
    public val nativeCollection: MongoCollection<T>,
    private val executor: MongoExecutor,
) {
    /** Inserts one document and returns its generated identifier when available. */
    public fun insert(document: T): BsonValue? = nativeCollection.insertOne(document).insertedId

    public fun insertAsync(document: T): CompletableFuture<BsonValue?> = executor.submit { insert(document) }

    @JvmOverloads
    public fun findOne(filter: Bson = Filters.empty()): T? = nativeCollection.find(filter).first()

    @JvmOverloads
    public fun findOneAsync(filter: Bson = Filters.empty()): CompletableFuture<T?> = executor.submit { findOne(filter) }

    /** Kotlin overload for a compact typed filter expression. */
    @JvmSynthetic
    public fun findOne(configure: MongoFilter.() -> Unit): T? = findOne(MongoFilter().apply(configure).filter)

    @JvmOverloads
    public fun find(filter: Bson = Filters.empty()): List<T> = nativeCollection.find(filter).into(mutableListOf())

    @JvmOverloads
    public fun findAsync(filter: Bson = Filters.empty()): CompletableFuture<List<T>> = executor.submit { find(filter) }

    /** Returns a lazily consumed native cursor; always close it with `use`. */
    @JvmOverloads
    public fun cursor(filter: Bson = Filters.empty()): MongoCursor<T> = nativeCollection.find(filter).iterator()

    /** Reads results using a projection and a codec for [resultClass]. */
    public fun <R : Any> findProjected(filter: Bson, projection: Bson, resultClass: Class<R>): List<R> =
        nativeCollection.withDocumentClass(resultClass).find(filter).projection(projection).into(mutableListOf())

    /** Builds a bounded query with filters, ordering and offset pagination. */
    @JvmSynthetic
    public fun find(configure: MongoQuery.() -> Unit): List<T> {
        val specification = MongoQuery().apply(configure)
        val query = nativeCollection.find(specification.filter)
        specification.sort?.let(query::sort)
        query.skip(specification.offset)
        if (specification.maximum > 0) query.limit(specification.maximum)
        return query.into(mutableListOf())
    }

    @JvmOverloads
    public fun updateOne(filter: Bson, update: Bson, upsert: Boolean = false): Long =
        updateOneResult(filter, update, upsert).modifiedCount

    /** Returns the driver's write result, including the identifier generated by an upsert. */
    @JvmOverloads
    public fun updateOneResult(filter: Bson, update: Bson, upsert: Boolean = false): UpdateResult =
        nativeCollection.updateOne(filter, update, UpdateOptions().upsert(upsert))

    @JvmSynthetic
    public fun updateOne(filter: Bson, upsert: Boolean = false, configure: MongoUpdate.() -> Unit): Long =
        updateOne(filter, MongoUpdate().apply(configure).update, upsert)

    /** Updates or creates one document and returns its resulting value. */
    @JvmOverloads
    public fun findOneAndUpdate(filter: Bson, update: Bson, upsert: Boolean = false): T? =
        nativeCollection.findOneAndUpdate(filter, update, FindOneAndUpdateOptions().upsert(upsert).returnDocument(ReturnDocument.AFTER))

    @JvmOverloads
    public fun updateOneAsync(filter: Bson, update: Bson, upsert: Boolean = false): CompletableFuture<Long> =
        executor.submit { updateOne(filter, update, upsert) }

    @JvmOverloads
    public fun replaceOne(filter: Bson, document: T, upsert: Boolean = false): Long =
        replaceOneResult(filter, document, upsert).modifiedCount

    @JvmOverloads
    public fun replaceOneResult(filter: Bson, document: T, upsert: Boolean = false): UpdateResult =
        nativeCollection.replaceOne(filter, document, ReplaceOptions().upsert(upsert))

    @JvmOverloads
    public fun replaceOneAsync(filter: Bson, document: T, upsert: Boolean = false): CompletableFuture<Long> =
        executor.submit { replaceOne(filter, document, upsert) }

    public fun deleteOne(filter: Bson): Long = nativeCollection.deleteOne(filter).deletedCount

    public fun deleteOneAsync(filter: Bson): CompletableFuture<Long> = executor.submit { deleteOne(filter) }

    @JvmOverloads
    public fun count(filter: Bson = Filters.empty()): Long = nativeCollection.countDocuments(filter)

    @JvmOverloads
    public fun createIndex(keys: Bson, options: IndexOptions = IndexOptions()): String = nativeCollection.createIndex(keys, options)

    public fun <R : Any> aggregate(pipeline: List<Bson>, resultClass: Class<R>): List<R> =
        nativeCollection.aggregate(pipeline, resultClass).into(mutableListOf())

    public fun <R : Any> aggregateAsync(pipeline: List<Bson>, resultClass: Class<R>): CompletableFuture<List<R>> =
        executor.submit { aggregate(pipeline, resultClass) }

    @JvmOverloads
    public fun bulkWrite(operations: List<WriteModel<T>>, ordered: Boolean = true): Long =
        bulkWriteResult(operations, ordered).modifiedCount.toLong()

    /** Returns separate insert, update, delete and upsert results. */
    @JvmOverloads
    public fun bulkWriteResult(operations: List<WriteModel<T>>, ordered: Boolean = true): BulkWriteResult =
        nativeCollection.bulkWrite(operations, BulkWriteOptions().ordered(ordered))

    /** Offset pagination for bounded result sets. Prefer [cursor] when processing large collections. */
    public fun page(filter: Bson, sort: Bson, page: Int, pageSize: Int): List<T> {
        require(page >= 0) { "Page index must not be negative" }
        require(pageSize in 1..1000) { "Page size must be between 1 and 1000" }
        val offset = Math.multiplyExact(page, pageSize)
        return nativeCollection.find(filter).sort(sort).skip(offset).limit(pageSize).into(mutableListOf())
    }

    /** Uses this collection's codec to decode aggregation results of the same type. */
    public fun aggregate(pipeline: List<Bson>): List<T> = nativeCollection.aggregate(pipeline).into(mutableListOf())

    /** Opens a server-side change stream. The caller must close the returned cursor. */
    public fun watch(): ChangeStreamIterable<T> = nativeCollection.watch()
}

/** A named MongoDB schema or data migration. */
public class MongoMigration(public val id: String, public val description: String, public val apply: (MongoDatabase) -> Unit) {
    init {
        validateMigration(id, description)
    }
}

/** Use the supplied session for every operation to keep the migration atomic. */
public fun interface MongoMigrationWork {
    public fun run(session: ClientSession, database: MongoDatabase)
}

public class MongoTransactionalMigration(
    public val id: String,
    public val description: String,
    public val apply: MongoMigrationWork,
) {
    init {
        validateMigration(id, description)
    }
}

private val migrationId = Regex("[A-Za-z0-9._-]{1,120}")

private fun validateMigration(id: String, description: String) {
    require(migrationId.matches(id)) { "Invalid migration id" }
    require(description.isNotBlank()) { "Migration description must not be blank" }
}

internal class MongoExecutor {
    private val running = AtomicBoolean(true)
    private val onExecutor = ThreadLocal<Boolean>()
    private val pending = ConcurrentHashMap.newKeySet<CompletableFuture<*>>()
    private val executor = Executors.newFixedThreadPool(4) { task ->
        Thread(task, "qavlen-mongo-${threadIds.incrementAndGet()}").apply { isDaemon = true }
    }

    fun <T> submit(block: () -> T): CompletableFuture<T> {
        val future = CompletableFuture<T>()
        pending += future
        future.whenComplete { _, _ -> pending.remove(future) }
        try {
            executor.execute {
                if (!future.isDone) {
                    onExecutor.set(true)
                    try {
                        future.complete(block())
                    } catch (failure: Throwable) {
                        future.completeExceptionally(failure)
                    } finally {
                        onExecutor.remove()
                    }
                }
            }
        } catch (failure: RejectedExecutionException) {
            future.completeExceptionally(IllegalStateException("MongoDB storage is closed", failure))
        }
        return future
    }

    fun close(): Boolean {
        if (!running.compareAndSet(true, false)) return false
        executor.shutdown()
        try {
            if (onExecutor.get() != true && executor.awaitTermination(5, TimeUnit.SECONDS)) return true
            stop()
        } catch (interrupted: InterruptedException) {
            stop()
            Thread.currentThread().interrupt()
        }
        return true
    }

    private fun stop() {
        executor.shutdownNow()
        pending.forEach { it.completeExceptionally(IllegalStateException("MongoDB storage is closed")) }
    }

    private companion object {
        val threadIds = AtomicInteger()
    }
}

/** Declarative update builder. Use native [Updates] for operators outside these common cases. */
public class MongoUpdate {
    private val operations = mutableListOf<Bson>()
    public val update: Bson get() = when (operations.size) {
        0 -> error("An update must contain at least one operation")
        1 -> operations.single()
        else -> Updates.combine(operations)
    }

    public fun set(field: String, value: Any?) {
        operations += Updates.set(field, value)
    }
    public fun unset(field: String) {
        operations += Updates.unset(field)
    }
    public fun increment(field: String, amount: Number) {
        operations += Updates.inc(field, amount)
    }
    public fun push(field: String, value: Any?) {
        operations += Updates.push(field, value)
    }
    public fun addToSet(field: String, value: Any?) {
        operations += Updates.addToSet(field, value)
    }
    public fun pull(field: String, value: Any?) {
        operations += Updates.pull(field, value)
    }
}

/** A simple MongoDB filter builder; Java callers can pass native `Filters` BSON directly. */
public class MongoFilter {
    private val clauses = mutableListOf<Bson>()
    public val filter: Bson get() = when (clauses.size) {
        0 -> Filters.empty()
        1 -> clauses.single()
        else -> Filters.and(clauses)
    }

    public fun eq(field: String, value: Any?) {
        clauses += Filters.eq(field, value)
    }
    public fun ne(field: String, value: Any?) {
        clauses += Filters.ne(field, value)
    }
    public fun gt(field: String, value: Any) {
        clauses += Filters.gt(field, value)
    }
    public fun gte(field: String, value: Any) {
        clauses += Filters.gte(field, value)
    }
    public fun lt(field: String, value: Any) {
        clauses += Filters.lt(field, value)
    }
    public fun lte(field: String, value: Any) {
        clauses += Filters.lte(field, value)
    }
    public fun exists(field: String, exists: Boolean = true) {
        clauses += Filters.exists(field, exists)
    }
}

/** A filter plus sort and offset pagination for [DocumentCollection.find]. */
public class MongoQuery {
    private val clauses = mutableListOf<Bson>()
    internal var sort: Bson? = null
        private set
    internal var offset: Int = 0
        private set
    internal var maximum: Int = 0
        private set
    internal val filter: Bson get() = when (clauses.size) {
        0 -> Filters.empty()
        1 -> clauses.single()
        else -> Filters.and(clauses)
    }

    public fun eq(field: String, value: Any?) {
        clauses += Filters.eq(field, value)
    }
    public fun ne(field: String, value: Any?) {
        clauses += Filters.ne(field, value)
    }
    public fun gt(field: String, value: Any) {
        clauses += Filters.gt(field, value)
    }
    public fun gte(field: String, value: Any) {
        clauses += Filters.gte(field, value)
    }
    public fun lt(field: String, value: Any) {
        clauses += Filters.lt(field, value)
    }
    public fun lte(field: String, value: Any) {
        clauses += Filters.lte(field, value)
    }
    public fun sortAscending(field: String) {
        sort = Sorts.ascending(field)
    }
    public fun sortDescending(field: String) {
        sort = Sorts.descending(field)
    }
    public fun skip(count: Int) {
        require(count >= 0)
        offset = count
    }
    public fun limit(count: Int) {
        require(count > 0)
        maximum = count
    }
}

/** Helpers for common pipeline expressions. Complex pipelines can use the native [Aggregates] API directly. */
public object MongoPipelines {
    @JvmStatic public fun match(filter: Bson): Bson = Aggregates.match(filter)

    @JvmStatic public fun sortDescending(field: String): Bson = Aggregates.sort(Sorts.descending(field))

    @JvmStatic public fun limit(count: Int): Bson {
        require(count > 0)
        return Aggregates.limit(count)
    }

    @JvmStatic public fun skip(count: Int): Bson {
        require(count >= 0)
        return Aggregates.skip(count)
    }

    @JvmStatic public fun group(field: String, vararg accumulators: com.mongodb.client.model.BsonField): Bson =
        Aggregates.group("\$$field", *accumulators)

    @JvmStatic public fun sum(alias: String, field: String): com.mongodb.client.model.BsonField =
        Accumulators.sum(alias, "\$$field")
}

/** Creates an ascending non-unique index. Use native `Indexes` and `IndexOptions` for compound or TTL indexes. */
public fun ascendingIndex(field: String): Bson = Indexes.ascending(field)

/** Creates a descending index. */
public fun descendingIndex(field: String): Bson = Indexes.descending(field)
