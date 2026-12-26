# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 232 files · ~132,288 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 3586 nodes · 12146 edges · 159 communities (81 shown, 78 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1169 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `057f4d5e`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.junit.jupiter.api.Test
- ClientSyncBridge
- coremodel.md
- CoWorldCommon
- FieldAccessor
- with
- BlockEntityCapture
- steps
- net.minecraft.nbt.CompoundTag
- Single implementation list
- Client server bootstrap
- CanonicalWriter
- Core model: live chunk simulation offloading
- .loadOrCreate
- .snapshotEnvelope
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- dry_run
- Border-only connection detection
- EntityCaptureTest
- Ownership handover
- BrainCaptureTest
- ChunkDeltaReceiver
- PingProber
- CoWorld
- SyncCacheStatus
- net.minecraft.world.entity.LivingEntity
- org.spongepowered.asm.mixin.injection.Inject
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
- AdapterManifestLoader
- ServerSyncCoordinator.java
- .reason
- BrainCapture
- ExtraCapture
- ChunkDeltaReceiverTest
- VillagerBehaviorCapture
- CoWorldLog
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- CanonicalNbtTest
- TriggerGateMixin.java
- org.apache.commons.lang3.mutable.MutableInt
- net.minecraft.world.entity.Entity
- SyncAttempt
- CoWorldLog
- .field
- net.minecraft.network.FriendlyByteBuf
- ManifestEntry
- .roots
- .prepare
- PublishedLightGate
- with
- Decline
- ServerSyncCoordinator
- SyncAdmission
- SyncFilePart
- RngCaptureTest
- ResidentChunkLightBoundary.java
- NavigationCapture
- ChunkSectionRestoreTest
- BackgroundSyncQueueTest
- AdmittedDelta
- .read
- Partitions
- ManifestBuilder
- State
- .stagingPath
- SyncAllowance
- ChunkDeltaReceiverTest.java
- TokenBucketTest
- release.yml
- NativeTailCapture
- Snapshot adapter
- Boundary
- CoWorldPacketsValidationTest
- .applyNextAtPausedTickTail
- State
- CoWorld release App rollout
- .loadManifest
- net.minecraft.world.level.ChunkPos
- .end
- plan
- stage
- SyncSendLedger
- at
- Bugs
- .register
- .checkStandaloneData
- java.nio.file.FileVisitResult
- SetEntityLookTargetSometimesMixin.java
- Handshake
- RngCapture
- BlockEventCapture
- ScheduledTickCapture
- .accept
- HandshakeHandler
- .get
- Hosted release App pilot proposal, not started
- SensingCapture
- SnapshotArmorStandRestore.java
- AdmittedDeltaTest
- CoWorldConfig
- CompoundFrame
- .prepare
- Technical Plan (Architecture)
- CanonicalReader
- ResidentChunkDeltaInstall
- AdapterManifestException
- .captureAtTickTail
- UnknownRandomSource
- ChunkCatchUpSessionTest
- CoWorldServer
- Partition
- env
- check
- State
- OneShotAccess
- org.junit.jupiter.params.ParameterizedTest
- TokenBucket
- land
- .requireSamePlainMetadata
- IsolatedRuntimeLoaderTest
- .inspectExecutionFiles
- .capturesArmadilloMovementSinkSubclass
- Environment
- .restoresCompositeChildStateAndShuffledOrder
- .WriteQueue
- SyncIdentity
- CachePinsTest

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 112 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `BrainCaptureTest` - 69 edges
5. `RuntimeArtifact` - 61 edges
6. `AdapterManifestTest` - 56 edges
7. `FieldAccessor` - 53 edges
8. `SyncFilePart` - 51 edges
9. `RngCaptureTest` - 51 edges
10. `HelloTest` - 51 edges

