---
description: >-
  Qavlen in ein Gradle- oder Maven-Projekt einbinden, mit oder ohne
  Gradle-Plugin.
icon: screwdriver-wrench
---

# Einrichtung

Diese Seite zeigt, wie du Qavlen in dein eigenes Projekt einbindest. Es gibt **zwei Wege**. Wähle einen und dann in den Tabs deine Build-Datei.

|                                    | Weg A: Gradle-Plugin                            | Weg B: ohne Plugin                        |
| ---------------------------------- | ----------------------------------------------- | ----------------------------------------- |
| Build-Tool                         | Gradle (`build.gradle.kts` oder `build.gradle`) | Gradle oder Maven (`pom.xml`)             |
| Aufwand                            | Sehr gering: ein paar Zeilen                    | Höher: du verdrahtest alles selbst        |
| Repositories, BOM, Plattform-API   | Werden für dich hinzugefügt                     | Du fügst sie hinzu                        |
| Befehlsverarbeitung (Annotationen) | Automatisch                                     | Du fügst den Prozessor hinzu              |
| `plugin.yml` und Shadow-Jar        | Werden für dich erzeugt                         | Du lieferst und baust sie selbst          |
| Am besten für                      | Neue Projekte (**empfohlen**)                   | Bestehende Builds, Maven, volle Kontrolle |

Aktuelle Version: **0.6.5** · Du brauchst **JDK 25**.

## Weg A: mit dem Gradle-Plugin

Wende das Plugin **einmal** in der Settings-Datei an. Es fügt die Repositories hinzu, importiert die BOM, ergänzt die Plattform-API und die passenden Menü- und Spiel-Adapter und richtet Befehlsverarbeitung, `plugin.yml` und Shadow-Packaging ein.

{% tabs %}
{% tab title="build.gradle.kts" %}
`settings.gradle.kts`

```kotlin
plugins {
    id("io.github.quadrixyt18.qavlen") version "0.6.5"
}

rootProject.name = "my-project"
```

`build.gradle.kts`

```kotlin
plugins {
    java
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }

qavlen {
    platform("paper", "26.3")   // [PLATTFORM]
    modules {
        config()               // [MODUL]
        commands()
    }
}
```
{% endtab %}

{% tab title="build.gradle" %}
`settings.gradle`

```groovy
plugins { id 'io.github.quadrixyt18.qavlen' version '0.6.5' }
rootProject.name = 'my-project'
```

`build.gradle`

```groovy
plugins {
    id 'java'
}

java { toolchain.languageVersion = JavaLanguageVersion.of(25) }

qavlen {
    platform 'paper', '26.3'   // [PLATTFORM]
    modules {
        config()               // [MODUL]
        commands()
    }
}
```
{% endtab %}
{% endtabs %}

Das war alles. Führe `./gradlew assemble` aus und setze das `-all.jar` ein.

Dabei ist `[PLATTFORM]` eine der folgenden:

| Plattform      | Gradle                   | Details                                    |
| -------------- | ------------------------ | ------------------------------------------ |
| Paper          | `platform("paper")`      | [Paper und Folia](../plattformen/paper.md) |
| Folia          | `platform("folia")`      | Gleicher Adapter wie Paper                 |
| Velocity       | `platform("velocity")`   | [Velocity](../plattformen/velocity.md)     |
| Minestom       | `platform("minestom")`   | [Minestom](../plattformen/minestom.md)     |
| JDA            | `platform("jda")`        | [JDA](../plattformen/jda.md)               |
| Standalone JVM | `platform("standalone")` | Normale JVM-Anwendung                      |

Und `[MODUL]` ist eines der folgenden (siehe [Modulübersicht](modules.md)):

| Gradle                | Was es macht                                                             |
| --------------------- | ------------------------------------------------------------------------ |
| `core()`              | Hilfsfunktionen, Dienste, Aufgaben                                       |
| `config()`            | Konfigdateien, Übersetzungen, JSON                                       |
| `commands()`          | Befehle und Annotationen                                                 |
| `storage("mariadb")`  | JDBC und Migrationen (auch `postgresql`, `sqlite`, `h2`, `none` möglich) |
| `storageSqlite()`     | Eingebettetes SQLite                                                     |
| `storageMongodb()`    | MongoDB                                                                  |
| `cache()` / `redis()` | Lokaler Cache / Redis-Cache                                              |
| `network()`           | HTTP/JSON-Client                                                         |
| `updater()`           | Update-Prüfung und automatische Paper-Updates                            |
| `menu()`              | Inventar-Menüs                                                           |
| `game()`              | Spiele und Arenen                                                        |

Für Kotlin ersetzt du `java` durch `kotlin("jvm") version "2.4.21"` (Groovy: `id 'org.jetbrains.kotlin.jvm' version '2.4.21'`). Ein KSP-Plugin fügst du **nicht** hinzu, Qavlen wendet seine getestete Version selbst an.

