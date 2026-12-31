# Syncing order

## Purpose

Use this order for an accepted CoWorld session. A completed file download is never a grant to tick chunks. The real server and existing owners keep their authority until [handover](handover.md) commits each prepared unit. CoWorld uses the server's selected runtime in an isolated same-process environment, not the player's own mod set.

## 1. Manifest and validation

Exchange stable server/world identities, exact Minecraft/loader/runtime versions, and file paths, stored lengths and hashes. Check execution-environment and required-state support before starting simulation. Verify matching cached files and reuse them; do not download unchanged runtime files again merely because the player rejoined. A matching filename or hostname is not proof of compatibility. Execution-file admission rechecks an exact published revision against the new offer. A verified hit needs no staging cleanup or new reservation. A corrupt revision fails closed. On a miss, the serialized client writer clears abandoned staging for the offered revision before measuring available allowance and free space; the server then sends the captured revision. This step does not reclaim completed revisions or other staging. Either endpoint expires an execution-file attempt after two minutes without progress; this does not end normal gameplay.

## 2. Runtime first

Sync the `versions/` and `libraries/` folders the installation has, and the exact server artifact selected by that runtime. Verify their bytes before use. `versions/` belongs to the launcher layout, so a dedicated server has none: a revision without those entries still boots from `libraries/` and the artifact, while a revision without `libraries/` refuses the launch. These folders come before sub-server boot because they supply the intended server runtime and dependencies. They become the classpath and main class of the sub-server process [bootstrap](client-server-bootstrap.md) launches; downloading them alone does not select or verify them for a launch.

A verified cache hit or atomically published transfer records a file-admission receipt for the sync attempt. It identifies the accepted manifest and published revision directory, not the live play listener. Attempt-scoped preparation holds a whole-cache pin while rechecking the exact receipt on the serialized file worker. Retirement before claim cancels the handoff. A claim transfers retention only: after retirement the handle no longer yields the receipt, but the holder still releases its pin. The client bridge has an internal method to inspect the current attempt's file metadata without opening a runtime. No sync or bootstrap flow calls it yet. The caller supplies a retirement probe that stays false after the session retires and can run on the file worker without reading client state. The bridge checks the actual play listener before inspecting and again before returning metadata; callers outside the bridge must check their own live connection at use. Only metadata is returned. The pin is released and no cache path or startup permission is handed out. A future evictor must coordinate with the same pin registry. The pin does not make files immutable, prove compatibility, start the runtime or grant ownership.

## 3. Server setup

Sync the **whole** `mods/` and **whole** `config/` folders. Do not reduce this to configs for currently installed mods or silently sanitize file contents. Keep them separate from the player's own runtime, mods and config. Datapacks in the world save belong to the next phase, not to a separate top-level datapack copy. All files remain subject to safe-path validation, integrity checks, disk allowance and sync throttling under [initial sync](sync.md).

## 4. World bootstrap and all player data

Sync consistent world metadata/settings, required registries and datapacks, and **all players' data, advancements and statistics** before authoritative ticking. For saves using `world/players/`, include everyone's files, not only the hosting player's. Apply the equivalent scope to other supported save layouts.

The copy itself is now made in three steps. `WorldBootstrapStaging` captures the selected save roots into a private verified copy at one completed save generation; `WorldBootstrapGeneration` is that generation, computed from the selected files' own paths, lengths and write times, because this Minecraft version exposes no save-generation signal, and a file written during the capture moves it and refuses the copy. `WorldBootstrapInstall` then writes the staged copy into the level directory the child will run, all of it or none of it: every entry is checked against its recorded length and SHA-256 as it is written, the whole thing is published by one atomic move, a level directory that already holds anything is refused rather than merged, and a failure leaves no directory behind. The one exception is the reuse of the previous section: a world that arrived as a transfer from the real server may find entries it already holds in that directory, verified by the hash the client answered with, so `WorldBootstrapInstall.complete` writes only the entries that did arrive into the directory and keeps what is already there. An entry that changed replaces the stale copy it had; a file that is not an entry of this revision is still not merged. A directory that holds nothing of this revision cannot be completed at all, so the whole world replaces it instead, once every entry of it is verified - and, when that directory names this same world, the entries the manifest does not select are carried into the new copy first: the chunk state the transfer never carries is the only copy a rejoin can reuse. The client's launch path calls it before the child process starts, so a child runs this world instead of generating one, and a refused copy refuses the launch. What the generation cannot see is a write that leaves both length and write time unchanged, and it does not quiesce the save.

These copies do not grant authority to simulate those players. [Player authority](player-border-handover.md) still transfers separately. Shared mod databases and host services remain real-server-owned under the mod-state policy in [initial sync](sync.md); they are not independently writable replicas on every sub-server.

## 5. Required chunk snapshots and catch-up

Sync chunk-level snapshots for eligible requested ownership units, including every member of an indivisible redstone set. Use the nearest-ring/movement-direction ordering in [initial sync](sync.md#deterministic-chunk-order), with existing claims and occupied-chunk restrictions still enforced. Do not send an entire 32-by-32-chunk region merely to transfer one owned chunk.

Capture each snapshot at an identified completed tick/version and track subsequent changes while it travels. Install the snapshot and apply those changes in order. The base cache-coverage square and TPS-reduced ownership request are distinct; downloading a candidate does not mean it can transfer.

## 6. Commit before ticking

Runtime boot and preparation without authority may happen once their prerequisites exist: the client launches the sub-server process from the verified revision and it runs without authority until handover commits. Authoritative ticking starts only after mandatory setup/world/player data, complete required chunk state, catch-up, readiness, final stop and [handover commitment](handover.md). The source remains owner until commitment. The destination starts from the next logical tick of the installed history, not an independently restarted world.

## 7. Background sync

Continue the remaining view chunks, then existing current-dimension background chunks, then other dimensions in the [deterministic queue order](sync.md#deterministic-chunk-order). Never generate terrain merely to fill the cache. Respect disk and bandwidth limits; if only optional background data cannot fit, pause background sync without deleting live state. Mandatory startup data cannot be deferred to this phase.

## 8. Continuous simulation cycle

This cycle runs alongside background sync, not after the entire world finishes downloading:

1. The real server sequences outside inputs and forwards them to the committed owner.
2. The owner applies ordered inputs and completes its simulation cycle.
3. It sends changed state and a completed-cycle heartbeat, or the heartbeat alone for a no-change cycle.
4. The real server validates and atomically installs the complete cycle, then acknowledges and relays accepted results.
5. Real-server-owned mod services receive their ordered accepted events without duplicated client-side host effects.

[Delta sync](delta-sync.md) owns input deduplication, heartbeat validation, versions, installed-state boundaries and missing-result recovery. Background transfer never authorizes a cached chunk to simulate independently.

## 9. Rejoin, changes and failure

Revalidate execution files, mandatory world/player prerequisites and active cached chunks after a fresh handshake. Keep only verified compatible completed content; replace mismatches with server state. Use a fresh snapshot when required resend history is unavailable. A cache never revives an old session or ownership grant.

Runtime/config/support changes and insufficient working space use the established hand-back or decline paths. A vanished owner follows [disconnect recovery](disconnect.md), which can lose results not yet installed on the real server. [Rejoin](rejoin.md), [initial sync](sync.md) and [bootstrap](client-server-bootstrap.md) define these detailed rules; this document defines their overall order.
