# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 231 files · ~134,440 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 3591 nodes · 12255 edges · 150 communities (92 shown, 58 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1173 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `86f59a69`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.junit.jupiter.api.Test
- ClientSyncBridge
- coremodel.md
- CoWorldServer
- ChestInventoryRestore.java
- with
- BlockEntityCapture
- steps
- net.minecraft.nbt.CompoundTag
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
- .prepare
- dry_run
- Border-only connection detection
- EntityCaptureTest
- Ownership handover
- BrainCaptureTest
- ChunkDeltaReceiver
- PingProber
- CoWorld
- assertequals
- net.minecraft.world.entity.LivingEntity
- OneShotStateMixin
- SyncAttemptTest
- release_app.py
- AdapterManifestTest
- Delta sync
- testing.md
- RngCaptureTest
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- SnapshotEntityGraphTest
- Disconnect
- Server configuration
- Entity handover
- CoWorldLog
- ServerSyncCoordinator.java
- .reason
- BrainCapture
- ExtraCapture
- ResidentChunkSourceDriver
- RngCapture
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- CanonicalNbtTest
- at
- FieldAccessor
- net.minecraft.world.entity.Entity
- net.minecraft.nbt.ListTag
- net.minecraft.world.level.chunk.LevelChunk
- .field
- AdapterManifestLoader
- .rejects
- .roots
- .prepare
- SnapshotEnvelopeBatch
- with
- Decline
- ServerSyncCoordinator
- ExecutionSource
- ClientSyncReceiver
- State
- ResidentChunkLightBoundary.java
- NavigationCapture
- ChunkSectionRestoreTest
- BackgroundSyncQueueTest
- State
- .read
- net.minecraft.network.FriendlyByteBuf
- ManifestBuilder
- .loadManifest
- CachePublisher
- .transfersAndPublishesOneRevision
- ChunkDeltaReceiverTest.java
- SyncWireTest
- release.yml
- java.nio.file.FileVisitResult
- Snapshot adapter
- Boundary
- CoWorldPacketsValidationTest
- .applyNextAtPausedTickTail
- Envelope
- CoWorld release App rollout
- SyncAdmission
- TokenBucket
- list
- .end
- plan
- stage
- SyncSendLedger
- ConnectionSendMixin.java
- Bugs
- AdapterAccessorTest
- .checkStandaloneData
- CoWorld Handshake
- PiglinAiMixin.java
- Handshake
- UnknownRandomSource
- BlockEventCapture
- ScheduledTickCapture
- PathCapture
- CanonicalReader
- MovementBehaviorCapture
- Hosted release App pilot proposal, not started
- SensingCapture
- net.minecraft.world.level.ChunkPos
- AdmittedDeltaTest
- HandshakeHandler
- Initial sync
- CompoundFrame
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- Technical Plan (Architecture)
- .register
- .installFirstAtPausedTickTail
- .hash
- assertthrows
- ExecutionRoot
- Alternatives Considered
- Logging
- .capturesArmadilloMovementSinkSubclass
- env
- check
- AdapterManifestException
- OneShotAccess
- Publication
- CachePinsTest
- land

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 113 edges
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
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- ``subTickCount`` --references--> `TransferUnit`  [INFERRED]
  docs/adapter.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/types/TransferUnit.java

## Import Cycles
- None detected.

## Communities (150 total, 58 thin omitted)

### Community 0 - "org.junit.jupiter.api.Test"
Cohesion: 0.08
Nodes (4): CanonicalWriterTest, ProtocolVersionTest, SyncAdmissionTest, TokenBucketTest

### Community 1 - "ClientSyncBridge"
Cohesion: 0.14
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 3 - "CoWorldServer"
Cohesion: 0.14
Nodes (14): CoWorldCommon, CoWorldServer, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+6 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.09
Nodes (5): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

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
Cohesion: 0.18
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 14 - "SyncAttempt"
Cohesion: 0.10
Nodes (8): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision

