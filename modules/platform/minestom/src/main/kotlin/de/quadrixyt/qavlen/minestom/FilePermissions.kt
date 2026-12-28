package de.quadrixyt.qavlen.minestom

import de.quadrixyt.qavlen.serialization.Comment
import de.quadrixyt.qavlen.serialization.Configs
import de.quadrixyt.qavlen.serialization.Configuration
import de.quadrixyt.qavlen.serialization.TypedConfig
import net.minestom.server.command.CommandSender
import net.minestom.server.entity.Player
import java.nio.file.Path
import java.util.Locale

/**
 * Permissions read from a YAML file, as a ready-made [MinestomPermissions] because Minestom has none of its own.
 *
 * ```yaml
 * default-group: default
 * groups:
 *   default:
 *     permissions: [example.version]
 *   moderator:
 *     inherits: [default]
 *     permissions: [example.kick, "-example.kick.admin"]
 *   admin:
 *     permissions: ["*"]
 * players:
 *   "c0a8e7d0-5b1f-4c5b-9a53-3f0f2b1d8a11": [admin]   # a UUID, or the player name for offline-mode servers
 * ```
 *
 * - A player without an entry belongs to `default-group`. The console and other non-player senders hold every permission.
 * - A group lists permission nodes and may `inherits` other groups.
 * - `*` grants everything, `example.*` grants everything below `example`, and a node with a leading `-` denies it.
 *   A denial always wins over a grant.
 *
 * The file is created with a small example when it does not exist. Call [reload] or [reloadIfModified] to apply edits
 * without a restart. A broken file keeps the previous permissions active and throws from the reload call.
 */
public class FilePermissions private constructor(private val config: TypedConfig<PermissionFile>) : MinestomPermissions {
    @Volatile
    private var index = Index.of(config.value)

    /** Reads the file again. On a failure the previous permissions stay active. */
    public fun reload() {
        index = Index.of(config.reload())
    }

    /** Reloads only when the file changed on disk. Returns `true` when it did. */
    public fun reloadIfModified(): Boolean = config.reloadIfModified().also { if (it) index = Index.of(config.value) }

    /** The groups [player] belongs to, without inherited ones. */
    public fun groupsOf(player: Player): List<String> = index.groupsOf(player.uuid.toString(), player.username)

    override fun has(sender: CommandSender, permission: String): Boolean {
        val player = sender as? Player ?: return true
        return allows(player.uuid.toString(), player.username, permission)
    }

    internal fun allows(uuid: String, name: String, permission: String): Boolean =
        index.allows(index.groupsOf(uuid, name), permission)

    public companion object {
        /** Opens [path], creating it from a small example when it does not exist. */
        @JvmStatic
        public fun open(path: Path): FilePermissions = FilePermissions(Configs.open(path, PermissionFile::class.java))
    }

    private class Index(private val file: PermissionFile) {
        private val resolved = file.groups.keys.associateWith { resolve(it, mutableSetOf()) }

        private fun resolve(group: String, visiting: MutableSet<String>): Set<String> {
            if (!visiting.add(group)) return emptySet() // a cycle contributes nothing new
            val definition = file.groups[group] ?: return emptySet()
            return definition.permissions.toSet() + definition.inherits.flatMap { resolve(it, visiting) }
        }

        fun groupsOf(uuid: String, name: String): List<String> {
            val assigned = file.players[uuid] ?: file.players.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
            return assigned ?: listOf(file.defaultGroup)
        }

        fun allows(groups: List<String>, permission: String): Boolean {
            val nodes = groups.flatMap { resolved[it].orEmpty() }.map { it.lowercase(Locale.ROOT) }
            val wanted = permission.lowercase(Locale.ROOT)
            if (nodes.any { it.startsWith("-") && matches(it.removePrefix("-"), wanted) }) return false
            return nodes.any { !it.startsWith("-") && matches(it, wanted) }
        }

        private fun matches(node: String, permission: String): Boolean = when {
            node == "*" || node == permission -> true
            node.endsWith(".*") -> permission.startsWith(node.removeSuffix("*"))
            else -> false
        }

        companion object {
            fun of(file: PermissionFile): Index = Index(file)
        }
    }
}

/** The structure of the permissions file. */
@Configuration("Qavlen permissions for Minestom. Edit the file and reload it to apply changes.")
internal data class PermissionFile(
    @Comment("Players without an entry below belong to this group")
    val defaultGroup: String = "default",
    @Comment(
        "Each group lists permission nodes. '*' grants everything, 'example.*' everything below example,",
        "and a node starting with '-' denies it (a denial always wins).",
    )
    val groups: Map<String, PermissionGroup> = mapOf(
        "default" to PermissionGroup(permissions = listOf("example.version")),
        "admin" to PermissionGroup(permissions = listOf("*")),
    ),
    @Comment("Players by UUID (or by name on offline-mode servers) and the groups they belong to")
    val players: Map<String, List<String>> = emptyMap(),
)

internal data class PermissionGroup(
    val inherits: List<String> = emptyList(),
    val permissions: List<String> = emptyList(),
)
