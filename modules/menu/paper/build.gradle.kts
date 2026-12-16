plugins {
    id("qavlen.library")
}

publishing.publications.named<org.gradle.api.publish.maven.MavenPublication>("maven") {
    artifactId = "qavlen-menu-paper"
}

dependencies {
    api(project(":menu"))
    api(project(":core"))
    compileOnly(project(":config"))
    compileOnly(libs.paper.api)
    testImplementation(libs.paper.api)
}