### Community 15 - "HelloTest"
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

### Community 19 - ".prepare"
Cohesion: 0.19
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

### Community 26 - "ChunkDeltaReceiver"
Cohesion: 0.16
Nodes (8): AdmittedDelta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 27 - "PingProber"
Cohesion: 0.18
Nodes (3): PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "assertequals"
Cohesion: 0.07
Nodes (4): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 34 - "OneShotStateMixin"
Cohesion: 0.12
Nodes (5): AcquirePoiMixin, OneShotStateMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 35 - "SyncAttemptTest"
Cohesion: 0.17
Nodes (3): CachePins, WriteQueue, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "RngCaptureTest"
Cohesion: 0.17
Nodes (3): RngCaptureTest, LegacyRandomSource, LegacyRandomSource

### Community 42 - "SyncManifest"
Cohesion: 0.09
Nodes (4): RuntimeArtifact, SyncManifest, SimpleFileVisitor<>, SyncManifestTest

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

### Community 51 - "CoWorldLog"
Cohesion: 0.10
Nodes (6): CoWorldClientClient, CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 53 - ".reason"
Cohesion: 0.16
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 56 - "ResidentChunkSourceDriver"
Cohesion: 0.17
Nodes (9): ResidentChunkSourceDriver, Attempt, Baseline, Changed, CheckedUnchanged, Output, Pending, Sink (+1 more)

### Community 57 - "RngCapture"
Cohesion: 0.17
Nodes (3): RngCapture, Partition, PositionRandom

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.12
Nodes (10): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin, SocializeAtBellMixin (+2 more)

### Community 62 - "at"
Cohesion: 0.12
Nodes (5): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, SetClosestHomeAsWalkTargetMixin, TriggerGateMixin

### Community 63 - "FieldAccessor"
Cohesion: 0.16
Nodes (3): AdapterAccessor, FieldAccessor, Timing

### Community 66 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.12
Nodes (10): NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkBlockRestore, Change, SlotState, ANDESITE (+2 more)

### Community 67 - ".field"
Cohesion: 0.06
Nodes (12): GoalCoverage, GoalField, VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION (+4 more)

### Community 69 - ".rejects"
Cohesion: 0.10
Nodes (6): CacheDeclaration, ManifestEntry, CacheDeclarationTest, Check, ManifestEntryTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 70 - ".roots"
Cohesion: 0.21
Nodes (5): SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "SnapshotEnvelopeBatch"
Cohesion: 0.21
Nodes (7): SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, SelectedBlockEntityRow, TickRows

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 76 - "ExecutionSource"
Cohesion: 0.13
Nodes (4): ExecutionSource, FrozenExecutionSource, PartSource, SyncFailure

### Community 78 - "State"
Cohesion: 0.12
Nodes (4): Partitions, PartitionState, State, ChunkSnapshotCaptureTest

### Community 79 - "ResidentChunkLightBoundary.java"
Cohesion: 0.06
Nodes (13): ChunkLightRestore, Layer, PublishedLightGate, Access, Busy, ResidentChunkLightBoundary, Access, View (+5 more)

### Community 81 - "ChunkSectionRestoreTest"
Cohesion: 0.06
Nodes (14): ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, ResidentChunkBiomeRestore, Change, ResidentChunkMetadataRestore, MapRows (+6 more)

### Community 82 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 83 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 86 - "ManifestBuilder"
Cohesion: 0.14
Nodes (8): ExecutionSnapshot, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 87 - ".loadManifest"
Cohesion: 0.24
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, CachePublisherTest, CacheUsageTest

### Community 90 - "ChunkDeltaReceiverTest.java"
Cohesion: 0.11
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "java.nio.file.FileVisitResult"
Cohesion: 0.21
Nodes (4): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 94 - "Snapshot adapter"
Cohesion: 0.06
Nodes (37): BlockSnapshotRestore, BlockSnapshotRestoreTest, Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract (+29 more)

