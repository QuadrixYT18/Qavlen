---
icon: screwdriver-wrench
---

# Einrichtung

Diese Seite beschreibt, wie du Qavlen in dein eigenes Projekt einbindest, mit Gradle oder Maven. Wähle unten in den Tabs deine Build-Datei.

{% hint style="success" %}
**Empfehlung:** Nutze das Gradle-Plugin (`build.gradle.kts` oder `build.gradle`). Es richtet Repositories, BOM, Plattform-API, Befehlsverarbeitung, `plugin.yml` und Shadow-Packaging für dich ein. Bei Maven machst du diese Schritte selbst.
{% endhint %}

## Qavlen zu deinem Projekt hinzufügen

Aktuelle Version: **0.6.3** · Du brauchst **JDK 25**.

{% tabs %}
{% tab title="pom.xml" %}
Ein Qavlen-Maven-Plugin gibt es nicht. Du importierst die **BOM** und deklarierst die gewünschten Module. Alle Artefakte kommen von **JitPack**.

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
      <version>v0.6.3</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>

<dependencies>
  <!-- Dein Plattform-Modul hier eintragen -->
  <dependency>
    <groupId>com.github.QuadrixYT18.Qavlen</groupId>
    <artifactId>qavlen-[PLATTFORM]</artifactId>
  </dependency>

  <!-- Die Module, die du brauchst -->
  <dependency>
    <groupId>com.github.QuadrixYT18.Qavlen</groupId>
    <artifactId>qavlen-[MODUL]</artifactId>
  </dependency>
</dependencies>
```

Die Modul-Artefakte beziehen ihre Version aus der BOM. Nur die BOM trägt `v0.6.3` (den JitPack-Tag).
{% endtab %}

{% tab title="build.gradle" %}
Wende das Plugin **einmal** in `settings.gradle` an:

```groovy
plugins { id 'io.github.quadrixyt18.qavlen' version '0.6.3' }
rootProject.name = 'my-project'
```

Wähle dann Plattform und Module in `build.gradle`:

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

{% tab title="build.gradle.kts" %}
Wende das Plugin **einmal** in `settings.gradle.kts` an:

```kotlin
plugins {
    id("io.github.quadrixyt18.qavlen") version "0.6.3"
}

rootProject.name = "my-project"
```

Wähle dann Plattform und Module in `build.gradle.kts`:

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
{% endtabs %}

Dabei ist `[PLATTFORM]` eine der folgenden:

| Plattform | Gradle | Maven-Artefakt | Details |
| --- | --- | --- | --- |
| Paper | `platform("paper")` | `qavlen-paper` | [Paper und Folia](paper.md) |
| Folia | `platform("folia")` | `qavlen-paper` | Gleicher Adapter wie Paper |
| Velocity | `platform("velocity")` | `qavlen-velocity` | [Velocity](velocity.md) |
| Minestom | `platform("minestom")` | `qavlen-menu-minestom` / `qavlen-game-minestom` | [Minestom](minestom.md) |
| JDA | `platform("jda")` | `qavlen-jda` | [JDA](jda.md) |
| Standalone JVM | `platform("standalone")` | keins | Normale JVM-Anwendung |

Und `[MODUL]` ist eines der folgenden (Details in der [Modulübersicht](modules.md)):

| Gradle | Maven-Artefakt | Was es macht |
| --- | --- | --- |
| `core()` | `qavlen-core` | Hilfsfunktionen, Dienste, Aufgaben |
| `config()` | `qavlen-config` | Konfigdateien, Übersetzungen, JSON |
| `commands()` | `qavlen-commands` | Befehle und Annotationen |
| `storage("mariadb")` | `qavlen-storage` | JDBC und Migrationen |
| `storageSqlite()` | `qavlen-storage-sqlite` | Eingebettetes SQLite |
| `storageMongodb()` | `qavlen-storage-mongodb` | MongoDB |
| `cache()` | `qavlen-cache` | Lokaler Cache |
| `redis()` | `qavlen-cache-redis` | Redis-Cache |
| `network()` | `qavlen-network` | HTTP/JSON-Client |
| `updater()` | `qavlen-updater` | Update-Prüfung |
| `menu()` | `qavlen-menu` (+ Adapter) | Inventar-Menüs |
| `game()` | `qavlen-game-api` (+ Adapter) | Spiele und Arenen |

{% hint style="info" %}
Bei Gradle werden die **Adapter** für Menüs und Spiele (`qavlen-menu-paper`, `qavlen-game-minestom`, ...) **automatisch** aus deiner Plattform gewählt. Bei Maven fügst du den passenden Adapter selbst hinzu.
{% endhint %}

## Plattform-APIs

Qavlen bündelt keine Server-APIs. Gradle fügt Paper und Velocity als `compileOnly` für dich hinzu. Bei Maven, oder für Minestom und JDA, deklarierst du sie selbst:

{% tabs %}
{% tab title="pom.xml" %}
```xml
<!-- Paper / Folia -->
<dependency>
  <groupId>io.papermc.paper</groupId>
  <artifactId>paper-api</artifactId>
  <version>26.3.build.256-stable</version>
  <scope>provided</scope>
