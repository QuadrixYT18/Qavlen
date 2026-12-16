plugins {
    java
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }

qavlen {
    platform("paper")
    modules { menu() }
}
