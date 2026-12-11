plugins {
    id("qavlen.example")
    application
}

application {
    mainClass.set("com.example.qavlen.minestom.Main")
}

dependencies {
    implementation(project(":game:minestom"))
    implementation(libs.minestom)
}
