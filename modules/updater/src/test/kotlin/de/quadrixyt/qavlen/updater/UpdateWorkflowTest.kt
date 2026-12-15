package de.quadrixyt.qavlen.updater

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.security.KeyPairGenerator
import java.security.Signature
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdateWorkflowTest {
    @TempDir
    lateinit var root: Path

    @Test
    fun `validated download stages and confirms the renamed installed jar after restart`() {
        val candidate = jar("2.0.0")
        val previous = jar("1.0.0")
        val installed = root.resolve("Plugin-1.0.0.jar")
        val installedAfterRestart = installed.resolveSibling("Plugin-2.0.0.jar")
        Files.write(installed, previous)
        val options = options()
            .installedArtifact(installed)
            .stageFileName { "Plugin-${it.version}.jar" }
            .backupDirectory(root.resolve("backups"))
            .releaseValidator { _, version -> assertEquals("2.0.0", version) }
            .build()
        val stage = withServer({ it.reply(candidate) }) { endpoint ->
            val progress = mutableListOf<UpdateProgress>()
            UpdateWorkflow(checker(endpoint), options, onProgress = UpdateProgressListener { progress.add(it) }).use { workflow ->
                assertIs<UpdateResult.Available>(workflow.check().get(5, TimeUnit.SECONDS))
                assertNull(workflow.downloadedUpdate)
                val download = workflow.download().get(5, TimeUnit.SECONDS)
                assertEquals(UpdateState.DOWNLOADED, workflow.state)
                assertEquals(candidate.size.toLong(), progress.last().receivedBytes)
                assertEquals(candidate.size.toLong(), progress.last().totalBytes)
                workflow.stage(download).also {
                    assertEquals(UpdateState.READY_TO_INSTALL, workflow.state)
                    assertEquals(it, workflow.pendingUpdate())
                    assertContentEquals(previous, Files.readAllBytes(installed))
                    assertFalse(Files.exists(download.temporaryFile))
                }
            }
        }
        assertContentEquals(previous, Files.list(root.resolve("backups")).use { Files.readAllBytes(it.findFirst().orElseThrow()) })
        assertFalse(Files.readString(stage.manifest).contains("secret-query"))
        Files.delete(installed)
        Files.move(stage.file, installedAfterRestart)
        UpdateWorkflow(checker(URI.create("https://example.invalid/")), options).use { workflow ->
            assertNull(workflow.pendingUpdate())
            assertFalse(workflow.verifyInstallation("1.0.0", installedAfterRestart))
            assertTrue(workflow.verifyInstallation("2.0.0", installedAfterRestart))
            assertEquals(UpdateState.INSTALLED, workflow.state)
            assertEquals(installedAfterRestart, assertNotNull(workflow.installedUpdate()).file)
            assertFalse(Files.exists(stage.manifest))
        }
    }

    @Test
    fun `checksum and invalid archives clean up temporary files`() {
        withServer({ it.reply(jar("2.0.0")) }) { endpoint ->
            UpdateWorkflow(checker(endpoint), options().expectedSha256("0".repeat(64)).build()).use { workflow ->
                val failure = assertFailsWith<ExecutionException> { workflow.download().get(5, TimeUnit.SECONDS) }
                assertIs<UpdateDownloadException>(failure.cause)
                assertEquals(UpdateState.FAILED, workflow.state)
            }
        }
        withServer({ it.reply("not a JAR".toByteArray()) }) { endpoint ->
            UpdateWorkflow(checker(endpoint), options().build()).use { workflow ->
                assertFailsWith<ExecutionException> { workflow.download().get(5, TimeUnit.SECONDS) }
            }
        }
        assertTempEmpty()
    }

    @Test
    fun `limit and transient rate limit are enforced`() {
        val requests = AtomicInteger()
        withServer(
            { exchange ->
                if (requests.incrementAndGet() == 1) {
                    exchange.responseHeaders.add("Retry-After", "0")
                    exchange.sendResponseHeaders(429, -1)
                } else {
                    exchange.reply(jar("2.0.0"))
                }
            },
        ) { endpoint ->
            UpdateWorkflow(checker(endpoint), options().maximumDownloadBytes(16).build()).use { workflow ->
                val failure = assertFailsWith<ExecutionException> { workflow.download().get(5, TimeUnit.SECONDS) }
                assertTrue(failure.cause?.message.orEmpty().contains("size limit"))
                assertEquals(2, requests.get())
            }
        }
        assertTempEmpty()
    }

    @Test
    fun `trusted signature validates and redirect does not forward credentials`() {
        val candidate = jar("2.0.0")
        val key = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()
        val signature = Signature.getInstance("Ed25519").run {
            initSign(key.private)
            update(candidate)
            sign()
        }
        val redirectReceivedCredentials = AtomicBoolean()
        val originReceivedCredentials = AtomicBoolean()
        withServer(
            { exchange ->
                redirectReceivedCredentials.set(exchange.requestHeaders.containsKey("Authorization"))
                exchange.reply(candidate)
            },
        ) { target ->
            withServer(
                { exchange ->
                    originReceivedCredentials.set(exchange.requestHeaders.getFirst("Authorization") == "Bearer private-token")
                    exchange.responseHeaders.add("Location", target.toString())
                    exchange.sendResponseHeaders(302, -1)
                },
            ) { origin ->
                val source = object : ReleaseSource {
                    override val description: String = "test source"

                    override fun releases(http: UpdateHttp, options: UpdateOptions): CompletableFuture<List<Release>> =
                        CompletableFuture.completedFuture(listOf(Release("2.0.0", UpdateChannel.STABLE, origin, origin, null, null)))

                    override fun downloadHeaders(uri: URI, options: UpdateOptions): Map<String, String> =
                        mapOf("Authorization" to "Bearer private-token")
                }
                val checker = UpdateChecker(source, "1.0.0", UpdateOptions.defaults(), origin)
                val options = options().validator(UpdateArtifactValidator.detachedSignature(key.public, signature)).build()
                UpdateWorkflow(checker, options).use { workflow ->
                    assertEquals("2.0.0", workflow.download().get(5, TimeUnit.SECONDS).version)
                }
            }
        }
        assertTrue(originReceivedCredentials.get())
        assertFalse(redirectReceivedCredentials.get())
    }

    @Test
    fun `timeout covers a stalled body after the headers`() {
        stalledBody { endpoint, _ ->
            val options = options().timeout(Duration.ofMillis(500)).build()
            UpdateWorkflow(checker(endpoint), options).use { workflow ->
                val failure = assertFailsWith<ExecutionException> { workflow.download().get(5, TimeUnit.SECONDS) }
                assertEquals("Update download timed out", failure.cause?.message)
                assertEquals(UpdateState.FAILED, workflow.state)
            }
        }
        assertTempEmpty()
    }

    @Test
    fun `cancel interrupts the body read and retires the download`() {
        stalledBody { endpoint, receivedHeaders ->
            val cancelled = CountDownLatch(1)
            UpdateWorkflow(checker(endpoint), options().build(), { event ->
                if (event.state == UpdateState.CANCELLED) cancelled.countDown()
            }).use { workflow ->
                val available = assertIs<UpdateResult.Available>(workflow.check().get(5, TimeUnit.SECONDS))
                val download = workflow.download(available)
                assertTrue(receivedHeaders.await(5, TimeUnit.SECONDS))
                assertTrue(workflow.cancel())
                assertTrue(download.isCancelled)
                assertTrue(cancelled.await(5, TimeUnit.SECONDS))
            }
        }
        assertTempEmpty()
    }

    @Test
    fun `manual download refuses a downgrade and a tampered staged file cannot be deleted`() {
        withServer({ it.reply(jar("2.0.0")) }) { endpoint ->
            UpdateWorkflow(checker(endpoint), options().build()).use { workflow ->
                val result = assertIs<UpdateResult.Available>(workflow.check().get(5, TimeUnit.SECONDS))
                assertFailsWith<ExecutionException> {
                    workflow.download(result.copy(latestVersion = "0.9.0")).get(5, TimeUnit.SECONDS)
                }
                val staged = workflow.stage(workflow.download(result).get(5, TimeUnit.SECONDS))
                Files.writeString(staged.file, "unexpected")
                assertFailsWith<IllegalArgumentException> { workflow.removeStaged() }
                assertTrue(Files.exists(staged.file))
            }
        }
    }

    private fun stalledBody(action: (URI, CountDownLatch) -> Unit) {
        val sent = CountDownLatch(1)
        val release = CountDownLatch(1)
        withServer(
            { exchange ->
                exchange.sendResponseHeaders(200, 4096)
                exchange.responseBody.write(0)
                exchange.responseBody.flush()
                sent.countDown()
                release.await(5, TimeUnit.SECONDS)
            },
        ) { endpoint ->
            try {
                action(endpoint, sent)
            } finally {
                release.countDown()
            }
        }
    }

    private fun options(): UpdateWorkflowOptions.Builder = UpdateWorkflowOptions.builder()
        .allowInsecureHttpForTrustedSource(true)
        .requireJarEntry("plugin.yml")
        .temporaryDirectory(root.resolve("tmp"))
        .installDirectory(root.resolve("update"))

    private fun checker(endpoint: URI): UpdateChecker = UpdateChecker.provider(
        UpdateProvider {
            CompletableFuture.completedFuture(
                listOf(PublishedUpdate("2.0.0", UpdateChannel.STABLE, URI.create("https://example.invalid/releases"), endpoint)),
            )
        },
        "1.0.0",
        UpdateOptions.builder().allowInsecureHttpForTrustedSource(true).build(),
    )

    private fun assertTempEmpty() {
        assertEquals(0L, Files.list(root.resolve("tmp")).use { it.count() })
    }

    private fun <T> withServer(handler: (HttpExchange) -> Unit, action: (URI) -> T): T {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange -> exchange.use(handler) }
        server.start()
        try {
            return action(URI.create("http://127.0.0.1:${server.address.port}/plugin.jar?secret-query"))
        } finally {
            server.stop(0)
        }
    }

    private fun HttpExchange.reply(content: ByteArray) {
        sendResponseHeaders(200, content.size.toLong())
        responseBody.use { it.write(content) }
    }

    private fun jar(version: String): ByteArray = ByteArrayOutputStream().use { bytes ->
        ZipOutputStream(bytes).use { out ->
            out.putNextEntry(ZipEntry("plugin.yml"))
            out.write("name: Plugin\nversion: $version\n".toByteArray())
            out.closeEntry()
        }
        bytes.toByteArray()
    }
}
