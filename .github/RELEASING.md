# Maintainer release guide

This guide covers a Qavlen release from version selection through public artifact checks. It is for maintainers; user installation instructions live in `docs/wiki/Installation.md`.

## Prepare a release

1. Choose the release version `X.Y.Z` and the matching Git tag `vX.Y.Z`.
2. Set `qavlenVersion=X.Y.Z` in `gradle.properties` and update the changelog with changes and the actual release date.
3. Generate and review ABI dumps when public Kotlin APIs changed. Keep generated dumps committed with the API changes.
4. Run the wrapper's full `build`, `checkKotlinAbi`, and `publishToMavenLocal` tasks. Review their reports and `git diff --check`.
5. Commit the release candidate on `master`, push it, and wait for CI to pass before creating the tag.

## Publish

Create and push an annotated tag only after the release commit and CI have been checked:

```powershell
git tag -a vX.Y.Z -m "Release Qavlen X.Y.Z"
git push origin vX.Y.Z
```

The release workflow builds the tagged source, publishes the library modules and BOM through JitPack, publishes the Gradle plugin marker and implementation using the `io.github.quadrixyt18.qavlen` namespace, and creates a GitHub Release from the matching changelog section. Library coordinates remain `com.github.QuadrixYT18.Qavlen`; the Plugin Portal version is `X.Y.Z`, while the JitPack version is the full tag `vX.Y.Z`.

The first Plugin Portal submission may require review. Do not treat the plugin as public until the Portal lists the exact plugin ID and version. The workflow checks for an existing marker before retrying publication; because Portal versions cannot be overwritten, confirm the prior run's state before rerunning a partially completed release.

Publisher credentials must be configured as repository Actions secrets named `GRADLE_PUBLISH_KEY` and `GRADLE_PUBLISH_SECRET`. Keep their values out of the repository and logs.

The release workflow passes those secret values to Gradle as `GRADLE_PUBLISH_KEY` and `GRADLE_PUBLISH_SECRET`, the environment-variable names supported by the Plugin Portal publishing flow. A missing value now fails before `publishPlugins` runs. If Gradle reports `Unauthorized`, the workflow configuration alone cannot distinguish an invalid key from a key that is not authorized for this plugin. Confirm the key pair in the Portal account that owns the plugin, replace the repository secrets if needed, and rerun the tag workflow. Never print the values while diagnosing the failure.

## Verify publication

After the release workflow succeeds:

- Confirm the GitHub Release points to the intended tag and changelog section.
- Check the JitPack build page for the tag, the module JARs and the BOM POM.
- Check the Gradle Plugin Portal for `io.github.quadrixyt18.qavlen` at `X.Y.Z`, including the marker and implementation publications.
- Create a clean consumer project with no Maven Local repository configured. Resolve the plugin from the Portal and its Qavlen dependencies from JitPack, then compile a minimal use of a selected module.
- After the Portal lists the plugin, dispatch the `Public consumer check` workflow with `checkPluginPortal` enabled. It builds the independent consumer with a clean hosted runner and no Maven Local repository.
- Record which automated checks passed. State separately whether Paper, Folia, Velocity or Minestom server runtime checks were run; compilation and adapter tests are not live server tests.

If the plugin is awaiting manual Portal review, complete the requested review steps and verify the listing before announcing it as available. Do not republish a version already accepted by the Portal.
