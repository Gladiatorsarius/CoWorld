# Testing

Every feature gets a test, written before the feature, in both places: a unit test for its logic and a game test that
runs it in the game, however small the feature, as long as the game test API can reach the behaviour at all. The two
are not alternatives: the unit test is the fast, deterministic one and the game test is the one that proves the wiring
inside the running game. Where a behaviour only exists in the game, put the logic in a plain class the unit test can
reach, and let the game test prove it end to end.

- Tests are JUnit 5, live in `CoWorld/src/test/`, and cover only code that needs no running game.
- Run them from `CoWorld/` with `./gradlew test`.
- CI runs them on every pull request that is ready for review; a draft pull request runs nothing until it is marked ready (see `.github/workflows/build.yml`).
- Mutation check: run `./gradlew pitest` from `CoWorld/`; CI fails unless the shared-protocol mutation score reaches 100% and uploads the report from `build/reports/pitest`.
- Behavior that needs a running game is covered by game tests where the Fabric Game Test API can reach it, and checked manually otherwise, following the matching design doc.

## In-game tests

Some behavior only exists in a running game: the snapshot adapter resolves native 26.3 accessors at runtime, and block capture reads a loaded chunk. Those checks are game tests, not JUnit tests.

- They live in `CoWorld/src/gametest/`, in their own source set and mod (`coworld-gametest`), and the build writes them into the `fabric-gametest` entrypoint of that mod's `fabric.mod.json`.
- Server game tests run from `CoWorld/` with `./gradlew runGameTest`; `./gradlew build` runs them too, and CI runs them once, in their own job, with `-x runGameTest` on the build job.
- `./gradlew gameTestIds` prints every server test id. An id is the entrypoint class and method in snake case in the game test mod's namespace, so `coworld-gametest:block_entity_marks_game_test_a_chest_insert_marks_its_chunk` is one test. The client game test is not in that list; it runs in the client job.
- Run one test, or the tests a pattern names, with `./gradlew runGameTest -PgameTestFilter='<selector>'`. The selector is one namespaced wildcard pattern over the ids: `*` matches any run of characters and `?` exactly one, so `coworld-gametest:block_entity_marks_game_test_*` is one class and `coworld-gametest:chunk_*` is every test of the classes whose names start with `Chunk`. Quote the selector, or the shell expands the `*`. The server reads only lowercase identifier characters plus those two, so an uppercase letter or a comma ends the pattern there, and a selector with no namespace is read as `minecraft:<selector>`, which selects nothing here.
- A selector that selects no test fails the build before the server boots, and after the run the build compares the selector the server reports, and its count, with what the selector matched, so a filter that ran nothing, or reached the server as something else, cannot pass.
- `-PgameTestHeap=<size>` sets the run's heap, 2G by default. The tests that capture or install a whole chunk root need it, because that decodes the level's full height: the `Snapshot*`, `ChunkSnapshot*`, `HeldChunkCapture`, `HandBackInstall`, `Rejoin`, `ServerSeedCapture` and `BootstrapContract` classes. A machine with 2G of memory runs one of the others with `-PgameTestHeap=1G -Dorg.gradle.jvmargs=-Xmx512m`; the build JVM carries its own 1G from `gradle.properties` and that flag lowers it for the build.
- The live snapshot install test moves one block between stone and andesite, because the one-slot restore handles exactly
  that pair today; it proves the path, not a general restore.
- Client game tests join a real dedicated server from a real client, so they cover the handshake end to end. The server must be a separate process that runs the mod's server entrypoint; an in-process server inside the client JVM never loads it. Start one with `./gradlew runServer`, pass its address in `COWORLD_GAMETEST_SERVER` (default `127.0.0.1:25565`), then run `./gradlew runClientGameTest`, which needs a display; CI runs it under xvfb.
- They run on a real headless dedicated server with the mod loaded, so they may assert real world and adapter state. A unit test covering the same logic does not replace the game test, and the game test does not replace the unit test.
- One behavior per test, named for what it checks, and no sleeping or waiting on wall-clock time.
- A failing run leaves the server log in `CoWorld/build/run/gameTest/logs/`.
- A new game-test class needs no entrypoint edit: the build registers every class that declares a `@GameTest` method, leaves out anything under a `support` package and an abstract class, and `GameTestRegistrationTest` fails if the registered list and the sources ever differ. A class that extends another class that declares game tests fails the build, because the scan does not follow inherited test methods yet. A class that declares no test method never runs, and the run still reports every test it did find as passed.
- The production rule gate hashes the run directory's mods root, which a game-test run does not have, so a test that needs the rule registry binds `VanillaRuleRegistry.vanilla().registry(gameVersion, identity)` directly.
- A redstone band is the whole column, because the resident capture always reads the level's full height. A vanilla rule refuses a band holding a state it cannot interpret, so a fixture that needs an accepted band tries a few locations and keeps the first the rules accept, rather than assuming one placement is clean.
- A claim round ranks nothing for a unit larger than the arbiter's set cap, so a game test that expects an offer uses the server's own cap rather than a small one.
- A band next to the test structure refuses: the framework's own blocks are states the vanilla rules cannot interpret. Place a fixture clear of the structure and load the chunks whose bands you track, since a band is only captured from a resident chunk.
- Never assert at a fixed tick. Wait for the effect with `succeedWhen`, bounded by the test's `maxTicks`: a batch
  runs many tests at once, and a loaded runner misses a fixed tick while the same assertion passes on an idle
  one. A test that idles to the end of its budget pays that on every run, so answer as soon as the condition holds.
- Never register a server tick listener in a test. Fabric cannot unregister one, so it runs for the rest of the game
  test server's life and keeps that test's helper and buffers alive. Use `TickProbe`, which holds one registration.
- Derive positions from `absolutePos` for a chunk the test loads. Two tests never work on the same absolute
  coordinates, and a shared `ChunkPos` constant is a shared coordinate; a chunk that must stay unloaded is the one
  case that may be a fixed far-away coordinate.
- Pass the test's `maxTicks` to `TickProbe.open`. The default budget is the framework's 20 ticks, so a step
  registered without its own budget is closed at 40 and the test fails on a missing state instead of its cause.
- New log lines go in [loggingmessages.md](loggingmessages.md) in the same change.

## How a test looks

- One behavior per test, named for what it checks (e.g. `rejectsUnknownProtocolVersion`).
- A test does not assert what its own fixture already looped until true, and does not recompute the answer the code
  under test computes; it asserts something that can fail for the reason the test names. The tick step is the one place
  that loops by design, and the assertions after it are still the test's.
- Arrange, act, assert, with no logic (no loops or ifs) in the assertions beyond a loop over a fixed expectation
  table and a guard that fails with a recorded cause. A game test whose effect arrives over several ticks keeps that state machine in its tick step, not in the
  assertions.
- A unit test is fast and deterministic: no game runtime, no network, no sleeping, no randomness.
- Test public behavior, not private details.
- A bug fix gets a test that fails before the fix.