### Community 95 - "Boundary"
Cohesion: 0.08
Nodes (7): ChunkCatchUp, Boundary, Delta, Scope, ChunkCatchUpSessionTest, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 97 - ".applyNextAtPausedTickTail"
Cohesion: 0.13
Nodes (3): CanonicalNbt, Limits, CanonicalReaderTest

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "SyncAdmission"
Cohesion: 0.17
Nodes (6): SyncAdmission, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 104 - "list"
Cohesion: 0.07
Nodes (3): ResidentChunkDeltaInstall, TransferUnit, TransferUnitTest

### Community 105 - ".end"
Cohesion: 0.13
Nodes (3): BlockCapture, ChunkSnapshotCapture, BlockCaptureTest

### Community 106 - "plan"
Cohesion: 0.29
Nodes (7): plan, base, version, environment, if, outputs, runs-on

### Community 107 - "stage"
Cohesion: 0.29
Nodes (7): stage, commit, environment, if, needs, outputs, runs-on

### Community 108 - "SyncSendLedger"
Cohesion: 0.27
Nodes (5): SyncSendLedger, Decision, ABORT_PROTOCOL_VIOLATION, APPLY, SyncSendLedgerTest

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "AdapterAccessorTest"
Cohesion: 0.13
Nodes (4): MethodAccessor, Mismatch, AdapterAccessorTest, Fixture

### Community 113 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 115 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 119 - "ScheduledTickCapture"
Cohesion: 0.07
Nodes (8): NativeScheduledQueueRestore, OrderKey, NativeScheduledTickBoundary, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, NativeScheduledTickBoundaryTest, ScheduledTickCaptureTest

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.45
Nodes (3): SnapshotEntityGraph, Member, Row

### Community 127 - "HandshakeHandler"
Cohesion: 0.09
Nodes (8): CoWorldConfig, HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, SessionManager

### Community 128 - "Initial sync"
Cohesion: 0.22
Nodes (9): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+1 more)

### Community 129 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 131 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 132 - ".register"
Cohesion: 0.36
Nodes (3): ClientNetworkBridge, ClientSettings, HelloSender

### Community 135 - ".installFirstAtPausedTickTail"
Cohesion: 0.13
Nodes (8): ResidentChunkSnapshotInstall, ExpectedBaseline, ChunkCatchUpSession, State, AWAITING_SNAPSHOT, INSTALLED, RETIRED, Snapshot and delta ordering

### Community 140 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 141 - "Logging"
Cohesion: 0.33
Nodes (5): Levels, Logging, Rules, What goes at debug, What goes at normal

### Community 143 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 144 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 146 - "OneShotAccess"
Cohesion: 0.16
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, SetHiddenStateMixin

### Community 147 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

### Community 149 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

## Knowledge Gaps
- **29 isolated node(s):** `STONE`, `ANDESITE`, `INT`, `LONG`, `POSITION` (+24 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 572 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **58 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CacheDeclaration` connect `.rejects` to `HelloTest`, `ServerSyncCoordinator.java`, `net.minecraft.network.FriendlyByteBuf`, `list`, `Handshake`, `Technical Plan (Architecture)`, `.register`?**
  _High betweenness centrality (0.043) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `STONE`, `ANDESITE`, `INT` to the rest of the system?**
  _29 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.junit.jupiter.api.Test` be split into smaller, more focused modules?**
  _Cohesion score 0.07680491551459294 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `SyncManifest` to `ClientSyncBridge`, `SyncAttempt`, `assertequals`, `SyncAttemptTest`, `ServerSyncCoordinator.java`, `.reason`, `.rejects`, `.roots`, `ServerSyncCoordinator`, `ExecutionSource`, `ClientSyncReceiver`, `net.minecraft.network.FriendlyByteBuf`, `SyncAdmission`, `list`?**
  _High betweenness centrality (0.034) - this node is a cross-community bridge._
- **Should `ClientSyncBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.14285714285714285 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldServer`, `ChunkSectionRestoreTest`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._