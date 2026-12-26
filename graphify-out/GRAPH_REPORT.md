# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 254 files · ~148,446 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 4015 nodes · 13817 edges · 164 communities (97 shown, 67 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1396 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `19934678`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.junit.jupiter.api.Test
- TransferUnit
- coremodel.md
- CoWorldCommon
- AdapterManifestTest
- with
- BlockEntityCapture
- steps
- EntityCapture
- Single implementation list
- Client server bootstrap
- ResidentChunkDeltaBindingTest.java
- Core model: live chunk simulation offloading
- .loadOrCreate
- OwnershipLedgerTest
- net.minecraft.network.FriendlyByteBuf
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- CoWorldServer.java
- dry_run
- Border-only connection detection
- EntityCaptureTest
- Ownership handover
- BrainCaptureTest
- BorderBandIndex
- PingProber
- CoWorld
- CoWorldPackets
- net.minecraft.world.entity.LivingEntity
- org.spongepowered.asm.mixin.injection.Inject
- SyncAttemptTest
- release_app.py
- .snapshotEnvelope
- Delta sync
- testing.md
- net.minecraft.nbt.CompoundTag
- ResidentChunkSourceDriver
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- SnapshotEntityGraphTest
- Disconnect
- Server configuration
- Entity handover
- ClientSyncBridge
- ServerSyncCoordinator.java
- .select
- BrainCapture
- ExtraCapture
- ChunkDeltaReceiverTest
- VillagerBehaviorCapture
- ResidentChunkDeltaBindingTest
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- CanonicalNbtTest
- CompositeBehaviorMixin.java
- InputWatermark
- EntityMemoryCapture
- .get
- Boundary
- .field
- RngCaptureTest
- ManifestEntry
- .reason
- .prepare
- SnapshotEnvelopeBatch
- with
- ResidentChunkLightBoundary.java
- ServerSyncCoordinator
- SyncAdmission
- .save
- CoWorldLog
- .replaceAtPausedTickTail
- NavigationCapture
- .refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished
- BackgroundSyncQueueTest
- .stage
- CanonicalChunkHasher
- .stage
- CachePublisher
- SyncAllowance
- ChunkDeltaReceiver
- .loadManifest
- release.yml
- net.minecraft.world.level.chunk.LevelChunk
- Snapshot adapter
- AdmittedDeltaTest
- Limits
- CoWorld release App rollout
- plan
- stage
- SyncSendLedger
- ConnectionSendMixin.java
- Bugs
- AdapterManifestLoader.java
- .checkStandaloneData
- PublishedLightGate
- SetEntityLookTargetSometimesMixin.java
- Handshake
- BlockEventCapture
- net.minecraft.world.ticks.ScheduledTick
- .resolve
- CanonicalWriter
- net.minecraft.world.entity.ai.Brain
- Hosted release App pilot proposal, not started
- SensingCapture
- .replaceAtPausedTickTail
- net.minecraft.world.level.ChunkPos
- CoWorldConfig
- Technical Plan (Architecture)
- java.nio.file.FileVisitResult
- .end
- AdmittedDelta
- .stage
- env
- check
- .add
- CoWorld Handshake
- ResidentChunkDeltaInstall
- .requireConsistent
- OneShotAccess
- .hash
- TpsGuardTest
- PathCapture
- net.minecraft.server.level.ServerLevel
- land
- TokenBucketTest
- .requireFullHeightmaps
- org.apache.commons.lang3.mutable.MutableInt
- `random` compound
- AdapterManifestException

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 113 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `BrainCaptureTest` - 69 edges
5. `RuntimeArtifact` - 61 edges
6. `AdapterManifestTest` - 56 edges
7. `FieldAccessor` - 53 edges
8. `TransferUnit` - 53 edges
9. `SyncFilePart` - 51 edges
10. `RngCaptureTest` - 51 edges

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

## Communities (164 total, 67 thin omitted)

### Community 0 - "org.junit.jupiter.api.Test"
Cohesion: 0.05
Nodes (8): Accept, CanonicalWriterTest, AcceptTest, DeclineTest, ProtocolVersionTest, ExecutionSourceTest, SyncAdmissionTest, ServerSyncCoordinatorTest

