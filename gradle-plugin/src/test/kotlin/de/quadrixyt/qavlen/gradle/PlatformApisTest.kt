package de.quadrixyt.qavlen.gradle

import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PlatformApisTest {
    @Test
    fun `native APIs use the published catalog versions`() {
        assertTrue(defaultPlatformApi("paper", "").startsWith("io.papermc.paper:paper-api:"))
        assertTrue(defaultPlatformApi("velocity", "").startsWith("com.velocitypowered:velocity-api:"))
        assertTrue(defaultPlatformApi("jda", "").startsWith("net.dv8tion:JDA:"))
    }

    @Test
    fun `unsupported Paper versions require an explicit coordinate`() {
        assertThrows(IllegalArgumentException::class.java) { defaultPlatformApi("paper", "unsupported") }
    }

    @Test
    fun `jdbc drivers use catalog coordinates`() {
        assertTrue(jdbcDriver("mariadb").startsWith("org.mariadb.jdbc:mariadb-java-client:"))
        assertTrue(jdbcDriver("postgresql").startsWith("org.postgresql:postgresql:"))
        assertTrue(jdbcDriver("h2").startsWith("com.h2database:h2:"))
        assertThrows(IllegalArgumentException::class.java) { jdbcDriver("unknown") }
    }
}
