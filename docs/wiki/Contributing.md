# Contributing

**English** · [Deutsch am Ende der Seite](#deutsch)

The repository's [CONTRIBUTING.md](https://github.com/QuadrixYT18/Qavlen/blob/master/CONTRIBUTING.md) describes the workflow. In short:

- Build with JDK 25 and `./gradlew build`, which compiles all modules and examples and runs tests, ktlint and detekt.
- Every behaviour change needs a test; Redis tests run when `REDIS_URL` is set.
- Public APIs need KDoc and must be usable from Java.
- Documentation lives in `docs/wiki`. The GitHub Actions workflow prepares the links with `scripts/prepare_wiki.py` and copies the pages to the GitHub Wiki after pushes that change them on `master`; the wiki must be initialized for the sync to succeed. Edit the repository files rather than maintaining a second copy in the Wiki UI.

## Deutsch

Der [CONTRIBUTING-Leitfaden](https://github.com/QuadrixYT18/Qavlen/blob/master/CONTRIBUTING.md)
beschreibt den vollständigen Ablauf. Verwende JDK 25 und starte Builds mit
`./gradlew build`. Änderungen am Verhalten benötigen Tests; öffentliche APIs
brauchen KDoc und müssen auch aus Java nutzbar sein.

Die Wiki-Quellen liegen unter `docs/wiki`. Bearbeite diese Dateien statt einer
separaten Kopie in der GitHub-Wiki-Oberfläche. Nach Änderungen auf `master`
bereitet der Workflow Links auf und synchronisiert die Seiten. Dafür muss die
GitHub-Wiki einmal initialisiert sein.
