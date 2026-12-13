plugins {
    id("qavlen.kotlin-example")
    application
}

dependencies {
    implementation(project(":storage-mongodb"))
}

application {
    mainClass.set("com.example.qavlen.storage.MongoExampleKt")
}
