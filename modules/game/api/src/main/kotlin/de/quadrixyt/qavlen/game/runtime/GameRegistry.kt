package de.quadrixyt.qavlen.game.runtime

import de.quadrixyt.qavlen.game.model.GameDefinition
import de.quadrixyt.qavlen.game.model.GameId
import java.util.UUID

/** An independent match created from a registered game definition. */
public data class GameMatch(public val id: UUID, public val definition: GameDefinition, public val instance: GameInstance)

/** Thread-safe registry for game definitions and their concurrently active matches. */
public class GameRegistry(private val factory: GameFactory) : AutoCloseable {
    private val lock = Any()
    private val definitions = linkedMapOf<GameId, GameDefinition>()
    private val matches = linkedMapOf<UUID, GameMatch>()

    /** Registers a game definition unless its identifier is already in use. */
    public fun register(definition: GameDefinition): Boolean = synchronized(lock) {
        if (definition.id in definitions) return false
        definitions[definition.id] = definition
        true
    }

    /** Removes a definition when it has no active matches. */
    public fun unregister(id: GameId): Boolean = synchronized(lock) {
        if (matches.values.any { it.definition.id == id }) return false
        definitions.remove(id) != null
    }

    /** Returns the registered definition, if present. */
    public fun definition(id: GameId): GameDefinition? = synchronized(lock) { definitions[id] }

    /** Creates a separately identified match for a registered definition. */
    public fun createMatch(id: GameId): GameMatch = synchronized(lock) {
        val definition = definitions[id] ?: error("Game ${id.value} is not registered")
        val instance = factory.create(definition)
        GameMatch(UUID.randomUUID(), definition, instance).also { matches[it.id] = it }
    }

    /** Creates a fresh match from a known definition, or returns null when it is not registered. */
    public fun tryCreateMatch(id: GameId): GameMatch? = synchronized(lock) {
        val definition = definitions[id] ?: return null
        val instance = factory.create(definition)
        GameMatch(UUID.randomUUID(), definition, instance).also { matches[it.id] = it }
    }

    /** Returns a match by its unique runtime id. */
    public fun match(id: UUID): GameMatch? = synchronized(lock) { matches[id] }

    /** Returns an immutable snapshot of active matches. */
    public fun activeMatches(): Collection<GameMatch> = synchronized(lock) { matches.values.toList() }

    /** Returns active matches for one definition as an immutable snapshot. */
    public fun matches(id: GameId): Collection<GameMatch> = synchronized(lock) {
        matches.values.filter { it.definition.id == id }
    }

    /** Removes and closes a match, releasing its scheduled tasks and listeners. */
    public fun removeMatch(id: UUID): Boolean {
        val match = synchronized(lock) { matches.remove(id) } ?: return false
        match.instance.close()
        return true
    }

    override fun close() {
        val active = synchronized(lock) {
            matches.values.toList().also {
                matches.clear()
                definitions.clear()
            }
        }
        active.forEach { it.instance.close() }
        factory.close()
    }
}

/** Java-friendly access to registry operations that use Kotlin inline game identifiers. */
public object GameRegistryJava {
    @JvmStatic public fun register(registry: GameRegistry, definition: GameDefinition): Boolean = registry.register(definition)

    @JvmStatic public fun unregister(registry: GameRegistry, gameId: String): Boolean = registry.unregister(GameId(gameId))

    @JvmStatic public fun definition(registry: GameRegistry, gameId: String): GameDefinition? = registry.definition(GameId(gameId))

    @JvmStatic public fun createMatch(registry: GameRegistry, gameId: String): GameMatch = registry.createMatch(GameId(gameId))

    @JvmStatic public fun tryCreateMatch(registry: GameRegistry, gameId: String): GameMatch? = registry.tryCreateMatch(GameId(gameId))

    @JvmStatic public fun matches(registry: GameRegistry, gameId: String): Collection<GameMatch> = registry.matches(GameId(gameId))
}
