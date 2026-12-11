plugins {
    id("qavlen.kotlin-example")
    application
}

application {
    mainClass.set("com.example.qavlen.minestom.MainKt")
}

dependencies {
    implementation(project(":game:minestom"))
    implementation(libs.minestom)
}
