# Testing

Automated checks gate every pull request; in-game behavior still needs manual verification.

## Tests first

Write the test that covers a feature before writing the feature, and commit the test in `CoWorld/src/test/`. The suite uses JUnit 5 and lives only in the shared, non-client code where it does not need a running game. Run it locally from `CoWorld/` with `./gradlew test`. `./gradlew build` also runs it, because `build` depends on `test`.

## CI workflow

The workflow is `.github/workflows/build.yml` at the repository root, with each job running its commands in `CoWorld/`. Triggers: pull requests targeting `main`, pushes to `main`, and manual dispatch. There are three jobs.

1. **Build** — `./gradlew build` on JDK 25 with the Gradle cache; the jar is uploaded for 14 days.
2. **Server smoke test** — `./gradlew runServer` with the mod loaded. Pass when the log contains `[CoWorldServer] Server loading`, `[CoWorldCommon] Common loading`, and the vanilla `Done (` line. The server is then stopped.
3. **Client start test** — `./gradlew runClient` under Xvfb with the mod loaded. Pass when the log contains `[CoWorldClient] Client loading` and `[CoWorldCommon] Common loading` and the process stays alive with no crash. No server connection and no handshake are exercised. The client is then stopped.

Both smoke jobs upload their logs. A missing marker or an early crash fails the job.

## Manual in-game checks

These are not automated. Work through the relevant design doc for each feature:

- handshake: three vanilla probes, null schema, incompatible or absent client, result logging
- ownership and handover: requested radius, overlapping claims, arbitration, redstone consolidation
- disconnect and rejoin: grace period, heartbeat reclaim from the latest applied state, resync
- redstone: boundary predicates, negative chunk coordinates, no interior scans

Log lines are listed in [loggingmessages.md](loggingmessages.md). Add new ones there in the same change.
