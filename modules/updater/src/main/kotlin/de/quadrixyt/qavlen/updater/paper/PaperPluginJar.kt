package de.quadrixyt.qavlen.updater.paper

import de.quadrixyt.qavlen.updater.SemanticVersion
import org.bukkit.plugin.PluginDescriptionFile
import org.yaml.snakeyaml.DumperOptions
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import org.yaml.snakeyaml.representer.Representer
import java.io.DataInputStream
import java.io.StringReader
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.util.jar.JarFile

internal fun releaseVersion(version: String): String = version.trim().removePrefix("v").removePrefix("V")

internal fun paperUpdateDirectory(plugins: Path, configuredFolder: String): Path? =
    configuredFolder.takeIf(String::isNotBlank)?.let { configured ->
        plugins.resolve(configured).toAbsolutePath().normalize().also { directory ->
            require(directory != plugins) { "Paper updates must use a directory separate from the plugin directory" }
        }
    }

internal fun findInstalledPluginJar(plugins: Path, codeSource: Path?, identity: PaperPluginIdentity): Path {
    val loaded = codeSource?.toAbsolutePath()?.normalize()
    if (loaded != null && loaded.none { it.toString() == ".paper-remapped" } && isPluginJar(loaded, identity)) {
        return loaded
    }
    // A remapped JAR has different bytes. Back up and verify the original JAR in the configured plugin directory.
    return Files.list(plugins).use { paths ->
        paths.filter { isPluginJar(it, identity) }.limit(2).toList().singleOrNull()
    } ?: error("The original installed JAR for ${identity.name} could not be located uniquely")
}

private fun isPluginJar(path: Path, identity: PaperPluginIdentity): Boolean =
    path.fileName.toString().endsWith(".jar") &&
        Files.isRegularFile(path, NOFOLLOW_LINKS) &&
        readPluginIdentity(path) == identity

internal fun readPluginIdentity(path: Path): PaperPluginIdentity? = runCatching {
    JarFile(path.toFile()).use { archive -> readPluginDescriptor(archive).identity }
}.getOrNull()

internal fun validatePaperJar(
    candidate: Path,
    installed: PaperPluginIdentity,
    expectedVersion: String,
    minecraftVersion: String,
    folia: Boolean,
) {
    JarFile(candidate.toFile(), true, JarFile.OPEN_READ, Runtime.version()).use { archive ->
        val descriptor = readPluginDescriptor(archive)
        val candidateIdentity = descriptor.identity
        require(candidateIdentity.name == installed.name) { "Update JAR belongs to a different plugin" }
        require(candidateIdentity.main == installed.main) { "Update JAR has a different plugin entry point" }
        require(releaseVersion(candidateIdentity.version) == releaseVersion(expectedVersion)) {
            "Update JAR version does not match the selected release"
        }
        require((SemanticVersion.compare(candidateIdentity.version, installed.version) ?: 0) > 0) {
            "Update JAR must be newer than the installed plugin"
        }
        validateApiVersion(descriptor, minecraftVersion)
        require(!folia || descriptor.foliaSupported) { "Update JAR does not declare Folia support" }
        validateMainClass(archive, candidateIdentity.main)
    }
}

internal fun validatePaperStageTarget(updateDirectory: Path, installed: Path, pluginName: String, name: String) {
    require(SAFE_JAR_NAME.matches(name) && ".." !in name) { "The update asset must have one safe .jar file name" }
    require(updateDirectory != installed.parent) { "Paper staging must use a directory separate from the loaded JAR" }
    val installedTarget = installed.resolveSibling(name)
    if (Files.exists(installedTarget, NOFOLLOW_LINKS)) {
        require(!Files.isSymbolicLink(installedTarget) && installed == installedTarget) {
            "Paper would replace another installed file named $name"
        }
    }
    if (Files.notExists(updateDirectory, NOFOLLOW_LINKS)) return
    require(Files.isDirectory(updateDirectory, NOFOLLOW_LINKS)) { "Paper requires a real update directory" }
    Files.list(updateDirectory).use { paths ->
        for (path in paths.toList()) {
            require(!Files.isSymbolicLink(path)) { "Paper's update directory contains a symbolic link" }
            if (path.fileName.toString() != name && Files.isRegularFile(path, NOFOLLOW_LINKS)) {
                require(readPluginIdentity(path)?.name != pluginName) {
                    "Another update JAR for $pluginName is already in Paper's update directory"
                }
            }
        }
    }
}

