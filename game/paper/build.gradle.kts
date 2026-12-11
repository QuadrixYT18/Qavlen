plugins {
    id("qavlen.library")
}

// Keep Gradle's in-build project identity distinct from :platform:paper, while publishing the stable public group.
group = "${rootProject.group}.game"

publishing.publications.named<org.gradle.api.publish.maven.MavenPublication>("maven") {
    groupId = rootProject.group.toString()
    artifactId = "qavlen-game-paper"
}

dependencies {
    api(project(":game:api"))
    compileOnly(project(":platform:paper"))
    runtimeOnly(project(":platform:paper"))
    compileOnly(libs.paper.api)
    testImplementation(libs.paper.api)
}
