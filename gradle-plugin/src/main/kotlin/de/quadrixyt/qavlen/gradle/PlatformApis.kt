package de.quadrixyt.qavlen.gradle

import java.util.Properties

private val platformApis = Properties().apply {
    val resource = requireNotNull(QavlenExtension::class.java.getResourceAsStream("/qavlen/platform-apis.properties"))
    resource.use(::load)
}

internal fun defaultPlatformApi(platform: String, paperVersion: String): String {
    val coordinate = requireNotNull(platformApis.getProperty(platform)) { "No native API configured for $platform." }
    if (platform == "paper" && paperVersion.isNotBlank()) {
        val version = coordinate.substringAfterLast(':')
        require(version == paperVersion || version.startsWith("$paperVersion.")) {
            "No bundled Paper API matches $paperVersion. Set qavlen.platformApi to a full dependency coordinate " +
                "or disable managePlatformApi and provide the dependency yourself."
        }
    }
    return coordinate
}

internal fun jdbcDriver(name: String): String {
    val drivers = Properties().apply {
        requireNotNull(QavlenExtension::class.java.getResourceAsStream("/qavlen/jdbc-drivers.properties")).use(::load)
    }
    return requireNotNull(drivers.getProperty(name)) { "Unknown JDBC driver '$name'." }
}
