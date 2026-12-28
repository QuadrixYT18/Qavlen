@file:OptIn(org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi::class)

package de.quadrixyt.qavlen.commands.processor

import com.google.testing.compile.Compilation
import com.google.testing.compile.Compiler.javac
import com.google.testing.compile.JavaFileObjects
import com.tschuchort.compiletesting.JvmCompilationResult
import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.configureKsp
import de.quadrixyt.qavlen.commands.CommandDiscovery
import de.quadrixyt.qavlen.commands.CommandDispatcher
import de.quadrixyt.qavlen.commands.CommandResult
import de.quadrixyt.qavlen.commands.CommandSource
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CommandProcessorTest {
    private class Source(private val permissions: Set<String>) : CommandSource {
        val messages = mutableListOf<String>()
        override val name = "tester"
        override val id = "tester"
        override val locale: Locale = Locale.ENGLISH
        override val handle: Any = this

        override fun hasPermission(permission: String) = permission in permissions

        override fun sendMessage(message: String) {
            messages += message
        }
    }

    private fun compileKotlin(vararg sources: SourceFile): JvmCompilationResult = KotlinCompilation().apply {
        this.sources = sources.toList()
        inheritClassPath = true
        messageOutputStream = System.out
        configureKsp { symbolProcessorProviders += CommandSymbolProcessorProvider() }
    }.compile()

    private fun discoverCommand(result: JvmCompilationResult, type: Class<*>): Any {
        // compile-testing does not add KSP's generated resources to its class loader.
        val classes = java.nio.file.Path.of(type.protectionDomain.codeSource.location.toURI())
        val resources = classes.parent.resolve("ksp/sources/resources")
        return java.net.URLClassLoader(arrayOf(resources.toUri().toURL()), result.classLoader).use { loader ->
            CommandDiscovery.instances(loader, "coins").single().also {
                assertEquals("coins", type.getMethod("getPrefix").invoke(it))
            }
        }
    }

    private fun compileJava(source: String): Compilation =
        javac().withProcessors(CommandAnnotationProcessor()).compile(JavaFileObjects.forSourceString("test.CoinsCommand", source))

    @Test
    fun `kotlin commands are generated and executable`() {
        val result = compileKotlin(
            SourceFile.kotlin(
                "CoinsCommand.kt",
                """
                package test

                import de.quadrixyt.qavlen.commands.CommandContext
                import de.quadrixyt.qavlen.commands.annotations.*

                enum class Reason { GIFT, REFUND }

                @Command("coins", aliases = ["money"], description = "Manage coins")
                @Permission("coins.use")
                class CoinsCommand(val prefix: String) {
                    val log = mutableListOf<String>()

                    @Execute
                    fun balance(context: CommandContext) { context.reply("balance") }

                    @Subcommand("give", aliases = ["add"])
                    @Permission("coins.admin")
                    @Cooldown(5)
                    fun give(target: String, @Range(min = 1.0, max = 100.0) amount: Int, @Optional reason: Reason?) {
                        log += "${'$'}target:${'$'}amount:${'$'}reason"
                    }

                    @Subcommand("admin reset")
                    fun reset(@Arg("player-name") playerName: String, @Greedy @Optional note: String?) {
                        log += "reset:${'$'}playerName:${'$'}note"
                    }
                }
                """.trimIndent(),
            ),
        )
        assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, result.messages)

        val type = result.classLoader.loadClass("test.CoinsCommand")
        val instance = discoverCommand(result, type)
        assertEquals(type, instance.javaClass)
        val dispatcher = CommandDispatcher()
        val definition = dispatcher.register(instance)
        val source = Source(setOf("coins.use", "coins.admin"))

        assertEquals(listOf("money"), definition.aliases)
        assertEquals(CommandResult.SUCCESS, dispatcher.execute(source, "coins"))
        assertEquals(CommandResult.SUCCESS, dispatcher.execute(source, "money add Alex 10 refund"))
        assertEquals(CommandResult.COOLDOWN, dispatcher.execute(source, "coins give Alex 10"))
        assertEquals(CommandResult.SUCCESS, dispatcher.execute(source, "coins admin reset Sam was cheating"))
        assertEquals(CommandResult.NO_PERMISSION, dispatcher.execute(Source(setOf("coins.use")), "coins give Alex 1"))
        dispatcher.cooldowns.reset("tester:coins give")
        assertEquals(CommandResult.INVALID_INPUT, dispatcher.execute(source, "coins give Alex 101"))

        @Suppress("UNCHECKED_CAST")
        val log = type.getMethod("getLog").invoke(instance) as List<String>
        assertEquals(listOf("Alex:10:REFUND", "reset:Sam:was cheating"), log)
        assertEquals("balance", source.messages.first())
        assertEquals(
            "/coins admin reset <player-name> [note]",
            "/coins admin " + definition.subcommand("admin")!!.subcommand("reset")!!.usage(),
        )
    }

    @Test
    fun `invalid kotlin signatures produce readable errors`() {
        val result = compileKotlin(
            SourceFile.kotlin(
                "Broken.kt",
                """
                package test

                import de.quadrixyt.qavlen.commands.annotations.*

                @Command("Broken")
                class Broken {
                    @Subcommand("list")
                    fun list(page: Int?, names: List<String>): Int = 0

                    @Subcommand("list")
                    suspend fun again() {}

                    @Subcommand("say")
                    fun say(@Greedy text: String, @Range(min = 1.0) target: String) {}

                    @Subcommand("opt")
                    fun opt(@Optional a: String?, b: String) {}
                }
                """.trimIndent(),
            ),
        )

        assertEquals(KotlinCompilation.ExitCode.COMPILATION_ERROR, result.exitCode)
        listOf(
            "Command name 'Broken' must be 1-32 lowercase letters",
            "Argument 'names' has an unsupported type: collections and arrays are not supported",
            "Argument 'page' is nullable; annotate it with @Optional",
            "Command method 'list' must not return a value",
            "Subcommand 'list' is declared more than once",
            "Command methods must not be suspend functions",
            "@Greedy is only allowed on the last argument",
            "@Range requires an Int, Long or Double argument",
            "Required argument 'b' must come before optional arguments",
        ).forEach { expected -> assertTrue(expected in result.messages, "Missing '$expected' in:\n${result.messages}") }
    }

    @Test
    fun `java commands are generated`() {
        val compilation = compileJava(
            """
            package test;

            import de.quadrixyt.qavlen.commands.CommandContext;
            import de.quadrixyt.qavlen.commands.annotations.*;

            @Command(name = "coins", aliases = {"money"})
            public class CoinsCommand {
                @Subcommand(path = "give")
                @Permission("coins.admin")
                public void give(CommandContext context, String target, @Range(min = 1, max = 100) int amount, @Optional Integer bonus) {
                }

                @Subcommand(path = "admin reset")
                public void reset(@Arg(name = "player") String player, @Greedy String note) {
                }
            }
            """.trimIndent(),
        )

        assertEquals(Compilation.Status.SUCCESS, compilation.status(), compilation.diagnostics().joinToString("\n"))
        val index = compilation.generatedFiles().single { it.name.replace('\\', '/').endsWith("META-INF/services/de.quadrixyt.qavlen.commands.CommandDescriptor") }
        assertEquals("test.CoinsCommand_QavlenCommand", index.getCharContent(true).toString().trim())
        val generated = compilation.generatedSourceFile("test.CoinsCommand_QavlenCommand").get().getCharContent(true).toString()
        assertTrue(".argument(\"amount\", de.quadrixyt.qavlen.commands.ArgumentTypes.integer(1, 100), \"\")" in generated, generated)
        assertTrue(".optionalArgument(\"bonus\", types.resolve(java.lang.Integer.class), \"\")" in generated, generated)
        assertTrue(".argument(\"note\", de.quadrixyt.qavlen.commands.ArgumentTypes.greedyString(), \"\")" in generated, generated)
        assertTrue("command.give(context, context.argument(\"target\", java.lang.String.class)" in generated, generated)
    }

    @Test
    fun `java completions are generated`() {
        val compilation = compileJava(
            """
            package test;

            import de.quadrixyt.qavlen.commands.annotations.*;

            @Command(name = "coins")
            public class CoinsCommand {
                @Subcommand(path = "give")
                public void give(@Completion("@players") String target, @Completion("5|10|50") int amount) {
                }
            }
            """.trimIndent(),
        )

        assertEquals(Compilation.Status.SUCCESS, compilation.status(), compilation.diagnostics().joinToString("\n"))
        val generated = compilation.generatedSourceFile("test.CoinsCommand_QavlenCommand").get().getCharContent(true).toString()
        assertTrue(".completion(\"@players\")" in generated, generated)
        assertTrue(".completion(\"5|10|50\")" in generated, generated)
    }

    @Test
    fun `kotlin completions are generated and applied`() {
        val result = compileKotlin(
            SourceFile.kotlin(
                "Pets.kt",
                """
                package test

                import de.quadrixyt.qavlen.commands.annotations.*

                @Command(name = "pets")
                class PetsCommand {
                    @Execute
                    fun pick(@Completion("cat|dog") kind: String) {}
                }
                """.trimIndent(),
            ),
        )
        assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, result.messages)
        val type = result.classLoader.loadClass("test.PetsCommand")
        val classes = java.nio.file.Path.of(type.protectionDomain.codeSource.location.toURI())
        val generated = classes.parent.resolve("ksp/sources/java").toFile().walkTopDown()
            .single { it.name == "PetsCommand_QavlenCommand.java" }.readText()
        assertTrue(".completion(\"cat|dog\")" in generated, generated)
    }

    @Test
    fun `invalid java signatures produce readable errors`() {
        val compilation = compileJava(
            """
            package test;

            import de.quadrixyt.qavlen.commands.annotations.*;

            @Command(name = "coins")
            public class CoinsCommand {
                @Subcommand(path = "give")
                void give(@Optional int amount, String[] names) {
                }

                @Subcommand(path = "take")
                public static String take() { return ""; }
            }
            """.trimIndent(),
        )

        assertEquals(Compilation.Status.FAILURE, compilation.status())
        val messages = compilation.errors().joinToString("\n") { it.getMessage(Locale.ENGLISH) }
        listOf(
            "Command method 'give' must be public",
            "Optional argument 'amount' must use a nullable or boxed type",
            "Argument 'names' has an unsupported type: arrays are not supported",
            "Command methods must not be static",
            "Command method 'take' must not return a value",
        ).forEach { expected -> assertTrue(expected in messages, "Missing '$expected' in:\n$messages") }
    }

    @Test
    fun `java commands inherit subcommands from base classes`() {
        val base = JavaFileObjects.forSourceString(
            "test.BaseCommand",
            """
            package test;

            import de.quadrixyt.qavlen.commands.CommandContext;
            import de.quadrixyt.qavlen.commands.annotations.Subcommand;

            public abstract class BaseCommand {
                @Subcommand(path = "info")
                public void info(CommandContext context) {
                }
            }
            """.trimIndent(),
        )
        val command = JavaFileObjects.forSourceString(
            "test.ShopCommand",
            """
            package test;

            import de.quadrixyt.qavlen.commands.annotations.Command;
            import de.quadrixyt.qavlen.commands.annotations.Subcommand;

            @Command(name = "shop")
            public class ShopCommand extends BaseCommand {
                @Subcommand(path = "buy")
                public void buy(String item) {
                }
            }
            """.trimIndent(),
        )

        val compilation = javac().withProcessors(CommandAnnotationProcessor()).compile(base, command)

        assertEquals(Compilation.Status.SUCCESS, compilation.status(), compilation.diagnostics().joinToString("\n"))
        val generated = compilation.generatedSourceFile("test.ShopCommand_QavlenCommand").get().getCharContent(true).toString()
        assertTrue("builder(\"info\")" in generated && "builder(\"buy\")" in generated, generated)
    }

    @Test
    fun `generated java source is deterministic`() {
        val source = """
            package test;

            import de.quadrixyt.qavlen.commands.annotations.*;

            @Command(name = "coins")
            public class CoinsCommand {
                @Subcommand(path = "b") public void b() {}
                @Subcommand(path = "a") public void a() {}
                @Subcommand(path = "c x") public void c(@Optional Integer amount) {}
            }
        """.trimIndent()

        val outputs = (1..3).map {
            compileJava(source).generatedSourceFile("test.CoinsCommand_QavlenCommand").get().getCharContent(true).toString()
        }

        assertEquals(1, outputs.toSet().size)
    }

    @Test
    fun `kotlin conditions, lengths and execute permissions are generated`() {
        val result = compileKotlin(
            SourceFile.kotlin(
                "Guarded.kt",
                """
                package test

                import de.quadrixyt.qavlen.commands.CommandCondition
                import de.quadrixyt.qavlen.commands.CommandException
                import de.quadrixyt.qavlen.commands.CommandSource
                import de.quadrixyt.qavlen.commands.annotations.*

                object Daytime : CommandCondition {
                    var day = true
                    override fun check(source: CommandSource) { if (!day) throw CommandException("night") }
                }

                class NotConsole : CommandCondition {
                    override fun check(source: CommandSource) { if (source.name == "console") throw CommandException("console") }
                }

                @Command("guarded")
                @Require(Daytime::class)
                class Guarded {
                    val log = mutableListOf<String>()

                    @Subcommand("name")
                    @Require(NotConsole::class)
                    fun name(@Length(min = 3, max = 5) value: String) { log += value }
                }

                @Command("secret")
                class Secret {
                    @Execute
                    @Permission("secret.use")
                    fun run() {}
                }
                """.trimIndent(),
            ),
        )
        assertEquals(KotlinCompilation.ExitCode.OK, result.exitCode, result.messages)

        val dispatcher = CommandDispatcher()
        val guarded = result.classLoader.loadClass("test.Guarded").getDeclaredConstructor().newInstance()
        dispatcher.register(guarded)
        dispatcher.register(result.classLoader.loadClass("test.Secret").getDeclaredConstructor().newInstance())
        val player = Source(emptySet())

        assertEquals(CommandResult.SUCCESS, dispatcher.execute(player, "guarded name alex"))
        assertEquals(CommandResult.INVALID_INPUT, dispatcher.execute(player, "guarded name al"))
        assertEquals(CommandResult.NO_PERMISSION, dispatcher.execute(player, "secret"))
        val daytime = result.classLoader.loadClass("test.Daytime")
        daytime.getMethod("setDay", Boolean::class.javaPrimitiveType).invoke(daytime.getField("INSTANCE").get(null), false)
        assertEquals(CommandResult.REJECTED, dispatcher.execute(player, "guarded name alex"))
    }

    @Test
    fun `invalid conditions and restrictions are reported`() {
        val result = compileKotlin(
            SourceFile.kotlin(
                "Invalid.kt",
                """
                package test

                import de.quadrixyt.qavlen.commands.CommandCondition
                import de.quadrixyt.qavlen.commands.CommandSource
                import de.quadrixyt.qavlen.commands.annotations.*

                class NeedsArgument(val text: String) : CommandCondition {
                    override fun check(source: CommandSource) {}
                }

                class NotACondition

                @Command("invalid")
                @Permission("invalid.use")
                class Invalid {
                    @Execute
                    @Permission("invalid.root")
                    @Require(NeedsArgument::class)
                    fun root() {}

                    @Subcommand("sub")
                    @Require(NotACondition::class)
                    fun sub(@Length(max = 3) count: Int) {}
                }
                """.trimIndent(),
            ),
        )

        assertEquals(KotlinCompilation.ExitCode.COMPILATION_ERROR, result.exitCode)
        listOf(
            "test.NeedsArgument needs a public constructor without required parameters",
            "test.NotACondition does not implement CommandCondition",
            "on the @Execute method would also restrict the subcommands",
            "Use @Permission on either the class or the @Execute method",
            "@Length requires a String argument",
        ).forEach { expected -> assertTrue(expected in result.messages, "Missing '$expected' in:\n${result.messages}") }
    }

    @Test
    fun `java conditions and lengths are generated`() {
        val condition = JavaFileObjects.forSourceString(
            "test.OnlyAdmins",
            """
            package test;

            import de.quadrixyt.qavlen.commands.CommandCondition;
            import de.quadrixyt.qavlen.commands.CommandException;
            import de.quadrixyt.qavlen.commands.CommandSource;

            public class OnlyAdmins implements CommandCondition {
                @Override
                public void check(CommandSource source) {
                    if (!source.hasPermission("admin")) throw new CommandException("admins only");
                }
            }
            """.trimIndent(),
        )
        val command = JavaFileObjects.forSourceString(
            "test.TagCommand",
            """
            package test;

            import de.quadrixyt.qavlen.commands.annotations.*;

            @Command(name = "tag")
            @Require(OnlyAdmins.class)
            public class TagCommand {
                @Subcommand(path = "set")
                public void set(@Length(min = 2, max = 16) String tag, @Greedy @Optional @Length(max = 100) String reason) {
                }
            }
            """.trimIndent(),
        )

        val compilation = javac().withProcessors(CommandAnnotationProcessor()).compile(condition, command)

        assertEquals(Compilation.Status.SUCCESS, compilation.status(), compilation.diagnostics().joinToString("\n"))
        val generated = compilation.generatedSourceFile("test.TagCommand_QavlenCommand").get().getCharContent(true).toString()
        assertTrue(".condition(new test.OnlyAdmins())" in generated, generated)
        assertTrue("ArgumentTypes.word(2, 16)" in generated, generated)
        assertTrue("ArgumentTypes.greedyString(0, 100)" in generated, generated)
    }
}
