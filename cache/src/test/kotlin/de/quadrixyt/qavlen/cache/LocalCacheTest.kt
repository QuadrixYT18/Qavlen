package de.quadrixyt.qavlen.cache

import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocalCacheTest {
    @Test
    fun `loads once, counts hits and invalidates`() {
        val cache = LocalCache.builder().maximumSize(100).build<String, Int>()
        val loads = AtomicInteger()

        assertEquals(
            3,
            cache.get("abc") {
                loads.incrementAndGet()
                it.length
            },
        )
        assertEquals(
            3,
            cache.get("abc") {
                loads.incrementAndGet()
                it.length
            },
        )
        assertNull(cache.get("missing") { null })
        cache.invalidate("abc")
        assertNull(cache.get("abc"))

        assertEquals(1, loads.get())
        assertEquals(1, cache.stats().hits)
    }

    @Test
    fun `async loads are shared and failures are not cached`() {
        val cache = LocalCache.builder().expireAfterWrite(Duration.ofMinutes(1)).build<Int, String>()
        val pending = CompletableFuture<String?>()
        val loads = AtomicInteger()

        val first = cache.getAsync(1) {
            loads.incrementAndGet()
            pending
        }
        val second = cache.getAsync(1) {
            loads.incrementAndGet()
            CompletableFuture.completedFuture("other")
        }
        pending.complete("one")

        assertEquals("one", first.join())
        assertEquals("one", second.join())
        assertEquals(1, loads.get())
        assertEquals("one", cache.get(1))
    }

    @Test
    fun `async null results are returned but not cached`() {
        val cache = LocalCache.builder().build<Int, String>()
        val loads = AtomicInteger()

        repeat(2) {
            assertNull(
                cache.getAsync(1) {
                    loads.incrementAndGet()
                    CompletableFuture.completedFuture(null)
                }.join(),
            )
        }

        assertEquals(2, loads.get())
        assertNull(cache.get(1))
    }

    @Test
    fun `cancelling one async waiter does not cancel the shared load`() {
        val cache = LocalCache.builder().build<Int, String>()
        val pending = CompletableFuture<String?>()
        val cancelled = cache.getAsync(1) { pending }
        val waiting = cache.getAsync(1) { CompletableFuture.completedFuture("unused") }

        assertTrue(cancelled.cancel(true))
        pending.complete("loaded")

        assertEquals("loaded", waiting.join())
        assertEquals("loaded", cache.get(1))
    }

    @Test
    fun `async loader failures are removed so the key can be retried`() {
        val cache = LocalCache.builder().build<Int, String>()

        val failed = cache.getAsync(1) { CompletableFuture.failedFuture(IllegalStateException("load failed")) }
        assertFailsWith<java.util.concurrent.CompletionException> { failed.join() }

        assertEquals("recovered", cache.getAsync(1) { CompletableFuture.completedFuture("recovered") }.join())
        assertEquals("recovered", cache.get(1))
    }

    @Test
    fun `evicts beyond the maximum size`() {
        val cache = LocalCache.builder().maximumSize(10).build<Int, Int>()
        repeat(100) { cache.put(it, it) }
        cache.cleanUp()

        assertEquals(10, cache.size())
    }
}
