# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 216 files · ~122,435 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 3384 nodes · 11388 edges · 146 communities (82 shown, 64 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1129 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `4c3b03a2`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- CanonicalWriterTest
- ClientSyncBridge
- coremodel.md
- CoWorldCommon
- ExecutionSource
- with
- ChunkBlockEntityRestoreTest
- steps
- EntityCaptureTest
- Single implementation list
- Client server bootstrap
- CoWorldLog
- Core model: live chunk simulation offloading
- .loadOrCreate
- SyncAttempt
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- map
- ServerSyncCoordinator.java
- dry_run
- Border-only connection detection
- at
- Ownership handover
- AdapterManifestLoader
- net.minecraft.network.FriendlyByteBuf
- PingProber
- CoWorld
- SyncWireTest
- net.minecraft.world.entity.LivingEntity
- AcquirePoiMixin.java
- SyncAttemptTest
- release_app.py
- AdapterManifestTest
- Delta sync
- testing.md
- net.minecraft.world.level.ChunkPos
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- SnapshotEntityGraphTest
- Disconnect
- Server configuration
- Entity handover
- EntityCapture
- BrainCaptureTest
- .reason
- BrainCapture
- ExtraCapture
- SyncAdmission
- VillagerBehaviorCapture
- net.minecraft.nbt.Tag
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- CanonicalNbtTest
- TriggerGateMixin.java
- org.apache.commons.lang3.mutable.MutableInt
- EntityMemoryCapture
- Snapshot adapter
- .field
- .captureSelector
- .rejects
- .roots
- ScheduledTickCapture
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- with
- Decline
- ServerSyncCoordinator
- CoWorldServer
- ClientSyncReceiver
- RngCaptureTest
- ChunkBlockEntityRestoreTest.java
- NavigationCapture
- PathCapture
- BackgroundSyncQueueTest
- .add
- net.minecraft.core.BlockPos
- CanonicalReaderTest
- ManifestBuilder
- net.minecraft.world.entity.ai.Brain
- CachePublisher
- SyncAllowance
- ChunkDeltaReceiverTest.java
- TokenBucketTest
- release.yml
- CoWorldPackets
- .stage
- Boundary
- CoWorldPacketsValidationTest
- ClientNetworkBridge.java
- CoWorld release App rollout
- CompoundFrame
- OneShotAccess
- .set
- CanonicalWriter
- plan
- stage
- SyncSendLedger
- .checkStandaloneData
- Bugs
- GoalCoverage
- ScheduledTickCaptureTest
- PiglinAiMixin.java
- Handshake
- .requireUnambiguousOrder
- BlockEventCapture
- .selectorMismatch
- .inspectExecutionFiles
- .prepare
- Hosted release App pilot proposal, not started
- SensingCapture
- env
- check
- land
- .end
- org.junit.jupiter.api.Test
- Technical Plan (Architecture)
- java.nio.file.FileVisitResult
- CoWorldConfig
- CanonicalChunkHasher
- ServerKeepAliveMixin.java
- .WriteQueue
- ExecutionRoot
- Alternatives Considered
- Publication
- CachePinsTest
- State
- CoWorld Handshake
- State

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 108 edges
2. `SyncManifest` - 94 edges
3. `ManifestEntry` - 83 edges
4. `BrainCaptureTest` - 69 edges
5. `RuntimeArtifact` - 61 edges
6. `AdapterManifestTest` - 56 edges
7. `SyncFilePart` - 51 edges
8. `RngCaptureTest` - 51 edges
9. `HelloTest` - 51 edges
10. `SyncAttemptTest` - 49 edges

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

## Communities (146 total, 64 thin omitted)

### Community 1 - "ClientSyncBridge"
Cohesion: 0.15
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 3 - "CoWorldCommon"
Cohesion: 0.10
Nodes (15): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+7 more)

### Community 4 - "ExecutionSource"
Cohesion: 0.16
Nodes (3): ExecutionSource, FrozenExecutionSource, SyncFailure

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "ChunkBlockEntityRestoreTest"
Cohesion: 0.11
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

### Community 11 - "CoWorldLog"
Cohesion: 0.11
Nodes (5): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 14 - "SyncAttempt"
Cohesion: 0.11
Nodes (6): Pin, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision

### Community 16 - "AGENTS.md"
Cohesion: 0.17
Nodes (10): Build and test, Commits, branches, pull requests, Design docs are the contract, Graphify code graph, Logging, Performance first, Project overview, Repository layout (+2 more)

### Community 17 - "pull_request_template.md"
Cohesion: 0.25
Nodes (7): Changes, Checklist, Linked issue, Performance, Summary, Testing, Type

### Community 18 - "Syncing order"
Cohesion: 0.18
Nodes (11): 1. Manifest and validation, 2. Runtime first, 3. Server setup, 4. World bootstrap and all player data, 5. Required chunk snapshots and catch-up, 6. Commit before ticking, 7. Background sync, 8. Continuous simulation cycle (+3 more)

### Community 20 - "ServerSyncCoordinator.java"
Cohesion: 0.06
Nodes (5): CoWorldDefaults, SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 23 - "at"
Cohesion: 0.14
Nodes (4): CompositeBehaviorAccess, CompositeBehaviorMixin, ConnectionSendMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "AdapterManifestLoader"
Cohesion: 0.13
Nodes (7): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter

### Community 27 - "PingProber"
Cohesion: 0.12
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.16
Nodes (5): VisibilityMemoryAccess, VisibilityMemoryCapture, SetEntityLookTargetSometimesMixin, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "AcquirePoiMixin.java"
Cohesion: 0.16
Nodes (4): AcquirePoiMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 41 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.07
Nodes (11): SnapshotArmorStandRestore, SnapshotEntityGraph, Member, Row, SnapshotEnvelopeBatch, Envelope, TickRows, TransferUnit (+3 more)

