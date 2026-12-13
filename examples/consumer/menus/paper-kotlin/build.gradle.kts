plugins {
    kotlin("jvm")
    id("io.github.quadrixyt18.qavlen")
    id("com.gradleup.shadow")
}

kotlin { jvmToolchain(25) }

qavlen {
    version.set("0.5.8")
    platform("paper")
    modules { menu() }
}

dependencies { compileOnly("io.papermc.paper:paper-api:26.3.build.256-stable") }

tasks.shadowJar { mergeServiceFiles() }
tasks.assemble { dependsOn(tasks.shadowJar) }
