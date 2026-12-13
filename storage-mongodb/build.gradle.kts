plugins {
    id("qavlen.library")
}

dependencies {
    api(libs.mongodb.driver.sync)
}

tasks.test {
    val integrationEnabled = providers.environmentVariable("QAVLEN_TEST_MONGODB_URI").map(String::isNotBlank).orElse(false)
    inputs.property("mongoIntegrationEnabled", integrationEnabled)
    outputs.upToDateWhen { !integrationEnabled.get() }
    outputs.doNotCacheIf("MongoDB integration tests use a live replica set") { integrationEnabled.get() }
}
