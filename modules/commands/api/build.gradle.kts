plugins {
    id("qavlen.library")
}

dependencies {
    api(project(":core"))
    api(project(":config"))
    compileOnly(libs.brigadier)
    testImplementation(libs.brigadier)
}