</dependency>

<!-- Velocity -->
<dependency>
  <groupId>com.velocitypowered</groupId>
  <artifactId>velocity-api</artifactId>
  <version>4.3.1</version>
  <scope>provided</scope>
</dependency>

<!-- Minestom / JDA: normaler Compile-Scope -->
<dependency>
  <groupId>net.minestom</groupId>
  <artifactId>minestom</artifactId>
  <version>2026.12.07b-26.3</version>
</dependency>
<dependency>
  <groupId>net.dv8tion</groupId>
  <artifactId>JDA</artifactId>
  <version>6.7.0</version>
</dependency>
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
dependencies {
    // Paper und Velocity fügt Qavlen als compileOnly hinzu.
    // Minestom und JDA deklarierst du selbst:
    implementation 'net.minestom:minestom:2026.12.07b-26.3'
    implementation 'net.dv8tion:JDA:6.7.0'
}
```
{% endtab %}

{% tab title="build.gradle.kts" %}
```kotlin
dependencies {
    // Paper und Velocity fügt Qavlen als compileOnly hinzu.
    // Minestom und JDA deklarierst du selbst:
    implementation("net.minestom:minestom:2026.12.07b-26.3")
    implementation("net.dv8tion:JDA:6.7.0")
}
```
{% endtab %}
{% endtabs %}

## Optional: Kotlin und Befehlsverarbeitung

Befehle nutzen Annotationen, die beim Build geprüft werden. Mit dem Gradle-Plugin passiert das automatisch (javac für Java, Qavlens verwaltetes KSP für Kotlin). Ein KSP-Plugin fügst du **nicht** selbst hinzu.

{% tabs %}
{% tab title="pom.xml" %}
Für Java trägst du den Prozessor im Compiler-Plugin ein. Nie als normale Abhängigkeit.

```xml
<plugin>
  <groupId>org.apache.maven.plugins</groupId>
  <artifactId>maven-compiler-plugin</artifactId>
  <configuration>
    <annotationProcessorPaths>
      <path>
        <groupId>com.github.QuadrixYT18.Qavlen</groupId>
        <artifactId>qavlen-commands-processor</artifactId>
        <version>v0.6.3</version>
      </path>
    </annotationProcessorPaths>
  </configuration>
</plugin>
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
plugins {
    id 'org.jetbrains.kotlin.jvm' version '2.4.21' // statt 'java', für Kotlin
}
```
{% endtab %}

{% tab title="build.gradle.kts" %}
```kotlin
plugins {
    kotlin("jvm") version "2.4.21" // statt java, für Kotlin
}
```
{% endtab %}
{% endtabs %}

## Beispiel

Ein minimales Paper-Plugin mit Qavlen:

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

## Nützliche Optionen (Gradle)

| Ziel | Einstellung |
| --- | --- |
| Eigenen Maven-Mirror nutzen | `qavlenRepositories { libraryRepository.set("https://maven.example.org/qavlen") }` in den Settings |
| Repositories selbst verwalten | `qavlen.manageRepositories=false` in `gradle.properties` |
| Jar selbst verpacken | `qavlen { autoShadow.set(false) }` |
| Andere Paper-API-Version | `platformApi.set("io.papermc.paper:paper-api:DEINE_VERSION")` vor `platform(...)` |
| Automatische Befehlserkennung abschalten | `automaticDiscovery.set(false)` vor `platform(...)` |

## Nützliche Tasks

| Task | Was er macht |
| --- | --- |
| `./gradlew assemble` | Baut das (geshadete) Plugin-Jar |
| `./gradlew qavlenCheck` | Prüft deine Qavlen-Konfiguration |
| `./gradlew qavlenVerifyJar` | Untersucht das gebaute Jar |
| `./gradlew runServer` / `runFolia` / `runVelocity` | Startet einen lokalen Server oder Proxy |

## Häufige Probleme

| Symptom | Wahrscheinliche Ursache |
| --- | --- |
| `UnsupportedClassVersionError` | JDK 25 für Build und Ausführung verwenden |
| `Unresolved reference: org.bukkit...` | `paper-api` als `compileOnly` / `provided` hinzufügen |
| Befehlsbindungen fehlen | Der Prozessor ist nicht eingerichtet, siehe oben |
| `NoClassDefFoundError` nach dem Deployment | Das geshadete `-all.jar` einsetzen, nicht das dünne Jar |
