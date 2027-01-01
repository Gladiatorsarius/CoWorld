# Snapshot adapter

## Purpose

This document specifies how CoWorld maps native Minecraft saved and runtime state into the [format-1 canonical root](rejoin.md#canonical-chunk-hash-format-1), and how the same state is restored for handover, shadow verification and recovery. It fills the adapter gap called out in [rejoin.md](rejoin.md#snapshot-adapter-schema-status) without changing the format-1 byte encoding or root-field names.

The adapter is the shared language between the real server and every sub-server. It is not a mod API, not a per-mod extension point, and not a reason to hash partial state. Mod-specific adapters are out of scope for V1; `mod_data` stays reserved and empty (see [Unresolved and open questions](#unresolved-and-open-questions)).

## Labels used in this document

- **Verified**: checked against the pinned Minecraft 26.3 artifact or the current repository.
- **Decided**: confirmed by the developer; binding for V1.
- **Proposed**: the recommended V1 design, not yet approved where it changes observable behaviour.
- **Unresolved**: needs a developer decision or a test before implementation.

## Scope and boundary

**Verified.** `ServerLevel.tick` runs, in order: world border and weather, sleep/clock handling, `tickTime`, `ServerChunkCache.tick` (chunk ticking), `runBlockEvents`, `tickBlockEntities`, the persistent entity-section tick, then debug synchronisation and random-state garbage collection. A snapshot is taken at the end of `ServerLevel.tick`, i.e. after the entity-section tick. That is the "completed tick N" boundary used by [handover](handover.md#snapshots-and-transfer-state) and [sync](sync.md).

Capture and restore both happen at that boundary only. Nothing in this document runs per tick except the RNG partition routing described under [`random`](#random-compound).

**Decided.** The adapter covers native state only in V1. A mod that needs additional state must provide its own adapter later; until then its chunks are not offloadable.

## Identity and versioning

**Decided.** The adapter has no separate fingerprint. Its normative identity is the existing protocol schema identity:

| Field | Value | Source |
|---|---|---|
| `schemaId` | `coworld-v1` | `ProtocolVersion.V1_SCHEMA_ID` |
| `schemaVersion` | `3` | `ProtocolVersion.V1_SCHEMA_VERSION` |

Consequences:

- Completing the initial V1 mapping before any usable snapshot is published keeps the identity above. After publication, a mapping change (field added, removed, retyped, reordered, default changed, accessor target changed) requires a `schemaVersion` bump. When the canonical bytes or root interpretation also change, bump `hash_format` and the cache-format version in the same change, per [rejoin](rejoin.md#canonical-chunk-hash-format-1).
- Cache compatibility metadata records `schemaId:schemaVersion` as the adapter identity, alongside the versions already required by [sync](sync.md#cache-directory-and-manifest).
- Hello already compares `schemaId`/`schemaVersion` (see [handshake](handshake.md)). A mismatch declines offloading; it is not repaired by full sync.
- There is no per-adapter version, no per-class version and no separate manifest digest in V1.

## Mapping principles

**Proposed.**

- The adapter emits exactly the root fields defined by [rejoin](rejoin.md#canonical-chunk-hash-format-1): `blocks`, `block_entities`, `entities`, `block_ticks`, `fluid_ticks`, `redstone`, `random`, `mod_data`, `extra`. It does not invent new root fields.
- Namespaced registry identifiers only. Never emit a runtime numeric registry id, palette index, class name or object identity where a registry key exists.
- Every mapped field declares, in the manifest: name, canonical type, order, default, absent-field policy and whether it is required. The [manifest](#manifest-structure) is the machine-readable form of that declaration.
- A field that is present in the source but has no declared mapping is a hard failure, not silently dropped. A field that is absent from the source and is required is a hard failure. Absent optional fields take their declared default.
- Derived state may be rebuilt only when this document defines a deterministic reconstruction. Otherwise capture it.
- Capture uses the same code path on both endpoints. There is no "server variant" and "client variant" of a mapping.

## Root field mapping

**Proposed** except where marked.

| Root field | Native source | Mapping notes |
|---|---|---|
| `blocks` | `LevelChunk` sections, states and properties | One palette-encoded row per section that holds a non-air block, ascending by section Y; a section that is all air is omitted. Full namespaced block id, property values as strings, palette in canonical order, one packed index per cell in `(y, z, x)` order, per [rejoin](rejoin.md#canonical-chunk-hash-format-1). |
| `block_entities` | `LevelChunk` block entities, `BlockEntity.saveWithFullMetadata` | Complete saved data, plus the transient overlay from [block entities](#block-entities-and-pistons). Normalize per [block entity canonical data hygiene](#block-entities-canonical-data-hygiene). Sorted `(y, z, x)`. |
| `entities` | `Entity` complete saved data plus overlay | Follow [entity handover](entity-handover.md#related-entities-and-block-references) grouping. Full NBT plus [entity overlay](#entities-and-ai). Sort by unsigned 128-bit UUID. |
| `block_ticks`, `fluid_ticks` | Runtime `LevelChunkTicks`: `tickQueue` and `pendingTicks` | Fields from `ScheduledTick`, not `SavedTick`. See [scheduled ticks](#scheduled-ticks). |
| `redstone` | Per [redstone](redstone.md) | Emit an empty compound in V1. Chunk-owned continuation is covered by `block_ticks`, `fluid_ticks`, `block_events` and `random`; [redstone](redstone.md) owns ownership and border rules. A non-empty compound requires a schema bump. |
| `random` | Per-chunk RNG partition | See [`random`](#random-compound). |
| `mod_data` | Empty in V1 | Reserved. Non-empty requires a future adapter and a schema bump. |
| `extra` | Chunk metadata plus adapter extras | Includes [chunk metadata](#extra-chunk-metadata), `block_events`, `sub_tick_count` and any declared overlay. |

`ChunkSnapshotCapture.captureAtTickTail` writes the 13 format-1 root fields for one loaded `LevelChunk` through the production section writers. It takes the completed level game time, the exact entity membership assigned by the caller, and the dimension's already-owned RNG partition store. It does not derive any partition from vanilla's level-global RNG. Only the adapter's mandated empty V1 `redstone` and `mod_data` compounds are supplied by the assembler; an empty native collection comes from its writer. A section decline aborts the whole capture without returning bytes. The completed tick remains external metadata, and the same time is passed to both scheduled-tick writers.

Its production caller is the snapshot sender's capture chain, which runs it synchronously at the tick tail with the entity membership it holds and the dimension's own partition store. The server-thread, level game time, handling flag and loaded chunk checks guard obvious misuse but do not establish the actual tick-tail call site or authority; the caller establishes eligibility, including the tick-container and mod-state rules below. The neighbor-update rule is the one capture checks for itself. The adapter emits the wire root only; this path does not prove live RNG routing, complete eligibility, multi-chunk atomicity, decoding, restoration or catch-up. It writes two debug lines, `capture start` and `capture end`, and nothing at normal level.

### Blocks restore staging

`BlockSnapshotRestore.stage` validates the complete `blocks` list for the destination dimension's supplied build height. It requires the three typed row members, rows strictly ascending and inside the build height, a present section holding at least one non-air cell (air being `minecraft:air`, `minecraft:cave_air` or `minecraft:void_air`, so a palette naming only those is refused), a palette strictly ordered by canonical key with every entry used, indices inside the palette, and `data` of exactly the length the palette size implies. Full registered block IDs and the exact declared properties with their canonical string values are required; an unknown block never becomes air, and a missing property never becomes a default. A section the list does not name stages as all air. A refusal returns no palettes.

The result is privately built native block-state palettes, one per section in bottom-up order. These are only block-state inputs to later construction of native sections with their separately restored biomes. The stage does not mutate a loaded chunk, create a block entity, restore metadata or install a section. The caller holds the decoded input stable and validates the other required sections before any live installation.

`ResidentChunkBlockRestore.replaceAtPausedTickTail` installs exactly one interior stone/andesite default-state difference in an exact resident singleton at the same completed game tick. Interior here means local X and Z 1-14, which excludes direct face adjacency across a chunk border but does not exclude the two-column redstone band. The caller owns the real completed tail, current attempt, exclusive pause and supported runtime, independently excludes relevant neighbor and border effects, lighting and queued effects, and validates the complete `block_entities` field and other remaining snapshot fields. The full block field is staged first. The selected old native state must match, the rest of the live block field must already match, and the selected slot must have no live, packed or snapshot block entity. Both states must remain equivalent for native section occupancy, fluids, heightmap predicates and lighting.

The primitive uses the native section setter, which updates the block palette and section counts but skips normal notifying world placement. It checks the resulting block field and marks the chunk unsaved; on runtime failure it attempts to restore the original logical block field. The internal palette encoding may remain changed after a failure. Marking the chunk unsaved can also enqueue eager saving; neither the dirty bit nor save scheduling is rolled back if reached. Keep the pause through the enclosing operation. If rollback fails, keep the destination paused pending recovery; do not resume as if the request was a refusal. This does not notify clients or neighbors, edit scheduled ticks or block events, restore the other snapshot fields, establish ownership or provide a production caller.

`ResidentChunkSnapshotInstall.installFirstAtPausedTickTail` verifies and installs a first canonical root for an existing paused resident singleton. Compare the producer's generation and tick/version to an independently authorized active attempt and scope. Verify the full native root under that pause. Accept an already-exact root without a write, or one supported block substitution only when the incoming bytes after allowing that exact row match every other field in native readback. Before dirty marking and publication, recapture the full native root inside the block setter's rollback scope and require byte equality with the expected source. A failed recapture leaves the catch-up receiver unpublished; on write failure the caller keeps the destination paused through verification or recovery. No other fields are written, and a verified baseline is not an ownership grant.

### Block entities: canonical data hygiene

**Verified.** `BlockEntity.saveWithFullMetadata` writes `x`, `y` and `z` from the block entity's world position into its NBT. `LevelChunk.getBlockEntityNbtForSaving` additionally writes `keepPacked=false` for a live block entity and `keepPacked=true` for a pending one. `SerializableChunkData` reads `keepPacked` only to decide whether to keep the NBT pending instead of installing a block entity. `keepPacked` is chunk-storage plumbing, not simulation state.

**Proposed.** Canonical `block_entities.data` must not carry chunk-storage plumbing or duplicated coordinates:

1. Strip `keepPacked` from the source NBT before it enters `data`. Never include it in the hash, the snapshot or a delta.
2. The canonical envelope already carries `x`, `y` and `z`. Strip any `x`, `y` or `z` keys from `data`. V1 omits them unconditionally; the manifest therefore declares no `data` coordinate fields and both endpoints apply the same strip.
3. Do not replace the stripped keys with local or relative coordinates. `data` keeps only state that is actually part of the block entity.
4. Apply the same normalisation to capture, cache hashing, transfer and delta emission. The same native block entity must produce byte-identical `data` regardless of whether it came from a live block entity or a pending NBT entry.
5. Golden-vector coverage must include block entities that set `keepPacked` and block entities that clear it in normal save paths, plus block entities whose source NBT contains `x`/`y`/`z`. Assert the canonical bytes are identical after normalisation and that the digest does not change between capture paths.

Live block entities save through the native full-metadata `ValueOutput` overload with a problem collector. Refuse the snapshot if the native encoder reports any problem, even if it returns partial NBT. Detached round-trip checks and live chest readback use the same checked save. Pending storage data was already encoded before this capture; unchanged normalization does not prove its original completeness or promote it.

`ChunkBlockEntityRestore.stage` creates detached vanilla block entities for the snapshot's present rows. It checks absolute sorted positions against the expected chunk and build height, resolves the native type against the staged block, rejects storage-only fields and reported loading problems, and reapplies the typed moving-piston overlay. A canonical re-save using the capture path must equal the supplied data. Omitted rows stay absent. This does not attach a `Level`, register a ticker, or make an unsupported chunk eligible for transfer.

`ChestInventoryRestore.replaceAtPausedTickTail` replaces only saved inventory slots of one closed, single normal chest. The caller establishes the actual pause, current attempt, completed same logical tick and independent evidence that the source block was a normal, single chest with no viewers, including spectators; the saved block-entity ID cannot prove either property. The destination must be the same resident native block entity, with no packed data, no counted openers, and no attached vanilla `ChestMenu` in the server player list, including spectators or a combined menu containing the chest. Staging uses detached vanilla decoding and a strict native re-save with an encode-problem collector. Incoming and resident chest metadata must otherwise match and contain only plain saved fields, including vanilla's explicitly empty `components` compound. This does not open loot tables, call the ordinary notifying slot setter, replace the block entity, or notify comparators, neighbors or clients. It checks the resulting native saved data, marks the chunk unsaved, and attempts to put back the original slots if an error interrupts replacement. Dirty state may remain on failure; keep the pause. No production caller or broader block-entity eligibility is implied.

### Scheduled ticks

**Verified.** `ScheduledTick<T>` carries `type`, `pos`, `triggerTick`, `priority`, `subTickOrder`. `SavedTick<T>` carries only `type`, `pos`, `delay`, `priority`; it drops `subTickOrder`. `LevelChunkTicks.pack` therefore loses execution order, and `unpack` reassigns order from list position. The rejoin root requires `order: Long`, so the adapter must read the runtime queue, not saved NBT.

**Proposed.** Emit one compound per scheduled tick, per [rejoin](rejoin.md#canonical-chunk-hash-format-1): `{target, x, y, z, due_tick, priority, order}`.

- `target`: full namespaced block or fluid id, resolved through the registry.
- `due_tick`: `triggerTick` as an absolute game time.
- `order`: `subTickOrder`, preserved exactly.
- Source order: convert `pendingTicks` to `ScheduledTick` exactly as `LevelChunkTicks.unpack` does (`due_tick = captureTick + delay`, `order = -pendingTicks.size() + index`), then merge with `tickQueue` and sort by `(triggerTick, priority, subTickOrder)`. `tickQueue` is a `PriorityQueue`, so raw iteration is heap order, not execution order. Sort with a comparator equivalent to `ScheduledTick.DRAIN_ORDER` before emitting.
- On restore, rebuild `LevelChunkTicks` and reinsert each tick with its captured `order`. Decode the exact field types, resolve target IDs through the block or fluid registry, and reject unknown priorities before returning the new container. Use `LevelChunkTicks.schedule` on a fresh container. Do not route through `unpack`, which would overwrite order. Reject duplicates and ticks outside the destination chunk before installing the container.
- Rebuild the per-position duplicate guard (`ticksPerPosition`) from the restored ticks; do not capture it separately.

`NativeScheduledQueueRestore.replaceAtPausedTickTail` replaces only the registered block and fluid schedules of a resident singleton at the same completed game tick. The caller owns the pause, current attempt and real tail. It verifies both world scheduler indexes and each container's position/target dedup index, rejects destination containers with packed ticks not yet unpacked, and stages both lists before changing anything. After replacement or rollback it checks that the exact rows, dedup membership, container registration and next-due indexes agree. In this slice each incoming order must precede the captured next sub-tick order; ambiguous equal native ordering keys decline, including in the queues needed for rollback. It preserves the existing chunk container objects, uses vanilla unregister/register to reset their callbacks and due indexes, and keeps the shared counter at the checked maximum. If a runtime failure interrupts replacement, it tries to restore the original queues, counter and registration; the caller must keep simulation paused even if rollback fails. This primitive has no production caller and installs no other snapshot state or tick grant.

## Accessors and mixins

**Decided.** All eleven site categories are accepted for V1. Public API first, then a narrow accessor, then a mixin. A required site that cannot be reached cleanly makes the affected state ineligible; it never falls back to approximate state.

| # | Category | Why it is needed |
|---|---|---|
| 1 | `LegacyRandomSource` seed and `MarsagliaPolarGaussian` fields | Exact RNG capture/restore; `setSeed` XORs and `reset` leaves stale Gaussian state. |
| 2 | `Level.subTickCount`; read-only `LightEngine.storage` and `LayerLightSectionStorage.visibleSectionData`/`queuedSections`/`updatingSectionData` | Future `subTickOrder` values after restore; distinguish published native light from pending layers at capture and before restoring `light_correct`; the source holds a fail-fast gate for the native combined publication pass across all columns, while flag restore still requires the caller to exclude overlapping reconciliation. Queued entries for other columns that no reconciliation is processing are allowed. `updatingSectionData` answers whether the engine stores a layer for a section, which is what the queued-light account reports. |
| 3 | `ServerLevel.blockEvents` and `blockEventsToReschedule` | Boundary queue capture/restore. |
| 4 | `LevelChunkTicks` `tickQueue`, `pendingTicks`, `ticksPerPosition` | Preserve scheduled-tick order. |
| 5 | `LevelTicks` container maps and transient dispatch collections | Cross-check/consistency at capture; not authoritative content. |
| 6 | `PistonMovingBlockEntity` transient fields | `progress`, `lastTicked`, `deathTicks` are not fully saved. |
| 7 | `Entity` `random` and transient counters | Per-entity RNG and tick continuity. |
| 8 | `CollectingNeighborUpdater` internals | Read-only on the capture path: the queue must be empty at the completed boundary, and a capture declines when it is not. The updater drains inside the tick, so the property cannot fail on 26.3; see [neighbor updates](#neighbor-updates). |
| 9 | `Mob.target`, `GoalSelector`, `WrappedGoal`, `Goal` transient state | Target references and running or locked goals. |
| 10 | `PathNavigation`, `Brain`, `Sensor`, `Sensing` transient state | Path, activity and sensing continuity. |
| 11 | `Entity` fluid interaction state (`fluidInteraction`, `wasTouchingWater`) | Restore-only: a created entity has not computed the fluid state its own first tick does, so state saved from that computation (a zombie's `InWaterTime`) reads as absent before the first comparison. The accessors reach the state alone, never the tick's effects on motion, fall distance or the entity's random stream. |

Rules for every site:

- The accessor declares the expected owner class, member name, member type and, for a method, the descriptor. The mod verifies the declaration at startup against the pinned artifact. A mismatch is a fail-closed error, not a warning.
- Accessors are narrow. No broad "reflect over all fields" helper, and no accessor that mutates state outside capture/restore.
- A mixin is used only where an accessor cannot reach the member. Every mixin is listed with its site number and reason in the implementation, and the list is kept beside the code.
- Site 8 is read-only: capture reads the queue once per capture and declines a non-empty one. The updater drains inside the tick, so the property cannot fail on 26.3, and the game test is the canary for a version bump that changes that.
- Category 5 is diagnostic. If `LevelTicks` and `LevelChunkTicks` disagree at capture, fail closed rather than choosing one. `NativeScheduledTickBoundary` checks both registered container identities and the next-due index against each native queue head, and requires the transient dispatch collections to be empty before `ChunkSnapshotCapture` writes a root. A pending native NBT list is not part of the due index; the queue capture still reads it explicitly. This is read-only and does not establish the tick tail or global tick eligibility.

## Native source capture entry point

`NativeTailCapture` listens to Fabric's `END_LEVEL_TICK` in the common entry point. It only handles explicitly armed one-shot requests. The caller supplies the exact loaded level and chunk, expected native game time, entity set, RNG partitions and a server-thread eligibility check. Only the next callback for that exact level can consume the request. Chunk replacement, a different game time or a retired attempt declines without delivering bytes or retrying. Cancellation removes the exact pending request; level unload removes any request for that level. The output callback, if any, runs synchronously at the event, after eligibility is checked again.

This event is a native `ServerLevel.tick` boundary, not independent proof that an unfrozen simulation tick advanced. The caller must still ensure the correct attempt, independently complete entity and RNG inputs, and exclude relevant dispatcher and border work. The source light read can decline during shared reconciliation and publication even if the worker is processing a different column. A decline is a tail that cannot be read, not a failed capture: `PublishedLightGate.Busy` is the one retryable refusal, it is answered as a wait by every caller that can wait (the deferred verification, the hand-back, the sender's budget and the install gametest all read again at a later tail), and it is never turned into a verdict on the chunk. A caller that cannot wait reads without the light instead: `captureAtTickTailWithoutPublishedLight` produces a root with no light section, which the install tail compares with `matchesAsInstalled` - that comparison skips the light and the light-correct flag - and the light stays the deferred verification's question. The produce tail is the other caller that cannot wait: it captures the same root every tracked tick, so `ResidentChunkSourceTrack` compares two light-less captures, and the delta replay it feeds captures without the light too, decodes through `decodeRootWithoutPublishedLight`, stages through `SnapshotEnvelopeBatch.stageWithoutPublishedLight` and hashes the light-less result for the change's complete-result digest. Those bytes are not a snapshot: they cannot be installed as one, and no unit of them is validated against a light section it does not carry. The hook does not establish ownership, pause, or atomic snapshot/delta start. No production caller arms a request yet. The low-level `ChunkSnapshotCapture` still requires its direct caller to supply the real tail and the other invariants.

## Native scheduler and dispatcher eligibility

`NativeSchedulerEligibility.inspect` reads the pinned 26.3 scheduled-dispatch conditions for an exact resident `LevelChunk` on its server thread. The non-loading resident lookup updates the native profiler counter and can update the native chunk lookup cache, but it does not write simulation state. The observation uses the level's normal-tick and non-debug checks and the same `ServerLevel.isPositionTickingWithEntitiesLoaded` predicate passed to both `LevelTicks` instances. This only answers whether that native scheduler currently considers the resident chunk eligible. Due time, each scheduler's own dispatch budget and future eligibility can change the actual outcome. The check runs only on request. It does not check for an empty queue, establish a completed tail or reject work arriving before the next boundary.

There is no supported exclusive scoped pause for this path. In 26.3, `ChunkTaskDispatcher` can pop a keyed batch and submit it to its executor before that batch executes. `hasWork()` checks the dispatcher's queue and priority queue, not the submitted batch. The threaded light engine then buffers native pre/post callbacks without a column key in the buffered entries, and a shared light update runs between those phases. The light publication gate protects storage readback, not callback intake or execution. A column key alone does not establish that lighting or neighbor work cannot reach the target from elsewhere. These paths cannot be certified idle or disjoint by polling the queue, looking at storage, or checking live scheduler eligibility.

Vanilla scheduled dispatch runs against the level's game time. Making the target ineligible for dispatch would still allow new rows to be scheduled and would leave due rows behind as shared game time advanced. It would not stop block events, neighbor updates, entity work, block-entity ticks or per-chunk random, weather and spawning paths, each of which has its own entry point. Until the runtime closes these paths and proves the exact logical continuation, treat native singleton pause eligibility as unsupported: no live hold, no final-stop acknowledgement and no tick grant. Do not drop work to force a quiet tail or use a whole-level freeze to claim a scoped pause.

Manual runtime checks for `inspect` (all are point-in-time observations, not hold tests). Two rows are asserted by a game test, `NativeSchedulerEligibilityGameTest`: an inspection from another thread, and an eligible resident chunk inspected on the server thread. They stay in the table because they are the same observation, and they are no longer manual:

| Fixture condition at inspection | Expected result |
|---|---|
| Exact resident chunk on its server thread, normal non-debug level, block-ticking holder and loaded entities | `ELIGIBLE_FOR_SCHEDULED_DISPATCH`, whether or not a row is pending. Asserted by a game test. |
| Detached, replaced, or wrong-level chunk object on the server thread | `NOT_RESIDENT`, without loading a chunk. |
| Exact resident chunk on its server thread, but outside native block-ticking range or with entities not yet loaded | `CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED`. |
| Exact resident chunk on its server thread, debug world or frozen with no step running | `LEVEL_NOT_RUNNING_SCHEDULED_TICKS`. |
| Inspection from another thread | `WRONG_THREAD`, before looking up the resident chunk. Asserted by a game test. |

## `random` compound

### Verified native shape

- `Level.random` is a single, world-global `LegacyRandomSource` created by `RandomSource.create()`. It is not persisted, and `LevelChunk` has no RNG field.
- `Entity.random` is a separate `LegacyRandomSource`, also not part of entity saved NBT.
- `LegacyRandomSource` holds an `AtomicLong seed` and a `MarsagliaPolarGaussian gaussianSource`. `SingleThreadedRandomSource` holds the same values in plain `long` and object fields, but its `gaussianSource` is allocated lazily on the first `nextGaussian` call. A null source captures as `have_next_next_gaussian=0` with `next_next_gaussian=0.0`; restore allocates the Gaussian object before writing those fields.
- `MarsagliaPolarGaussian` holds `nextNextGaussian` (double) and `haveNextNextGaussian` (boolean).
- `LegacyRandomSource.setSeed(s)` writes `(currentSeed ^ 25214903917) & 281474976710655` and calls `gaussianSource.reset()`. `reset()` clears only `haveNextNextGaussian`; it leaves `nextNextGaussian` unchanged.
- Therefore neither public `setSeed` nor `reset` can restore exact state. Restore must write the raw seed and both Gaussian fields.

### Partition model

**Decided.** Each simulated chunk gets its own RNG partition keyed by `(dimension, chunk_x, chunk_z)`.

- The partition is created once from server-provided seed and position state, then evolves.
- The seed comes from a random source the server owns and keeps separate from the level's own: drawing from `Level.random` would shift vanilla's sequence for every other consumer, and deriving it from the world seed would tell a client something about the world it must not learn.
- The real server owns the partition for a chunk it captures (`ServerChunkRandoms`): created from a seed the server supplies, dropped when the chunk unloads, when the session ends and when ownership returns. A child persists the partitions of the chunks it holds beside the world it saves and adopts them when a later session starts against that world: a region file cannot carry a partition, so without that store a chunk that survived a stop could be found and never hashed. It does not yet route the real server's own `Level.random` draws into that partition, so a partition the server holds does not evolve while the real server ticks the chunk; that routing is a later piece. Random-tick and precipitation positions advance the independent per-chunk copy of vanilla’s `Level.randValue` recurrence with 32-bit overflow. Its evolving state is the `random` compound in that chunk's root. The simulator dimension keeps one live partition per owned chunk. Install from the validated state, select the partition from the block position for scheduled draws and the ticked chunk for position draws, and capture both streams before releasing ownership. A missing partition fails closed. For a multi-chunk transfer unit, capture every partition before removal and reconstruct every partition before installation.
- Chunk-scoped draws that vanilla makes through `Level.random` (scheduled block ticks, random block and fluid ticks, and precipitation-driven block changes) are routed to the partition by the adapter. This is the "explicit partition and transfer contract" allowed by [handover](handover.md#snapshots-and-transfer-state).
- The world-global `Level.random` stays server-owned shared state for draws that are not chunk-scoped. Those draws are not part of a chunk snapshot and are accessed through ordered owner inputs/results. The real server also owns thunder draws and publishes the resulting lightning and entity effects in order.
- Entity RNG is per entity and travels in that entity's overlay, not in the chunk partition.
- This is a deliberate behaviour change from vanilla's single global sequence. If a chunk-scoped draw cannot be routed to its partition, or a non-chunk-scoped draw is claimed by a chunk, the affected chunk is ineligible for offloading (fail closed); it is not approximated.

### Narrow native routing

The pinned 26.3 `ServerLevel.tickBlock` call supplies the exact installed partition's draws, and nothing else, for one caller-dispatched scheduled frosted-ice tick. `NativeScheduledRandom.dispatch` requires the server thread, the exact loaded native chunk, that chunk's registered native block tick container, a non-border block position and an installed partition for the chunk. Under the native light-publication gate it then requires the block to still be the certified type, no pending entry at that position, light that rules out melting, and a sub-tick counter that can still take one reschedule. The vanilla method then runs and schedules its own next tick. After the call, exactly one sub-tick order must have been consumed and the next entry must be present.

The mixin pins only the RNG argument of that call. No other read of `Level.random` is redirected, and a refused dispatch never falls back to a global draw. A callback with no claim keeps its original vanilla source. A native exception after dispatch starts is not a rollback.

This is one route, not general eligibility to offload a chunk, and no production caller dispatches it yet. Random block and fluid ticks, position draws, precipitation, thunder, entity RNG and any opaque mod callback are not authorized by this route; their own partition mapping or server-owned inputs remain required. Frosted ice is the only certified type because it draws from the supplied source and reads only in-chunk state at an interior position.

### Exact encoding

`random` is one compound:

| Field | Type | Meaning |
|---|---|---|
| `kind` | String | `legacy` or `single_threaded`. Any other value fails closed. |
| `seed` | Long | Raw internal 48-bit seed, right-justified, no XOR and no mask change. A chunk partition rejects values outside the unsigned 48-bit range. |
| `have_next_next_gaussian` | Byte | `0` or `1`. Any other value fails closed. |
| `next_next_gaussian` | Double | Raw IEEE-754 bits, always emitted, even when the flag is `0`. |
| `position_state` | Int | Raw position stream state. Required in the chunk root and omitted in entity RNG overlays. |

`ThreadSafeLegacyRandomSource` has the same shape as `legacy`; if it is ever encountered, map it to `legacy`. V1 does not otherwise produce it.

### Capture and restore

Capture, in order:

1. Read the raw seed directly from `AtomicLong.get()` or the plain `long` field.
2. Read `gaussianSource.nextNextGaussian` and `gaussianSource.haveNextNextGaussian`.
3. Emit the compound with the fields above.

Restore, in order:

1. Write the raw seed directly. Never call `setSeed`.
2. Write `nextNextGaussian` and `haveNextNextGaussian` directly. Never call `reset`.
3. Run a self-check: draw the next eight `nextInt` and one `nextGaussian` and compare against the captured continuation vector in debug builds.

The Gaussian object's back-reference to its source is not captured; it is the same object.

### Tests

**Proposed.** Add golden-vector tests in shared code per [testing](testing.md):

- Seeds `0`, `1`, `-1`, `25214903917`, `281474976710655` and one random seed.
- For each seed, record the first 64 `nextInt`, `nextDouble`, `nextFloat` and `nextLong` values.
- Capture after an odd number of `nextGaussian` calls so `have_next_next_gaussian` is `1`, restore, and assert the continuation is byte-identical to the uninterrupted stream. Also cover the `0` case.
- Assert `next_next_gaussian` bits survive signed zero and NaN payloads in a synthetic direct-field test.
- Distribution continuity: over a large restored stream, assert the sample mean and variance are within a fixed tolerance of the uninterrupted stream's, and that the exact sequence matches. The exact match is the real contract; the statistical check guards against a silently wrong restore.

## `subTickCount`

**Verified.** `Level.subTickCount` is a private `long`, read and incremented only by `nextSubTickCount()`. It is not written to world data and has no vanilla caller that persists it. `WorldGenRegion` has a separate `AtomicLong` counter used during generation; that one is excluded.

Before installation, `SnapshotAdapter` can preflight the supplied envelopes against an independently established `TransferUnit` (dimension and exact member coordinates). A missing member, an extra member or a member from another dimension fails before installation. This is identity validation, not border discovery, complete-state validation or an ownership grant. `SnapshotEnvelopeBatch` takes the raw member list before it loses duplicate coordinates in a map. It stages private root copies, then runs the same envelope checks against that independent unit. The tick, version and generation remain per-chunk metadata; this does not establish their freshness or prove that an attempt is current. No sync or handover flow calls this staging primitive yet. Callers must bound and exclusively hold decoded inputs during staging, then validate sections and current attempt before installing anything.

**Proposed.** Capture it as `extra.sub_tick_count` (Long) at the boundary. Because it is level-global, every chunk in one transfer unit must carry the same value; a mismatch fails closed. On restore, set the destination counter to `max(current, captured)` before restoring scheduled ticks, so newly created `subTickOrder` values cannot collide with restored ones. Decline an exhausted counter (`Long.MAX_VALUE`) before it can wrap on the next tick. `WorldGenRegion` state is never captured.

## `extra.block_events`

### Verified native shape

- `ServerLevel.blockEvents` is an `ObjectLinkedOpenHashSet<BlockEventData>`: insertion order, deduplicated by record equality.
- `ServerLevel.blockEventsToReschedule` is a `List<BlockEventData>`.
- `runBlockEvents` clears the reschedule list, drains `blockEvents`, requeues events whose chunk is not ticking, then re-adds the reschedule list. It runs after `chunkSource.tick` and before `tickBlockEntities`.
- `BlockEventData` is a record of `pos`, `block`, `paramA`, `paramB`.

### Boundary contract

**Proposed.**

- At the completed boundary, `blockEvents` may be non-empty and `blockEventsToReschedule` must be empty.
- A non-empty `blockEvents` is normal: events raised during block-entity or entity ticking are processed on the next tick, and events for non-ticking chunks are requeued.
- Vanilla clears `blockEventsToReschedule` at the start of `runBlockEvents`, but leaves its entries after re-adding them to `blockEvents`. A real completed tail can therefore still have a non-empty reschedule list when a chunk was not ticking. This slice refuses capture or restore at such a tail; it does not clear or ignore the list.

### Encoding and restore

Emit `extra.block_events` as a list of compounds `{x: Int, y: Int, z: Int, block: String, param_a: Int, param_b: Int}`.

- Capture only events whose position is in the transfer unit, in `blockEvents` iteration order.
- A level that is not a `ServerLevel` has no boundary queue, so capture emits an empty list.
- `BlockEventCapture.replaceAtPausedTickTail` uses a staged exact-unit envelope at the caller-owned paused tail on the server thread. This slice requires a resident singleton in the same dimension and at the same completed logical tick. It decodes the exact fields and registry keys, checks the reschedule list is empty, and rejects out-of-chunk and repeated identical input rows before effects. Distinct parameter pairs at one position remain distinct.
- Replace only that chunk’s events in `blockEvents` in captured order. Other chunks’ events retain their relative order. On a runtime error, attempt to restore the exact original native queue order, and keep the pause through failure. `isHandlingTick()` becoming false does not prove that the level has finished entity ticking or that the caller owns the pause. The caller establishes the real completed tail and current attempt independently. The primitive installs no other state. The general install calls it after the scheduled queues and before its recapture, and a refused replacement refuses the install.
- An empty list is valid and is the common case.
- Cross-chunk ordering is not preserved by this field. The existing [sync ordering](sync.md) and whole-set rules decide which unit runs first.

## `extra` chunk metadata

**Proposed.** Besides `block_events` and `sub_tick_count`, `extra` carries the remaining chunk state required by [rejoin](rejoin.md#canonical-chunk-hash-format-1):

| Key | Type | Native source | Rule |
|---|---|---|---|
| `chunk_status` | String | `ChunkAccess.getPersistedStatus()` | Chunk-status registry key. At a completed boundary it is `minecraft:full`; any other value fails closed. |
| `inhabited_time` | Long | `ChunkAccess.getInhabitedTime()` | Required. Restored before the first tick. |
| `light_correct` | Boolean (Byte 1/0) | `ChunkAccess.isLightCorrect()` | Required. Restored after light install. |
| `biomes` | List | `LevelChunkSection.getBiomes()` | One compound `{y: Int, palette: List<String>, data: IntArray}` per section, sorted by `y`. |
| `light` | List | `LevelLightEngine` block and sky layer data | One compound `{y: Int, layer: String, data: ByteArray}` per non-null `DataLayer`, sorted by `(y, layer)`. |
| `heightmaps` | List | `ChunkAccess.getHeightmaps()` | One compound `{type: String, data: LongArray}` per present heightmap, sorted by `type`. |

- `biomes[].palette`: biome registry keys, sorted by unsigned UTF-8 bytes. `data`: 64 palette indexes in `(y, z, x)` quart order (`x`, `y`, `z` in `0..3`), remapped to that sorted palette. A biome holder without a registry key fails closed.
- `light[].layer` is `block` or `sky`. `data` is the `DataLayer`'s packed 2048-byte nibble array. Use the light engine’s section range, including its boundary padding. A null native layer is omitted and stays unloaded on the destination. Capture reads published native storage, not the public queue-aware getter. A target queued row or a publication change during the read declines the snapshot. On a threaded server engine, capture tries the adapter gate without waiting for the worker. The worker holds that gate across both native layer passes, from reconciliation through visible-map publication. Reconciliation drops queued entries without the storage monitor; reading between that removal and the map swap would also report stale data. A busy gate declines capture even if an unrelated column is being reconciled. Queued rows for other columns are supported when the gate is available. The caller still excludes relevant dispatcher and border work. The gate does not cover dispatch callbacks before or after publication, and is not a dispatcher drain.
- `heightmaps[].type` is the `Heightmap.Types` serialization key; `data` is `Heightmap.getRawData()`.
- `carverBiomeSettings`, `skyLightSources` and `gameEventListenerRegistrySections` are transient and rebuilt on install; they are not captured.
- A non-empty `UpgradeData` or non-null `BlendingData` fails closed in V1; neither has a declared mapping.

`ChunkSectionRestore.stage` combines the staged block palettes with the captured `extra.biomes` to construct detached native `LevelChunkSection` objects. The caller supplies the independently expected destination height and registered biome holders from that destination's registry. There must be one biome row per section at its absolute bottom Y, with all 64 quart cells, a strictly ordered palette of distinct full IDs and only valid indexes. Unknown or unused IDs, missing rows, and malformed data decline instead of substituting a biome. The native section constructor computes its block/fluid counters. This builds sections only; it does not install them or restore the other `extra` state, block entities or entities.

Biomes reach the destination only through that staging: an install writes the snapshot's biome cells as part of replacing the chunk's sections, and there is no separate biome-only restore. A primitive that rewrote the cells of a live chunk on its own would write them a second time after the terrain stage already had, so the adapter does not carry one.

`ChunkLightRestore.stage` validates `extra.light` and builds detached native `DataLayer`s for the present rows. It uses the destination engine's padded section range and supported layers, rejects wrong sizes, unaligned Y values, duplicates and out-of-order rows, and copies the packed bytes without interpreting missing rows as zero-filled. It does not queue any layer or set `light_correct`; installation is separate.

`ResidentChunkLightBoundary.restoreFlagAtPausedTickTail` restores only `light_correct`, and only if the resident light engine already publishes the same complete layer inventory and packed nibble data. It rejects any pending storage row for the padded target column. The public layer getter can return a queued override, so the check reads the pinned published map separately and refuses a publication change during verification. The caller independently holds the current attempt, actual completed tail and an exclusive terrain and lighting boundary, including no relevant earlier or in-flight work in the light dispatcher, and no overlapping reconciliation of the shared light storage queues for any column, since that drops queued entries without holding the storage monitor and can hide a queued target row from this check; queued entries for other columns that nothing is reconciling are allowed. The storage check is not a task-queue drain or proof of that exclusion. No layer is queued or changed, no light propagation is requested, and there is no production caller or tick grant.

`ChunkHeightmapRestore.stage` validates `extra.heightmaps` and copies each present map into detached native packed storage. The destination build height determines the number of bits per column, and every packed value must be a valid relative height. Only known distinct vanilla keys in canonical order are accepted; absent maps are not primed. Installing the maps or checking them against the staged blocks is separate.

`ResidentChunkMetadataRestore.replaceAtPausedTickTail` installs the packed heightmaps and inhabited time of a paused, aligned resident singleton without replacing the chunk or its map objects. The caller must independently establish matching blocks, current attempt, owned pause and actual completed tail. The primitive requires an exact native map inventory and matching packed lengths, so it cannot create, remove or prime a heightmap. It checks the result and attempts to restore the original words and time on a runtime failure. It marks changed metadata unsaved; dirty state may remain on failure. No terrain, light, light flags, or other simulation state is installed, and there is no production caller.

`ChunkTerrainRestore.stage` composes a decoded root into an unregistered native `LevelChunk` shell for a caller-established completed tick tail. It restores sections, packed heightmaps, inhabited time and the chunk's detached native scheduled tick queues. Full-chunk default heightmaps must be present, because vanilla's constructor would otherwise supply empty maps; optional maps are included only when captured. Block entities and light layers are both staged and returned separately; no level binding, light queueing, marking light correct, loading the chunk or registering ticks occurs. Entity relationships, block events, shared counters and RNG still require their own restore boundary.

## Neighbor updates

**Decided.** The invariant is that `CollectingNeighborUpdater` is empty at the completed boundary: `stack` and `addedThisLayer` are empty and `count` is zero. On 26.3 that cannot fail: `addAndRun` pushes a cascade and drains it inside the same tick, and `count` returns to zero as the outermost cascade unwinds, so the collections hold state only while a cascade runs and never across a tick boundary. The game test asserts the property anyway, as a canary: a vanilla version that left the queue populated across a tick would fail it, and that is the signal to define an encoding.

Capture reads the queue and refuses a root when it is not empty. `ChunkSnapshotCapture.captureAtTickTail` calls `NeighborUpdateBoundary.requireEmpty` before it writes any section, so a version that left updates queued across a boundary declines the unit instead of publishing state that dropped them. The refusal is that unit's decline, not a failed tick: `ServerChunkCaptures` answers it as a declined capture with nothing read, so the tick's budget is given back, and `NativeTailCapture` logs it as a declined tail with the counts, both at debug. Nothing is captured from the queue, V1 defines no encoding for it, and the decline is terminal for the unit. The read is three field reads once per capture, not per tick. It is not a pause and does not prove the tail is quiet.

Accessor category 8 therefore has a production accessor, declared and verified at startup like every other site. The game test asserts the property at the real tail and that a live capture passes the same read.

## Entities and AI

### Persisted vs transient

**Verified.** Entity and living-entity saved NBT already covers position, rotation, motion, health, inventory, effects and serializable brain memories (`Brain.pack` / `Brain.Packed`). It does not cover everything.

**Proposed.** Split every entity into:

- persisted NBT, captured through the normal save path; and
- a declared transient overlay, captured by the adapter.

Living-entity `attributes` are an ID-keyed vanilla map encoded as a list. Write the set the entity type declares, not the instances the entity happens to have materialized: each declared attribute with this entity's own base, or the type's default when it has no instance, and with that attribute's own permanent modifiers in the order the map holds them. Sort that list by the full attribute ID and reject duplicates; a row for an attribute the type does not declare is not written, because the restore drops it and the recapture could never write it back. The set is canonical, the modifier order inside a row is not: round-tripping a live piglin can change the map iteration order without changing its attributes, and two copies that added the same modifiers in different orders still differ. That is the accepted risk, and it is why the rule is stated about the set rather than about the bytes of a row.

Vanilla writes the attribute rows from the instances that exist, and a row appears the first time something reads that attribute, so the vanilla map describes what the entity has done rather than what it is. Two copies of one zombie then serialize apart because one of them has ticked (run 53124710495 refused a chunk for `attributes[minecraft:movement_speed] expected=absent captured={base:0.23}`, the type's own default). Reading the effective set must not create an instance either: `AttributeMap.getInstance` does, and a capture that used it would change the entity it was capturing.

The restore path also reapplies the validated vanilla `Rotation` floats after vanilla load, which otherwise reduces the saved yaw modulo 360. This preserves raw yaw (for example 360 rather than 0) without storing it twice.

Only fields proven absent from saved NBT go in the overlay. Prove it with a save/load round-trip test per class, not by inspection alone. The overlay is part of the entity's `data`, so it is hashed and transferred with the entity.

Replace nested vanilla `Passengers` data with optional `passengers` (an ordered List of UUID ByteArrays) and `vehicle` (a UUID ByteArray for a rider). Use the same 16-byte, big-endian UUID representation as the entity envelope. Each rider’s saved `Pos` is its own position. Mob data uses the same optional UUID representation for `target`. Resolve it against staged or available destination entities before applying the overlay. A missing referenced target declines the install when the snapshot could have carried it: a member of the same unit, which this restore staged, or an entity the destination holds and this install is about to remove. A target the snapshot could not carry - an entity outside the unit, or a player the destination does not hold - is not a target of this snapshot: the member is restored without that reference and the log names the identity, because the mob's own AI re-acquires one and declining there made any unit that held a mob chasing something across its edge uncommittable (run 53213974524, chunk 6,-5).

`SnapshotEntityGraph.stage` checks the closed non-player mount subset of an exact-unit envelope batch before native entity construction. It verifies strict UUID row order, uniqueness across roots, agreement with the vanilla saved UUID, and reciprocal acyclic mount links with no duplicate rider claims. All members of each captured mount group must be in the same root; the graph preserves that assignment and the original passenger order without using a rider's physical chunk as its ownership key. Player rows and dangling mount references decline at this boundary. Support for external player relationships, leash groups, destination type and UUID checks, full native and AI state, and live installation remains separate. This is not an eligibility check or a proof of the captured lead's position or the complete entity set.

`SnapshotArmorStandRestore.stage` loads one captured, unmounted vanilla armor stand from that graph on the destination server thread outside level handling. It checks the expected dimension, member UUID, root chunk, and standalone position, applies vanilla loading and the pinned entity overlay, then requires a byte-exact canonical re-save. It rejects the load-only `Team` field before calling vanilla, so it cannot change destination scoreboard membership. Any reported load problem or changed data declines. The object carries a destination level reference but is not registered. It does not resolve other native types, mounted entities or AI, prove the completed tick tail, adjudicate live UUID conflicts, or install the object.

In mob data, `brain_overlay` contains `active_activities` (List of namespaced activity identifiers in ascending order), `last_schedule_update` (Long), and `sensors` (Compound keyed by namespaced sensor identifier). Each sensor entry contains one Long, `time_to_tick`. The sensor keys must exactly match the destination brain's configured sensors. Restore the countdowns and active set onto the vanilla-loaded brain. Serializable brain memories still round-trip through vanilla saved NBT. Vanilla drops live memories without a codec, including attack cooldown. V1 stores populated `attack_cooling_down` and `cant_reach_walk_target_since` slots under those keys in `brain_overlay`. Each compound contains `value` (Boolean Byte for cooldown, Long for the timestamp) and `ttl` (Long ticks remaining, or Long.MAX_VALUE for a non-expiring slot). For block-position trackers, `look_target` and `walk_target` use the same `value` and `ttl` envelope. Their `value` is a compound containing exact Double coordinates `x`, `y`, and `z`. A walk value also contains Float `speed` and Int `close_enough_dist`. An entity-backed tracker replaces the three coordinates with `entity` (UUID ByteArray) and the Boolean Bytes `track_eye_height` and `target_eye_height`. The `attack_target` slot uses a living entity's UUID ByteArray as its value. Resolve those UUIDs before applying any overlay. Other tracker classes decline until mapped. The optional `path` memory uses the same envelope. Its value contains ordered `nodes` (List of compounds with `pos` as a three-element IntArray, `type` as a namespaced lower-case PathType name, and `cost_malus` as Float), `target` (three-element IntArray), `next_node_index` (Int), and `reached` (Boolean Byte). If vanilla's cached target distance differs from the distance derived from the current nodes, capture declines. Search and debug state are outside this path representation. A uniquely registered vanilla `MoveToTargetSink` adds `move_to_target_sink` with `running` and `uses_brain_path` (Boolean Bytes), `end_timestamp` (Long), `remaining_cooldown` (Int), `speed_modifier` (Float), and optional `last_target_pos` (three-element IntArray). Its path must be null or share the brain's `path` memory. Restore that reference and the behavior state without invoking the start callback. Direct registrations of running `DoNothing`, `AnimalPanic`, `CountDownCooldownTicks`, `VillagerPanicTrigger`, `GoToPotentialJobSite`, `Swim`, and `LookAtTargetSink` are recorded in the optional `timed_behaviors` List. Each entry contains the Int `priority`, namespaced String `activity`, zero-based Int `index` in the vanilla registration set, binary String `class`, and Long `end_timestamp`. Entries are sorted by priority, activity, and index. Restore verifies the registration and applies the running status and end timestamp without starting the behavior. Direct vanilla `GateBehavior` and `RunOne` registrations use the same registration key, replacing `end_timestamp` with a `gate` compound. A site 10 constructor hook records the initial child order. The payload preserves the current child order as an IntArray permutation, scheduler RNG as a native RNG compound, running status as a Boolean Byte, and `children` in original order. Each child records its class and Int weight, with a nested gate or Long deadline when applicable. Site 10 also retains the live cooldown holder used by `StrollAroundPoi` and `StrollToPoi`. Their direct or nested entries carry a required `poi_stroll` compound containing String `kind` (`stroll_around_poi` or `stroll_to_poi`), Boolean Byte `running`, and Long `cooldown`, even when stopped. Site 10 hooks attach stable factory identities to the one-shots returned by `InteractWith`, `BabyFollowAdult`, `RandomStroll`, `SetWalkTargetFromLookTarget`, and `SetEntityLookTarget`. The `one_shot` compound stores String `kind` (`interact_with`, `baby_follow_adult`, `random_stroll`, `walk_from_look_target`, or `entity_look_target`) and Boolean Byte `running`. `SleepInBed`, `WorkAtPoi`, `WorkAtComposter`, and `VillagerMakeLove` always emit `persistent_timer`, with Boolean Byte `running` and Long `end_timestamp` and `timer`. The latter preserves the sleep retry time, last work-site check, or birth timestamp. `AnimalMakeLove` uses that envelope for its spawn deadline. `ArmadilloBallUp` uses it for the peek countdown and includes Boolean Byte `danger_was_around`. `ArmadilloPanic`, `FollowTemptation`, and `RandomLookAround` use the shared status and deadline mapping. The pinned armadillo movement-sink subclass uses the same overlay as `MoveToTargetSink`. The breeding partner uses the entity-memory UUID encoding and must resolve to an ageable mob. The `TriggerGate` factory retains its separate shuffle list through a site 10 return hook and uses a `trigger_gate` compound with the same ordering, RNG and child fields. `SetEntityLookTargetSometimes` uses kind `look_target_ticker` and also stores Int `ticks_until_next_start` from its live ticker. A gate child this build has no mapping for is skipped while it is not running: its entry records the class and the Int weight and no state, restore leaves the destination's own instance as its brain built it, and the recapture reads that same entry back. A running unmapped child declines, because its state exists and cannot be carried, and a destination that ran it on invented state would be a different world. The snapshot can also contain a stopped gate because its shuffled order and random stream still affect future starts. Other running behaviors decline until mapped. The optional `entity_memories` compound carries declared entity-valued memory modules without vanilla codecs. Its keys are namespaced memory-module identifiers. Each value has the same `ttl` envelope and a `value` containing a UUID ByteArray or a List of UUID ByteArrays in native list order. Player-typed slots require player references. The wanted-item slot requires an item entity reference. Unknown modules, malformed values and unresolved entities decline restore. The optional `visible_mobs` memory preserves the nearby UUID ByteArray list in native order and a cache List containing `uuid` and Boolean Byte `visible` only for evaluated entries, in nearby list order. Site 10’s common visibility mixin retains the existing map when vanilla constructs its predicate. Restore seeds that map on a new vanilla visibility memory bound to the destination level and owner. The piglin sensor count slots `visible_adult_hoglin_count` and `visible_adult_piglin_count` use the same envelope with a nonnegative Int value. A present zero is distinct from an omitted slot. An omitted slot is empty. A populated memory without a vanilla codec or declared mapping declines capture. The piglin's nearby and visible adult-piglin lists use ordered `AbstractPiglin` UUIDs. The visible nemesis and huntable or baby hoglin slots use single UUIDs resolving to `Mob` or `Hoglin`, respectively. `nearest_repellent` is a `value`/`ttl` record with three IntArray coordinates. Villager `secondary_job_site` stores the native ordered list of job positions in its `value`/`ttl` record. Each position contains the namespaced `dimension` and an IntArray `position` with three block coordinates.

The V1 `piglin_conditional_walk` one-shot uses the same `one_shot` envelope. A site 10 hook at the piglin idle-movement factory marks only its conditional walk action, shared by idle and avoid. Vanilla calls the wrapped action as a trigger, so there is no separate child running state; the action stores its result in brain memories. The pinned `walk_from_block_memory`, `village_random_stroll`, `socialize_at_bell`, `inside_brownian_walk` and `go_to_closest_village` factories also use that envelope. Site 10 retains the `stroll_to_poi_list` cooldown and the home-search factory's actual timestamp and recent-home map. The latter uses `home_search` with a `cooldown` Long for the timestamp and `recent_homes`, a LongArray of packed block-position and expiration pairs sorted by signed position key, even when stopped. Duplicate or out-of-order positions decline before the map changes. `JumpOnBed`, `TradeWithVillager`, `HarvestFarmland` and `UseBonemeal` always emit `persistent_timer` with `running`, `end_timestamp` and a `villager` compound. `JumpOnBed` stores `target_bed`, `reach_time`, `jumps` and `jump_cooldown`; trading stores `items` as sorted item identifiers; harvest stores `target`, `next_start`, `time_worked` and the original ordered `candidates`; bonemeal stores `crop`, `next_work`, `last_session` and `time_worked`. Positions are IntArrays of three coordinates, or empty when the target is absent. Counters are Ints, while `next_start`, `next_work` and `last_session` are Longs. Restore resolves every item and validates each value before changing the behavior. Each villager also stores `last_gossip_time` as a required Long in its entity data. The site 7 accessor preserves vanilla's 1,200-tick gossip cooldown; the saved `LastGossipDecay` is separate. Restore validates the timestamp before mutating the entity. Site 10 also binds the native `AcquirePoi` clock and retry-cache boundary. Its job, home and meeting factories use `poi_stroll` kinds `acquire_poi_job`, `acquire_poi_home`, and `acquire_poi_meeting`; `cooldown` is the next scheduled search tick. Capture and restore decline while the POI retry map is nonempty, since its retries retain a level RNG reference whose authority is not yet transferable. No retry is silently dropped.

The `interact_with_door` one-shot stores the native Int `remaining_cooldown` and `last_checked_node` as a three-coordinate IntArray (empty if none), even while stopped. The cached node is compared by coordinate equality. A populated `DOORS_TO_CLOSE` memory remains server-owned and declines capture. Stopped `GiveGiftToHero` entries preserve the `gift_cooldown` Int under the `persistent_timer.villager` compound. Running gifts still decline. The `set_hidden_state` one-shot preserves its native Int `ticks_hidden`, including when a bell cycle was interrupted and the associated memories are absent. Active `HIDING_PLACE` and `HEARD_BELL_TIME` memories remain server-owned and decline capture.

Piglin `CrossbowAttack` may be omitted only when stopped and `UNCHARGED`: its phase can survive stop, and the stored delay is overwritten on the next charge before it can be read. Other phases and running crossbow attacks decline capture and restore. Baby piglins and piglins in `RIDE` are server-owned: the baby mount ticker and ride-specific nested shuffle are not transferred.

Store the navigation speed as `navigation.speed_modifier` (Double) in mob data. A navigation path is either a standalone `navigation.path` compound in the path format above or `navigation.uses_brain_path` (Boolean Byte, true). The latter binds navigation to the very same decoded object as the brain memory. The required `navigation.runtime` compound preserves Int `tick`, `last_stuck_check` and `reach_range`; Long `timeout_timer`, `last_timeout_check` and `time_last_recompute`; Double `timeout_limit`; Float `max_distance_to_waypoint`, `required_path_length` and `max_visited_nodes_multiplier`; and Boolean Byte `has_delayed_recomputation` and `is_stuck`. `last_stuck_check_pos` is a three-Double List in x, y, z order. `timeout_cached_node` and optional `target_pos` are three-element IntArrays in x, y, z order. Ground navigation also requires Boolean Byte `avoid_sun` and `can_path_to_targets_below_surface`. Wall-climber navigation adds optional `wall_climb_target` in the same IntArray format.

Mob data includes a required `sensing` compound with two UUID ByteArray lists, `seen` and `unseen`, each sorted by unsigned UUID. Capture omits cached local IDs that no longer resolve, and restore omits UUIDs unavailable at the destination. A UUID may occur at most once across both lists. Restore maps the UUIDs to destination-local IDs before replacing either cache.

Known overlay members, pending the round-trip proof:

| Owner | Transient fields |
|---|---|
| `Entity` | `random`, `tickCount`, `xRotO`, `yRotO`, `moveDist`, `horizontalCollision`, `verticalCollision`, `verticalCollisionBelow`, `minorHorizontalCollision`, `firstTick` |
| `Mob` | `target`, goal/target selector running and locked state |
| `PathNavigation` | `path`, `speedModifier`, `tick`, `lastStuckCheck`, `lastStuckCheckPos`, timeout fields, `maxDistanceToWaypoint`, `hasDelayedRecomputation`, `timeLastRecompute`, `targetPos`, `reachRange`, `isStuck`, `requiredPathLength` |
| `Brain` | `activeActivities`, `lastScheduleUpdate` (serializable memories are already in NBT) |
| `Sensor` | `timeToTick` |
| `Sensing` | `seen`, `unseen` |

`Entity` saved NBT already covers `OnGround`, `PortalCooldown` and `invulnerable_time`, so the overlay omits them. The pinned artifact has no `walkDist` field; `moveDist` is the distance counter.

Armadillo snapshots include required Long `armadillo_state_ticks` for the age of the current curl state. Vanilla saves the state itself and the scute timer, and the snapshot overlay supplies the elapsed state ticks.

Raid lifecycle and raid-dependent villager behavior stay authoritative on the real server in V1. Capture and restore decline a villager at a raid that has not stopped. No raid state is copied into a chunk snapshot. Baby villagers stay server-owned in V1 until their simultaneous movement sinks and `NearestBedSensor` cache can be restored and proven. The `JumpOnBed` registration exists within supported adult gates, where vanilla does not start it; its snapshot mapping does not establish baby support.

### V1 mob coverage

**Decided.** All vanilla `Mob` subclasses are supported through the generic goal, navigation, brain and sensor machinery. The thirteen entities below are the regression set: one per AI mechanism, tested end to end.

| Mechanism | Tested entity |
|---|---|
| Ground goal AI, passive | `minecraft:cow` |
| Ground goal AI with world interaction | `minecraft:sheep` |
| Melee target AI | `minecraft:zombie` |
| Ranged target AI | `minecraft:skeleton` |
| Target without a navigation path | `minecraft:creeper` |
| Village defender, no brain | `minecraft:iron_golem` |
| Tamable, entity references | `minecraft:wolf` |
| Brain, schedule and sensing | `minecraft:villager` |
| Second brain variant, nether | `minecraft:piglin` |
| Flying navigation | `minecraft:parrot` |
| Water navigation | `minecraft:cod` |
| Recent brain with transient curl state | `minecraft:armadillo` |
| Non-standard mover, no pathfinding | `minecraft:ghast` |

No other vanilla mob has its own test. Every remaining vanilla mob type rests on the same shared machinery, and the goal-coverage test enumerates it from the pinned artifact. The non-tested set is:

- **Brain-based** (rests on the `villager`, `piglin` and `armadillo` tests; navigation is covered by `parrot`, `cod` and the ground tests): `minecraft:allay`, `minecraft:axolotl`, `minecraft:breeze`, `minecraft:camel`, `minecraft:copper_golem`, `minecraft:creaking`, `minecraft:frog`, `minecraft:goat`, `minecraft:happy_ghast`, `minecraft:hoglin`, `minecraft:nautilus`, `minecraft:piglin_brute`, `minecraft:sniffer`, `minecraft:tadpole`, `minecraft:warden`, `minecraft:zoglin`, `minecraft:zombie_nautilus`.
- **Goal-based, no brain** (rests on the `cow`, `sheep`, `zombie`, `skeleton`, `creeper`, `iron_golem` and `wolf` tests): `minecraft:bat`, `minecraft:bee`, `minecraft:blaze`, `minecraft:bogged`, `minecraft:camel_husk`, `minecraft:cat`, `minecraft:cave_spider`, `minecraft:chicken`, `minecraft:dolphin`, `minecraft:donkey`, `minecraft:drowned`, `minecraft:elder_guardian`, `minecraft:enderman`, `minecraft:endermite`, `minecraft:ender_dragon`, `minecraft:evoker`, `minecraft:fox`, `minecraft:giant`, `minecraft:glow_squid`, `minecraft:guardian`, `minecraft:horse`, `minecraft:husk`, `minecraft:illusioner`, `minecraft:llama`, `minecraft:magma_cube`, `minecraft:mooshroom`, `minecraft:mule`, `minecraft:ocelot`, `minecraft:panda`, `minecraft:parched`, `minecraft:phantom`, `minecraft:pig`, `minecraft:pillager`, `minecraft:polar_bear`, `minecraft:pufferfish`, `minecraft:rabbit`, `minecraft:ravager`, `minecraft:salmon`, `minecraft:shulker`, `minecraft:silverfish`, `minecraft:skeleton_horse`, `minecraft:slime`, `minecraft:snow_golem`, `minecraft:spider`, `minecraft:squid`, `minecraft:stray`, `minecraft:strider`, `minecraft:sulfur_cube`, `minecraft:trader_llama`, `minecraft:tropical_fish`, `minecraft:turtle`, `minecraft:vex`, `minecraft:vindicator`, `minecraft:wandering_trader`, `minecraft:witch`, `minecraft:wither`, `minecraft:wither_skeleton`, `minecraft:zombie_horse`, `minecraft:zombie_villager`, `minecraft:zombified_piglin`.

A mob whose class or goal is not in the pinned artifact (a mod-added or unknown AI class) stays on the real server and fails closed.

### Goal-class coverage

**Verified.** The pinned artifact has 206 transitive subclasses of `net.minecraft.world.entity.ai.goal.Goal`, including abstract bases, anonymous classes and `WrappedGoal`. The count is artifact-derived; do not hard-code it.

**Proposed coverage rule.**

- Construct the entity and load its saved data through vanilla first. Validate the rebuilt ordered goals and target goals against the captured selector shapes before restoring transient state. This preserves goals installed during saved-data load, including the skeleton weapon goal.
- Capture per selector: the ordered `(priority, goal_class, flags)` list from `availableGoals` (an insertion-ordered set), the per-goal flag the restore will set (the live `WrappedGoal.isRunning`, written stopped for the goal classes the rule below lists), `lockedFlags` (`Flag -> goal_class+priority+goal_index`, using the zero-based index in the validated selector order) and `disabledFlags`.
- Capture per goal: only the fields in its registry entry. A goal with no non-derivable state needs an empty entry, not a special case.
- A concrete `Goal` class present at runtime without a registry entry fails closed for that entity.
- **A goal that acts on an entity the snapshot does not capture is restored stopped, never running.** Fifteen goal classes keep the entity they act on in a field of their own that the manifest does not capture. Twelve of them dereference that field on the tick path with no null check at all: `FollowParentGoal` (`parent`), `FollowOwnerGoal` (`owner`), `BreedGoal` (`partner`), `BegGoal` (`player`), `LookAtPlayerGoal` (`lookAt`), `OcelotAttackGoal` (`target`), `MoveTowardsTargetGoal` (`target`), `RangedAttackGoal` (`target`), `AvoidEntityGoal` (`toAvoid`, dereferenced in `tick` once the path is not done), `TemptGoal` (`player`, dereferenced in `tick` and on the `canScare()` branch of `canContinueToUse`), `NonTameRandomTargetGoal` (the `target` it inherits from `NearestAttackableTargetGoal`, which its own `canContinueToUse` hands to `TargetingConditions.test`; the `ifnonnull` inside that method guards the mob, not the target, and the target is dereferenced at bci 8 before any branch) and `FollowFlockLeaderGoal` (whose leader vanilla keeps on `AbstractSchoolingFish`, not on the goal, and whose `stop()` calls `mob.stopFollowing()` on it). Vanilla only reaches each of them running after a `start()` that filled that field, so a goal restored running runs on `null` and throws on the tick path; a child server died that way on a restored school (NPE in `AbstractSchoolingFish.stopFollowing` from `FollowFlockLeaderGoal.stop`, client-gametest run 52971264153). Three more classes are in the rule although their own code does guard the reference: `FollowPlayerRiddenEntityGoal` (`following`) and `Dolphin$DolphinSwimWithPlayerGoal` (`player`) open their own `canContinueToUse` with an `ifnull` on it, so a restored-running instance is stopped by the selector's sweep rather than throwing, and `SulfurCube$SulfurCubeSearchForItemsGoal` (`targetItem`) has no `canContinueToUse` of its own at all, so the inherited default calls its `canUse` every tick, which assigns `targetItem` and returns false when it is null, which makes its unguarded `tick` read unreachable. All three stay in the rule because the safe direction costs one tick of restart delay and nothing else. The reference cannot be rebound at install either: every entity of a snapshot is created before any of them is in the level, and the level still holds the copies the install replaces, so a lookup at that moment names an entity that is about to be discarded. Each of them comes back stopped with no control flag locked, and vanilla restarts it through `canUse`. The rule follows the class hierarchy, so the artifact's subclasses inherit it (`Fox$FoxFollowParentGoal`, the fox, panda and turtle breed goals, the interact, trading, fox and panda look-at goals, the cat, ocelot, panda, rabbit and wolf avoid goals, `Drowned$DrownedTridentAttackGoal`, and the tempt goals: `TemptGoal$ForNonPathfinders`, `Cat$CatTemptGoal`, `Ocelot$OcelotTemptGoal`, `SulfurCube$SulfurCubeTemptGoal`). Two listed classes are package-private in the artifact and join the rule by name instead of by class literal. `FollowMobGoal`, `LeapAtTargetGoal`, `OfferFlowerGoal`, `Cat$CatRelaxOnOwnerGoal`, `Raider$ObtainRaidLeaderBannerGoal`, `Enderman$EndermanLookForPlayerGoal` and most of the target goals (`TargetGoal` and its subclasses, including the fox's trusted-target goal, whose `canContinueToUse` falls back to a null check before it reads `targetMob`; `NonTameRandomTargetGoal` is the exception listed above) keep a reference too and keep their running flag: they null-check it, or they only read it in `start()`. Capture writes the flag the install restores rather than the live one, and records only the locks that goal will hold, because the install compares its recapture with the snapshot it installed and refuses the chunk when the two differ.
- The shipped manifest declares every concrete `Goal` subclass found in the pinned artifact. The coverage scaffold uses empty `fields` lists until the Mob AI overlay declares each goal’s transient fields. `RandomLookAroundGoal` captures the current relative look direction and remaining look time in the goal entry’s `state` compound. `RandomStrollGoal` uses that compound for its destination, interval and pending trigger. The same fields apply to the vanilla village, swimming and water-avoiding stroll variants, including the flying variant, as well as the village-return, fish, parrot and turtle goals. The silverfish merge goal adds its merge flag and optional selected direction, which is required while merging. `LeapAtTargetGoal` selects its target again before each start. The llama caravan goal stores the current speed modifier and distance-check countdown. The creeper’s `SwellGoal` keeps its own optional target UUID, resolved through the same destination lookup as the mob target before any overlay writes. Its entity overlay also stores a required `creeper_swelling` compound containing the previous progress, current progress and swell direction as Int fields (`previous`, `current`, and `direction`). Vanilla’s saved fuse length does not preserve the live progress.

Per-class capture-contract template:

| Column | Meaning |
|---|---|
| `goal_class` | Full binary name. |
| `persistent` | Fields already covered by entity NBT, with the NBT key. |
| `transient` | Fields to capture, in declaration order: name, type, default, absent policy. |
| `derivable` | Fields rebuilt from `registerGoals()` or from other captured state, with the reconstruction rule. |
| `fail_closed` | What makes this goal unevaluable. |

**Proposed test.** A shared-code test walks the pinned artifact, enumerates every concrete `Goal` subclass and asserts it is either stateless/reconstructible or has a manifest entry. This is the "exhaustive static enumeration"; the document does not hand-maintain the list.

## Block entities and pistons

**Verified.** `PistonMovingBlockEntity.saveAdditional` writes `movedState`, `direction`, `progress` (from `progressO`), `extending` and `source`. It does not write the live `progress`, `lastTicked` or `deathTicks`. `loadAdditional` sets both `progress` and `progressO` from the saved value. `PistonBaseBlock` reads `getLastTicked()` to avoid extending twice in the same tick.

**Proposed.** Add a `PistonMovingBlockEntity` overlay: `{progress: Float, progress_o: Float, last_ticked: Long, death_ticks: Int}` directly in `block_entities.data`. Capture replaces the saved `progress` (which vanilla writes from `progressO`) with the live value, then adds the other three keys. Restore both progress fields and both counters after NBT load. Do not rely on the saved `progress` alone; at a completed boundary the live `progress` can differ from `progressO`. A pending moving-piston NBT entry has already lost those fields, so capture declines instead of promoting it and inventing defaults.

Block-entity ticker scheduling (`Level.blockEntityTickers`, `pendingBlockEntityTickers`, `tickingBlockEntities`) is transient. V1 derives registration from the block-entity type and chunk load. Tick order within a chunk follows block-entity iteration order; cross-chunk order follows [sync](sync.md). If a block entity proves order-sensitive across chunks, it is pinned to the real server until an ordering contract exists.

## Manifest structure

**Decided.** Ship one adapter manifest as `src/main/resources/coworld/adapter-manifest.json`, JSON parsed with the bundled Gson, identical on both endpoints because both use the same jar. The manifest is the machine-readable form of this document and is validated once at server startup and before the client's first Hello.

Top-level fields:

| Field | Type | Rule |
|---|---|---|
| `schema_id` | String | Must equal `coworld-v1`. |
| `schema_version` | Int | Must equal `3`; any mapping change bumps it. |
| `entries` | List | Sorted by `kind`, then `target`. |

Each entry:

| Field | Type | Rule |
|---|---|---|
| `kind` | String | One of `root`, `class`, `goal`, `block_entity`, `entity`, `random`. |
| `target` | String | Root field or full binary class name. |
| `fields` | List | In declaration order. |
| `fail_closed` | Boolean | Default `true`. |

Each field:

| Field | Type | Rule |
|---|---|---|
| `name` | String | Canonical key. |
| `type` | String | One of the format-1 tag names from [rejoin](rejoin.md#canonical-chunk-hash-format-1), `Byte` through `LongArray`. |
| `order` | Int | Explicit; ties are not allowed. |
| `default` | `{"type": <tag name>, "value": <JSON value>}` or absent | Required when `absent` is `default`. |
| `absent` | String | `omit`, `default` or `fail`. |
| `required` | Boolean | `true` means absent is always a failure. |

Validation rules:

- An unknown `schema_version`, `kind`, `type`, `absent` value or duplicate target fails closed.
- The manifest must declare exactly the nine root targets from the root field mapping; a missing or extra root target fails closed.
- Unsorted entries or duplicate field orders fail closed.
- A class entry that does not exist in the pinned artifact fails closed.
- A `goal` entry for an abstract class is allowed but never matched at runtime.
- The manifest is not a fingerprint. It carries no digest, and cache compatibility uses `schemaId:schemaVersion` together with the cache-format and hash-format versions the manifest announces: a canonical-bytes change moves those two and leaves the adapter identity alone.

## Fail-closed rules

Any of these declines offloading for the affected world or chunk and makes the affected cache entry unusable. None are repaired by full sync.

| Condition | Result |
|---|---|
| Unknown or mismatched `schemaId:schemaVersion` | Decline. |
| Manifest missing, malformed or inconsistent with the artifact | Decline; the client sends `offloading=false`, the server declines the handshake. |
| Accessor target class, member or signature mismatch | Decline. |
| Required field absent, or present but unmapped | Decline. |
| Unknown block, entity, goal, block-entity or RNG class | Decline the affected unit, except a stopped gate child, whose entry is skipped rather than declining. |
| Chunk-scoped RNG draw with no partition, or a non-chunk-scoped draw claimed by a chunk | Decline the affected unit. |
| `keepPacked` or coordinate keys survive into canonical `block_entities.data` | Decline. |
| Coordinate validation fails under the validating variant | Decline. |
| Non-empty `blockEventsToReschedule` at capture | Decline. |
| More than 256 boundary `block_events` rows in one unit | Decline: the queue is level-global and dispatched on the next tick, so an uncapped list would let a relayed snapshot queue unbounded work for the whole level. |
| A refusal after the block-event section (light, entities, verification) | Decline. The caller keeps the chunk paused, but that does not contain the block events: the queue is level-global and dispatches on the next tick whatever the caller does with the chunk, so those events run against a chunk that is neither its old state nor the snapshot's. Pausing the chunk limits the damage to that chunk; it does not prevent the dispatch. |
| Non-empty `CollectingNeighborUpdater` at capture | Decline. |
| Non-`FULL` `chunk_status` at capture | Decline. |
| Non-empty `UpgradeData` or non-null `BlendingData` | Decline. |
| Non-empty `redstone` compound in V1 | Decline. |
| Unsupported mod attachment or non-empty `mod_data` in V1 | Decline. |
| Any partial capture or partial restore | Decline; never hash or install partial state. |

Validate the decoded format-1 root envelope against the expected dimension and chunk before interpreting its sections. The envelope check requires each root collection, the chunk RNG partition, the declared metadata types inside `extra`, and empty V1 `redstone` and `mod_data` compounds. Section contents still require their own validation before installation.

`SnapshotAdapter.decodeRoot` reads one uncompressed canonical compound into detached NBT and runs that envelope check before returning it. Build and validate the caller's byte, depth and tagged-value policy before handling snapshots; invalid local policy is a setup error, not a bad snapshot. The root starts at depth one and the decoder has a hard ceiling of 128 levels. Valid writer output outside the receiver's limits declines. The caller still bounds decompression and aggregate in-flight state, verifies attempt and boundary metadata, and validates every section before installing.

The reader bounds size prefixes before allocating payloads and rejects malformed UTF-8, duplicate or unordered compound keys, unknown tags, truncation and trailing bytes. It keeps primitive widths and reads float and double bit patterns directly into JVM primitives without text conversion. The pinned hosted JVM tests cover signed zero and quiet NaN payloads; signaling NaNs are subject to the JVM and tag representation, not guaranteed to round-trip bit-for-bit. Format-1 lists can hold different types. Such decoded `ListTag` values are not a promise that vanilla NBT serialization can write them as-is. Native restore must validate and translate each section to its required representation rather than routing the root through a vanilla NBT writer. No live flow calls this reader yet.

A decline is a normal terminal outcome, not an error to retry blindly. Log it once at normal level per [logging](logging.md).

## Testing

**Proposed**, following [testing](testing.md):

- Golden-vector tests for RNG capture/restore, including Gaussian parity and bit-exact doubles.
- Golden-vector tests for every capture site: the canonical bytes of one fixed fixture at each writer - a block
  section, a block-entity entry including the moving-piston overlay, an entity entry, a block tick and a fluid tick,
  the `random` compound, a block-event row, the `extra` metadata, a biome row, a light layer and a heightmap - plus
  the assembled format-1 root itself. A changed key, type or field order fails a vector instead of only a field read.
- Block-entity hygiene golden vectors: block entities that set `keepPacked` and block entities that clear it in normal save paths, plus block entities whose source NBT carries `x`/`y`/`z`. Assert canonical `data` is byte-identical after normalisation and the digest is unchanged between capture paths.
- Round-trip tests for every overlay class: capture, save/load, restore, compare.
- Scheduled-tick order test: capture a chunk with equal-time ticks at different `subTickOrder`, restore, assert exact execution order.
- Block-event test: non-empty `blockEvents` and empty `blockEventsToReschedule` at the boundary; assert insertion order survives.
- Goal enumeration test described above.
- Fail-closed tests for each row in the table.
- Continuation test: simulate a small scenario for N ticks, capture, restore on a fresh instance, run M ticks, and compare blocks, block entities, scheduled ticks and entity state at matching completed ticks. Entity-position jitter is ignored per [handover](handover.md#optional-verification); RNG state is not.

## Performance

**Decided** by the project rules.

- Capture runs only for handover, cache publication and verification, never every tick.
- Reuse per-capture buffers and avoid per-field allocation. The sixty-four-bit primitive paths stay primitive in the hot copy loop.
- The only per-tick cost introduced by this design is the RNG partition routing. Measure it before and after; a performance fix without both numbers is not accepted.
- The manifest is validated once at startup, not per chunk.

## Logging plan

**Decided.** All adapter lines use logger `CoWorldCommon`, the `[adapter]` tag, and counts, class names, versions and reasons only. Never log raw seeds, NBT, positions, inventory contents or any player data.

Normal:

- `[adapter] manifest invalid reason={}`
- `[adapter] accessor mismatch site={} target={} member={}`

Debug:

- `[adapter] manifest loaded schema={}:{} entries={}`
- `[adapter] accessors active sites={}`
- `[adapter] capture start unit={} tick={}`
- `[adapter] capture end unit={} tick={} blocks={} block_entities={} entities={} block_ticks={} fluid_ticks={} elapsed_us={}`
- `[adapter] restore start unit={} tick={}`
- `[adapter] restore end unit={} tick={} blocks={} block_entities={} entities={} block_ticks={} fluid_ticks={} elapsed_us={}`
- `[adapter] declined unit={} reason={}`
- `[adapter] goal coverage miss goal_class={} entity_type={}`
- `[adapter] rng routing tick={} routed={} unscoped={}`

A declined unit is a debug line, not a normal one: a level that is frozen declines a unit on every tick, so at normal
it would be the loudest line the adapter has. There is no `manifest entry used` line: the manifest is validated once at
startup and no capture consults an entry afterwards, so a line claiming an entry was used would be false.

Every message is listed in [loggingmessages](loggingmessages.md).

## Relationship to the other documents

- [rejoin](rejoin.md#snapshot-adapter-schema-status) remains the normative format-1 byte and root-field contract. Its "not yet specified" paragraph becomes a pointer to this document once this design is approved. The format-1 bytes themselves do not change.
- [handover](handover.md#snapshots-and-transfer-state) defines the completed-tick boundary and the complete-state requirement; this document supplies the native mapping.
- [sync](sync.md#cache-directory-and-manifest) records the adapter identity in the cache manifest.
- [entity handover](entity-handover.md) defines grouping and ordering; this document supplies the entity overlay.
- [redstone](redstone.md) owns redstone state; this document supplies its capture plumbing.
- `SnapshotAdapter.java` in the planned layout is the implementation home; this document is its contract.

## Unresolved and open questions

1. **Neighbor-update encoding (closed for V1).** No encoding is defined, and capture carries nothing from the queue. On 26.3 the updater drains inside the tick, so the empty-at-boundary property cannot fail; capture reads the queue only to decline a non-empty one, and the game test is the canary for a version bump that changes that. A version that left updates queued across a boundary needs an encoding and a schema bump before its units can be captured.
2. **Cross-chunk block-event ordering.** The field preserves within-unit order only. Confirm that [sync](sync.md) ordering is sufficient, or pin order-sensitive units.
3. **Entity overlay completeness.** The overlay table is a starting point; the per-class save/load round-trip test is the authority. A class that fails the round trip is pinned until its overlay is declared.
4. **`rejoin.md` wording change.** Replacing the "not yet specified" paragraph with a pointer to this document is a doc edit that should land with approval, not before.
5. **Mod adapters.** Explicitly out of V1. `mod_data` stays empty until a versioned mod adapter exists.
