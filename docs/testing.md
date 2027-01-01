# Testing

Every feature gets a test, written before the feature, in both places: a unit test for its logic and a game test that
runs it in the game, however small the feature, as long as the game test API can reach the behaviour at all. The two
are not alternatives: the unit test is the fast, deterministic one and the game test is the one that proves the wiring
inside the running game. Where a behaviour only exists in the game, put the logic in a plain class the unit test can
reach, and let the game test prove it end to end.

- Unit tests are JUnit 5, live in `CoWorld/src/test/`, and cover only code that needs no running game.
- Run them from `CoWorld/` with `./gradlew test`.
- The build logic in `CoWorld/buildSrc/` has its own tests: run `./gradlew buildSrc:build`, which CI runs in the same invocation as `build`. Gradle builds only the jar the main build needs, so nothing else runs them.
- CI runs them on every pull request that is ready for review; a draft pull request runs nothing until it is marked ready (see `.github/workflows/build.yml`).
- Mutation check: run `./gradlew pitest` from `CoWorld/`; CI fails unless the mutation score of every package the check targets reaches 100% and uploads the report from `build/reports/pitest`.
- Behavior that needs a running game is covered by game tests where the Fabric Game Test API can reach it, and checked manually otherwise, following the matching design doc.

## In-game tests

Some behavior only exists in a running game: the snapshot adapter resolves native 26.3 accessors at runtime, and block capture reads a loaded chunk. Those checks are game tests, not JUnit tests.

- They live in `CoWorld/src/gametest/`, in their own source set and mod (`coworld-gametest`). That mod's `fabric.mod.json` carries two markers, `__coworld_gametest_entrypoints__` for the server list and `__coworld_client_gametest_entrypoints__` for the client list, and the build fills them from the sources. The scan, the selector model and the filter are typed classes in `CoWorld/buildSrc/`, next to the project whose build logic they are. The scan reads one shape: `@GameTest` at the start of a line, its arguments on that line, and the method on that line or the next; a `manualOnly = true` argument, a second annotation between the two, arguments that wrap, or a signature that never arrives fail the build with the class and the line, and two classes whose simple names collide on one id fail with both class names, because the server runs one test per id. The annotation is read unqualified, so a fully qualified `@net.minecraft.gametest.framework.GameTest` is invisible to the scan and to the guard.
- Server game tests run from `CoWorld/` with `./gradlew runGameTest`; `./gradlew build` runs them too, and CI runs them once, in their own job, with `-x runGameTest` on the build job. The configuration cache stays on for all of them, so no command here needs a flag to opt out.
- `./gradlew gameTestIds` prints every server test id. An id is the entrypoint class and method in snake case in the game test mod's namespace, so `coworld-gametest:block_entity_marks_game_test_a_chest_insert_marks_its_chunk` is one test. The client game test is not in that list; it runs in the client job.
- Run one test, or the tests a pattern names, with `./gradlew runGameTest -PgameTestFilter='<selector>'`. The selector is one namespaced wildcard pattern over the ids: `*` matches any run of characters and `?` exactly one, so `coworld-gametest:block_entity_marks_game_test_*` is one class and `coworld-gametest:chunk_*` is every test of the classes whose names start with `Chunk`. Quote the selector, or the shell expands the `*`. The server reads only lowercase identifier characters plus those two, so an uppercase letter or a comma ends the pattern there, and a selector with no namespace is read as `minecraft:<selector>`, which selects nothing here.
- A selector that selects no test fails the build before the server boots, and after the run the build compares the selector the server reports, and its count, with what the selector matched, so a filter that ran nothing, or reached the server as something else, cannot pass.
- `-PgameTestHeap=<size>` sets the run's heap, 2G by default. The tests that capture or install a whole chunk root need it, because that decodes the level's full height: the `Snapshot*`, `ChunkSnapshot*`, `HeldChunkCapture`, `HandBackInstall`, `Rejoin`, `ServerSeedCapture` and `BootstrapContract` classes, and the adapter proofs `AdapterRoot`, `BlockEntityDataHygiene`, `BlockEventBoundary`, `BlocksRestoreStaging`, `EntityAiOverlay`, `ExtraMetadata`, `MovingPistonCapture`, `RandomPartition`, `ScheduledTickOrder` and `SubTickCountRestore`. A machine with 2G of memory runs one of the others with `-PgameTestHeap=1G -Dorg.gradle.jvmargs=-Xmx512m`; the build JVM carries its own 1G from `gradle.properties` and that flag lowers it for the build.
- The live snapshot install test moves one block between stone and andesite, because the one-slot restore handles exactly
  that pair today; it proves the path, not a general restore.