### Community 1 - "TransferUnit"
Cohesion: 0.10
Nodes (17): TransferUnit, ClaimArbiter, Claimant, HandBackReason, CLEAN_SHUTDOWN, CONSOLIDATION, FAILURE_RECOVERY, ROUTINE (+9 more)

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

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "ResidentChunkDeltaBindingTest.java"
Cohesion: 0.10
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 14 - "OwnershipLedgerTest"
Cohesion: 0.13
Nodes (21): OwnershipLedger, Abort, Attempt, Boundary, Chunk, Commit, Committed, FinalState (+13 more)

### Community 15 - "net.minecraft.network.FriendlyByteBuf"
Cohesion: 0.07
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

### Community 20 - "CoWorldServer.java"
Cohesion: 0.07
Nodes (3): ClientSettings, Decline, ProtocolVersion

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
Cohesion: 0.14
Nodes (4): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 26 - "BorderBandIndex"
Cohesion: 0.05
Nodes (40): BorderBandIndex, Bands, Boundary, Chunk, Detection, Position, Revision, Status (+32 more)

### Community 27 - "PingProber"
Cohesion: 0.09
Nodes (10): HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber, Echo (+2 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "org.spongepowered.asm.mixin.injection.Inject"
Cohesion: 0.16
Nodes (4): AcquirePoiMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 35 - "SyncAttemptTest"
Cohesion: 0.07
Nodes (16): CachePins, Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication (+8 more)

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "ResidentChunkSourceDriver"
Cohesion: 0.18
Nodes (8): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink

### Community 42 - "SyncManifest"
Cohesion: 0.08
Nodes (5): RuntimeArtifact, SyncManifest, Check, SyncManifestTest, SyncWireTest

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
Cohesion: 0.11
Nodes (7): ClientNetworkBridge, ClientSyncBridge, Play, Retention, HelloSender, ClientSyncBridgeTest, Link

### Community 52 - "ServerSyncCoordinator.java"
Cohesion: 0.06
Nodes (5): CoWorldDefaults, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 54 - "BrainCapture"
Cohesion: 0.16
Nodes (3): BrainCapture, LiveMemories, Prepared

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "ResidentChunkDeltaBindingTest"
Cohesion: 0.20
Nodes (3): ResidentChunkDeltaBinding, Change, ResidentChunkDeltaBindingTest

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.12
Nodes (10): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+2 more)

### Community 62 - "CompositeBehaviorMixin.java"
Cohesion: 0.12
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 63 - "InputWatermark"
Cohesion: 0.08
Nodes (16): InputDelivery, InputReplayWindow, CausePage, Offer, BUFFERED, CONFLICT, DUPLICATE, READY (+8 more)

### Community 65 - ".get"
Cohesion: 0.14
Nodes (3): ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest

### Community 66 - "Boundary"
Cohesion: 0.10
Nodes (9): Boundary, Scope, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED, ChunkCatchUpSessionTest (+1 more)

### Community 67 - ".field"
Cohesion: 0.05
Nodes (9): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, Timing, AdapterAccessorTest, Fixture (+1 more)

### Community 68 - "RngCaptureTest"
Cohesion: 0.05
Nodes (10): RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, RngCaptureTest, LegacyRandomSource (+2 more)

### Community 69 - "ManifestEntry"
Cohesion: 0.10
Nodes (4): CacheDeclaration, ManifestEntry, CacheDeclarationTest, ManifestEntryTest

### Community 70 - ".reason"
Cohesion: 0.11
Nodes (9): ClientSyncReceiver, ExecutionRoot, ExecutionSnapshot, SelectedRoots, ClientSyncReceiverTest, Setup, Fixtures, ManifestBuilderTest (+1 more)

