plugins {
    id("qavlen.plugin-example")
}

dependencies {
    compileOnly(libs.paper.api)
    implementation(project(":platform:paper"))
    implementation(project(":updater"))
    implementation(project(":game:paper"))
    implementation(project(":menu:paper"))
    annotationProcessor(project(":commands-processor"))
}
