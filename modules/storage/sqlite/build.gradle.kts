plugins {
    id("qavlen.library")
}

dependencies {
    api(project(":storage"))
    implementation(libs.sqlite.jdbc)
    testImplementation(libs.sqlite.jdbc)
}