### Community 42 - "SyncManifest"
Cohesion: 0.13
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

### Community 52 - "BrainCaptureTest"
Cohesion: 0.13
Nodes (4): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 53 - ".reason"
Cohesion: 0.16
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 54 - "BrainCapture"
Cohesion: 0.16
Nodes (3): BrainCapture, LiveMemories, Prepared

### Community 55 - "ExtraCapture"
Cohesion: 0.11
Nodes (3): ExtraCapture, ExtraCaptureTest, HolderOwner<>

### Community 56 - "SyncAdmission"
Cohesion: 0.09
Nodes (8): SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING, SyncIdentity

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.13
Nodes (10): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+2 more)

### Community 63 - "org.apache.commons.lang3.mutable.MutableInt"
Cohesion: 0.18
Nodes (3): DoorInteraction, InteractWithDoorMixin, SetHiddenStateMixin

### Community 65 - "Snapshot adapter"
Cohesion: 0.05
Nodes (38): ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene (+30 more)

### Community 66 - ".field"
Cohesion: 0.15
Nodes (3): AdapterAccessor, Mismatch, Timing

### Community 69 - ".rejects"
Cohesion: 0.10
Nodes (6): CacheDeclaration, ManifestEntry, CacheDeclarationTest, Check, ManifestEntryTest, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 70 - ".roots"
Cohesion: 0.20
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.22
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "Decline"
Cohesion: 0.13
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.17
Nodes (3): TokenBucket, ServerSyncCoordinator, Session

### Community 76 - "CoWorldServer"
Cohesion: 0.32
Nodes (5): CoWorldServer, Debug, Logging messages, Normal, Warnings and errors (always shown)

### Community 78 - "RngCaptureTest"
Cohesion: 0.05
Nodes (11): ChunkSnapshotCapture, RngCapture, Partition, Partitions, PartitionState, PositionRandom, State, RngCaptureTest (+3 more)

### Community 82 - "BackgroundSyncQueueTest"
Cohesion: 0.14
Nodes (14): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+6 more)

### Community 84 - "net.minecraft.core.BlockPos"
Cohesion: 0.07
Nodes (6): ChunkTerrainRestore, Staged, NativeScheduledQueueRestore, OrderKey, NativeScheduledTickBoundary, NativeScheduledTickBoundaryTest

### Community 85 - "CanonicalReaderTest"
Cohesion: 0.16
Nodes (3): CanonicalReader, Limits, CanonicalReaderTest

### Community 86 - "ManifestBuilder"
Cohesion: 0.16
Nodes (7): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 88 - "CachePublisher"
Cohesion: 0.10
Nodes (7): CachePublisher, SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>, CachePublisherTest, CacheUsageTest

### Community 90 - "ChunkDeltaReceiverTest.java"
Cohesion: 0.05
Nodes (33): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED, ChunkCatchUp (+25 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - ".stage"
Cohesion: 0.08
Nodes (7): BlockSnapshotRestore, ChunkHeightmapRestore, Layer, BlockSnapshotRestoreTest, ChunkHeightmapRestoreTest, ChunkSectionRestoreTest, ChunkTerrainRestoreTest

### Community 95 - "Boundary"
Cohesion: 0.09
Nodes (5): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest, ChunkDeltaReceiverTest

### Community 98 - "ClientNetworkBridge.java"
Cohesion: 0.18
Nodes (3): ClientNetworkBridge, ClientSettings, HelloSender

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 103 - "OneShotAccess"
Cohesion: 0.15
Nodes (3): OneShotAccess, OneShotStateMixin, SetClosestHomeAsWalkTargetMixin

### Community 104 - ".set"
Cohesion: 0.14
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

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

### Community 130 - "org.junit.jupiter.api.Test"
Cohesion: 0.11
Nodes (3): ProtocolVersionTest, ChunkCatchUpSessionTest, SyncAdmissionTest

### Community 131 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 140 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 141 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

### Community 145 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 148 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 157 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

## Knowledge Gaps
- **27 isolated node(s):** `INT`, `LONG`, `POSITION`, `OPTIONAL_POSITION`, `POSITION_LIST` (+22 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 556 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **64 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`?**
  _High betweenness centrality (0.044) - this node is a cross-community bridge._
- **Are the 26 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.canonical()`) actually correct?**
  _`CanonicalWriter` has 26 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INT`, `LONG`, `POSITION` to the rest of the system?**
  _27 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CanonicalWriterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.13333333333333333 - nodes in this community are weakly interconnected._
- **Why does `FieldAccessor` connect `net.minecraft.nbt.Tag` to `ChunkBlockEntityRestoreTest`, `TimedBehaviorCapture.java`, `net.minecraft.world.level.ChunkPos`, `GoalCoverage.java`, `EntityCapture`, `BrainCapture`, `ExtraCapture`, `VillagerBehaviorCapture`, `.field`, `ScheduledTickCapture`, `net.minecraft.world.entity.ai.behavior.BehaviorControl`, `RngCaptureTest`, `NavigationCapture`, `net.minecraft.core.BlockPos`, `net.minecraft.world.entity.ai.Brain`, `.set`, `GoalCoverage`, `BlockEventCapture`, `.selectorMismatch`, `.prepare`, `SensingCapture`, `list`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.10476190476190476 - nodes in this community are weakly interconnected._
- **Why does `CacheDeclaration` connect `.rejects` to `HelloTest`, `net.minecraft.network.FriendlyByteBuf`, `CoWorldPackets`, `ClientNetworkBridge.java`, `Handshake`, `Technical Plan (Architecture)`, `list`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._