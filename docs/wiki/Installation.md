# Installation

**Deutsch** · [English](Installation-EN.md)

Verwende JDK 25 und den Gradle Wrapper. Die folgenden Beispiele nutzen die veröffentlichte Version 0.6.3. Für neue Gradle-Projekte empfiehlt sich das Qavlen-Plugin.

## Installation mit dem Gradle-Plugin

Wende das Plugin einmal in den Settings an. Im Projekt genügt das Java- oder Kotlin-Plugin und der `qavlen`-Block. Qavlen richtet Repositories, BOM und die ausgewählten Abhängigkeiten ein. Paper und Velocity erhalten ihre API auf `compileOnly`. Minestom und JDA benötigen ihre Laufzeit in deiner Anwendung. Die Gradle-Plugin-Seite erklärt die Repository-Modi und das Abschalten der Automatik.

```kotlin
plugins {
    id("io.github.quadrixyt18.qavlen") version "0.6.3"
}

rootProject.name = "example"
```

```kotlin
plugins {
    java
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }

qavlen {
    platform("standalone")
    modules { config() }
}
```

```groovy
// settings.gradle
plugins { id 'io.github.quadrixyt18.qavlen' version '0.6.3' }
rootProject.name = 'example'
```

```groovy
// build.gradle
plugins {
    id 'java'
}

java { toolchain.languageVersion = JavaLanguageVersion.of(25) }
qavlen {
    platform 'standalone'
    modules { config() }
}
```

## Manuelle Installation

Für direkte Bibliotheksabhängigkeiten verwende die JitPack-Gruppe `com.github.QuadrixYT18.Qavlen` und den Tag `v0.6.3`. Der Plugin-Portal-Eintrag verwendet dagegen `0.6.3`. Importiere die BOM, damit die Module keine einzelnen Versionsnummern benötigen.

### Gradle

Ergänze JitPack in den wirksamen Dependency-Repositories. Importiere dann die BOM und wähle die Bibliotheken. Bei zentralen Repositories gehört JitPack in die Settings.

```kotlin
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://jitpack.io") {
            content { includeGroup("com.github.QuadrixYT18.Qavlen") }
        }
    }
}
```

```kotlin
dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.6.3"))
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-config")
}
```

### Maven

Füge JitPack hinzu und importiere die BOM unter `dependencyManagement`. Deklariere die gewünschten Module anschließend ohne eigene Versionsnummer.

```xml
<repositories>
  <repository>
    <id>jitpack.io</id>
    <url>https://jitpack.io</url>
  </repository>
</repositories>
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>com.github.QuadrixYT18.Qavlen</groupId>
      <artifactId>qavlen-bom</artifactId>
      <version>v0.6.3</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>
<dependencies>
  <dependency>
    <groupId>com.github.QuadrixYT18.Qavlen</groupId>
    <artifactId>qavlen-config</artifactId>
  </dependency>
</dependencies>
```

## Plattform-APIs bei manuellen Builds

Paper/Folia und Velocity liefern ihre APIs zur Laufzeit, daher verwende `compileOnly` beziehungsweise Maven `provided`. Minestom und JDA gehören bei eigenständigen Anwendungen in `implementation`. Für eine reine JVM-Anwendung ist keine Plattform-API nötig. Bei manueller Storage-Installation ergänzt du den JDBC-Treiber selbst.

| Projekt | Separat deklarieren |
| --- | --- |
| Paper oder Folia | `paper-api` als `compileOnly` aus Papers Maven-Repository |
| Velocity | `velocity-api` als `compileOnly` aus Papers Maven-Repository |
| Minestom | Minestom als `implementation` |
| JDA | JDA als `implementation` |
| Eigenständige JVM | Keine Plattform-API nötig |
