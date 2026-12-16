package de.quadrixyt.qavlen.gradle

import org.gradle.testkit.runner.GradleRunner
import java.io.File
import java.util.UUID

// Gradle can keep Kotlin DSL cache files open on Windows until its daemon exits.
internal fun GradleRunner.withQavlenArguments(vararg arguments: String): GradleRunner =
    withArguments(
        *arguments,
        "-Pqavlen.managePlatformApi=false",
        "--max-workers=2",
        "--project-cache-dir",
        File(System.getProperty("qavlen.test.cache"), UUID.randomUUID().toString()).absolutePath,
    )