### Nützliche Optionen

| Ziel                                     | Einstellung                                                                                        |
| ---------------------------------------- | -------------------------------------------------------------------------------------------------- |
| Eigenen Maven-Mirror nutzen              | `qavlenRepositories { libraryRepository.set("https://maven.example.org/qavlen") }` in den Settings |
| Repositories selbst verwalten            | `qavlen.manageRepositories=false` in `gradle.properties`                                           |
| Jar selbst verpacken                     | `qavlen { autoShadow.set(false) }`                                                                 |
| Andere Paper-API-Version                 | `platformApi.set("io.papermc.paper:paper-api:DEINE_VERSION")` vor `platform(...)`                  |
| Automatische Befehlserkennung abschalten | `automaticDiscovery.set(false)` vor `platform(...)`                                                |
| Anderer Scope als `implementation`       | `module("core", "api")` (braucht `java-library`)                                                   |

### Nützliche Tasks

| Task                                               | Was er macht                            |
| -------------------------------------------------- | --------------------------------------- |
| `./gradlew assemble`                               | Baut das (geshadete) Plugin-Jar         |
| `./gradlew qavlenCheck`                            | Prüft deine Qavlen-Konfiguration        |
| `./gradlew qavlenVerifyJar`                        | Untersucht das gebaute Jar              |
| `./gradlew runServer` / `runFolia` / `runVelocity` | Startet einen lokalen Server oder Proxy |

## Weg B: ohne das Gradle-Plugin

Du importierst die **BOM** und deklarierst die Module als normale Abhängigkeiten. Alle Qavlen-Artefakte kommen von **JitPack** unter der Gruppe `com.github.QuadrixYT18.Qavlen`. Die BOM trägt die Version (`v0.6.5`, der JitPack-Tag), die Module selbst brauchen keine Version.

{% tabs %}
{% tab title="build.gradle.kts" %}
`settings.gradle.kts`

```kotlin
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://jitpack.io") {
            content { includeGroup("com.github.QuadrixYT18.Qavlen") }
        }
        maven("https://repo.papermc.io/repository/maven-public/") // Paper / Velocity
    }
}
```

`build.gradle.kts`

```kotlin
plugins {
    java
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }

dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.6.5"))

    // [PLATTFORM] und [MODUL]: Artefaktnamen ohne Version
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-paper")
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-config")
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-commands")

    // Plattform-API: der Server liefert sie zur Laufzeit
    compileOnly("io.papermc.paper:paper-api:26.3.build.256-stable")

    // Befehls-Annotationen (Java). Nie als implementation.
    annotationProcessor("com.github.QuadrixYT18.Qavlen:qavlen-commands-processor:v0.6.5")
}
```
{% endtab %}

{% tab title="build.gradle" %}
`settings.gradle`

```groovy
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven {
            url 'https://jitpack.io'
            content { includeGroup 'com.github.QuadrixYT18.Qavlen' }
        }
        maven { url 'https://repo.papermc.io/repository/maven-public/' } // Paper / Velocity
    }
}
```

`build.gradle`

```groovy
plugins {
    id 'java'
}

java { toolchain.languageVersion = JavaLanguageVersion.of(25) }

dependencies {
    implementation platform('com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.6.5')

    // [PLATTFORM] und [MODUL]: Artefaktnamen ohne Version
    implementation 'com.github.QuadrixYT18.Qavlen:qavlen-paper'
    implementation 'com.github.QuadrixYT18.Qavlen:qavlen-config'
    implementation 'com.github.QuadrixYT18.Qavlen:qavlen-commands'

    // Plattform-API: der Server liefert sie zur Laufzeit
    compileOnly 'io.papermc.paper:paper-api:26.3.build.256-stable'

    // Befehls-Annotationen (Java). Nie als implementation.
    annotationProcessor 'com.github.QuadrixYT18.Qavlen:qavlen-commands-processor:v0.6.5'
}
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<properties>
  <maven.compiler.release>25</maven.compiler.release>
</properties>

<repositories>
  <repository>
    <id>jitpack.io</id>
    <url>https://jitpack.io</url>
  </repository>
  <!-- Nur für Paper / Velocity -->
  <repository>
    <id>papermc</id>
    <url>https://repo.papermc.io/repository/maven-public/</url>
  </repository>
</repositories>

<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>com.github.QuadrixYT18.Qavlen</groupId>
      <artifactId>qavlen-bom</artifactId>
      <version>v0.6.5</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>

<dependencies>
  <!-- [PLATTFORM] und [MODUL]: keine Version nötig, die BOM liefert sie -->
  <dependency>
    <groupId>com.github.QuadrixYT18.Qavlen</groupId>
    <artifactId>qavlen-paper</artifactId>
  </dependency>
  <dependency>
    <groupId>com.github.QuadrixYT18.Qavlen</groupId>
    <artifactId>qavlen-config</artifactId>
  </dependency>
  <dependency>
    <groupId>com.github.QuadrixYT18.Qavlen</groupId>
    <artifactId>qavlen-commands</artifactId>
  </dependency>

  <!-- Plattform-API: der Server liefert sie zur Laufzeit -->
  <dependency>
    <groupId>io.papermc.paper</groupId>
    <artifactId>paper-api</artifactId>
    <version>26.3.build.256-stable</version>
    <scope>provided</scope>
  </dependency>
</dependencies>

<build>
  <plugins>
    <!-- Befehls-Annotationen (Java). Nie als normale Abhängigkeit. -->
    <plugin>
      <groupId>org.apache.maven.plugins</groupId>
      <artifactId>maven-compiler-plugin</artifactId>
      <configuration>
        <annotationProcessorPaths>
          <path>
            <groupId>com.github.QuadrixYT18.Qavlen</groupId>
            <artifactId>qavlen-commands-processor</artifactId>
            <version>v0.6.5</version>
          </path>
        </annotationProcessorPaths>
      </configuration>
    </plugin>
  </plugins>
</build>
```
{% endtab %}
{% endtabs %}

