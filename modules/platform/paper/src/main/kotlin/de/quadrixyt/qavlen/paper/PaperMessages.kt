package de.quadrixyt.qavlen.paper

import de.quadrixyt.qavlen.adventure.AdventureMessages
import de.quadrixyt.qavlen.language.Translations
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.MiniMessage
import org.bukkit.plugin.Plugin
import java.util.Locale

/** Paper-friendly localization helpers. Using them is optional. */
public object PaperMessages {
    private val miniMessage: MiniMessage = MiniMessage.miniMessage()

    /** Parses a MiniMessage string into an Adventure component for inventory titles or other Paper UI. */
    @JvmStatic
    public fun miniMessage(text: String): Component = miniMessage.deserialize(text)

    /**
     * Loads bundled translations and copies missing defaults to `<plugin data folder>/<directory>`.
     *
     * Put files such as `src/main/resources/lang/en.yml` and `lang/de.yml` in the plugin. Existing files are
     * preserved and receive newly added default keys when this method is called again after an update.
     * Translation values support MiniMessage and the `{placeholder}` syntax provided by [AdventureMessages].
     *
     * This helper does not register listeners or require localization to be used by the plugin.
     */
    @JvmStatic
    @JvmOverloads
    public fun load(
        plugin: Plugin,
        locales: List<Locale>,
        defaultLocale: Locale = Locale.ENGLISH,
        resourcePath: String = "lang",
        directory: String = "lang",
    ): AdventureMessages {
        require(locales.isNotEmpty()) { "At least one translation locale is required" }
        val translations = Translations.builder()
            .defaultLocale(defaultLocale)
            .editableResources(
                plugin.javaClass.classLoader,
                resourcePath,
                locales.distinct(),
                plugin.dataFolder.toPath().resolve(directory),
            )
            .build()
        return AdventureMessages(translations)
    }
}
