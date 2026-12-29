# Testing

Every feature gets a test, written before the feature.

- Tests are JUnit 5, live in `CoWorld/src/test/`, and cover only shared code that needs no running game.
- Run them from `CoWorld/` with `./gradlew test`.
- CI runs them on every pull request that is ready for review; a draft pull request runs nothing until it is marked ready (see `.github/workflows/build.yml`).
- Mutation check: run `./gradlew pitest` from `CoWorld/`; CI fails unless the shared-protocol mutation score reaches 100% and uploads the report from `build/reports/pitest`.
- Behavior that needs a running game is covered by game tests where the Fabric Game Test API can reach it, and checked manually otherwise, following the matching design doc.

## In-game tests

Some behavior only exists in a running game: the snapshot adapter resolves native 26.3 accessors at runtime, and block capture reads a loaded chunk. Those checks are game tests, not JUnit tests.

- They live in `CoWorld/src/gametest/`, in their own source set and mod (`coworld-gametest`), and the build writes them into the `fabric-gametest` entrypoint of that mod's `fabric.mod.json`.
- Server game tests run from `CoWorld/` with `./gradlew runGameTest`; `./gradlew build` runs them too, and CI runs them once, in their own job, with `-x runGameTest` on the build job.
- Run one test, or the tests a pattern names, with `./gradlew runGameTest -PgameTestFilter=<selector>`; `./gradlew gameTestIds` prints every id. A test's id is its entrypoint class and method in snake case in the game test mod's namespace, so `coworld-gametest:block_entity_marks_game_test_*` is one class and `coworld-gametest:chunk_*` is every test of the classes whose names start with `Chunk`. The selector is one namespaced wildcard pattern: `*` matches any run of characters and `?` exactly one, and the server reads only lowercase identifier characters plus those two, so an uppercase letter or a comma ends the pattern there and a selector with no namespace is read as `minecraft:<selector>`, which selects nothing here. A selector that selects no test fails the build before the server boots. `-PgameTestHeap=<size>` sets the run's heap, 2G by default, so a small machine runs one test with `-PgameTestHeap=1G`.
- The live snapshot install test moves one block between stone and andesite, because the one-slot restore handles exactly
  that pair today; it proves the path, not a general restore.
- A game test that captures and installs a whole chunk root needs more heap than the default: the snapshot install test decodes a full-height root more than once, so the `gameTest` run carries its own `-Xmx2G` in `build.gradle`. The setting is scoped to that run and changes nothing for a normal client or server.
- Client game tests join a real dedicated server from a real client, so they cover the handshake end to end. The server must be a separate process that runs the mod's server entrypoint; an in-process server inside the client JVM never loads it. Start one with `./gradlew runServer`, pass its address in `COWORLD_GAMETEST_SERVER` (default `127.0.0.1:25565`), then run `./gradlew runClientGameTest`, which needs a display; CI runs it under xvfb.
- They run on a real headless dedicated server with the mod loaded, so they may assert real world and adapter state. Anything a JUnit test can cover stays in `CoWorld/src/test/`.
- One behavior per test, named for what it checks, and no sleeping or waiting on wall-clock time.
- A failing run leaves the server log in `CoWorld/build/run/gameTest/logs/`.
- A new game-test class needs no entrypoint edit: the build registers every class that declares a `@GameTest` method, leaves out anything under a `support` package, and `GameTestRegistrationTest` fails if the registered list and the sources ever differ. A class that declares no test method never runs, and the run still reports every test it did find as passed.
- The production rule gate hashes the run directory's mods root, which a game-test run does not have, so a test that needs the rule registry binds `VanillaRuleRegistry.vanilla().registry(gameVersion, identity)` directly.
- A redstone band is the whole column, because the resident capture always reads the level's full height. A vanilla rule refuses a band holding a state it cannot interpret, so a fixture that needs an accepted band tries a few locations and keeps the first the rules accept, rather than assuming one placement is clean.
- A claim round ranks nothing for a unit larger than the arbiter's set cap, so a game test that expects an offer uses the server's own cap rather than a small one.
- A band next to the test structure refuses: the framework's own blocks are states the vanilla rules cannot interpret. Place a fixture clear of the structure and load the chunks whose bands you track, since a band is only captured from a resident chunk.
- New log lines go in [loggingmessages.md](loggingmessages.md) in the same change.

## How a test looks

- One behavior per test, named for what it checks (e.g. `rejectsUnknownProtocolVersion`).
- Arrange, act, assert, with no logic (no loops or ifs) in the test.
- Fast and deterministic: no game runtime, no network, no sleeping, no randomness.
- Test public behavior, not private details.
- A bug fix gets a test that fails before the fix.
