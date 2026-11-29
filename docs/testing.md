# Testing

Every feature gets a test, written before the feature.

- Tests are JUnit 5, live in `CoWorld/src/test/`, and cover only shared code that needs no running game.
- Run them from `CoWorld/` with `./gradlew test`.
- CI runs them on every pull request (see `.github/workflows/build.yml`).
- Behavior that needs a running game is checked manually, following the matching design doc.
- New log lines go in [loggingmessages.md](loggingmessages.md) in the same change.
