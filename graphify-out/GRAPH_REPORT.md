# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 238 files · ~137,876 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 3656 nodes · 12472 edges · 154 communities (97 shown, 57 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 1183 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `d614b4b9`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.junit.jupiter.api.Test
- .register
- coremodel.md
- CoWorldServer
- .replaceAtPausedTickTail
- with
- BlockEntityCapture
- steps
- EntityCapture
- Single implementation list
- Client server bootstrap
- CanonicalWriter
- Core model: live chunk simulation offloading
- .loadOrCreate
- SyncAttempt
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
- ChunkDeltaReceiverTest.java
- PingProber
- CoWorld
- CanonicalWriterTest
- net.minecraft.world.entity.LivingEntity
- org.spongepowered.asm.mixin.injection.Inject
- SyncAttemptTest
- release_app.py
- AdapterManifestTest
- Delta sync
- testing.md
- net.minecraft.nbt.CompoundTag
- RngCaptureTest
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- SnapshotEntityGraphTest
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridge
- net.minecraft.resources.Identifier
- .reason
- BrainCapture
- ExtraCapture
- Boundary
- VillagerBehaviorCapture
- .requireConsistent
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- with
- CompositeBehaviorMixin.java
- AdapterManifestLoader.java
- EntityMemoryCapture
- org.apache.commons.lang3.mutable.MutableInt
- .field
- .requireFullHeightmaps
- .rejects
- .roots
- .prepare
- SnapshotEnvelopeBatch
- with
- Decline
- ServerSyncCoordinator
- SyncAdmission
- SyncFilePart
- .installAtPausedTickTail
- ResidentChunkLightBoundary.java
- NavigationCapture
- .stage
- net.minecraft.world.level.ChunkPos
- CoWorldLog
- SyncWireTest
- net.minecraft.network.FriendlyByteBuf
- ManifestBuilder
- .stage
- CachePublisher
- SyncAllowance
- ChunkDeltaReceiver
- NativeTerrainWitness
- release.yml
- net.minecraft.server.level.ServerLevel
- Snapshot adapter
- SnapshotAdapter
- .accepts
- Limits
- State
- CoWorld release App rollout
- TokenBucketTest
- .end
- plan
- stage
- SyncSendLedger
- ConnectionSendMixin.java
- Bugs
- AdmittedDeltaTest
- .checkStandaloneData
- PublishedLightGate
- SetEntityLookTargetSometimesMixin.java
- Handshake
- java.nio.file.FileVisitResult
- BlockEventCapture
- ScheduledTickCapture
- PathCapture
- CoWorld Handshake
- .get
- Hosted release App pilot proposal, not started
- SensingCapture
- .replaceAtPausedTickTail
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- CoWorldConfig
- Initial sync
- .requireSamePlainMetadata
- net.minecraft.world.level.chunk.LevelChunk
- Technical Plan (Architecture)
- TransferUnit
- .hash
- env
- CompoundFrame
- check
- .stage
- .save
- .stage
- .inspectExecutionFiles
- NativeSchedulerEligibility
- SnapshotArmorStandRestore.java
- OneShotAccess
- path
- land
- Publication
- CachePinsTest
- Alternatives Considered
- MovementBrain

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 115 edges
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

## Communities (154 total, 57 thin omitted)

### Community 0 - "org.junit.jupiter.api.Test"
Cohesion: 0.10
Nodes (4): CanonicalNbtTest, ProtocolVersionTest, ChunkCatchUpSessionTest, SyncAdmissionTest

### Community 1 - ".register"
Cohesion: 0.21
Nodes (4): ClientNetworkBridge, CoWorldClientClient, ClientSettings, HelloSender

### Community 3 - "CoWorldServer"
Cohesion: 0.12
Nodes (19): CoWorldCommon, CoWorldServer, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+11 more)

### Community 4 - ".replaceAtPausedTickTail"
Cohesion: 0.22
Nodes (5): ChestInventoryRestore, Block entities: canonical data hygiene, Blocks restore staging, Root field mapping, Scheduled ticks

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
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - ".loadOrCreate"
Cohesion: 0.18
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 14 - "SyncAttempt"
Cohesion: 0.12
Nodes (7): Pin, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision, WriteQueue

### Community 15 - "HelloTest"
Cohesion: 0.08
Nodes (3): Hello, HelloTest, Wire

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
Cohesion: 0.13
Nodes (5): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 26 - "ChunkDeltaReceiverTest.java"
Cohesion: 0.11
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 27 - "PingProber"
Cohesion: 0.11
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "org.spongepowered.asm.mixin.injection.Inject"
Cohesion: 0.13
Nodes (5): AcquirePoiMixin, SocializeAtBellMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "RngCaptureTest"
Cohesion: 0.05
Nodes (10): RngCapture, Partition, PartitionState, PositionRandom, State, ChunkSnapshotCaptureTest, RngCaptureTest, LegacyRandomSource (+2 more)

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

### Community 51 - "ClientSyncBridge"
Cohesion: 0.15
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 52 - "net.minecraft.resources.Identifier"
Cohesion: 0.06
Nodes (5): CoWorldDefaults, ProtocolVersion, SyncPackets, SyncAdmissionResult, SyncCacheStatus

### Community 53 - ".reason"
Cohesion: 0.16
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 56 - "Boundary"
Cohesion: 0.07
Nodes (12): ResidentChunkSnapshotInstall, ExpectedBaseline, Boundary, Scope, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED (+4 more)

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.13
Nodes (9): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+1 more)

