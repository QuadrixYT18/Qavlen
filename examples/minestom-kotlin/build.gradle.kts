plugins {
    id("qavlen.kotlin-example")
    application
}

application {
    mainClass.set("com.example.qavlen.minestom.MainKt")
}

dependencies {
    implementation(project(":platform:minestom"))
    implementation(project(":game:minestom"))
    implementation(project(":menu:minestom"))
    implementation(libs.minestom)
}
