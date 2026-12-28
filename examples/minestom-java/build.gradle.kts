plugins {
    id("qavlen.example")
    application
}

application {
    mainClass.set("com.example.qavlen.minestom.Main")
}

dependencies {
    implementation(project(":platform:minestom"))
    implementation(project(":game:minestom"))
    implementation(project(":menu:minestom"))
    implementation(libs.minestom)
}
