package de.quadrixyt.qavlen.storage.mongodb

import com.mongodb.MongoWriteException
import com.mongodb.client.model.Filters
import com.mongodb.client.model.IndexOptions
import com.mongodb.client.model.Indexes
import com.mongodb.client.model.InsertOneModel
import com.mongodb.client.model.Projections
import com.mongodb.client.model.Sorts
import com.mongodb.client.model.Updates
import org.bson.Document
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@EnabledIfEnvironmentVariable(named = "QAVLEN_TEST_MONGODB_URI", matches = ".+")
class MongoStorageIntegrationTest {
    @Test
    fun `typed collections support CRUD projections indexes and asynchronous queries`() = withStorage { storage ->
        val players = storage.collection("players", Document::class.java)
        players.createIndex(Indexes.ascending("name"), IndexOptions().unique(true))
        players.createIndex(Indexes.compoundIndex(Indexes.ascending("team"), Indexes.descending("score")))
        players.createIndex(Indexes.ascending("expiry"), IndexOptions().expireAfter(60, TimeUnit.SECONDS))

        val alex = Filters.eq("name", "Alex")
        val robin = Filters.eq("name", "Robin")
        assertNotNull(players.updateOneResult(alex, Updates.set("score", 20), upsert = true).upsertedId)
        assertEquals(22, players.findOneAndUpdate(alex, Updates.inc("score", 2))?.getInteger("score"))
        assertFailsWith<MongoWriteException> { players.insert(Document("name", "Alex")) }
        assertEquals(1, players.bulkWriteResult(listOf(InsertOneModel(Document("name", "Robin").append("score", 11)))).insertedCount)
        assertEquals(1L, players.replaceOneAsync(robin, Document("name", "Robin").append("score", 15)).join())
        assertEquals(2, players.findAsync(Filters.gte("score", 15)).join().size)
        assertEquals("Alex", players.page(Filters.empty(), Sorts.descending("score", "name"), 0, 1).single().getString("name"))
        val projection = Projections.fields(Projections.include("score"), Projections.excludeId())
        assertEquals(Document("score", 22), players.findProjected(alex, projection, Document::class.java).single())
        players.cursor(robin).use { assertEquals(15, it.next().getInteger("score")) }
        assertEquals(1L, players.deleteOneAsync(robin).join())
        assertEquals(1L, players.count())
    }

    @Test
    fun `replica set supports rollback atomic migrations change streams and GridFS`() = withStorage { storage ->
        val events = storage.collection("events", Document::class.java)
        val stream = events.watch().maxAwaitTime(5, TimeUnit.SECONDS)
        stream.cursor().use { cursor ->
            events.insert(Document("name", "initial"))
            assertEquals("initial", assertNotNull(cursor.tryNext()).fullDocument?.getString("name"))
        }

        assertFailsWith<IllegalStateException> {
            storage.transaction { session, database ->
                database.getCollection("events").insertOne(session, Document("name", "aborted"))
                error("abort")
            }
        }
        assertNull(events.findOne(Filters.eq("name", "aborted")))
        val migration = MongoTransactionalMigration("01", "insert schema marker") { session, database ->
            database.getCollection("events").insertOne(session, Document("name", "migrated"))
        }
        assertEquals(listOf("01"), storage.migrateTransactionally(listOf(migration)))
        assertTrue(storage.migrateTransactionally(listOf(migration)).isEmpty())
        assertEquals(1L, events.count(Filters.eq("name", "migrated")))

        val content = "Backup data".toByteArray()
        val files = storage.gridFs()
        val id = content.inputStream().use { files.uploadFromStream("backup.txt", it) }
        val downloaded = ByteArrayOutputStream()
        files.downloadToStream(id, downloaded)
        assertContentEquals(content, downloaded.toByteArray())
    }

    private fun withStorage(block: (MongoStorage) -> Unit) {
        MongoStorage.connect {
            uri(checkNotNull(System.getenv("QAVLEN_TEST_MONGODB_URI")))
            database("qavlen_test_${UUID.randomUUID().toString().replace("-", "")}")
        }.use { storage ->
            try {
                block(storage)
            } finally {
                storage.nativeDatabase.drop()
            }
        }
    }
}
