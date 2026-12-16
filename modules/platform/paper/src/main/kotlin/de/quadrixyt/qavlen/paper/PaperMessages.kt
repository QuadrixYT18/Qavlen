package de.quadrixyt.qavlen.paper

import de.quadrixyt.qavlen.adventure.AdventureMessages
import de.quadrixyt.qavlen.adventure.AudienceLocaleResolver
import de.quadrixyt.qavlen.adventure.AudienceRenderer
import de.quadrixyt.qavlen.language.Translations
import net.kyori.adventure.identity.Identity
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextReplacementConfig
import net.kyori.adventure.text.minimessage.MiniMessage
import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.jar.JarFile
import java.util.regex.Pattern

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
        return AdventureMessages(
            translations,
            audienceRenderer = PaperPlaceholderRenderer(plugin),
            localeResolver = AudienceLocaleResolver { audience, fallback ->
                (audience as? Player)?.locale() ?: audience.get(Identity.LOCALE).orElse(fallback)
            },
        )
    }

    /**
     * Loads bundled files directly under `lang/`, or returns null when none exist.
     * The default is German if present, then English, then the first available locale.
     */
    @JvmStatic
    public fun discover(plugin: Plugin): AdventureMessages? {
        val location = plugin.javaClass.protectionDomain.codeSource?.location?.toURI()
            ?.takeIf { it.scheme == "file" }?.let(Path::of)
        val names = when {
            location == null -> emptyList()
            Files.isDirectory(location) -> {
                val lang = location.resolve("lang")
                if (Files.isDirectory(lang)) {
                    Files.list(lang).use { paths -> paths.map { it.fileName.toString() }.toList() }
                } else {
                    emptyList()
                }
            }
            Files.isRegularFile(location) -> JarFile(location.toFile()).use { jar ->
                jar.entries().asSequence().map { it.name }
                    .filter { it.startsWith("lang/") && '/' !in it.removePrefix("lang/") }
                    .map { it.removePrefix("lang/") }.toList()
            }
            else -> emptyList()
        }
        val locales = names.asSequence()
            .filter { it.substringAfterLast('.', "").lowercase(Locale.ROOT) in setOf("yml", "yaml", "json") }
            .map { it.substringBeforeLast('.') }
            .filter { it.matches(Regex("[a-zA-Z]{2,3}([_-][a-zA-Z0-9]{2,8})*")) }
            .map { Locale.forLanguageTag(it.replace('_', '-')) }
            .filter { it.language.isNotEmpty() }.distinct().sortedBy(Locale::toLanguageTag).toList()
        if (locales.isEmpty()) return null
        val default = listOf(Locale.GERMAN, Locale.ENGLISH).firstOrNull { it in locales } ?: locales.first()
        return load(plugin, locales, default)
    }
}

/** PlaceholderAPI is optional and is only resolved after its plugin has enabled. */
private class PaperPlaceholderRenderer(private val plugin: Plugin) : AudienceRenderer {
    @Volatile private var expansion: java.lang.reflect.Method? = null

    override fun render(audience: net.kyori.adventure.audience.Audience, component: Component): Component {
        val player = audience as? Player ?: return component
        val papi = plugin.server.pluginManager.getPlugin("PlaceholderAPI") ?: return component
        if (!papi.isEnabled) return component
        val method = expansion ?: runCatching {
            Class.forName("me.clip.placeholderapi.PlaceholderAPI", true, papi.javaClass.classLoader)
                .getMethod("setPlaceholders", OfflinePlayer::class.java, String::class.java)
        }.getOrNull()?.also { expansion = it } ?: return component
        val replacement = TextReplacementConfig.builder().match(PLACEHOLDER).replacement { match, _ ->
            val original = match.group()
            val value = runCatching { method.invoke(null, player, original) as String }.getOrDefault(original)
            Component.text(value)
        }.build()
        return component.replaceText(replacement)
    }

    private companion object {
        val PLACEHOLDER: Pattern = Pattern.compile("%[^%\\s]+%")
    }
}
