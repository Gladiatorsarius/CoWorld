# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 218 files · ~124,374 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 3425 nodes · 11557 edges · 150 communities (79 shown, 71 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1138 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `539295ec`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- CanonicalWriterTest
- ClientSyncBridge
- coremodel.md
- CoWorldCommon
- SyncAdmission
- with
- BlockEntityCapture
- steps
- net.minecraft.nbt.CompoundTag
- Single implementation list
- Client server bootstrap
- OneShotAccess
- Core model: live chunk simulation offloading
- .loadOrCreate
- net.minecraft.world.level.ChunkPos
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.world.level.LevelHeightAccessor
- ServerSyncCoordinator.java
- dry_run
- Border-only connection detection
- ConnectionSendMixin.java
- Ownership handover
- BrainCaptureTest
- ChunkDeltaReceiver
- PingProber
- CoWorld
- AdapterManifestTest
- net.minecraft.world.entity.LivingEntity
- org.spongepowered.asm.mixin.injection.Inject
- SyncAttemptTest
- release_app.py
- .snapshotEnvelope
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
- EntityCaptureTest
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- .reason
- BrainCapture
- ExtraCapture
- ChunkDeltaReceiverTest
- VillagerBehaviorCapture
- AdapterAccessorTest
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- CanonicalNbtTest
- CompositeBehaviorMixin.java
- org.apache.commons.lang3.mutable.MutableInt
- EntityMemoryCapture
- ChunkSectionRestore.java
- .stage
- .captureSelector
- PartitionState
- .rejects
- .roots
- FieldAccessor
- .stage
- with
- Decline
- ServerSyncCoordinator
- State
- SyncFilePart
- RngCaptureTest
- AdapterManifestLoader
- NavigationCapture
- GoalCoverage
- BackgroundSyncQueueTest
- AdmittedDelta
- .prepare
- CanonicalReaderTest
- ManifestBuilder
- net.minecraft.world.entity.ai.Brain
- .stagingPath
- SyncAllowance
- ChunkDeltaReceiverTest.java
- TokenBucketTest
- release.yml
- net.minecraft.network.FriendlyByteBuf
- Snapshot adapter
- Boundary
- CoWorldPacketsValidationTest
- .requireSamePlainMetadata
- ScheduledTickCaptureTest
- CoWorld release App rollout
- CompoundFrame
- SnapshotAdapter
- CanonicalReader
- CanonicalWriter
- plan
- stage
- SyncSendLedger
- ExecutionRoot
- Bugs
- .field
- .checkStandaloneData
- ChunkCatchUpSessionTest
- SetEntityLookTargetSometimesMixin.java
- Handshake
- CoWorldServer
- BlockEventCapture
- NativeScheduledQueueRestoreTest
- PathCapture
- java.nio.file.FileVisitResult
- ChunkTerrainRestoreTest
- Hosted release App pilot proposal, not started
- SensingCaptureTest.java
- env
- AdmittedDeltaTest
- check
- land
- .end
- org.junit.jupiter.api.Test
- Technical Plan (Architecture)
- .selectorMismatch
- CanonicalChunkHasher
- RngCapture
- Logging
- list
- .requireConsistent
- AdapterManifestException
- SyncIdentity
- .declinesUnknownLegacySubclass
- ChunkLightRestore.java
- State
- UnknownRandomSource
- CoWorld Handshake
- Partition

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 108 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `BrainCaptureTest` - 69 edges
5. `RuntimeArtifact` - 61 edges
6. `AdapterManifestTest` - 56 edges
7. `FieldAccessor` - 52 edges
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

## Communities (150 total, 71 thin omitted)

### Community 1 - "ClientSyncBridge"
Cohesion: 0.05
Nodes (18): ClientNetworkBridge, CoWorldClientClient, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, CoWorldLog (+10 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.15
Nodes (12): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+4 more)

### Community 4 - "SyncAdmission"
Cohesion: 0.11
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.12
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.10
Nodes (21): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+13 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "OneShotAccess"
Cohesion: 0.15
Nodes (3): OneShotAccess, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 14 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.15
Nodes (9): SnapshotEntityGraph, Member, Row, SnapshotEnvelopeBatch, BlockEventRows, SelectedBlockEntityRow, TickRows, TransferUnit (+1 more)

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

### Community 19 - "net.minecraft.world.level.LevelHeightAccessor"
Cohesion: 0.31
Nodes (3): ChunkHeightmapRestore, Layer, ChunkHeightmapRestoreTest