### Community 61 - "with"
Cohesion: 0.07
Nodes (27): run, COWORLD_TERRAIN_EVIDENCE, jobs, native-terrain, name, defaults, env, runs-on (+19 more)

### Community 62 - "CompositeBehaviorMixin.java"
Cohesion: 0.14
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 66 - "org.apache.commons.lang3.mutable.MutableInt"
Cohesion: 0.17
Nodes (3): DoorInteraction, InteractWithDoorMixin, SetHiddenStateMixin

### Community 67 - ".field"
Cohesion: 0.05
Nodes (9): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, Timing, AdapterAccessorTest, Fixture (+1 more)

### Community 68 - ".requireFullHeightmaps"
Cohesion: 0.27
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 69 - ".rejects"
Cohesion: 0.11
Nodes (4): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest

### Community 70 - ".roots"
Cohesion: 0.24
Nodes (4): Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "SnapshotEnvelopeBatch"
Cohesion: 0.17
Nodes (6): SnapshotEnvelopeBatch, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.18
Nodes (3): ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "SyncAdmission"
Cohesion: 0.09
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 77 - "SyncFilePart"
Cohesion: 0.14
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 78 - ".installAtPausedTickTail"
Cohesion: 0.18
Nodes (6): ResidentChunkTerrainInstall, BlockChange, Mutation, RecoveryRequired, RolledBack, ResidentChunkTerrainInstallTest

### Community 79 - "ResidentChunkLightBoundary.java"
Cohesion: 0.19
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 81 - ".stage"
Cohesion: 0.14
Nodes (6): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BiomeRows, ChunkSectionRestoreTest, HolderOwner<>

### Community 82 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.25
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 83 - "CoWorldLog"
Cohesion: 0.11
Nodes (5): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 86 - "ManifestBuilder"
Cohesion: 0.12
Nodes (10): ExecutionRoot, ExecutionSnapshot, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp (+2 more)

### Community 87 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, CachePublisherTest, CacheUsageTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.11
Nodes (16): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED, ChunkCatchUp (+8 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.17
Nodes (5): NativeTailCapture, Cancellation, Captured, Pending, Partitions

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (32): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Capture and restore, Encoding and restore, Entities and AI, Exact encoding (+24 more)

### Community 95 - "SnapshotAdapter"
Cohesion: 0.18
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 97 - "Limits"
Cohesion: 0.16
Nodes (3): CanonicalReader, Limits, CanonicalReaderTest

### Community 98 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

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

### Community 113 - "PublishedLightGate"
Cohesion: 0.14
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 115 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 116 - "java.nio.file.FileVisitResult"
Cohesion: 0.20
Nodes (4): SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 119 - "ScheduledTickCapture"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 121 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 126 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.22
Nodes (3): ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 128 - "Initial sync"
Cohesion: 0.22
Nodes (9): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+1 more)

### Community 131 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.09
Nodes (10): TerrainReadbackFault, ChunkSnapshotCapture, ResidentChunkBlockRestore, ResidentChunkDeltaInstall, Change, SlotState, ANDESITE, STONE (+2 more)

### Community 132 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 134 - "TransferUnit"
Cohesion: 0.21
Nodes (5): SnapshotEntityGraph, Member, Row, TransferUnit, TransferUnitTest

### Community 136 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 137 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 139 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 140 - ".stage"
Cohesion: 0.36
Nodes (3): ChunkLightRestore, Layer, `extra` chunk metadata

### Community 144 - "NativeSchedulerEligibility"
Cohesion: 0.25
Nodes (6): NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS, NOT_RESIDENT, WRONG_THREAD

### Community 146 - "OneShotAccess"
Cohesion: 0.15
Nodes (3): OneShotAccess, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin

### Community 148 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 149 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

### Community 151 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

## Knowledge Gaps
- **34 isolated node(s):** `STONE`, `ANDESITE`, `INT`, `LONG`, `POSITION` (+29 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 595 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **57 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldServer`, `.replaceAtPausedTickTail`, `.stage`?**
  _High betweenness centrality (0.035) - this node is a cross-community bridge._
- **Are the 32 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 32 INFERRED edges - model-reasoned connections that need verification._
- **What connects `STONE`, `ANDESITE`, `INT` to the rest of the system?**
  _34 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.junit.jupiter.api.Test` be split into smaller, more focused modules?**
  _Cohesion score 0.09795918367346938 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `SyncManifest` to `SyncAttempt`, `SyncAttemptTest`, `ClientSyncBridge`, `net.minecraft.resources.Identifier`, `.rejects`, `.roots`, `ServerSyncCoordinator`, `SyncAdmission`, `SyncFilePart`, `SyncWireTest`, `net.minecraft.network.FriendlyByteBuf`, `.revisionId`, `assertequals`, `path`?**
  _High betweenness centrality (0.030) - this node is a cross-community bridge._
- **Should `CoWorldServer` be split into smaller, more focused modules?**
  _Cohesion score 0.11724137931034483 - nodes in this community are weakly interconnected._
- **Why does `ManifestEntry` connect `.rejects` to `HelloTest`, `SyncManifest`, `net.minecraft.resources.Identifier`, `net.minecraft.network.FriendlyByteBuf`, `ManifestBuilder`, `CachePublisher`, `assertequals`, `path`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._