### Community 72 - "SnapshotEnvelopeBatch"
Cohesion: 0.15
Nodes (11): SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows, Block entities: canonical data hygiene (+3 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "ResidentChunkLightBoundary.java"
Cohesion: 0.20
Nodes (3): ResidentChunkLightBoundary, Access, View

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.13
Nodes (4): SyncIdentity, CoWorldServer, ServerSyncCoordinator, Session

### Community 76 - "SyncAdmission"
Cohesion: 0.16
Nodes (7): SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 78 - "CoWorldLog"
Cohesion: 0.13
Nodes (4): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest

### Community 81 - ".refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished"
Cohesion: 0.22
Nodes (3): ChunkLightRestoreTest, LightChunkGetter, LightChunkGetter

### Community 82 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 84 - ".stage"
Cohesion: 0.38
Nodes (3): ChunkLightRestore, Layer, `extra` chunk metadata

### Community 86 - ".stage"
Cohesion: 0.11
Nodes (6): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 88 - "CachePublisher"
Cohesion: 0.05
Nodes (14): CachePublisher, SimpleFileVisitor<>, ExecutionSource, FrozenExecutionSource, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget (+6 more)

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.25
Nodes (9): ChunkCatchUp, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.12
Nodes (6): ChunkSnapshotCapture, ResidentChunkBlockRestore, ResidentChunkSnapshotInstall, ExpectedBaseline, ResidentChunkSourceTrack, Started

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (27): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Encoding and restore, Entities and AI, `extra.block_events`, Fail-closed rules (+19 more)

### Community 97 - "Limits"
Cohesion: 0.16
Nodes (3): CanonicalReader, Limits, CanonicalReaderTest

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

### Community 111 - "AdapterManifestLoader.java"
Cohesion: 0.20
Nodes (4): DefaultValue, Entry, Field, AdapterManifestLoader

### Community 113 - "PublishedLightGate"
Cohesion: 0.13
Nodes (5): PublishedLightGate, Access, Busy, NativeLightPublicationMixin, PublishedLightGateTest

### Community 115 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 119 - "net.minecraft.world.ticks.ScheduledTick"
Cohesion: 0.16
Nodes (3): NativeScheduledQueueRestore, OrderKey, ScheduledTickCaptureTest

### Community 120 - ".resolve"
Cohesion: 0.15
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 126 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.15
Nodes (4): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row

### Community 128 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 129 - "java.nio.file.FileVisitResult"
Cohesion: 0.21
Nodes (4): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 131 - ".end"
Cohesion: 0.13
Nodes (3): BlockCapture, BlockCaptureTest, ChunkSnapshotCaptureTest

### Community 132 - "AdmittedDelta"
Cohesion: 0.18
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 134 - ".stage"
Cohesion: 0.34
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 135 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 136 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 137 - ".add"
Cohesion: 0.09
Nodes (4): CanonicalNbt, CompoundFrame, Frame, ListFrame

### Community 143 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 144 - "ResidentChunkDeltaInstall"
Cohesion: 0.25
Nodes (4): ResidentChunkDeltaInstall, SlotState, ANDESITE, STONE

### Community 146 - "OneShotAccess"
Cohesion: 0.15
Nodes (3): OneShotAccess, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin

### Community 153 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.17
Nodes (10): NativeTailCapture, Cancellation, Captured, Pending, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED, ELIGIBLE_FOR_SCHEDULED_DISPATCH, LEVEL_NOT_RUNNING_SCHEDULED_TICKS (+2 more)

### Community 162 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 179 - ".requireFullHeightmaps"
Cohesion: 0.27
Nodes (3): ChunkTerrainRestore, Staged, ChunkTerrainRestoreTest

### Community 180 - "org.apache.commons.lang3.mutable.MutableInt"
Cohesion: 0.17
Nodes (3): DoorInteraction, InteractWithDoorMixin, SetHiddenStateMixin

### Community 184 - "`random` compound"
Cohesion: 0.33
Nodes (6): Capture and restore, Exact encoding, Partition model, `random` compound, Tests, Verified native shape

## Knowledge Gaps
- **61 isolated node(s):** `INT`, `LONG`, `POSITION`, `OPTIONAL_POSITION`, `POSITION_LIST` (+56 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 630 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **67 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `SnapshotEnvelopeBatch`, `.stage`, ``random` compound`?**
  _High betweenness centrality (0.039) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INT`, `LONG`, `POSITION` to the rest of the system?**
  _61 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.junit.jupiter.api.Test` be split into smaller, more focused modules?**
  _Cohesion score 0.04893882646691636 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `SyncManifest` to `net.minecraft.network.FriendlyByteBuf`, `CoWorldPackets`, `SyncAttemptTest`, `ClientSyncBridge`, `ServerSyncCoordinator.java`, `ManifestEntry`, `.reason`, `ServerSyncCoordinator`, `SyncAdmission`, `CachePublisher`, `net.minecraft.world.level.ChunkPos`, `uuid`?**
  _High betweenness centrality (0.035) - this node is a cross-community bridge._
- **Should `TransferUnit` be split into smaller, more focused modules?**
  _Cohesion score 0.09789288849868305 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `ManifestEntry` to `Single implementation list`, `net.minecraft.network.FriendlyByteBuf`, `CoWorldServer.java`, `CoWorldPackets`, `ClientSyncBridge`, `Handshake`, `Technical Plan (Architecture)`?**
  _High betweenness centrality (0.029) - this node is a cross-community bridge._