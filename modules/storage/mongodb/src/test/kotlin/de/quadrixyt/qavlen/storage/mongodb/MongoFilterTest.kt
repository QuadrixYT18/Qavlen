package de.quadrixyt.qavlen.storage.mongodb

import com.mongodb.client.model.Filters
import org.bson.BsonDocument
import org.bson.codecs.configuration.CodecRegistries
import org.bson.codecs.configuration.CodecRegistry
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals

class MongoFilterTest {
    private val registry: CodecRegistry = CodecRegistries.fromRegistries(
        com.mongodb.MongoClientSettings.getDefaultCodecRegistry(),
    )

    @Test
    fun `filter builder combines criteria using and`() {
        val filter = MongoFilter().apply {
            eq("name", "Alex")
            gte("score", 10)
        }.filter
        val document = filter.toBsonDocument(BsonDocument::class.java, registry)
        val expected = Filters.and(Filters.eq("name", "Alex"), Filters.gte("score", 10))
        assertEquals(expected.toBsonDocument(BsonDocument::class.java, registry), document)
    }

    @Test
    fun `query supports sorting and validated pagination`() {
        val query = MongoQuery().apply {
            eq("active", true)
            sortDescending("score")
            skip(20)
            limit(10)
        }
        assertEquals(20, query.offset)
        assertEquals(10, query.maximum)
        kotlin.test.assertNotNull(query.sort)
        kotlin.test.assertFailsWith<IllegalArgumentException> { MongoQuery().limit(0) }
    }

    @Test
    fun `default filter equals native match-all`() {
        val native = Filters.empty().toBsonDocument(BsonDocument::class.java, registry)
        val built = MongoFilter().filter.toBsonDocument(BsonDocument::class.java, registry)
        assertEquals(native, built)
    }

    @Test
    fun `connection string pool database and timeout values respect builder overrides`() {
        val connection = "mongodb://localhost:27017/players?maxPoolSize=12&serverSelectionTimeoutMS=1250"
        val settings = MongoSettings.builder().uri(connection).build()
        assertEquals("players", settings.database)
        assertEquals(12, settings.maxPoolSize)
        assertEquals(Duration.ofMillis(1250), settings.serverSelectionTimeout)
        val overridden = MongoSettings.builder().uri(connection).maxPoolSize(4).database("test").build()
        assertEquals("test", overridden.database)
        assertEquals(4, overridden.maxPoolSize)
    }
}
