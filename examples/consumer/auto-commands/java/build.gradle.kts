plugins {
    java
}
version = "1.0.0"
java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }
qavlen {
    platform("paper", "26.3")
    modules { storage("h2") }
    paper { mainClass.set("example.javaapp.ExamplePlugin") }
}
dependencies { runtimeOnly("io.papermc.paper:paper-api:26.3.build.256-stable") }
