package com.example.qavlen.paper

import de.quadrixyt.qavlen.adventure.AdventureMessages
import de.quadrixyt.qavlen.commands.annotations.Command
import de.quadrixyt.qavlen.commands.annotations.Cooldown
import de.quadrixyt.qavlen.commands.annotations.Execute
import de.quadrixyt.qavlen.commands.annotations.Permission
import de.quadrixyt.qavlen.commands.annotations.Range
import de.quadrixyt.qavlen.commands.annotations.Sender
import de.quadrixyt.qavlen.commands.annotations.Subcommand
import de.quadrixyt.qavlen.language.placeholder
import de.quadrixyt.qavlen.menu.MenuItemProvider
import de.quadrixyt.qavlen.menu.MenuPages
import de.quadrixyt.qavlen.menu.paper.PaperMenus
import de.quadrixyt.qavlen.paper.ItemBuilder
import de.quadrixyt.qavlen.paper.PaperScheduler
import de.quadrixyt.qavlen.paper.PersistentKey
import de.quadrixyt.qavlen.paper.SafeTeleport
import net.kyori.adventure.text.Component
import org.bukkit.Material
import org.bukkit.entity.Player
import java.util.concurrent.CompletableFuture

@Command("coins", description = "coins.description")
class CoinsCommand(
    private val coins: PersistentKey<Long, Long>,
    private val scheduler: PaperScheduler,
    private val messages: AdventureMessages,
    private val startingBalance: Long,
) {
    @Execute
    fun balance(@Sender player: Player) {
        messages.send(player, "coins.balance", placeholder("amount", coins.getOrDefault(player, startingBalance)))
    }

    @Subcommand("give")
    @Permission("example.coins.give")
    fun give(@Sender sender: Player, target: Player, @Range(min = 1.0, max = 1_000_000.0) amount: Int) {
        // Entity data must be changed on the entity's own thread, which matters on Folia.
        scheduler.entity(target, {
            coins.set(target, coins.getOrDefault(target, startingBalance) + amount)
            messages.send(target, "coins.received", placeholder("amount", amount))
        })
        messages.send(sender, "coins.given", placeholder("amount", amount), placeholder("player", target.name))
    }
}

@Command("players")
class PlayersCommand(private val messages: AdventureMessages, private val menus: PaperMenus) {
    @Execute
    fun open(@Sender player: Player) {
        val pages = MenuPages(player.server.onlinePlayers.toList(), 45).sort(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        val spec = de.quadrixyt.qavlen.menu.menu<Player, org.bukkit.inventory.ItemStack>(
            "online-players", Component.empty(), 6,
        ) {
            titleFrom { viewer -> messages.render(viewer, "players.title") }
            repeat(45) { index ->
                this.slot(
                    index,
                    MenuItemProvider { _, state ->
                        val online = pages.page(state.page).getOrNull(index)
                        CompletableFuture.completedFuture(online?.let {
                            ItemBuilder.of(Material.PLAYER_HEAD)
                                .profile(it.playerProfile)
                                .name(messages, player, "players.entry", placeholder("player", it.name))
                                .lore(messages, player, "players.lore", placeholder("world", it.world.name))
                                .build()
                        })
                    },
                ) { click ->
                        pages.page(click.session.state.page).getOrNull(click.slot)?.let { click.player.sendMessage(Component.text(it.name)) }
                }
            }
            item(45, ItemBuilder.of(Material.ARROW).name(messages, player, "players.previous").build()) { click ->
                click.session.page(click.session.state.page - 1, pages.pageCount)
                menus.runtime.refresh(click.player)
            }
            item(53, ItemBuilder.of(Material.ARROW).name(messages, player, "players.next").build()) { click ->
                click.session.page(click.session.state.page + 1, pages.pageCount)
                menus.runtime.refresh(click.player)
            }
        }
        menus.open(player, spec).page(0, pages.pageCount)
    }
}

@Command("spawn")
class SpawnCommand(private val scheduler: PaperScheduler, private val messages: AdventureMessages) {
    @Execute
    @Cooldown(10)
    fun spawn(@Sender player: Player) {
        SafeTeleport.teleport(player, player.world.spawnLocation).thenAccept { success ->
            scheduler.entity(player, { messages.send(player, if (success) "spawn.teleported" else "spawn.failed") })
        }
    }
}
