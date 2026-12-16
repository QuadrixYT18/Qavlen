package de.quadrixyt.qavlen.gradle

import com.sun.net.httpserver.HttpServer
import org.gradle.api.GradleException
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith

class ServerDownloadsTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `downloads stable builds and preserves the previous file on failure`() {
        val jar = "server jar".toByteArray()
        val hash = MessageDigest.getInstance("SHA-256").digest(jar).joinToString("") { "%02x".format(it) }
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val base = "http://127.0.0.1:${server.address.port}"
        var channel = "STABLE"
        var checksum = hash
        server.createContext("/projects/") { exchange ->
            val body = """[{"id":2,"channel":"$channel","downloads":{"server:default":{"url":"$base/server.jar","checksums":{"sha256":"$checksum"}}}}]"""
                .toByteArray()
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.createContext("/server.jar") { exchange ->
            exchange.sendResponseHeaders(200, jar.size.toLong())
            exchange.responseBody.use { it.write(jar) }
        }
        server.start()
        try {
            val target = directory.resolve("server.jar")
            ServerDownloads.download("paper", "26.3", base, false, target)
            assertContentEquals(jar, Files.readAllBytes(target))

            checksum = "0".repeat(64)
            assertFailsWith<GradleException> { ServerDownloads.download("paper", "26.3", base, false, target) }
            assertContentEquals(jar, Files.readAllBytes(target))

            channel = "EXPERIMENTAL"
            checksum = hash
            assertFailsWith<GradleException> { ServerDownloads.download("velocity", "3.4.0-SNAPSHOT", base, false, target) }
            ServerDownloads.download("velocity", "3.4.0-SNAPSHOT", base, true, target)
            assertContentEquals(jar, Files.readAllBytes(target))
        } finally {
            server.stop(0)
        }
    }
}
