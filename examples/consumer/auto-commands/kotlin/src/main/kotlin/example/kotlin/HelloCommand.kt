package example.kotlin
import de.quadrixyt.qavlen.commands.CommandSource
import de.quadrixyt.qavlen.commands.annotations.Command
import de.quadrixyt.qavlen.commands.annotations.Execute

@Command("hello", aliases = ["hi"])
class HelloCommand(private val greetings: GreetingService) {
    @Execute
    fun hello(source: CommandSource) { source.sendMessage(greetings.greeting()) }
}