## Surprising Connections (you probably didn't know these)
- `Exchange` --references--> `CoWorldPackets`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Compatibility and cache validity` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java

## Import Cycles
- None detected.

## Communities (159 total, 78 thin omitted)

### Community 1 - "ClientSyncBridge"
Cohesion: 0.15
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 3 - "CoWorldCommon"
Cohesion: 0.10
Nodes (18): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+10 more)

### Community 4 - "FieldAccessor"
Cohesion: 0.06
Nodes (6): FieldAccessor, BlockSnapshotRestore, ChestInventoryRestore, ResidentChunkBlockRestore, ResidentChunkSnapshotInstall, ExpectedBaseline

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.10
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.05
Nodes (40): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+32 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.25
Nodes (8): Bootstrap isolation probe (development only), Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 15 - "HelloTest"
Cohesion: 0.07
Nodes (4): Hello, Check, HelloTest, Wire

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
Cohesion: 0.22
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.16
Nodes (3): BrainCaptureTest, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 26 - "ChunkDeltaReceiver"
Cohesion: 0.23
Nodes (8): Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 27 - "PingProber"
Cohesion: 0.19
Nodes (3): PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 34 - "org.spongepowered.asm.mixin.injection.Inject"
Cohesion: 0.19
Nodes (4): AcquirePoiMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "CachePublisher"
Cohesion: 0.17
Nodes (3): CachePublisher, SimpleFileVisitor<>, SyncFailure

### Community 42 - "SyncManifest"
Cohesion: 0.10
Nodes (3): RuntimeArtifact, SyncManifest, SyncManifestTest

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
Cohesion: 0.05
Nodes (4): CoWorldDefaults, ProtocolVersion, SyncPackets, SyncAdmissionResult

### Community 53 - ".reason"
Cohesion: 0.09
Nodes (4): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest, SyncAdmissionTest

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.18
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.11
Nodes (10): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin, SocializeAtBellMixin (+2 more)

### Community 63 - "org.apache.commons.lang3.mutable.MutableInt"
Cohesion: 0.18
Nodes (3): DoorInteraction, InteractWithDoorMixin, SetHiddenStateMixin

### Community 65 - "SyncAttempt"
Cohesion: 0.10
Nodes (10): Pin, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING, RETIRED (+2 more)

### Community 66 - "CoWorldLog"
Cohesion: 0.22
Nodes (3): CoWorldLog, CoWorldLogTest, Verified native shape

### Community 67 - ".field"
Cohesion: 0.05
Nodes (9): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, Timing, AdapterAccessorTest, Fixture (+1 more)

### Community 69 - "ManifestEntry"
Cohesion: 0.10
Nodes (4): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest

### Community 70 - ".roots"
Cohesion: 0.15
Nodes (8): ExecutionRoot, ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture, ServerSyncCoordinatorTest

### Community 72 - "PublishedLightGate"
Cohesion: 0.14
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 76 - "SyncAdmission"
Cohesion: 0.10
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 77 - "SyncFilePart"
Cohesion: 0.14
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 79 - "ResidentChunkLightBoundary.java"
Cohesion: 0.10
Nodes (8): ChunkLightRestore, Layer, ResidentChunkLightBoundary, Access, View, ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 81 - "ChunkSectionRestoreTest"
Cohesion: 0.06
Nodes (15): ChunkHeightmapRestore, Layer, ChunkSectionRestore, ChunkTerrainRestore, Staged, ResidentChunkBiomeRestore, Change, ResidentChunkMetadataRestore (+7 more)

### Community 82 - "BackgroundSyncQueueTest"
Cohesion: 0.15
Nodes (13): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+5 more)

### Community 83 - "AdmittedDelta"
Cohesion: 0.20
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 85 - "Partitions"
Cohesion: 0.17
Nodes (3): Partitions, PartitionState, ChunkSnapshotCaptureTest

### Community 86 - "ManifestBuilder"
Cohesion: 0.16
Nodes (7): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 90 - "ChunkDeltaReceiverTest.java"
Cohesion: 0.11
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "NativeTailCapture"
Cohesion: 0.30
Nodes (4): NativeTailCapture, Cancellation, Captured, Pending

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (36): BlockSnapshotRestoreTest, Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract, Capture and restore (+28 more)

### Community 95 - "Boundary"
Cohesion: 0.15
Nodes (6): ChunkCatchUp, Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest, Snapshot and delta ordering

### Community 98 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 103 - ".loadManifest"
Cohesion: 0.28
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 104 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.09
Nodes (12): SnapshotEntityGraph, Member, Row, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata (+4 more)

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 109 - "at"
Cohesion: 0.11
Nodes (5): CompositeBehaviorAccess, CompositeBehaviorMixin, InteractWithMixin, ConnectionSendMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - ".register"
Cohesion: 0.20
Nodes (4): ClientNetworkBridge, CoWorldClientClient, ClientSettings, HelloSender

### Community 113 - "java.nio.file.FileVisitResult"
Cohesion: 0.16
Nodes (4): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 115 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 119 - "ScheduledTickCapture"
Cohesion: 0.07
Nodes (8): NativeScheduledQueueRestore, OrderKey, NativeScheduledTickBoundary, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, NativeScheduledTickBoundaryTest, ScheduledTickCaptureTest

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 129 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 130 - ".prepare"
Cohesion: 0.21
Nodes (5): IsolatedRuntimeLoader, ProbeClassLoader, Profile, BUNDLED_PROBE_V1, DEDICATED_SERVER

### Community 131 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 135 - "ResidentChunkDeltaInstall"
Cohesion: 0.15
Nodes (7): CanonicalChunkHasher, ResidentChunkDeltaInstall, Change, SlotState, ANDESITE, STONE, CanonicalChunkHasherTest

### Community 143 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 144 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 145 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 146 - "OneShotAccess"
Cohesion: 0.15
Nodes (3): OneShotAccess, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin

### Community 149 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

## Knowledge Gaps
- **29 isolated node(s):** `STONE`, `ANDESITE`, `INT`, `LONG`, `POSITION` (+24 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 578 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **78 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `SyncManifest` connect `SyncManifest` to `ClientSyncBridge`, `SyncCacheStatus`, `SyncAttemptTest`, `list`, `ServerSyncCoordinator.java`, `SyncAttempt`, `net.minecraft.network.FriendlyByteBuf`, `ManifestEntry`, `.roots`, `ServerSyncCoordinator`, `SyncAdmission`, `SyncFilePart`, `net.minecraft.world.level.ChunkPos`, `.revisionId`?**
  _High betweenness centrality (0.031) - this node is a cross-community bridge._
- **Are the 29 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 29 INFERRED edges - model-reasoned connections that need verification._
- **What connects `STONE`, `ANDESITE`, `INT` to the rest of the system?**
  _29 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.1038961038961039 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `ManifestEntry` to `Single implementation list`, `HelloTest`, `ServerSyncCoordinator.java`, `net.minecraft.network.FriendlyByteBuf`, `.register`, `Handshake`, `Technical Plan (Architecture)`, `assertequals`?**
  _High betweenness centrality (0.031) - this node is a cross-community bridge._
- **Should `FieldAccessor` be split into smaller, more focused modules?**
  _Cohesion score 0.05540499849442939 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `ChunkSectionRestoreTest`?**
  _High betweenness centrality (0.029) - this node is a cross-community bridge._