package de.quadrixyt.qavlen.gradle

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.nio.file.Files

/** Adds untranslated static message keys used by Kotlin sources to the project's YAML language files. */
@DisableCachingByDefault(because = "The task updates editable language resource files in the project.")
public abstract class QavlenScanTranslationsTask : DefaultTask() {
    @get:Internal
    public abstract val kotlinSourceDirectory: DirectoryProperty

    @get:Internal
    public abstract val languageDirectory: DirectoryProperty

    init {
        group = "qavlen"
        description = "Scans Kotlin message calls and adds missing keys to the language YAML files."
        kotlinSourceDirectory.convention(project.layout.projectDirectory.dir("src/main/kotlin"))
        languageDirectory.convention(project.layout.projectDirectory.dir("src/main/resources/lang"))
    }

    @TaskAction
    public fun scan() {
        val source = kotlinSourceDirectory.get().asFile.toPath()
        if (!Files.isDirectory(source)) return

        val kotlinFiles = Files.walk(source).use { paths ->
            paths.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".kt") }.toList()
        }
        val keys = kotlinFiles.flatMap { path ->
            val text = Files.readString(path)
            (
                keyCall.findAll(text).map { it.groupValues[1] } +
                    menuKeyCall.findAll(text).map { it.groupValues[1] } +
                    descriptionKeyCall.findAll(text).map { it.groupValues[1] }
                ).toList()
        }.toSortedSet()
        if (keys.isEmpty()) return

        val directory = languageDirectory.get().asFile.toPath()
        Files.createDirectories(directory)
        val files = Files.list(directory).use { paths ->
            paths.filter {
                Files.isRegularFile(it) &&
                    (it.fileName.toString().endsWith(".yml") || it.fileName.toString().endsWith(".yaml"))
            }.toList()
        }
        val languageFiles = files.ifEmpty { listOf(directory.resolve("de.yml")) }
        var inserted = 0
        for (file in languageFiles) {
            var content = if (Files.exists(file)) Files.readString(file) else ""
            val knownKeys = yamlKeys(content)
            val missing = keys.filterNot(knownKeys::contains)
            if (missing.isNotEmpty()) {
                missing.forEach { key -> content = insertYamlKey(content, key) }
                Files.writeString(file, content)
                inserted += missing.size
            }
        }
        if (inserted > 0) {
            logger.lifecycle("Qavlen added $inserted empty language value(s) to ${languageFiles.size} file(s).")
            logger.lifecycle("Fill the new values in $directory.")
        }
    }

    private fun yamlKeys(content: String): Set<String> {
        val result = mutableSetOf<String>()
        val parents = mutableListOf<Pair<Int, String>>()
        for (line in content.lineSequence()) {
            val match = yamlLine.matchEntire(line) ?: continue
            val indent = match.groupValues[1].length
            val rawName = match.groupValues[2].ifEmpty { match.groupValues[3] }.ifEmpty { match.groupValues[4] }
            val name = rawName.removeSurrounding("\"").removeSurrounding("'")
            while (parents.lastOrNull()?.first?.let { it >= indent } == true) parents.removeAt(parents.lastIndex)
            val path = (parents.map { it.second } + name).joinToString(".")
            result += path
            val value = match.groupValues[5].trim()
            if (value.isEmpty() || value.startsWith('#')) parents += indent to name
        }
        return result
    }

    private fun insertYamlKey(content: String, key: String): String {
        val segments = if (':' in key) listOf(key) else key.split('.')
        val lines = content.split('\n').toMutableList()
        if (lines.lastOrNull().isNullOrEmpty()) lines.removeAt(lines.lastIndex)
        var parentPath = emptyList<String>()
        for ((index, segment) in segments.withIndex()) {
            val entries = yamlEntries(lines)
            val path = parentPath + segment
            if (path.joinToString(".") in entries) {
                parentPath = path
                continue
            }
            val isLeaf = index == segments.lastIndex
            val parentLine = if (parentPath.isEmpty()) null else entries[parentPath.joinToString(".")]
            val indent = parentLine?.let { leadingSpaces(lines[it]) + 2 } ?: 0
            val line = "${" ".repeat(indent)}${yamlName(segment)}:${if (isLeaf) " \"\"" else ""}"
            val insertAt = if (parentLine == null) {
                lines.size
            } else {
                val parentIndent = leadingSpaces(lines[parentLine])
                (parentLine + 1 until lines.size).firstOrNull { candidate ->
                    yamlLine.matchEntire(lines[candidate])?.let { it.groupValues[1].length <= parentIndent } == true
                } ?: lines.size
            }
            lines.add(insertAt, line)
            parentPath = path
        }
        return lines.joinToString("\n").trimEnd() + "\n"
    }

    private fun yamlEntries(lines: List<String>): Map<String, Int> {
        val entries = linkedMapOf<String, Int>()
        val parents = mutableListOf<Pair<Int, String>>()
        lines.forEachIndexed { index, line ->
            val match = yamlLine.matchEntire(line) ?: return@forEachIndexed
            val indent = match.groupValues[1].length
            val rawName = match.groupValues[2].ifEmpty { match.groupValues[3] }.ifEmpty { match.groupValues[4] }
            val name = rawName.removeSurrounding("\"").removeSurrounding("'").trim()
            while (parents.lastOrNull()?.first?.let { it >= indent } == true) parents.removeAt(parents.lastIndex)
            val path = (parents.map { it.second } + name).joinToString(".")
            entries[path] = index
            val value = match.groupValues[5].trim()
            if (value.isEmpty() || value.startsWith('#')) parents += indent to name
        }
        return entries
    }

    private fun yamlName(name: String): String =
        if (name.matches(Regex("[A-Za-z0-9_-]+"))) name else "\"${name.replace("\\", "\\\\").replace("\"", "\\\"")}\""

    private fun leadingSpaces(line: String): Int = line.takeWhile { it == ' ' }.length

    private companion object {
        private val menuKeyCall = Regex(
            """\.\s*(?:menu|localizedBuilder)\s*\(\s*["'][^"']+["']\s*,\s*["']([A-Za-z0-9_-]+(?:[.:][A-Za-z0-9_-]+)+)["']""",
        )
        private val keyCall = Regex(
            """(?:\b(?:messages|translations|i18n|localization)\s*\.\s*(?:render|send|actionBar|title|renderLines|format)\s*\(|""" +
                """\.\s*(?:name|lore)\s*\(\s*messages\s*,)(?:[^()]|\([^()]*\))*?["']([A-Za-z0-9_-]+(?:[.:][A-Za-z0-9_-]+)*)["']""",
        )
        private val descriptionKeyCall = Regex(
            """(?:\.\s*description\s*\(|@(?:Command|Subcommand|Arg)\s*\([^)]*?\bdescription\s*=\s*)\s*""" +
                """["']([A-Za-z0-9_-]+(?:[.:][A-Za-z0-9_-]+)+)["']""",
        )
        private val yamlLine = Regex("""^(\s*)(?:"([^"]+)"|'([^']+)'|([^:#][^:]*?))\s*:\s*(.*)$""")
    }
}
