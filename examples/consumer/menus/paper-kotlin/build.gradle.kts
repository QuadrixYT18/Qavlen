plugins {
    kotlin("jvm")
}

kotlin { jvmToolchain(25) }

qavlen {
    platform("paper")
    modules { menu() }
}