### Das machst du ohne Plugin selbst

| Aufgabe                      | Was zu tun ist                                                                                                                                                                             |
| ---------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Plattform-API                | Paper und Velocity: `compileOnly` / Maven `provided`. Minestom und JDA: normale Abhängigkeit. Siehe Tabelle unten.                                                                         |
| Menü- und Spiel-Adapter      | Den Adapter für deine Plattform selbst hinzufügen: `qavlen-menu-paper`, `qavlen-menu-minestom`, `qavlen-game-paper`, `qavlen-game-minestom`.                                               |
| Datenbanktreiber             | Den JDBC-Treiber (zum Beispiel MariaDB oder PostgreSQL) selbst hinzufügen.                                                                                                                 |
| `plugin.yml`                 | In `src/main/resources` selbst schreiben.                                                                                                                                                  |
| Packaging                    | Qavlen in dein Jar bündeln (Shadow bei Gradle, Maven Shade bei Maven), relocaten und dieses Jar einsetzen.                                                                                 |
| Befehlsverarbeitung (Kotlin) | Der Prozessor läuft mit KSP, das du mit Gradle einrichtest (`ksp("...qavlen-commands-processor:v0.6.5")`). Bei Maven [registrierst du Befehle stattdessen im Code](../module/commands.md). |

### Plattform-APIs

| Plattform     | Maven-Koordinaten                                  | Scope                      |
| ------------- | -------------------------------------------------- | -------------------------- |
| Paper / Folia | `io.papermc.paper:paper-api:26.3.build.256-stable` | `compileOnly` / `provided` |
| Velocity      | `com.velocitypowered:velocity-api:4.3.1`           | `compileOnly` / `provided` |
| Minestom      | `net.minestom:minestom:2026.12.07b-26.3`           | `implementation` / compile |
| JDA           | `net.dv8tion:JDA:6.7.0`                            | `implementation` / compile |

Mit dem Plugin (Weg A) werden Paper und Velocity für dich hinzugefügt. Minestom und JDA deklarierst du immer selbst.

## Beispiel

Ein minimales Paper-Plugin mit Qavlen, gültig für beide Wege:

{% tabs %}
{% tab title="Java" %}
```java
public final class MyPlugin extends QavlenPaperPlugin {
}

@Command(name = "hello")
public final class HelloCommand {

    @Execute
    public void hello(CommandSource source) {
        source.sendMessage("Hallo!");
    }
}
```
{% endtab %}

{% tab title="Kotlin" %}
```kotlin
class MyPlugin : QavlenPaperPlugin()

@Command("hello")
class HelloCommand {

    @Execute
    fun hello(source: CommandSource) {
        source.sendMessage("Hallo!")
    }
}
```
{% endtab %}
{% endtabs %}

Weiter: [Schnellstart: Paper-Plugin](quickstart.md) für eine vollständige Anleitung, oder die [Modulübersicht](modules.md).

## Häufige Probleme

| Symptom                                    | Wahrscheinliche Ursache                                                                      |
| ------------------------------------------ | -------------------------------------------------------------------------------------------- |
| `UnsupportedClassVersionError`             | JDK 25 für Build und Ausführung verwenden                                                    |
| `Unresolved reference: org.bukkit...`      | `paper-api` als `compileOnly` / `provided` hinzufügen                                        |
| Befehlsbindungen fehlen                    | Der Prozessor ist nicht eingerichtet (Weg B) oder die automatische Erkennung ist aus (Weg A) |
| `NoClassDefFoundError` nach dem Deployment | Das geshadete `-all.jar` einsetzen, nicht das dünne Jar                                      |
| Abhängigkeit `qavlen-...` nicht gefunden   | JitPack-Repository fehlt, oder dem BOM-Tag fehlt das `v` (`v0.6.5`)                          |
