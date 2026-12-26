# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 234 files · ~135,542 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 3641 nodes · 12391 edges · 149 communities (95 shown, 54 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1181 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `b4ca8493`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.junit.jupiter.api.Test
- ClientSyncBridge
- coremodel.md
- CoWorldCommon
- ChestInventoryRestore.java
- with
- BlockEntityCapture
- steps
- EntityCapture
- Single implementation list
- Client server bootstrap
- Core model: live chunk simulation offloading
- .loadOrCreate
- SyncAttempt
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- ResidentChunkSourceDriver
- dry_run
- Border-only connection detection
- Partitions
- Ownership handover
- BrainCaptureTest
- ChunkDeltaReceiver
- PingProber
- CoWorld
- net.minecraft.resources.Identifier
- net.minecraft.world.entity.LivingEntity
- AcquirePoiMixin.java
- SyncAttemptTest
- release_app.py
- AdapterManifestTest
- Delta sync
- testing.md
- CachePublisher
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- SnapshotEntityGraphTest
- Disconnect
- Server configuration
- Entity handover
- net.minecraft.network.FriendlyByteBuf
- ServerSyncCoordinator.java
- .reason
- BrainCapture
- ExtraCapture
- ChunkDeltaReceiverTest
- VillagerBehaviorCapture
- with
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- CanonicalNbtTest
- CompositeBehaviorMixin.java
- FieldAccessor
- .accept
- net.minecraft.world.level.chunk.LevelChunk
- .captureSelector
- .stage
- CacheDeclarationTest
- .roots
- .prepare
- net.minecraft.world.level.ChunkPos
- with
- Decline
- ServerSyncCoordinator
- SyncAdmission
- ClientSyncReceiver
- RngCaptureTest
- PublishedLightGate
- CoWorldLog
- .stage
- BackgroundSyncQueueTest
- CachePins
- ResidentChunkLightBoundary.java
- State
- ManifestBuilder
- .stage
- .stagingPath
- SyncAllowance
- ChunkDeltaReceiverTest.java
- SyncWireTest
- release.yml
- net.minecraft.server.level.ServerLevel
- Snapshot adapter
- Boundary
- CoWorldPackets
- Limits
- State
- CoWorld release App rollout
- .get
- TokenBucketTest
- CanonicalWriter
- plan
- stage
- SyncSendLedger
- ConnectionSendMixin.java
- Bugs
- AdapterAccessorTest
- ChunkLightRestoreTest
- CoWorld Handshake
- SetEntityLookTargetSometimesMixin.java
- Handshake
- RngCapture
- BlockEventCapture
- ScheduledTickCapture
- .captureAtTickTail
- CanonicalReader
- MovementBehaviorCapture
- Hosted release App pilot proposal, not started
- SensingCapture
- .replaceAtPausedTickTail
- AdmittedDeltaTest
- CoWorldConfig
- .register
- .add
- UnknownRandomSource
- Technical Plan (Architecture)
- .applyNextAtPausedTickTail
- .selectorMismatch
- LightChunkGetter
- TokenBucket
- CoWorldServer
- ExecutionRoot
- env
- check
- Alternatives Considered
- OneShotAccess
- Publication
- land

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 115 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `BrainCaptureTest` - 69 edges
5. `RuntimeArtifact` - 61 edges
6. `AdapterManifestTest` - 56 edges
7. `FieldAccessor` - 53 edges
8. `SyncFilePart` - 51 edges
9. `Boundary` - 51 edges
10. `RngCaptureTest` - 51 edges

## Surprising Connections (you probably didn't know these)
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java

## Import Cycles
- None detected.

## Communities (149 total, 54 thin omitted)

### Community 0 - "org.junit.jupiter.api.Test"
Cohesion: 0.08
Nodes (4): CanonicalWriterTest, ProtocolVersionTest, ChunkCatchUpSessionTest, SyncAdmissionTest

### Community 1 - "ClientSyncBridge"
Cohesion: 0.15
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (19): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+11 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.10
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "EntityCapture"
Cohesion: 0.05
Nodes (8): EntityCapture, CreeperSwelling, Overlay, NavigationCapture, Field, PathCapture, EntityCaptureTest, SnapshotArmorStandRestoreTest

