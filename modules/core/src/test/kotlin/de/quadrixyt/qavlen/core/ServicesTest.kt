package de.quadrixyt.qavlen.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ServicesTest {
    class Repository(private val closed: MutableList<String>) : AutoCloseable {
        override fun close() {
            closed += "repository"
        }
    }
    class Session(val repository: Repository, private val closed: MutableList<String>) : AutoCloseable {
        override fun close() {
            closed += "session"
        }
    }
    class First(val second: Second)
    class Second(val first: First)

    @Test
    fun `injects singleton dependencies and closes in reverse order`() {
        val closed = mutableListOf<String>()
        val services = services {
            instance(closed)
            singleton<Repository>()
            singleton<Session>()
        }
        // JVM constructor signatures use java.util.List.
        val session = services.get<Session>()
        assertSame(session.repository, services.get<Repository>())
        assertSame(session, services.get<Session>())
        services.close()
        services.close()
        assertEquals(listOf("session", "repository"), closed)
        assertFailsWith<IllegalStateException> { services.get<Session>() }
    }

    @Test
    fun `reports circular dependencies`() {
        val services = services {
            singleton<First>()
            singleton<Second>()
        }
        val error = assertFailsWith<IllegalStateException> { services.get<First>() }
        assertTrue(error.message.orEmpty().contains("Circular"))
        services.close()
    }

    @Test
    fun `rejects ambiguous interface bindings`() {
        val services = Services().instance("a").instance(StringBuilder("b"))
        assertFailsWith<IllegalArgumentException> { services.get(CharSequence::class.java) }
        services.close()
    }
}