- Client game tests join a real dedicated server from a real client, so they cover the handshake end to end. The server must be a separate process that runs the mod's server entrypoint; an in-process server inside the client JVM never loads it. Start one with `./gradlew runServer`, pass its address in `COWORLD_GAMETEST_SERVER` (default `127.0.0.1:25565`), then run `./gradlew runClientGameTest`, which needs a display; CI runs it under xvfb with SDL forced to EGL, because Xvfb's GLX has no visual that matches the sRGB-capable OpenGL framebuffer 26.3 asks SDL3 for, and with OpenAL on its null device, because a runner has no sound card. A client run that opened no OpenGL window, or that could not open its audio device, fails the job instead of passing on a fallback.
- They run on a real headless dedicated server with the mod loaded, so they may assert real world and adapter state. A unit test covering the same logic does not replace the game test, and the game test does not replace the unit test.
- One behavior per test, named for what it checks, and no sleeping or waiting on wall-clock time. The one
  exception is a fixture that drives a real child process or a thread, where there is no game tick to wait on: those
  fixtures are named in `TestingRulesTest`, and a wait loop on the clock anywhere else fails the build.
- A failing run leaves the server log in `CoWorld/build/run/gameTest/logs/`.
- A new game-test class needs no entrypoint edit: the build registers every class that declares a `@GameTest` method and leaves out anything under a `support` package. An abstract class that declares a test fails the build, because the server instantiates every entrypoint class, and so does a class that extends one that declares game tests, because the scan does not follow inherited test methods yet. `GameTestRegistrationTest` compares the registered list with every source that mentions `@GameTest`, minus the one support fixture it names, so a class that silently stops being registered fails it. A class that declares no test method never runs, and the run still reports every test it did find as passed.
- The production rule gate hashes the run directory's mods root, which a game-test run does not have, so a test that needs the rule registry binds `VanillaRuleRegistry.vanilla().registry(gameVersion, identity)` directly.
- A redstone band is the whole column, because the resident capture always reads the level's full height. A vanilla rule refuses a band holding a state it cannot interpret, so a fixture that needs an accepted band tries a few locations and keeps the first the rules accept, rather than assuming one placement is clean.
- A claim round ranks nothing for a unit larger than the arbiter's set cap, so a game test that expects an offer uses the server's own cap rather than a small one.
- A band next to the test structure refuses: the framework's own blocks are states the vanilla rules cannot interpret. Place a fixture clear of the structure and load the chunks whose bands you track, since a band is only captured from a resident chunk.
- A fixture that installs into a chunk takes `support/HeldChunk`: it holds a chunk 48 chunks from the test's plot, so no other plot's writes can land in the chunk under test, and it waits for the hold to load, to block tick, and to have run the scheduled work it queued before the fixture captures it.
- A fixture that installs a snapshot drives that install to its verdict across tails, the way the intake does: an install that deferred before reading is offered the same snapshot again at a later tail, and one that wrote the chunk and queued its light is verified at a later tail. One attempt is not a verdict, and a case that reads it as one fails on a busy runner instead of on the install. There is a third answer of the same kind: a refusal the intake treats as retryable - a write that could not be verified, or a member whose copy the level knows and its own lookup cannot find yet - leaves the unit offerable, so the fixture offers the same snapshot again at a later tail, spaced by production's own retry cadence (`entity_group_retry_ticks`, 20 ticks) and bounded (six re-offers in the held-copy cases, `MAX_REFUSAL_ATTEMPTS`), and a fixture that never installs fails naming the count and the last outcome instead of retrying to its deadline. A case whose expected answer is that refusal does not re-offer it, because for that case the refusal is the verdict. The write that makes the destination differ goes in an earlier tail than the install, because a block edit queues the section's light and an install in the same tail reads a column the engine has not published; a case that writes it in the install's own tail may rely on the re-offer instead, since the first attempt can refuse on that queued light and the next one reads a settled column.
- A new or converted test does not assert at a fixed tick. Wait for the effect with `succeedWhen`, bounded by the
  test's `maxTicks`: a batch
  runs many tests at once, and a loaded runner misses a fixed tick while the same assertion passes on an idle
  one. A test that idles to the end of its budget pays that on every run, so answer as soon as the condition holds.
