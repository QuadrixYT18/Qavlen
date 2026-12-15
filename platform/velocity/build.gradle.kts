plugins {
    id("qavlen.library")
}

dependencies {
    api(project(":commands"))
    api(project(":config"))
    compileOnly(libs.velocity.api)
    testImplementation(libs.velocity.api)
    testImplementation(libs.adventure.plain)
}
