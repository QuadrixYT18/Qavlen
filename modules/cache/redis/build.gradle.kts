plugins {
    id("qavlen.library")
}

dependencies {
    api(project(":cache"))
    api(project(":config"))
    api(libs.jedis)
}
