package example.javaapp;

import de.quadrixyt.qavlen.commands.CommandDefinition;
import de.quadrixyt.qavlen.commands.CommandModule;
import de.quadrixyt.qavlen.commands.CommandRegistry;

public final class CoinsCommands implements CommandModule {
    private final GreetingService greetings;

    public CoinsCommands(GreetingService greetings) { this.greetings = greetings; }

    @Override
    public void register(CommandRegistry commands) {
        commands.add(CommandDefinition.builder("coins")
            .aliases("money")
            .subcommand("balance", sub -> sub.executes(context -> context.reply(greetings.greeting())))
            .build());
    }
}
