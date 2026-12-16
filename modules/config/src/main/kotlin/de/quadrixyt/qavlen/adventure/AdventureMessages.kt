package de.quadrixyt.qavlen.adventure

import de.quadrixyt.qavlen.config.MessageComponents
import de.quadrixyt.qavlen.language.MessageTemplate
import de.quadrixyt.qavlen.language.Placeholder
import de.quadrixyt.qavlen.language.Translations
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.identity.Identity
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.title.Title
import java.util.Locale

/**
 * Renders translations as Adventure components, with the same rules as [MessageComponents] in `qavlen-config`.
 *
 * Translation values are trusted MiniMessage markup written by the server owner. Placeholder values are not:
 * strings, numbers and dates are formatted for the locale and inserted as literal text, so they can never inject
 * tags such as `<click>`. [ComponentLike][net.kyori.adventure.text.ComponentLike] values are inserted as components.
 * Placeholders can be written as `{player}` or `<player>`, see [MessageComponents]. Every message may use `<prefix>`
 * or `{prefix}`, which renders the translation key [prefixKey] when it exists.
 *
 * For texts stored in a configuration, [de.quadrixyt.qavlen.config.ConfigSection.getComponent] needs no translations.
 */
public class AdventureMessages private constructor(
    public val translations: Translations,
    private val miniMessage: MiniMessage,
    private val prefixKey: String,
    private val audienceRenderer: AudienceRenderer,
    private val localeResolver: AudienceLocaleResolver,
) {
    @JvmOverloads
    public constructor(
        translations: Translations,
        miniMessage: MiniMessage = MiniMessage.miniMessage(),
        prefixKey: String = "prefix",
    ) : this(
        translations,
        miniMessage,
        prefixKey,
        AudienceRenderer { _, component -> component },
        AudienceLocaleResolver { audience, fallback -> audience.get(Identity.LOCALE).orElse(fallback) },
    )

    /** Creates a renderer with platform-specific audience handling. */
    public constructor(
        translations: Translations,
        audienceRenderer: AudienceRenderer,
        localeResolver: AudienceLocaleResolver,
    ) : this(translations, MiniMessage.miniMessage(), "prefix", audienceRenderer, localeResolver)

    /** Renders a key for the viewer's locale, including any platform-specific substitutions. */
    public fun render(audience: Audience, key: String, placeholders: Map<String, Any?>): Component =
        audienceRenderer.render(audience, render(locale(audience), key, placeholders))

    public fun render(audience: Audience, key: String, vararg placeholders: Placeholder): Component =
        render(audience, key, placeholders.toMap())

    /** Renders one component per line for the viewer. */
    public fun renderLines(audience: Audience, key: String, placeholders: Map<String, Any?>): List<Component> =
        renderLines(locale(audience), key, placeholders).map { audienceRenderer.render(audience, it) }

    public fun renderLines(audience: Audience, key: String, vararg placeholders: Placeholder): List<Component> =
        renderLines(audience, key, placeholders.toMap())

    /** Retains the platform renderer when using another translation catalog. */
    public fun withTranslations(translations: Translations): AdventureMessages =
        AdventureMessages(translations, miniMessage, prefixKey, audienceRenderer, localeResolver)

    /** Renders [key] for [locale]. Missing or blank values are shown as `Value <key> is missing`. */
    public fun render(locale: Locale, key: String, placeholders: Map<String, Any?>): Component {
        val template = translations.template(locale, key)
            ?.takeUnless { it.source.isBlank() }
            ?: return missingValue(key)
        return render(template, locale, placeholders)
    }

    public fun render(locale: Locale, key: String, vararg placeholders: Placeholder): Component =
        render(locale, key, placeholders.toMap())

    /** Renders an already resolved template. */
    public fun render(template: MessageTemplate, locale: Locale, placeholders: Map<String, Any?>): Component =
        render(template, locale, placeholders, prefix = true)

    private fun render(template: MessageTemplate, locale: Locale, placeholders: Map<String, Any?>, prefix: Boolean): Component {
        val prefixComponent = if (prefix && ("<prefix>" in template.source || "{prefix}" in template.source)) {
            translations.template(locale, prefixKey)?.let { render(it, locale, emptyMap(), prefix = false) } ?: Component.empty()
        } else {
            null
        }
        return MessageComponents.render(template, placeholders, prefixComponent, miniMessage) { segment ->
            translations.formatPlaceholder(segment, locale, placeholders)
        }
    }

    /**
     * Renders [text], MiniMessage with `{placeholders}` taken from a configuration value instead of a translation
     * file. Placeholder values are inserted as plain text, exactly as for translations.
     *
     * @throws IllegalArgumentException when [text] has malformed placeholders
     */
    public fun renderText(text: String, locale: Locale, placeholders: Map<String, Any?>): Component =
        render(MessageTemplate.parse(text), locale, placeholders)

    public fun renderText(text: String, locale: Locale, vararg placeholders: Placeholder): Component =
        renderText(text, locale, placeholders.toMap())

    /** Sends [text] rendered with [renderText] in the audience's locale. */
    public fun sendText(audience: Audience, text: String, vararg placeholders: Placeholder) {
        audience.sendMessage(audienceRenderer.render(audience, renderText(text, locale(audience), placeholders.toMap())))
    }

    /**
     * Renders a multi-line translation as one component per line, for item lore, books or scoreboards.
     * Lines are split before MiniMessage parsing, so tags must be closed on the line that opens them.
     */
    public fun renderLines(locale: Locale, key: String, placeholders: Map<String, Any?>): List<Component> {
        val template = translations.template(locale, key)
            ?.takeUnless { it.source.isBlank() }
            ?: return listOf(missingValue(key))
        return template.source.split('\n').map { line -> render(MessageTemplate.parse(line), locale, placeholders) }
    }

    public fun renderLines(locale: Locale, key: String, vararg placeholders: Placeholder): List<Component> =
        renderLines(locale, key, placeholders.toMap())

    /** Resolves the audience's locale, falling back to the catalog's default. */
    public fun locale(audience: Audience): Locale = localeResolver.resolve(audience, translations.defaultLocale)

    public fun send(audience: Audience, key: String, vararg placeholders: Placeholder) {
        audience.sendMessage(render(audience, key, placeholders.toMap()))
    }

    public fun send(audience: Audience, key: String, placeholders: Map<String, Any?>) {
        audience.sendMessage(render(audience, key, placeholders))
    }

    public fun actionBar(audience: Audience, key: String, vararg placeholders: Placeholder) {
        audience.sendActionBar(render(audience, key, placeholders.toMap()))
    }

    /** Shows a title. [subtitleKey] may be `null`; [times] defaults to the client's standard fade timings. */
    @JvmOverloads
    public fun title(
        audience: Audience,
        titleKey: String,
        subtitleKey: String?,
        placeholders: Map<String, Any?> = emptyMap(),
        times: Title.Times? = null,
    ) {
        val subtitle = subtitleKey?.let { render(audience, it, placeholders) } ?: Component.empty()
        audience.showTitle(Title.title(render(audience, titleKey, placeholders), subtitle, times))
    }

    private fun Array<out Placeholder>.toMap(): Map<String, Any?> = associate { it.name to it.value }

    private fun missingValue(key: String): Component = Component.text("Value $key is missing")
}

/** Optional platform integration applied after a component has been rendered safely. */
public fun interface AudienceRenderer {
    public fun render(audience: Audience, component: Component): Component
}

/** Resolves a platform audience's locale using the catalog default when unavailable. */
public fun interface AudienceLocaleResolver {
    public fun resolve(audience: Audience, fallback: Locale): Locale
}