- A new or converted test does not register its own server tick listener. Fabric cannot unregister one, so it runs for
  the rest of the game test server's life and keeps that test's helper and buffers alive. Use `TickProbe`, which holds
  one registration.
- Derive positions from `absolutePos` for a chunk the test loads. Two tests never work on the same absolute
  coordinates, and a shared `ChunkPos` constant is a shared coordinate; a chunk that must stay unloaded is the one
  case that may be a fixed far-away coordinate.
- Pass the test's `maxTicks` to `TickProbe.open`. A step registered without a budget is closed one grace after
  `@GameTest`'s own default budget, so a test that declares a longer `maxTicks` and forgets to pass it fails on a
  missing state instead of its cause.
- A snapshot case opens its step with `support/SnapshotTails`, not with `TickProbe` directly. A capture refuses at a
  tail where the level's neighbor-update queue is not empty or where the light engine is publishing, and both guards
  belong to the level: every test in a batch shares that one level and runs its step in the same tick, so "the first
  tail I saw" is not a tail the case can capture at. `SnapshotTails.open(level, maxTicks, step)` runs the step only at
  a tail those two guards are clear at and asks again at the next one otherwise, which is what a live sender does with a
  declined capture. Those are the only guards it checks: a chunk that is not resident, or a boundary that no longer
  matches, still refuses for the case that asked, and that refusal is the case's to read. A case that provokes a
  refusal on purpose - it holds a chunk it kept unloaded and waits for the capture to come back - opens its step with
  `SnapshotTails.openEveryTail` instead: that case needs ticks, not a clean capture, and a batch that keeps the level's
  queue busy can leave only a handful of quiet tails in a whole verdict window. Such a case measures elapsed time on
  the level's clock, `level.getGameTime()`, never on the number of tails its own step saw.
  A case whose prologue has to land in the same tail as its capture re-runs that prologue on every attempt
  instead of queueing once and retrying the read: a queued block event dispatches with the next tick, so a row queued
  for an attempt that declined is gone by the tail the case reads at.
- The chain a snapshot case drives is `support/SnapshotChainFixtures`: the ownership answer, the player answer, the
  hold it takes on the chunks it captures, the chunk sets it asks for, and the chain built over them. A case adds only
  the shape it hands the chain and the assertions it reads off what comes out. The one exception is the delivery case,
  which seeds its own randoms and reads the server's tick count so its two captures are comparable.
- New log lines go in [loggingmessages.md](loggingmessages.md) in the same change.

## How a test looks

- One behavior per test, named for what it checks (e.g. `rejectsUnknownProtocolVersion`).
- A test's fixture may loop until the game is ready and may compute the expected answer; the assertion still has to
  be able to fail for the reason the test names, and it must not recompute the answer the code under test computes.
  The tick step is the one place that loops by design, and the assertions after it are still the test's.
- Arrange, act, assert, with no logic (no loops or ifs) in the assertions beyond a loop over a fixed expectation
  table and a guard that fails with a recorded cause. A game test whose effect arrives over several ticks keeps that state machine in its tick step, not in the
  assertions.
- A unit test is fast and deterministic: no game runtime, no network, no sleeping, no randomness.
- Test public behavior, not private details.
- A bug fix gets a test that fails before the fix.
