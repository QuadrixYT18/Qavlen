plugins {
    id("qavlen.library")
}

dependencies {
    api(project(":commands"))
    api(project(":config"))
    // Minestom ships Adventure; MiniMessage is not part of it, so the messages need it at runtime.
    api(libs.adventure.minimessage)
    compileOnly(libs.minestom)
    testImplementation(libs.minestom)
    testImplementation(libs.adventure.plain)
}
