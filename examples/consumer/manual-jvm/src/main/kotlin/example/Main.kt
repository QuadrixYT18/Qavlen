package example

import de.quadrixyt.qavlen.config.YamlConfig
import java.nio.file.Path

fun main() {
    val config = YamlConfig.load(Path.of("config.yml"))
    println("Hello, ${config.getString("app.name", "Qavlen")}")
}
