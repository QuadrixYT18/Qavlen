---
icon: house
---

# Qavlen

Qavlen is a modular library for **Java and Kotlin**. You pick only the building blocks you need: configuration, commands, menus, games, databases, caching, HTTP clients and update checks. Ready-made integrations exist for **Paper/Folia, Velocity, Minestom and Discord (JDA)**.

{% hint style="info" %}
Current release: **0.6.3** · Java **25** · Gradle **9.9.1**
{% endhint %}

## What do you want to do?

| I want to… | Start here |
| --- | --- |
| Set up my build with `build.gradle.kts`, `build.gradle` or `pom.xml` | [Setting up](setting-up.md) |
| Build my first Paper or Folia plugin | [Quickstart: Paper plugin](quickstart.md) |
| See which modules exist and what each one does | [Module overview](modules.md) |
| Use Qavlen from Java or from Kotlin | [Java and Kotlin](java-and-kotlin.md) |
| Check versions and requirements | [Compatibility](compatibility.md) |

## How Qavlen is organized

Qavlen consists of **16 modules**. Every module is optional. The [Gradle plugin](setting-up.md) selects modules for you, adds the matching platform adapters and keeps all versions in sync through the **BOM**. Without the plugin you add the modules yourself, in Gradle or Maven.

```text
Your project
  ├── platform   →  paper · velocity · minestom · jda · standalone
  └── modules    →  config · commands · menu · game · storage · cache · network · updater
```

## Source code

The source code lives at [github.com/QuadrixYT18/Qavlen](https://github.com/QuadrixYT18/Qavlen). Qavlen is licensed under the Apache License 2.0.
