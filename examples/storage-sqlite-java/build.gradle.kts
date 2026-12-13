plugins {
    id("qavlen.example")
    application
}

dependencies {
    implementation(project(":storage-sqlite"))
}

application {
    mainClass.set("com.example.qavlen.storage.SqliteExample")
}
