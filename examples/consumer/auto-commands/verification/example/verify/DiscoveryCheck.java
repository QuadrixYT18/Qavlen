package example.verify;

import de.quadrixyt.qavlen.commands.CommandDiscovery;
import de.quadrixyt.qavlen.core.Services;

public final class DiscoveryCheck {
    public static void main(String[] args) {
        var loader = DiscoveryCheck.class.getClassLoader();
        try (var services = new Services().discover(loader)) {
            var commands = CommandDiscovery.instancesWith(loader, services);
            if (commands.size() != 1 || !commands.getFirst().getClass().getSimpleName().equals("HelloCommand")) {
                throw new IllegalStateException("Unexpected commands: " + commands);
            }
            var components = services.all();
            if (components.size() != 3 || components.stream().noneMatch(it -> it.getClass().getSimpleName().equals("JoinListener"))) {
                throw new IllegalStateException("Unexpected components: " + components);
            }
            var definitions = CommandDiscovery.moduleDefinitions(services);
            if (definitions.size() != 1 || !definitions.getFirst().getName().equals("coins")) {
                throw new IllegalStateException("Unexpected DSL commands: " + definitions);
            }
            try {
                java.sql.DriverManager.getDriver("jdbc:h2:mem:qavlen_test");
            } catch (java.sql.SQLException failure) {
                throw new IllegalStateException("H2 driver missing", failure);
            }
        }
    }
}
