# Testing

Every feature gets a test, written before the feature.

- Tests are JUnit 5, live in `CoWorld/src/test/`, and cover only shared code that needs no running game.
- Run them from `CoWorld/` with `./gradlew test`.
- CI runs them on every pull request (see `.github/workflows/build.yml`).
- Mutation check: run `./gradlew pitest` from `CoWorld/`; CI fails unless the shared-protocol mutation score reaches 100% and uploads the report from `build/reports/pitest`.
- Behavior that needs a running game is checked manually, following the matching design doc.
- New log lines go in [loggingmessages.md](loggingmessages.md) in the same change.

## How a test looks

- One behavior per test, named for what it checks (e.g. `rejectsUnknownProtocolVersion`).
- Arrange, act, assert, with no logic (no loops or ifs) in the test.
- Fast and deterministic: no game runtime, no network, no sleeping, no randomness.
- Test public behavior, not private details.
- A bug fix gets a test that fails before the fix.
