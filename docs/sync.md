# Initial sync

For the complete startup and continuous-sync sequence, see [syncing order](syncing-order.md).

## Purpose

After Accept, sync the server's complete mods, config, versions and libraries folders and required world data into an isolated per-server cache. The player's own client mods are not the sub-server's mod set. The player keeps using the real server while sync runs; no downloaded chunk becomes owned merely because it arrived.

## Order

Follow [syncing order](syncing-order.md) for the complete phase sequence: validate manifests, finish `versions/` and `libraries/` plus the selected server artifact, finish whole `mods/` and `config/`, then mandatory world metadata/datapacks and all player data. Prepare required chunk snapshots/catch-up and commit handover before ticking. Remaining view and background chunks continue alongside the live change stream. No mandatory bootstrap phase can be deferred to background.

At radius zero, no ownership is requested. Existing claims can clip the square; connected redstone sets can extend it. See [handover](handover.md) and [redstone](redstone.md).

## Deterministic chunk order

Use one ordering for initial sync, rejoin, and newly needed chunks during movement. Complete the execution manifest and all mandatory bootstrap/player data first. Sync required ownership chunks before the remaining view-area chunks, and those before background world chunks; whole-set handover requirements still must be ready before commitment. Ownership candidates use the effective TPS-reduced square plus required whole-set members; existing committed claims still limit which can actually transfer. View eligibility is the inclusive square in the current dimension with radius `min(client view distance, server view-distance cap)`, using the [rejoin active-area boundaries](rejoin.md#active-area-and-hashes). View-only data is cached without local authoritative simulation. Background eligibility is existing stored world chunks outside these higher-priority classes, in this or another dimension; do not generate terrain just to populate the cache. Disk allowance still limits background progress. Within each priority class, sort pending chunks in the current dimension by this ascending tuple:

1. `max(abs(dx), abs(dz))`, the nearest square chunk ring first.
2. `-(dx * vx + dz * vz)`, movement-facing chunks first within that ring.
3. Signed absolute chunk X, then signed absolute chunk Z, both ascending.

Here `(dx, dz)` is the chunk's offset from the player's current chunk. `(vx, vz)` is the horizontal block-position difference between the last two consecutive completed real-server ticks' authoritative player samples in this dimension. Use the same captured samples for an entire queue ordering; no normalization is needed. If either sample is missing, follows a teleport/dimension change, or the player is stationary, use `(0, 0)`. A diagonal uses both components, so ties still fall through to X/Z. This changes transfer priority, not ownership eligibility.

Refresh the pending queue when the sampled player chunk, movement vector, or requested areas change. Do not interrupt or restart a snapshot already being transmitted just to reorder the queue. A chunk needed in multiple classes occurs once in the highest-priority class. Within the background class, finish pending current-dimension chunks first using the ring/direction/X/Z tuple above, then other dimensions in full namespaced identifier order using unsigned lexicographic UTF-8 bytes. Within each other dimension, use signed chunk X then Z because there is no player-relative direction there. Stream existing world data, not newly generated chunks merely to fill an ordering.

The server-side `BackgroundSyncQueue` orders pending candidates supplied by a future sync coordinator. Replanning leaves the active snapshot alone. No live sync flow calls it yet. It neither selects eligible chunks nor discovers or generates stored chunks, and it does not send snapshots or grant ownership.

`ChunkSnapshotSender` drives the ordering above for one session at a time: it replans only when its pending work is exhausted, so a plan is not replaced under itself, and turns the selected chunk into a `coworld:chunk_snapshot` packet naming the completed tick, version and owner generation the real server states. A chunk whose boundary cannot be stated or whose capture produces nothing is dropped without a packet and returns on the next plan rather than being sent with a guessed boundary. The capture and the boundary are the caller's; the sender reads no chunk and proves nothing about what it sends.

`ServerChunkCaptures` is the real server's capture: a chunk of its own world, at the completed tick the snapshot names, with the partition `ServerChunkRandoms` holds or creates from the server's seed. Two captures of an unchanged chunk at the same tick produce the same bytes, which is what lets the receiver treat the snapshot as one boundary. A dimension the server does not have, a chunk that is not loaded and a level that is handling a tick all produce nothing, so the sender sends no packet for that chunk rather than one it cannot stand behind. The limit stands: the real server's own `Level.random` draws are not routed into the partition yet.

`SessionChunkSets` supplies the two classes the ordering starts from for one session: the chunks of its requested ownership radius whose committed owner is that session, and the chunks of its view radius. A chunk in both is offered as ownership, because the queue keeps the first class a chunk appears in. Background chunks are not included - they are stored world chunks outside both squares, which needs the store rather than the ledger, and the docs forbid generating terrain to fill the cache, so an empty background set is a smaller cache rather than a wrong order. `SessionSnapshots` then sends at most one snapshot per session per tick, keeping each session's last authoritative sample so the queue can tell a moving player from a stationary one, and retiring a session's sample and queue when it disconnects.

`ServerChunkBoundaries` joins the three facts a snapshot names, each from its own owner: the completed tick from the server's tick counter, the version from `ServerChunkVersions`, and the owner generation from the ownership record. A chunk nothing has anchored has no boundary, and the sender then sends nothing for it. The sync coordinator calls the snapshot stepper once per session per tick after the manifest is out, and retires a session's stepper on disconnect, so the ordering sample, the queue and the tracked chunks are released with the session.

## Snapshot and delta ordering

Capture a complete chunk snapshot at the end of an identified tick N, with its chunk version V. Capturing that boundary and starting delta tracking are one consistent operation: every later change is queued, including changes made while the snapshot is still in transit.

Change detection while a chunk is in transit is marks, not captures. `ServerChunkMarks` holds one bit per watched chunk per family of change, and `ServerChunkTracking` consumes those bits at the tick tail: a marked chunk advances its version by one for that tick, a quiet one costs a map lookup. The capture itself happens once, in the sender, for a snapshot actually sent. This replaces the first attempt, which captured a tracked chunk every tick and measured 35.7 ms per tracked chunk per tick on the #230 gametest log - about 70% of a tick - and which could not be paid on a production path.

What is marked, and what is not, is stated rather than hidden. A block state change is marked from the resident-chunk hook that already reports the same change to the border band trigger. A block-entity data change that leaves the block state alone, an entity entering, leaving or moving inside the chunk, and a scheduled block or fluid tick being added or removed have no hook yet, so a chunk that changes only that way keeps its version until something else marks it. That is a limit of the marks, not of the version scheme, and it is what a later piece closes. A server with nothing tracked pays one volatile read per changed block and nothing per tick.

Install the snapshot first, then apply deltas after V in version order. Buffer later arrivals until their predecessors exist; do not apply a delta to an older, unrelated snapshot. A missing version invokes [resend or fresh-snapshot recovery](delta-sync.md#ordering-and-recovery).

Caught up means the snapshot and all subsequent deltas through an explicitly identified completed tick/version have been applied. It does not mean the client can tick freely or that the source has stopped changing. [Handover](handover.md) performs a final catch-up at its later stop boundary before changing authority.

The internal `ChunkCatchUp` cursor classifies changed-version metadata against one installed chunk snapshot. Its local `Scope` and `Boundary` values are interim caller-side types, not shared packet or ownership types. Use the producer's actual dimension, chunk, generation, tick and versions. The local baseline ID partitions caller-managed work; it does not prove remote lineage unless the protocol defines it. After handover commits, the cursor expects the new committed owner's generation for incoming deltas, even if the installed snapshot carries the former generation. The caller checks the payload and current attempt and serializes installation with recording the resulting boundary. Receiving or classifying a delta does not advance that boundary. A replacement snapshot starts a new cursor; buffered data from the old baseline is never relabeled. No live flow calls this cursor yet. It does not buffer deltas, apply state, handle no-change markers or prove a chunk is caught up.

The dormant `ChunkDeltaReceiver` retains later delta arrivals for one baseline inside the documented retained-record and byte caps, holds one pending record outside them, and advances the installed version only on the receipt it issued for the record that currently continues the boundary. The receipt identifies admitted metadata, not a payload, and a metadata duplicate does not replace the bound payload. Those caps count entries and bytes, not producer tick age or remaining batches; a conflicting version latches the receiver for a fresh snapshot, and ready to apply is not caught up. No live flow calls it yet.

`ResidentChunkSnapshotInstall.installFirstAtPausedTickTail` is a narrow adapter path from a verified native first baseline to `ChunkCatchUpSession`. It publishes only after an independently paused singleton is byte-exact, either already or after one supported native block replacement. The caller owns the attempt, expected dimension/chunk, producer generation, confirmed tick/version, true native tail and pause. This does not generalize to a new or divergent chunk, replacement baseline, cross-generation handover, delta application, or a proof that the chunk is caught up. No production coordinator uses it yet.

`ResidentChunkSourceDriver` makes the local startup step explicit for the restricted resident source path: it initializes the track before offering its matching baseline and does not offer a later tail unless the baseline was accepted. The driver runs on one caller-owned native tail stream, with no production hook. The caller uses a fresh baseline ID per attempt, owns all eligibility and capture inputs, and accepts outputs in order. Acceptance is local only and is not installation or delivery to a peer. See [delta sync](delta-sync.md#ordering-and-recovery) for its result and retirement rules.

## Storage and identity

The real server creates one random UUIDv4 for its server installation and one random UUIDv4 for each world save on first CoWorld initialization. Persist the server ID in installation-level CoWorld metadata and the world ID in that save's CoWorld metadata, separate from session state. Write metadata atomically before advertising either ID or allowing cache sync. A persistence/read failure declines offloading rather than using a temporary identity. Once initialized, missing/corrupt identity metadata requires explicit repair or reidentification, not silently reusing a hostname as identity.

Keep these IDs across normal restart, moving the installation/save, and restoring its backup. Back up both metadata records. A fresh installation gets a new server ID even with an existing world; a fresh world gets a new world ID even on the same server. A restored instance replacing the old one retains identity; an intentionally independent clone must regenerate its server/world identities before accepting CoWorld clients. Exact metadata filenames are implementation details. IDs establish cache identity, not authentication.

Store a separate cache directory under the game directory for each stable server UUID + world UUID. It contains separate mods, config, versions, libraries and world data plus an integrity/compatibility manifest. Dimension and chunk X/Z identify chunks within it. A session ID or a matching hostname alone is not proof that cached world data belongs to this world.

The manifest records CoWorld, Minecraft and cache-format versions, hash format and the [snapshot-adapter/schema identity](rejoin.md#snapshot-adapter-schema-status), the server execution manifest, and completed verified content. Only atomically completed writes with matching hashes are reusable. Interrupted or unverified temporary data is not marked complete. Exact directory spelling is an implementation detail; neither the real server's live disk path nor another server's cache is the sub-server's data directory.

The client's [disk allowance](handshake.md#disk-allowance) caps all cached storage, including temporary writes; it is not only a world-data limit. Apply the storage policy below across all server/world cache directories. CoWorld supports one running Minecraft client per game directory. The cache writer is serialized inside that client only; for concurrent clients, use separate game directories.

## Eviction and insufficient space

One eviction candidate is one complete server UUID + world UUID cache directory, including its mods, config, versions, libraries, world files, metadata and temporary files. Never evict individual completed chunks or mod files to make a live cache appear complete. Pin the directory while any connection, sub-server, local singleplayer use, or outstanding writer uses it. A pin lasts through confirmed hand-back and shutdown, not just the disconnect button. Multiple users of the same directory retain separate pins; it is inactive only after the last pin is released.

Maintain last-use metadata on opening, using and releasing a cache. Serialize these events with an increasing persisted use counter; smaller counters mean older use. Choose unpinned directories in oldest-use order, then unsigned server UUID and world UUID as deterministic tie-breaks. A never-used directory sorts before used directories. A metadata failure makes that directory non-evictable until repaired, not implicitly oldest.

Use one serialized allowance ledger shared by all cache writers. Count stored file lengths, including manifests, copies and incomplete writes. Before allocating a write, reserve its full stored length while still counting old files that will coexist with it. Increase the reservation before any growth, and release it only after confirmed deletion or conversion into counted completed bytes. Check actual filesystem available space as well; an allowance is not a disk-space guarantee. Do not count a failed deletion as reclaimed space. Remove abandoned, unverified temporary writes with no active writer first, then evict whole inactive caches until the required reservation fits. Recheck space and handle allocation/write errors even after a successful reservation.

If required working data cannot fit, decline startup. During active ownership, stop new ownership offers and request normal hand-back, keeping live state in memory and retaining the active cache until hand-back confirms. A failed write does not authorize deleting authoritative state, dropping ownership, or reporting a successful hand-back. If the process or connection fails, use [disconnect recovery](disconnect.md); unapplied state can still be lost.

The internal `CacheEvictionFlow` evicts one admitted whole directory at a time. Every file deletion runs inside one guard admission on the held directory handle; the empty world and then server directory are removed afterwards by name, while each is still the directory whose file key was captured before the pass. A byte is credited only after its delete call returned, only inside a store the allowance ledger counts, and never beyond what the ledger already counts. Run it only after abandoned staging with no active writer has been swept: staging bytes are counted, so evicting whole caches first would remove caches a sweep would have spared. The same instance sweeps that staging first, in `sweepAbandonedStaging`: every revision directory of an unpinned world's staging store that the caller does not list as active is deleted through the same counted settlement, and a name that is not a directory is left alone rather than followed. It does not check filesystem free space, prune the evicted identity's last-use entry from the use index, or run from a live flow yet. The caller supplies the shared ledger, root, index and pin registry of the serialized cache worker, and must pin a directory before creating or writing it.

If only optional background data cannot fit, pause background transfer without disabling an otherwise supported active sub-server. Retry when allowance, free space or cache-use state changes, not on a tight failed-write loop. Background transfer may remain incomplete indefinitely. No disk allowance promises a complete offline world.

## Mods, config, runtime and world scope

Sync every regular file recursively under the real server's actual `mods/`, `config/`, `versions/` and `libraries/` roots, including hidden files and files not selected for loading. Do not filter client-only files or arbitrary config entries out of this transfer. The manifest records root kind (`mods`, `config`, `versions` or `libraries`), normalized relative path, stored byte length and SHA-256 content hash. Sort entries by root kind and unsigned UTF-8 path bytes. Nested JARs remain bytes within their containing JAR, not a second independently rewritten file. Runtime dependency discovery does not authorize leaving other folder files out of the copy.

Reject absolute paths, `..` segments, symlinks, special files and paths that escape the selected source root or destination cache root. Reject duplicate normalized paths and platform case/normalization collisions before writing. A required unsafe entry declines offloading rather than following it or silently dropping it. Never merge these files into the player's own mods/config/runtime folders. Exact directory names on the server can be configured, but the selected roots and manifest must be explicit.

The whole-folder policy can send secrets or administrative settings stored inside these selected roots to every accepted offloading client. The server operator must treat these folders as disclosed to those clients and remove or relocate private material before enabling offloading. CoWorld does not claim that copied configuration is sanitized. Files copied for compatibility are not automatically permission to open listeners, contact external services or perform administrative side effects in the sub-server.

Capture a consistent manifest/files revision: freeze the selected bytes during transfer, or restart validation if a file changes. Hash-check before publishing a complete revision atomically. Any mods/config/runtime revision change invalidates the previous execution-environment match; hand back affected ownership before restarting with the changed environment. The runtime selection includes its exact Minecraft/server artifact and loader/library revision, resolved through the version metadata and manifest hashes rather than filenames alone. If its required artifact is stored outside the four selected roots, include that explicitly identified artifact as a manifest entry; do not copy unrelated installation files. All runtime bytes count against disk allowance and sync throttling. Downloading them does not prove that the same-process loader has selected and isolated them. A copied client-only JAR stays in the cache even if the dedicated-server loading rules do not execute it.

The internal `WorldBootstrapStaging` copies the five selected world roots of one completed save generation into a fresh private directory under a caller-supplied store and publishes it with one atomic rename, so a partial copy is never visible. Each file keeps its world root kind as its directory inside the copy, which keeps the named world-root selection and both player-data spellings apart. The capture builds the world manifest before and after the copy and refuses the revision when either build differs, when a copied file does not match its manifest length and hash, or when the caller's save generation moves; the published copy is read back against the manifest before publication. It reads the selected source three times (manifest, copy and confirmation) and the copy once, all off the tick path. It carries the accepted server/world identity but does not verify it against the identity records, prove the copied metadata usable, send bytes, start a world or authorize startup. The caller supplies the store, the disk allowance and a save boundary that stays at one completed generation and invalidates before any selected byte or entry can change. No live flow calls it yet.

Datapacks under the world save belong to world sync, not a separate top-level server datapack directory. Required world datapacks, registries, dimension definitions and simulation settings must be ready before any chunk that depends on them starts ticking. Continue existing stored chunk data in the documented priority order; do not copy live region files concurrently and call them completed-tick snapshots. World metadata that affects simulation comes from the server's consistent authoritative revision; chunk state uses snapshots and deltas. Logs, backups, unselected executables, unrelated installation files and files outside the selected roots are not implicitly included merely because the server uses them. The complete transferable-state boundary is defined in [handover](handover.md#complete-state-scope).

## Mod-state policy

Copying a mod/config/runtime file is not permission to run every service or duplicate every writable database. Before offloading, classify each required mod's behavior and state under a declared compatibility contract:

| State or behavior | Location and sync policy |
| --- | --- |
| Per-chunk/entity simulation and transferable runtime state | Run only under its committed simulator. Include full persistent/transient state in snapshots, deltas, handovers and recovery under the [complete-state contract](handover.md#complete-state-scope). |
| World-global shared state | Keep its authoritative copy on the real server. Supply the supported ordered inputs/results or explicit partition/transfer contract. Do not clone an independently writable global database into every owner. |
| Audit/history databases and administrative logging | Keep the database and writes on the real server. Owners report the relevant event intents with their identified result cycles; publish service effects only after the corresponding state cycle is accepted. Reject superseded generations and deduplicate retransmissions. A snapshot must not replay historical log entries as new events. This does not promise recovery of events never received/applied by the real server. |
| Network services, profiling and host administration | Keep real-server listeners, external-service integrations and server administration on the real server. A copied configuration must not cause a second port bind, duplicate webhook, duplicate admin task or other repeated host side effect. Offloading support requires a declared safe execution mode or adapter for a required mod; copying or omitting its database is not such a mode. |
| Unknown required mod behavior | Keep affected chunks on the real server. If the dependency cannot be localized, decline offloading for the world until supported. Never silently omit required simulation state or guess that saved NBT is complete. |

### Where the classification comes from

The classification is curated, in `CoWorld/src/main/resources/coworld-modstate.json`, and it is the authority for both halves of it: the behavior inventory and the declared policy. An entry is one mod file:

```json
{"mods": [
  {"sha256": "<64 lowercase hex>", "behaviors": {"block-ticks": "TRANSFERABLE_SIMULATION"}},
  {"file_prefix": "coworld-", "behaviors": {"chunk-simulation": "TRANSFERABLE_SIMULATION"}}
]}
```

`sha256` pins one exact file: it is the SHA-256 of the file in `mods/`, so any update to that mod stops matching and the mod becomes unknown again. `file_prefix` matches by file name and exists only for this mod's own jar, whose hash changes with every build; nothing else may use it. `behaviors` maps a behavior name to one of the classifier's policies (`TRANSFERABLE_SIMULATION`, `AUTHORITATIVE_ORDERED_INPUTS_RESULTS`, `AUTHORITATIVE_PARTITION_TRANSFER`, `HOST_ONLY_SERVICE`). An entry either declares at least one behavior or declares `"simulation_state": "none"`, which is how a library with no simulation behavior of its own is certified: it contributes no requirement and no policy, because there is nothing about it to carry. An entry that declares neither, or both, is refused.

The rule is fail-closed: a file with no entry is unknown behavior, unknown behavior is declined, and a declined classification vetoes the child launch. So a server can only launch a child once every file in its `mods/` root has an entry, including this mod's own jar. The shipped table carries that one entry, so a server whose `mods/` root holds only this mod can launch a child, and any other file in that root vetoes it.

The table ships with two entries: this mod's own jar, and one Fabric API build.

```json
{"mods": [
  {"file_prefix": "coworld-", "behaviors": {"chunk-simulation": "TRANSFERABLE_SIMULATION", "loopback-link": "HOST_ONLY_SERVICE"}},
  {"sha256": "ec6c9dbd884d68ae071fdc96cbdd91f2a5256bf3085a3b457e475827b31cad19", "simulation_state": "none"}
]}
```

How that entry was checked: `chunk-simulation` is the chunk simulation this mod offloads, and a child runs the same mod in the sub-server role, so it stays transferable simulation. `loopback-link` is the child's own link listener, which is a `ServerSocket` bound to an ephemeral port on the loopback address in `SubServerAgent`, and the server entry point returns into the sub-server role before it builds any session, sync or ownership state, so nothing world-global is duplicated by a child. 

To add an entry: read the mod, write down the behaviors it has and the policy each one needs, take the file's SHA-256, and add one object to the array. Do not add an entry for a mod nobody has read: the entry is a claim that offloading that mod's behavior is safe, and a wrong entry permits something nobody checked. A malformed table (unknown policy, an entry with no behaviors, both pin kinds, a duplicate pin) is refused at startup rather than guessed at, and a server whose table or mods root cannot be read reports no evidence, which also vetoes the launch.

A mod that uses Fabric's data attachment API is never certifiable, whatever the table says: the V1 snapshot cannot carry an attachment and Fabric's API cannot enumerate a target's attachments, so offloading such a mod's chunks would lose them silently. `AttachmentApiUse` reads every class in the mod file at any package depth, and every nested jar except the attachment API's own module - and that exception is decided by what the nested jar is, not what it is called: its own module descriptor's `id` field must be that module and it must carry the API's registry class, so a jar with a matching file name and no descriptor is read like any other - and declines the mod when any of them references the attachment registry, the target interface or the type interface. Any use counts, not only registering a type, because a mod can attach a value to a type another mod declared. Two ways to use the API still escape the check - a shaded copy under another package, and reflective access - so it guards ordinary use rather than proving its absence. The check is conservative on purpose: a false positive costs an offload, a false negative loses state.

One third-party file is certified, the Fabric API bundle, and only as a library with no simulation state of its own: the entry above pins one build by its SHA-256 and says `"simulation_state": "none"`. The pin is `0.167.0+26.3`, the version this mod compiles against (`fabric_api_version` in `CoWorld/gradle.properties`), and the hash is the hash of the jar that version resolves to: `ec6c9dbd884d68ae071fdc96cbdd91f2a5256bf3085a3b457e475827b31cad19`. Any other Fabric API jar is unknown and declines the launch until it is read the same way.

**This is a static reading of that exact jar, not an end-to-end test.** Nothing here plays a chunk across a boundary with Fabric API loaded; the claim is about what the classes in that build do. It also does not cover a server-side attachment registered by some other mod: that mod is refused by the attachment rule above, before the table is consulted.

How the build was read, module by module. The bundle has no top-level classes of its own; it is 45 nested module jars, and every class in every one was scanned for references to chunk classes (`LevelChunk`, `ChunkSection`, `ChunkAccess`, `ChunkMap`, `SerializableChunkData`, `ChunkPos`, and the `net/minecraft/world/level/chunk/` package) and to the attachment registry. Only `data-attachment-api-v1` references the attachment API, and it registers no type of its own, so the attachment rule does not veto the bundle.

Thirty-five modules reference no chunk class at all: the registry, tag, recipe, loot, resource-loader, serialization, data-generation and command surfaces; the event and inventory plumbing; the permission, message, game-rule, advancement, creative-tab, debug and mod-protocol APIs; the base, lookup, object-builder and widener plumbing; and the client rendering, input, screen and model modules.

Ten reference chunk classes. Eight of them are server-relevant and were read one by one:

| Module | What it does with a chunk | State a handover could lose |
| --- | --- | --- |
| `biome-api-v1` | applies biome modifications while a chunk is generated, through a selection context | none: it runs at generation on the server that generates, and a modified biome is in the chunk's saved data |
| `block-api-v1` | `LevelChunkSectionMixin` and `ChunkSectionBlockStateCounterMixin` on the air check, plus a block-entity ticker hook | none: the mixins hold no fields and change no stored state |
| `block-getter-api-v2` | chunk lookups, client code only | none on a server |
| `networking-api-v1` | a chunk-map accessor mixin so a packet can name a chunk by position | none: it reads the map, it does not keep state in it |
| `registry-sync-v0` | a log helper on chunk serialization, `SerializableChunkDataMixin`, and a dynamic-registry sync at join | none: the mixin logs, the sync copies registry entries |
| `lifecycle-events-v1` | `LoadedChunksCache` keeps the set of loaded chunks for `CHUNK_LOAD`/`CHUNK_UNLOAD` | none: the set is rebuilt from the chunks that actually load, so a child that loads a chunk reports it |
| `data-attachment-api-v1` | the attachment mechanism itself: registry, target interface, per-target map, `ChunkAccessMixin` and `ChunkHolderMixin` | none in this build, because no module registers a type and the map is empty |
| `renderer-api-v1` | chunk model and buffer building, client code only | none on a server |

The remaining two, `renderer-indigo` and `rendering-v1`, are the client rendering modules already listed above: they reference chunk classes to build models and render, and neither runs on a dedicated server.


This classification does not narrow the complete `mods/`, `config/`, `versions/` or `libraries/` folder-copy scope, and does not sanitize their contents. Files in those roots still transfer even if the corresponding behavior remains server-owned. World-level audit/history databases are not required chunk state and do not join the background chunk stream merely because they sit under the world save. A supported local singleplayer copy may lack these real-server services; it is not proof that the whole server installation was reproduced.

Keep global-service ownership separate from chunk authority. If an accepted simulation result needs an administrative side effect, route that effect to the real server's service, not to another independently running service on the client. A mod with no safe distinction between required simulation and forbidden duplicate host behavior is not offload-compatible until that distinction is implemented. Native field mappings and exact mod adapters still require the [versioned adapter manifest](rejoin.md#snapshot-adapter-schema-status).

## Failure and resume

Before ownership transfer, a sync failure leaves ownership unchanged and normal play continues through the real server. A reconnect runs a fresh handshake, revalidates completed cached files/chunks and their compatibility, and resumes from verified content. It never trusts an interrupted write or resumes an old ownership/session grant.

Once chunks have transferred, a later transfer/sync failure does not silently change their owner. Use [handover](handover.md) or [disconnect recovery](disconnect.md). Locally cached world data can be retained for rejoin or singleplayer, but local edits never overwrite the real server during reconciliation.