### Community 9 - "Single implementation list"
Cohesion: 0.10
Nodes (21): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+13 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - ".loadOrCreate"
Cohesion: 0.15
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 14 - "SyncAttempt"
Cohesion: 0.12
Nodes (7): Pin, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision, WriteQueue

### Community 15 - "HelloTest"
Cohesion: 0.16
Nodes (3): Hello, Check, HelloTest

### Community 16 - "AGENTS.md"
Cohesion: 0.17
Nodes (10): Build and test, Commits, branches, pull requests, Design docs are the contract, Graphify code graph, Logging, Performance first, Project overview, Repository layout (+2 more)

### Community 17 - "pull_request_template.md"
Cohesion: 0.25
Nodes (7): Changes, Checklist, Linked issue, Performance, Summary, Testing, Type

### Community 18 - "Syncing order"
Cohesion: 0.18
Nodes (11): 1. Manifest and validation, 2. Runtime first, 3. Server setup, 4. World bootstrap and all player data, 5. Required chunk snapshots and catch-up, 6. Commit before ticking, 7. Background sync, 8. Continuous simulation cycle (+3 more)

### Community 19 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.20
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 20 - "ResidentChunkSourceDriver"
Cohesion: 0.15
Nodes (9): ResidentSourceDriverWitness, Fixture, ResidentChunkSourceDriver, Attempt, Changed, CheckedUnchanged, Output, Pending (+1 more)

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 23 - "Partitions"
Cohesion: 0.13
Nodes (4): Partition, Partitions, PartitionState, PositionRandom

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.13
Nodes (4): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 26 - "ChunkDeltaReceiver"
Cohesion: 0.12
Nodes (14): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED, ChunkDeltaReceiver (+6 more)

### Community 27 - "PingProber"
Cohesion: 0.10
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "net.minecraft.resources.Identifier"
Cohesion: 0.07
Nodes (5): SnapshotArmorStandRestore, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.20
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "AcquirePoiMixin.java"
Cohesion: 0.13
Nodes (5): AcquirePoiMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 37 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 42 - "SyncManifest"
Cohesion: 0.09
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, ManifestEntryTest, SyncManifestTest

### Community 43 - "Multi-client arbitration"
Cohesion: 0.33
Nodes (6): Distance and simultaneous claims, Eligible claims, How it interacts with the rest, Multi-client arbitration, The rule, What it's for

### Community 44 - "Player border handover"
Cohesion: 0.33
Nodes (6): Crossing tick, Ownership borders, Player border handover, Preparation, Teleport, What players see

### Community 45 - "Rejoin"
Cohesion: 0.33
Nodes (6): Active area and hashes, Canonical chunk hash, format 1, Compatibility, Purpose, Rejoin, Snapshot adapter schema status

### Community 47 - "Disconnect"
Cohesion: 0.40
Nodes (5): Cache reconciliation, Clean shutdown, Disconnect, Mid-transfer ownership, Ungraceful loss

### Community 48 - "Server configuration"
Cohesion: 0.50
Nodes (4): Admission and ownership, Performance and verification, Server configuration, Transfer and liveness

### Community 49 - "Entity handover"
Cohesion: 0.50
Nodes (4): Entity handover, Ownership and trigger, Related entities and block references, Tick ordering and state

### Community 52 - "ServerSyncCoordinator.java"
Cohesion: 0.06
Nodes (7): CoWorldDefaults, ProtocolVersion, SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CoWorldLog

### Community 53 - ".reason"
Cohesion: 0.15
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 54 - "BrainCapture"
Cohesion: 0.15
Nodes (3): BrainCapture, Prepared, MovementBrain

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (8): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST

### Community 58 - "with"
Cohesion: 0.07
Nodes (29): run, COWORLD_SOURCE_DRIVER_EVIDENCE, jobs, native-driver, name, defaults, env, runs-on (+21 more)

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.12
Nodes (11): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetHiddenStateMixin, SetWalkTargetFromBlockMemoryMixin (+3 more)

### Community 62 - "CompositeBehaviorMixin.java"
Cohesion: 0.12
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 63 - "FieldAccessor"
Cohesion: 0.15
Nodes (4): AdapterAccessor, FieldAccessor, Timing, Member

### Community 64 - ".accept"
Cohesion: 0.20
Nodes (3): LiveMemories, EntityMemoryCapture, Binding

