package de.quadrixyt.qavlen.updater

import java.net.URI
import java.util.concurrent.CompletableFuture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull

class CustomProviderTest {
    @Test
    fun `HTTP endpoint uses the exact URL and supplies update metadata`() {
        TestServer { request ->
            if (request.uri.path != "/updates/manifest.json") return@TestServer TestResponse(404)
            TestResponse(
                body = """
                    {"releases":[
                        {"version":"3.1","platforms":["velocity"],"releaseUrl":"https://example.test/3.1"},
                        {"version":"2.2","minecraftVersions":["26.4"],"releaseUrl":"https://example.test/2.2"},
                        {"version":"2.1","channel":"beta","releaseUrl":"https://example.test/2.1"},
                        {"version":"2.0","platforms":["bukkit"],"minecraftVersions":["26.3"],
                         "releaseUrl":"https://example.test/2.0","downloadUrl":"https://example.test/file?opaque=1",
                         "artifactName":"Plugin-2.0.jar","sha256":"$HASH"}
                    ]}
                """.trimIndent(),
            )
        }.use { server ->
            val endpoint = server.uri.resolve("updates/manifest.json?track=main")
            assertFailsWith<IllegalArgumentException> { UpdateChecker.http(endpoint, "1.0") }
            val options = UpdateOptions.builder().platform("paper").minecraftVersion("26.3")
                .assetPattern("Plugin-.*\\.jar").allowInsecureHttpForTrustedSource(true).build()
            UpdateChecker.http(endpoint, "1.0", options).use { checker ->
                val result = assertIs<UpdateResult.Available>(checker.check())
                assertEquals("2.0", result.latestVersion)
                assertEquals("Plugin-2.0.jar", checker.downloadMetadata(result).artifactName)
                assertEquals(HASH, checker.downloadMetadata(result).sha256)
                assertFalse("opaque=" in result.toString())
                assertEquals("main", server.requests.single().query["track"])
            }
        }
    }

    @Test
    fun `custom provider validates URLs and filters artifact names`() {
        val release = PublishedUpdate(
            "2.0",
            UpdateChannel.STABLE,
            URI.create("https://example.test/downloads"),
            URI.create("https://example.test/Other.jar"),
        )
        val options = UpdateOptions.builder().assetPattern("Plugin.*").build()
        val provider = UpdateProvider { CompletableFuture.completedFuture(listOf(release)) }
        UpdateChecker.provider(provider, "1.0", options).use { checker ->
            assertNull(assertIs<UpdateResult.Available>(checker.check()).downloadUrl)
        }
        val invalid = UpdateProvider {
            CompletableFuture.completedFuture(listOf(release.copy(downloadUrl = URI.create("https://user@example.test/app.jar"))))
        }
        UpdateChecker.provider(invalid, "1.0", options).use { checker ->
            assertIs<UpdateResult.Failed>(checker.check())
        }
    }

    private companion object {
        const val HASH = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
    }
}
