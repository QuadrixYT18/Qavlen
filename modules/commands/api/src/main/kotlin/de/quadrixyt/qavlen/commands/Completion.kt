package de.quadrixyt.qavlen.commands

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Supplies tab-completion candidates for an argument, referenced by name such as `@players`.
 *
 * Candidates are filtered by prefix and de-duplicated by the dispatcher, so an implementation may return
 * everything that is valid.
 */
public fun interface Completion {
    /**
     * @param parameter the text after the colon of the reference, for example `1-10` for `@range:1-10`, or `null`
     * @param input the partially typed word, possibly empty
     */
    public fun complete(parameter: String?, input: String, source: CommandSource): List<String>
}

/**
 * Named completions that commands can use without writing an [ArgumentType], in the style of `@players`.
 *
 * A reference is one of:
 * - `@name` or `@name:parameter` for a registered completion
 * - `a|b|c` for a fixed list of values
 *
 * Built in on every platform: `@nothing`, `@booleans` and `@range:<min>-<max>`. Platform adapters add `@players`
 * and similar ones. Names are case-insensitive.
 */
public class CompletionRegistry {
    private val completions = ConcurrentHashMap<String, Completion>()

    init {
        register("nothing") { _, _, _ -> emptyList() }
        register("booleans") { _, _, _ -> listOf("true", "false") }
        register("range") { parameter, _, _ -> range(parameter) }
    }

    /** Registers [completion] as `@name`, replacing an earlier one. */
    public fun register(name: String, completion: Completion): CompletionRegistry = apply {
        require(NAME.matches(name)) { "Invalid completion name '$name'; use lowercase letters, digits, '-' or '_'" }
        completions[name.lowercase(Locale.ROOT)] = completion
    }

    /** `true` when [reference] is a fixed list or names a registered completion. */
    public fun contains(reference: String): Boolean = isList(reference) || completions.containsKey(nameOf(reference))

    /** All registered completion names, without the leading `@`. */
    public val names: Set<String> get() = completions.keys.toSortedSet()

    /**
     * Candidates for [reference].
     *
     * @throws IllegalArgumentException when the reference is unknown
     */
    public fun complete(reference: String, input: String, source: CommandSource): List<String> {
        if (isList(reference)) return reference.split('|').filter(String::isNotEmpty)
        val completion = requireNotNull(completions[nameOf(reference)]) {
            "Unknown completion '$reference'. Known completions: ${names.joinToString { "@$it" }}"
        }
        return completion.complete(reference.substringAfter(':', "").ifEmpty { null }, input, source)
    }

    private fun isList(reference: String): Boolean = !reference.startsWith("@") && reference.isNotBlank()

    private fun nameOf(reference: String): String = reference.removePrefix("@").substringBefore(':').lowercase(Locale.ROOT)

    private fun range(parameter: String?): List<String> {
        val match = parameter?.let { RANGE.matchEntire(it) } ?: return emptyList()
        val (from, to) = match.destructured
        val start = from.toLong()
        val end = to.toLong()
        if (end < start) return emptyList()
        return (start..minOf(end, start + MAX_RANGE_CANDIDATES - 1)).map(Long::toString)
    }

    private companion object {
        val NAME = Regex("[a-z0-9_-]{1,32}")
        val RANGE = Regex("(-?\\d{1,18})-(-?\\d{1,18})")
        const val MAX_RANGE_CANDIDATES = 100L
    }
}