### Community 66 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.12
Nodes (6): ResidentChunkBlockRestore, SlotState, ANDESITE, STONE, ResidentChunkSourceTrack, ChunkCatchUp

### Community 68 - ".stage"
Cohesion: 0.26
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 69 - "CacheDeclarationTest"
Cohesion: 0.14
Nodes (3): CacheDeclaration, CacheDeclarationTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 70 - ".roots"
Cohesion: 0.19
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.12
Nodes (12): SnapshotEntityGraph, Member, Row, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata (+4 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "Decline"
Cohesion: 0.14
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 76 - "SyncAdmission"
Cohesion: 0.09
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 79 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 80 - "CoWorldLog"
Cohesion: 0.11
Nodes (8): CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound, Tests, Verified native shape

### Community 81 - ".stage"
Cohesion: 0.09
Nodes (7): BlockSnapshotRestore, ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 82 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 83 - "CachePins"
Cohesion: 0.17
Nodes (4): CachePins, ExecutionFileInspection, Details, CachePinsTest

### Community 84 - "ResidentChunkLightBoundary.java"
Cohesion: 0.20
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 86 - "ManifestBuilder"
Cohesion: 0.15
Nodes (7): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 87 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 90 - "ChunkDeltaReceiverTest.java"
Cohesion: 0.11
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.18
Nodes (5): NativeTailCapture, Cancellation, Captured, Pending, CoWorldLog

### Community 94 - "Snapshot adapter"
Cohesion: 0.08
Nodes (26): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+18 more)

### Community 95 - "Boundary"
Cohesion: 0.11
Nodes (11): Baseline, Started, Boundary, Delta, Scope, ChunkCatchUpSession, State, AWAITING_SNAPSHOT (+3 more)

### Community 98 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 105 - "CanonicalWriter"
Cohesion: 0.15
Nodes (3): BlockCapture, CanonicalWriter, BlockCaptureTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 109 - "ConnectionSendMixin.java"
Cohesion: 0.26
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "AdapterAccessorTest"
Cohesion: 0.13
Nodes (4): MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 112 - "ChunkLightRestoreTest"
Cohesion: 0.28
Nodes (4): ChunkLightRestore, Layer, ChunkLightRestoreTest, `extra` chunk metadata

### Community 113 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 115 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 119 - "ScheduledTickCapture"
Cohesion: 0.07
Nodes (8): NativeScheduledQueueRestore, OrderKey, NativeScheduledTickBoundary, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, NativeScheduledTickBoundaryTest, ScheduledTickCaptureTest

### Community 120 - ".captureAtTickTail"
Cohesion: 0.19
Nodes (7): ChunkSnapshotCapture, ResidentChunkSnapshotInstall, ExpectedBaseline, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 128 - ".register"
Cohesion: 0.26
Nodes (3): ClientNetworkBridge, ClientSettings, HelloSender

### Community 129 - ".add"
Cohesion: 0.09
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 131 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 135 - ".applyNextAtPausedTickTail"
Cohesion: 0.12
Nodes (5): CanonicalChunkHasher, CanonicalNbt, ResidentChunkDeltaInstall, Change, CanonicalChunkHasherTest

### Community 143 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 144 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 145 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 146 - "OneShotAccess"
Cohesion: 0.14
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 147 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

### Community 149 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

## Knowledge Gaps
- **29 isolated node(s):** `STONE`, `ANDESITE`, `INT`, `LONG`, `POSITION` (+24 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 591 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **54 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `CoWorldLog`, `ChunkLightRestoreTest`, `.captureAtTickTail`?**
  _High betweenness centrality (0.035) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `STONE`, `ANDESITE`, `INT` to the rest of the system?**
  _29 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.junit.jupiter.api.Test` be split into smaller, more focused modules?**
  _Cohesion score 0.07740112994350283 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `CacheDeclarationTest` to `HelloTest`, `SyncManifest`, `net.minecraft.network.FriendlyByteBuf`, `CoWorldPackets`, `Handshake`, `.register`, `Technical Plan (Architecture)`, `list`?**
  _High betweenness centrality (0.031) - this node is a cross-community bridge._
- **Should `ClientSyncBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.14708603145235893 - nodes in this community are weakly interconnected._
- **Why does `Technical Plan (Architecture)` connect `Technical Plan (Architecture)` to `CoWorld Handshake`?**
  _High betweenness centrality (0.024) - this node is a cross-community bridge._