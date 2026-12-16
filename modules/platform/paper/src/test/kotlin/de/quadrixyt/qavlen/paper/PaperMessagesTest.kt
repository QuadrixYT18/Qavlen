package de.quadrixyt.qavlen.paper

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PaperMessagesTest {
    @Test
    fun `MiniMessage helper returns a parsed Adventure component`() {
        val component = PaperMessages.miniMessage("<gradient:red:blue><bold>Shop</bold></gradient>")

        assertEquals("Shop", PlainTextComponentSerializer.plainText().serialize(component))
    }
}
