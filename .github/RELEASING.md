# Releasing Qavlen

Releases are started by pushing one final commit to `master`. The release workflow validates and builds that exact commit, then creates the annotated tag and GitHub Release, verifies the JitPack modules and BOM, submits the Gradle plugin if needed, and records the outcome in the Actions summary.

## Prepare the release

1. Keep `gradle.properties` on the next `-SNAPSHOT` version while preparing development commits.
2. Commit implementation, test, build, and documentation changes in separate Conventional Commits (`feat`, `fix`, `refactor`, `perf`, `test`, `docs`, `build`, or `ci`, as appropriate). Push these commits to `master` and let normal CI pass.
3. Update the changelog with the complete English release notes and release date. Set `qavlenVersion` in `gradle.properties` to the stable version. Run `python3 scripts/sync_changelog.py` to refresh the GitBook changelog pages from it; the unit tests fail while the pages are out of date. Check the BOM, plugin metadata, examples, and documentation for version references.
4. Make the final commit with the exact subject and no body:

   ```text
   chore: release X.Y.Z
   ```

5. Push that commit to `master`. Do not create a tag or GitHub Release manually. The release workflow runs the full checks for the final commit before publishing anything. The ordinary CI workflow skips only that push event to avoid running the same build twice; pull requests and all other pushes still run CI.

The workflow rejects non-stable versions, mismatched changelog/property versions, empty release notes, and any final commit message that does not match exactly. It does not publish `SNAPSHOT` versions.

Verification and publication are separate jobs. If publication fails, use GitHub Actions' **Re-run failed jobs** so the already successful full build is not repeated. The optional manual dispatch validates and builds again before resuming; it is intended for a later Portal-status check when no failed job remains to rerun.

## What the workflow publishes

After the final commit passes link checking, ABI checks, the full Gradle build, tests, TestKit, examples, and Maven publication validation, the workflow:

- Creates the annotated `vX.Y.Z` tag, but refuses to replace an existing tag or reuse one that points elsewhere.
- Creates a GitHub Release from the matching changelog section, or resumes an existing release for the same tag.
- Requests the JitPack build and waits for all library JARs and the BOM POM to appear in its build log.
- Publishes the Gradle plugin marker and implementation using `GRADLE_PUBLISH_KEY` and `GRADLE_PUBLISH_SECRET` repository Actions secrets.
- Records the tag, JitPack, and Plugin Portal results in the workflow summary.

Library dependencies continue to use the `vX.Y.Z` JitPack tag; the Plugin Portal version is `X.Y.Z`. The tag is created from the already-tested release commit. It does not start another Actions workflow: the master-push release workflow performs the complete release itself. This avoids relying on events created with `GITHUB_TOKEN`, which do not normally start additional workflows.

## Resume a partial release

The release workflow is serialized per ref and its steps are idempotent where the external service allows it. A rerun verifies an existing tag and release rather than replacing them. JitPack is polled again; it builds the tag if needed.

The Plugin Portal is special because a successful initial submission can remain hidden while it awaits manual approval. The workflow records a hidden submission state in the GitHub Release body before it uploads. If the run stops after that point, the workflow will not blindly submit the same version again. Check the plugin's status in the Plugin Portal account first:

- If the exact version is public, rerun the workflow; the public marker check skips another upload.
- If the version is pending review, do not resubmit. Wait for the Portal decision. The release workflow can be dispatched later to finish status recording.
- If the Portal confirms the version is neither public nor pending review (for example, a prior submission was declined or removed), dispatch the `Release` workflow on `master` with the same version and enable `confirmPortalResubmission`. This confirmation is required only after an ambiguous or resolved prior upload.

Do not delete or move a tag to resume a release. If an existing tag points to another commit, stop and investigate rather than changing it.

## Gradle Plugin Portal availability

The workflow distinguishes a version visible in Plugin Portal Maven metadata from a successful upload awaiting review. A submission under manual review is reported as pending, not as publicly available. The initial approval is handled by the Portal maintainers; no automated rerun can replace that review. Repository users should not be told that the plugin version is available until the exact version is publicly listed.

Keep the publishing secrets in GitHub Actions settings. Never put API keys in files, command-line arguments, commit messages, or workflow output.