private data class PaperPluginDescriptor(
    val identity: PaperPluginIdentity,
    val apiVersion: String?,
    val foliaSupported: Boolean,
    val paper: Boolean,
)

private fun readPluginDescriptor(archive: JarFile): PaperPluginDescriptor {
    val paper = archive.getJarEntry("paper-plugin.yml")
    val entry = paper ?: archive.getJarEntry("plugin.yml")
        ?: throw IllegalArgumentException("Update JAR has no Paper or Bukkit plugin descriptor")
    val contents = archive.getInputStream(entry).use { it.readNBytes(MAX_DESCRIPTOR_BYTES + 1) }
    require(contents.size <= MAX_DESCRIPTOR_BYTES) { "Plugin descriptor is too large" }
    val text = contents.decodeToString(throwOnInvalidSequence = true)
    val yamlOptions = LoaderOptions().apply {
        isAllowDuplicateKeys = false
        maxAliasesForCollections = 20
    }
    val dumper = DumperOptions()
    val yaml = Yaml(SafeConstructor(yamlOptions), Representer(dumper), dumper, yamlOptions).load<Map<*, *>>(text)
        ?: throw IllegalArgumentException("Plugin descriptor is empty")
    val identity = if (paper == null) {
        val bukkit = PluginDescriptionFile(StringReader(text))
        PaperPluginIdentity(bukkit.name, bukkit.main, bukkit.version)
    } else {
        PaperPluginIdentity(yaml.required("name"), yaml.required("main"), yaml.required("version"))
    }
    return PaperPluginDescriptor(identity, yaml["api-version"]?.toString(), yaml["folia-supported"] == true, paper != null)
}

private fun Map<*, *>.required(key: String): String =
    requireNotNull(this[key]?.toString()?.takeIf(String::isNotBlank)) { "Update JAR descriptor has no $key" }

private fun validateApiVersion(descriptor: PaperPluginDescriptor, minecraftVersion: String) {
    val api = descriptor.apiVersion?.takeUnless { it.isBlank() || it.equals("none", ignoreCase = true) }
    if (api == null) {
        require(!descriptor.paper) { "Paper plugin descriptor must declare an API version" }
        return
    }
    val comparison = SemanticVersion.compare(api, minecraftVersion)
    val minimum = if (descriptor.paper) "1.19" else "1.13"
    require(API_VERSION.matches(api) && comparison != null && comparison <= 0 && (SemanticVersion.compare(api, minimum) ?: -1) >= 0) {
        "Update JAR declares an unsupported Minecraft API version"
    }
}

private fun validateMainClass(archive: JarFile, main: String) {
    val classEntry = requireNotNull(archive.getJarEntry(main.replace('.', '/') + ".class")) {
        "Update JAR has no plugin entry-point class"
    }
    archive.getInputStream(classEntry).use { stream ->
        val header = DataInputStream(stream)
        require(header.readInt() == 0xCAFEBABE.toInt()) { "Update JAR has an invalid entry-point class" }
        val minor = header.readUnsignedShort()
        val major = header.readUnsignedShort()
        require(minor != 0xFFFF && major in 45..(Runtime.version().feature() + 44)) {
            "Update JAR entry-point class requires an unsupported Java version"
        }
    }
}

private const val MAX_DESCRIPTOR_BYTES = 64 * 1024
private val API_VERSION = Regex("""\d+\.\d+(?:\.\d+)?""")
private val SAFE_JAR_NAME = Regex("""[A-Za-z0-9][A-Za-z0-9._-]{0,127}\.jar""")
