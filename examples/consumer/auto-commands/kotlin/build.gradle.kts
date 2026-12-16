plugins {
    kotlin("jvm") version "2.4.21"
}
version = "1.0.0"
kotlin { jvmToolchain(25) }
qavlen {
    platform("paper", "26.3")
    modules {
        storage("h2")
        menu()
    }
    paper { mainClass.set("example.kotlin.ExamplePlugin") }
}
dependencies { runtimeOnly("io.papermc.paper:paper-api:26.3.build.256-stable") }
