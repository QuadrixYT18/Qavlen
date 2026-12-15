package de.quadrixyt.qavlen.game.minestom

import de.quadrixyt.qavlen.game.model.ArenaDefinition
import de.quadrixyt.qavlen.game.model.GameDefinition
import de.quadrixyt.qavlen.game.model.GameId
import de.quadrixyt.qavlen.game.model.GameLocation
import net.minestom.server.MinecraftServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class MinestomGamePlatformTest {
    @Test
    fun `adapter creates and removes native instances`() {
        MinecraftServer.init()
        try {
            val platform = MinestomGamePlatform()
            val worldName = "qavlen-${UUID.randomUUID()}"
            val world = platform.world.createWorld(worldName).join()

            assertEquals(worldName, world.name)
            assertEquals(worldName, platform.world.world(worldName)?.name)
            assertTrue(platform.world.removeWorld(worldName).join())
            assertFalse(platform.world.removeWorld(worldName).join())
            platform.close()
        } finally {
            MinecraftServer.stopCleanly()
        }
    }

    @Test
    fun `adapter game instances use common match lifecycle`() {
        MinecraftServer.init()
        try {
            val game = MinestomGamePlatform().createGame(GameDefinition(GameId("minestom-test"), 1, 4))
            assertEquals("minestom-test", game.definition.id.value)
            game.close()
        } finally {
            MinecraftServer.stopCleanly()
        }
    }

    @Test
    fun `arena allocation clones and reset restores a registered template`() {
        MinecraftServer.init()
        try {
            val platform = MinestomGamePlatform()
            val templateName = "template-${UUID.randomUUID()}"
            val arenaName = "arena-${UUID.randomUUID()}"
            val template = platform.world.createWorld(templateName).join()
            assertTrue(template.setBlock(0, 64, 0, "stone"))
            val definition = ArenaDefinition(
                id = "arena-test-${UUID.randomUUID()}",
                world = templateName,
                waitingSpawn = GameLocation(templateName, 0.0, 65.0, 0.0),
                playerSpawns = listOf(GameLocation(templateName, 1.0, 65.0, 0.0)),
                template = templateName,
            )

            val arena = platform.arenas.allocate(definition, arenaName).join()
            assertEquals("minecraft:stone", arena.world.block(0, 64, 0))
            assertTrue(arena.world.setBlock(0, 64, 0, "dirt"))
            arena.reset().join()
            assertEquals("minecraft:stone", arena.world.block(0, 64, 0))

            arena.close().join()
            platform.world.removeWorld(templateName).join()
            platform.close()
        } finally {
            MinecraftServer.stopCleanly()
        }
    }
}
