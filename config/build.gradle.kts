plugins {
    id("qavlen.library")
}

dependencies {
    implementation(project(":core"))
    implementation(libs.snakeyaml)
    api(libs.jackson.databind)
    implementation(libs.jackson.kotlin)
    implementation(libs.jackson.toml)
    // Provided by Paper and Velocity; other applications add adventure-text-minimessage to use components.
    compileOnly(libs.adventure.api)
    compileOnly(libs.adventure.minimessage)
    testImplementation(libs.adventure.api)
    testImplementation(libs.adventure.minimessage)
    testImplementation(libs.adventure.plain)
}
