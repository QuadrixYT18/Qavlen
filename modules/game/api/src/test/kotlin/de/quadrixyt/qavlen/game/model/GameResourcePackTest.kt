package de.quadrixyt.qavlen.game.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.util.UUID

class GameResourcePackTest {
    @Test
    fun `accepts a valid HTTPS pack and SHA1`() {
        val id = UUID.randomUUID()
        val pack = GameResourcePack(id, "https://example.test/pack.zip", "0123456789abcdef0123456789abcdef01234567", true, "Install map pack")

        assertEquals(id, pack.id)
        assertEquals(true, pack.required)
    }

    @Test
    fun `rejects invalid URLs and hashes`() {
        assertThrows(IllegalArgumentException::class.java) { GameResourcePack(UUID.randomUUID(), "file:///pack.zip") }
        assertThrows(IllegalArgumentException::class.java) {
            GameResourcePack(UUID.randomUUID(), "https://example.test/pack.zip", "invalid")
        }
    }
}
