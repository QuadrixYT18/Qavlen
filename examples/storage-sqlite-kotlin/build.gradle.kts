plugins {
    id("qavlen.kotlin-example")
    application
}

dependencies {
    implementation(project(":storage-sqlite"))
}

application {
    mainClass.set("com.example.qavlen.storage.SqliteExampleKt")
}
