package de.quadrixyt.qavlen.game.paper

import de.quadrixyt.qavlen.game.model.GameDefinition
import de.quadrixyt.qavlen.game.model.GameId
import de.quadrixyt.qavlen.game.model.GamePlayerId
import de.quadrixyt.qavlen.game.model.GameResult
import de.quadrixyt.qavlen.game.model.GameState
import org.bukkit.plugin.Plugin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.lang.reflect.Proxy

class PaperGamePlatformTest {
    @Test
    fun `adapter creates games with shared lifecycle and closes resources`() {
        val platform = PaperGamePlatform(testPlugin())
        val game = platform.createGame(GameDefinition(GameId("paper-test"), minPlayers = 1, maxPlayers = 2, autoStart = false))
        val player = GamePlayerId("paper-player")

        assertTrue(game.join(player))
        assertTrue(game.start())
        assertTrue(game.begin())
        assertTrue(game.end())
        assertTrue(game.finish(GameResult(GameId("paper-test"), winners = setOf(player))))
        assertEquals(GameState.CLOSED, game.state)
        assertFalse(game.start())

        platform.close()
        assertEquals(GameState.CLOSED, game.state)
    }

    private fun testPlugin(): Plugin = Proxy.newProxyInstance(
        Plugin::class.java.classLoader,
        arrayOf(Plugin::class.java),
    ) { proxy, method, arguments ->
        when (method.name) {
            "getName" -> "QavlenTest"
            "toString" -> "QavlenTestPlugin"
            "hashCode" -> System.identityHashCode(proxy)
            "equals" -> proxy === arguments?.firstOrNull()
            else -> null
        }
    } as Plugin
}
