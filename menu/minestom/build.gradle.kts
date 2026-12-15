plugins {
    id("qavlen.library")
}

publishing.publications.named<org.gradle.api.publish.maven.MavenPublication>("maven") {
    artifactId = "qavlen-menu-minestom"
}

dependencies {
    api(project(":menu"))
    compileOnly(libs.minestom)
    testImplementation(libs.minestom)
}
