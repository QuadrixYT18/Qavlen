# Mitwirken

**Deutsch** · [English](Contributing-EN.md)

Baue das Projekt mit JDK 25 und `./gradlew build`. Der Build kompiliert Module und Beispiele und führt Tests sowie Stilprüfungen aus. Ergänze für Verhaltensänderungen Tests und dokumentiere öffentliche APIs mit KDoc. Java muss dieselben Funktionen verwenden können. Redis-Tests laufen mit gesetztem `REDIS_URL`.

## Wiki und Prüfungen

Bearbeite die deutschen Seiten unter `docs/wiki` und die zugehörigen `-EN.md`-Seiten gemeinsam. Der [Workflow](https://github.com/QuadrixYT18/Qavlen/blob/master/.github/workflows/wiki.yml) überträgt Änderungen auf `master` ins GitHub Wiki. Das Wiki muss einmal in GitHub initialisiert worden sein.

Mit `python -m unittest discover -s scripts -p "test_*.py"` prüfst du die Hilfsskripte. `python scripts/check_module_layout.py` vergleicht die Modulstruktur mit der zentralen Liste. Aktualisiere bei beabsichtigten Änderungen öffentlicher Schnittstellen die betroffenen ABI-Dumps mit `updateKotlinAbi` und prüfe sie anschließend mit `checkKotlinAbi`.