### Community 20 - "ServerSyncCoordinator.java"
Cohesion: 0.05
Nodes (6): CoWorldDefaults, ProtocolVersion, SyncPackets, SyncAdmissionResult, SyncCacheStatus, CoWorldLog

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 23 - "ConnectionSendMixin.java"
Cohesion: 0.26
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.13
Nodes (5): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 26 - "ChunkDeltaReceiver"
Cohesion: 0.20
Nodes (9): ChunkCatchUp, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 27 - "PingProber"
Cohesion: 0.07
Nodes (11): CoWorldConfig, HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber (+3 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "org.spongepowered.asm.mixin.injection.Inject"
Cohesion: 0.12
Nodes (6): AcquirePoiMixin, SocializeAtBellMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin, TriggerGateMixin

### Community 35 - "SyncAttemptTest"
Cohesion: 0.07
Nodes (16): CachePins, Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication (+8 more)

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "CachePublisher"
Cohesion: 0.18
Nodes (3): CachePublisher, SimpleFileVisitor<>, SyncFailure

### Community 42 - "SyncManifest"
Cohesion: 0.13
Nodes (4): ManifestEntry, RuntimeArtifact, SyncManifest, SyncManifestTest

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

### Community 52 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.20
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 53 - ".reason"
Cohesion: 0.16
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - "AdapterAccessorTest"
Cohesion: 0.18
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.13
Nodes (9): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+1 more)

### Community 62 - "CompositeBehaviorMixin.java"
Cohesion: 0.17
Nodes (3): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin

### Community 63 - "org.apache.commons.lang3.mutable.MutableInt"
Cohesion: 0.19
Nodes (3): DoorInteraction, InteractWithDoorMixin, SetHiddenStateMixin

### Community 69 - ".rejects"
Cohesion: 0.13
Nodes (4): CacheDeclaration, CacheDeclarationTest, Check, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 70 - ".roots"
Cohesion: 0.18
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - "FieldAccessor"
Cohesion: 0.06
Nodes (10): FieldAccessor, ChestInventoryRestore, ChunkTerrainRestore, Staged, NativeScheduledQueueRestore, OrderKey, NativeScheduledTickBoundary, ScheduledTickCapture (+2 more)

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 77 - "SyncFilePart"
Cohesion: 0.15
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 82 - "BackgroundSyncQueueTest"
Cohesion: 0.15
Nodes (13): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+5 more)

### Community 83 - "AdmittedDelta"
Cohesion: 0.16
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 85 - "CanonicalReaderTest"
Cohesion: 0.16
Nodes (3): CanonicalNbt, Limits, CanonicalReaderTest

### Community 86 - "ManifestBuilder"
Cohesion: 0.16
Nodes (7): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 90 - "ChunkDeltaReceiverTest.java"
Cohesion: 0.11
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (31): BlockSnapshotRestore, BlockSnapshotRestoreTest, Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract (+23 more)

### Community 95 - "Boundary"
Cohesion: 0.17
Nodes (5): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest, Snapshot and delta ordering

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 103 - "SnapshotAdapter"
Cohesion: 0.28
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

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

### Community 115 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 121 - "java.nio.file.FileVisitResult"
Cohesion: 0.21
Nodes (4): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 127 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 128 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 129 - ".end"
Cohesion: 0.14
Nodes (3): BlockCapture, ChunkSnapshotCapture, BlockCaptureTest

### Community 130 - "org.junit.jupiter.api.Test"
Cohesion: 0.07
Nodes (4): ManifestEntryTest, ProtocolVersionTest, SyncWireTest, SyncAdmissionTest

### Community 131 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 137 - "Logging"
Cohesion: 0.29
Nodes (6): Levels, Logging, One logger per module, Rules, What goes at debug, What goes at normal

### Community 144 - "ChunkLightRestore.java"
Cohesion: 0.15
Nodes (5): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, `extra` chunk metadata

### Community 145 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 148 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

## Knowledge Gaps
- **27 isolated node(s):** `INT`, `LONG`, `POSITION`, `OPTIONAL_POSITION`, `POSITION_LIST` (+22 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 559 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **71 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Snapshot adapter` connect `Snapshot adapter` to `ClientSyncBridge`, `coremodel.md`, `CoWorldCommon`, `ChunkLightRestore.java`?**
  _High betweenness centrality (0.035) - this node is a cross-community bridge._
- **Are the 26 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.canonical()`) actually correct?**
  _`CanonicalWriter` has 26 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INT`, `LONG`, `POSITION` to the rest of the system?**
  _27 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CanonicalWriterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.13333333333333333 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `.rejects` to `ClientSyncBridge`, `HelloTest`, `SyncManifest`, `net.minecraft.network.FriendlyByteBuf`, `Handshake`, `Technical Plan (Architecture)`, `list`?**
  _High betweenness centrality (0.033) - this node is a cross-community bridge._
- **Should `ClientSyncBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.051111111111111114 - nodes in this community are weakly interconnected._
- **Why does `FieldAccessor` connect `FieldAccessor` to `BlockEntityCapture`, `net.minecraft.nbt.CompoundTag`, `net.minecraft.nbt.Tag`, `GoalCoverage.java`, `net.minecraft.world.entity.ai.behavior.BehaviorControl`, `BrainCapture`, `ExtraCapture`, `VillagerBehaviorCapture`, `NavigationCapture`, `GoalCoverage`, `.prepare`, `net.minecraft.world.entity.ai.Brain`, `.field`, `BlockEventCapture`, `SensingCaptureTest.java`, `.selectorMismatch`, `RngCapture`?**
  _High betweenness centrality (0.030) - this node is a cross-community bridge._