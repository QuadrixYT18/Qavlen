import java.util.zip.ZipFile
import org.gradle.jvm.tasks.Jar

subprojects {
    pluginManager.withPlugin("java") {
        val main = extensions.getByType<SourceSetContainer>().getByName("main")
        main.java.srcDir(rootProject.file("verification"))
        val jar = tasks.named<Jar>("jar").flatMap { it.archiveFile }
        val runtimeCheck = tasks.register<JavaExec>("verifyDiscoveryRuntime") {
            classpath = main.runtimeClasspath
            mainClass.set("example.verify.DiscoveryCheck")
        }
        tasks.register("verifyDiscovery") {
            dependsOn("jar", runtimeCheck)
            inputs.file(jar)
            doLast {
                ZipFile(jar.get().asFile).use { zip ->
                    val index = zip.getEntry("META-INF/services/de.quadrixyt.qavlen.commands.CommandDescriptor")
                    check(index != null) { "Missing generated command index" }
                    val entries = zip.getInputStream(index).bufferedReader().use { it.readText().trim() }
                    check(entries.endsWith("HelloCommand_QavlenCommand")) { entries }
                    val components = zip.getEntry("META-INF/qavlen/components")
                    check(components != null) { "Missing component index" }
                    val names = zip.getInputStream(components).bufferedReader().use { it.readText() }
                    check(names.contains("GreetingService") && names.contains("JoinListener")) { names }
                    check(zip.getEntry("plugin.yml") != null) { "Missing generated plugin.yml" }
                }
            }
        }
    }
}
tasks.register("verifyDiscovery") { dependsOn(":kotlin:verifyDiscovery", ":java:verifyDiscovery") }
