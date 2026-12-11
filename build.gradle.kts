plugins {
    alias(libs.plugins.kotlin.jvm) apply false
}

allprojects {
    group = "com.github.QuadrixYT18.Qavlen"
    version = providers.gradleProperty("qavlenVersion").get()
}
