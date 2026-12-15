plugins {
    id("qavlen.library")
}

dependencies {
    implementation(project(":core"))
    api(project(":config"))
    compileOnly(libs.brigadier)
    testImplementation(libs.brigadier)
}
