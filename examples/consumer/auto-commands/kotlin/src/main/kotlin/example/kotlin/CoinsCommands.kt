package example.kotlin

import de.quadrixyt.qavlen.commands.CommandModule
import de.quadrixyt.qavlen.commands.CommandRegistry
import de.quadrixyt.qavlen.commands.onExecute
import de.quadrixyt.qavlen.commands.sub

class CoinsCommands(private val greetings: GreetingService) : CommandModule {
    override fun register(commands: CommandRegistry) {
        commands.command("coins") {
            aliases("money")
            sub("balance") {
                onExecute { reply(greetings.greeting()) }
            }
        }
    }
}
