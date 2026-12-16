package example.javaapp;
import de.quadrixyt.qavlen.commands.CommandSource;
import de.quadrixyt.qavlen.commands.annotations.Command;
import de.quadrixyt.qavlen.commands.annotations.Execute;
@Command(name = "hello", aliases = {"hi"})
public final class HelloCommand {
    private final GreetingService greetings;
    public HelloCommand(GreetingService greetings) { this.greetings = greetings; }
    @Execute
    public void hello(CommandSource source) { source.sendMessage(greetings.greeting()); }
}
