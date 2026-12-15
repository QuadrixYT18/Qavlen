plugins {
    id("qavlen.library")
}

publishing.publications.named<org.gradle.api.publish.maven.MavenPublication>("maven") {
    artifactId = "qavlen-game-minestom"
}

dependencies {
    api(project(":game:api"))
    compileOnly(libs.minestom)
    testImplementation(libs.minestom)
}
