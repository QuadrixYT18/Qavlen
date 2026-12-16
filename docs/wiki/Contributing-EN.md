# Contributing

**English** · [Deutsch](Contributing.md)

The repository's [CONTRIBUTING.md](https://github.com/QuadrixYT18/Qavlen/blob/master/CONTRIBUTING.md) describes the workflow. In short:

- Build with JDK 25 and `./gradlew build`, which compiles all modules and examples and runs tests, ktlint and detekt.
- Every behaviour change needs a test; Redis tests run when `REDIS_URL` is set.
- Public APIs need KDoc and must be usable from Java.
- Documentation lives in `docs/wiki`. The GitHub Actions workflow prepares the links with `scripts/prepare_wiki.py` and copies the pages to the GitHub Wiki after pushes that change them on `master`; the wiki must be initialized for the sync to succeed. Edit the repository files rather than maintaining a second copy in the Wiki UI.

Run `python -m unittest discover -s scripts -p "test_*.py"` for the helper scripts and `python scripts/check_module_layout.py` for the module layout. For intentional public API changes, update the affected dumps with `updateKotlinAbi` and verify them with `checkKotlinAbi`. Keep the German and `-EN.md` pages in sync.
