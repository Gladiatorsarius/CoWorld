# Releasing CoWorld

A push to `main` runs release planning only. It does not push a version commit, create a tag, or create a release. The release workflow can also report the next version from `main` when manually run without a release PR number.

1. An authorized maintainer makes a `release/v<version>-alpha` branch and opens a version-only pull request into `main`. Change only the `version=` value in `CoWorld/gradle.properties`. Do not add `[skip ci]` to the bump. The ordinary PR workflow must pass all four required checks. Graph refresh skips the `release/` branches so it does not add generated files to a version-only PR.
2. Review and merge the PR with a merge commit, not squash or rebase. Use the existing branch protections and review process. Neither the planning job nor the publishing job creates or auto-merges a PR.
3. Manually dispatch the `release` workflow from `main` with the merged PR number. The default `dry_run` verifies the PR, version, and exact merge SHA without publishing. Run with `dry_run` off when ready to create the draft release for that PR.

Publishing builds from the verified PR merge commit, even if `main` has changed since then. It tags that commit and uploads the jar to a draft GitHub release. It does not promote the draft to a public release. After a partial failure, dispatch again with the **same PR number**. A matching tag or empty draft can be resumed; a matching uploaded jar is left alone. A tag at another commit, an existing asset that conflicts with the build, or a published release missing its asset is refused without overwriting it. Do not prepare a new version just to retry an old release.
