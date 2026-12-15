plugins {
    id("qavlen.library")
}

dependencies {
    api(project(":commands"))
    api(project(":config"))
    compileOnly(libs.paper.api)
    testImplementation(libs.paper.api)
    testImplementation(libs.adventure.plain)
}
