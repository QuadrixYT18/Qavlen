plugins {
    id("qavlen.library")
}

publishing.publications.named<org.gradle.api.publish.maven.MavenPublication>("maven") {
    artifactId = "qavlen-game-api"
}
