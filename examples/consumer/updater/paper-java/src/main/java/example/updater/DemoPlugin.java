package example.updater;

import de.quadrixyt.qavlen.commands.CommandDefinition;
import de.quadrixyt.qavlen.commands.CommandDispatcher;
import de.quadrixyt.qavlen.config.YamlConfig;
import de.quadrixyt.qavlen.paper.PaperCommands;
import de.quadrixyt.qavlen.updater.UpdateChannel;
import de.quadrixyt.qavlen.updater.UpdateOptions;
import de.quadrixyt.qavlen.updater.UpdateWorkflow;
import de.quadrixyt.qavlen.updater.paper.PaperUpdates;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.util.regex.Pattern;

public final class DemoPlugin extends JavaPlugin {
    private UpdateWorkflow workflow;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        YamlConfig config = YamlConfig.load(getDataPath().resolve("config.yml"));
        String repository = config.getString("github.repository", "").trim();
        PaperCommands commands = new PaperCommands(this, new CommandDispatcher());
        commands.register(CommandDefinition.builder("qupdatestatus")
            .permission("qavlen.updater.demo.status")
            .description("Show the plugin's current update state")
            .executes(context -> {
                String state = workflow == null ? "DISABLED" : workflow.getState().name();
                context.getSource().sendMessage(getName() + " " + getPluginMeta().getVersion() + " · " + state);
            })
            .build());
        if (repository.isEmpty()) {
            return;
        }

        String configuredPattern = config.getString("github.asset-pattern", "");
        String assetPattern = configuredPattern.isBlank() ? Pattern.quote(getName()) + "-.+\\.jar" : configuredPattern;
        UpdateChannel channel = config.getBoolean("github.allow-prereleases", false)
            ? UpdateChannel.BETA : UpdateChannel.STABLE;
        UpdateOptions checkerOptions = UpdateOptions.builder()
            .assetPattern(assetPattern)
            .channel(channel)
            .githubToken(() -> {
                String token = System.getenv("QAVLEN_GITHUB_TOKEN");
                return token == null || token.isBlank() ? null : token;
            })
            .build();
        workflow = PaperUpdates.github(this, repository, checkerOptions, options -> {
            options.autoDownload(config.getBoolean("auto-download", false))
                .installOnRestart(config.getBoolean("install-on-restart", false))
                .checkInterval(Duration.ofMinutes(config.getLong("check-interval-minutes", 30)));
            int backups = config.getInt("keep-backups", 3);
            if (backups > 0) {
                options.backupDirectory(getDataPath().resolve("update-backups"), backups);
            }
        });
        workflow.start();
    }

    @Override
    public void onDisable() {
        if (workflow != null) {
            workflow.close();
            workflow = null;
        }
    }
}
