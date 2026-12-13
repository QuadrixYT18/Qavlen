plugins {
    id("qavlen.library")
}

dependencies {
    api(project(":updater"))
    compileOnly(libs.paper.api)
    testImplementation(libs.paper.api)
}
