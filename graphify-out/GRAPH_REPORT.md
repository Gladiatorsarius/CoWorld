# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 235 files · ~137,655 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 3678 nodes · 12602 edges · 168 communities (88 shown, 80 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1216 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `66845353`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- CanonicalWriterTest
- .register
- coremodel.md
- CoWorldCommon
- .rejects
- with
- BlockEntityCapture
- steps
- net.minecraft.nbt.CompoundTag
- Single implementation list
- Client server bootstrap
- ChunkDeltaReceiverTest.java
- Core model: live chunk simulation offloading
- .loadOrCreate
- SyncAttempt
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- .prepare
- ClientNetworkBridge.java
- dry_run
- Border-only connection detection
- EntityCaptureTest
- Ownership handover
- BrainCaptureTest
- AdapterManifestTest
- PingProber
- CoWorld
- net.minecraft.world.entity.LivingEntity
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- SyncAttemptTest
- release_app.py
- .snapshotEnvelope
- Delta sync
- testing.md
- net.minecraft.nbt.Tag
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
- assertequals
- .reason
- BrainCapture
- ExtraCapture
- ChunkDeltaReceiverTest
- VillagerBehaviorCapture
- .loadManifest
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- org.junit.jupiter.api.Test
- CompositeBehaviorMixin.java
- .field
- net.minecraft.world.entity.Entity
- Boundary
- .captureSelector
- ClosedMountStagePlanTest
- CacheDeclarationTest
- .roots
- .prepare
- SnapshotEnvelopeBatch
- with
- Decline
- ServerSyncCoordinator
- SyncAdmission
- ClientSyncReceiver
- .capture
- Partitions
- NavigationCapture
- ChunkSectionRestoreTest
- BackgroundSyncQueueTest
- CoWorldLog
- AdapterManifestLoader
- net.minecraft.network.FriendlyByteBuf
- ExecutionRoot
- ManifestBuilder
- CachePublisher
- SyncAllowance
- ChunkDeltaReceiver
- release.yml
- net.minecraft.world.level.chunk.LevelChunk
- Snapshot adapter
- AdmittedDeltaTest
- .accepts
- Limits
- State
- CoWorld release App rollout
- .get
- TokenBucketTest
- net.minecraft.world.level.ChunkPos
- .end
- plan
- stage
- SyncSendLedger
- .replaceAtPausedTickTail
- Bugs
- .set
- .checkStandaloneData
- ResidentChunkLightBoundary.java
- SetEntityLookTargetSometimesMixin.java
- Handshake
- CompoundFrame
- BlockEventCapture
- ScheduledTickCapture
- .resolve
- State
- net.minecraft.world.entity.ai.Brain
- Hosted release App pilot proposal, not started
- SensingCapture
- .replaceAtPausedTickTail
- .stage
- CoWorldConfig
- Technical Plan (Architecture)
- CoWorld Handshake
- env
- FieldAccessor
- check
- .applyNextAtPausedTickTail
- ScheduledTickCaptureTest
- CanonicalWriter
- .putInt
- .selectorMismatch
- HandshakeHandler
- land
- .accept
- ExecutionFileInspection
- AdapterManifestException
- OneShotAccess
- ServerSyncCoordinator.java
- SnapshotEntityGraph
- .stage
- CachePinsTest
- RngCapture
- CoWorldLog
- UnknownRandomSource
- org.junit.jupiter.params.ParameterizedTest
- .member
- .requireConsistent
- Initial sync
- PositionRandom
- State
- State
- SetClosestHomeAsWalkTargetMixin.java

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
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java

## Import Cycles
- None detected.

## Communities (168 total, 80 thin omitted)

### Community 3 - "CoWorldCommon"
Cohesion: 0.09
Nodes (19): CoWorldClientClient, CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package (+11 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.06
Nodes (11): BlockEntityCapture, PistonState, ChunkBlockEntityRestore, ChunkHeightmapRestore, Layer, ChunkTerrainRestore, Staged, BlockEntityCaptureTest (+3 more)

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "ChunkDeltaReceiverTest.java"
Cohesion: 0.11
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - ".loadOrCreate"
Cohesion: 0.18
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

### Community 14 - "SyncAttempt"
Cohesion: 0.09
Nodes (11): Pin, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE, COMMITTING, RETIRED (+3 more)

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

### Community 27 - "PingProber"
Cohesion: 0.21
Nodes (3): PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.14
Nodes (5): AcquirePoiMixin, InsideBrownianWalkMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 36 - "release_app.py"
Cohesion: 0.07
Nodes (39): api(), bump_subject(), candidate_plan(), checked_jar(), CheckedArtifact, command(), existing_release(), git() (+31 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 42 - "SyncManifest"
Cohesion: 0.11
Nodes (5): ManifestEntry, RuntimeArtifact, SyncManifest, SimpleFileVisitor<>, SyncManifestTest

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
Cohesion: 0.13
Nodes (6): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 52 - "assertequals"
Cohesion: 0.07
Nodes (4): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 53 - ".reason"
Cohesion: 0.16
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.16
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 58 - ".loadManifest"
Cohesion: 0.28
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.08
Nodes (13): BabyFollowAdultMixin, GoToClosestVillageMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetHiddenStateMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+5 more)

### Community 62 - "CompositeBehaviorMixin.java"
Cohesion: 0.13
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

### Community 63 - ".field"
Cohesion: 0.14
Nodes (3): AdapterAccessor, Mismatch, Timing

### Community 66 - "Boundary"
Cohesion: 0.09
Nodes (10): ResidentChunkSnapshotInstall, ExpectedBaseline, ChunkCatchUp, Boundary, Delta, Scope, ChunkCatchUpSession, ChunkCatchUpSessionTest (+2 more)

### Community 68 - "ClosedMountStagePlanTest"
Cohesion: 0.25
Nodes (3): Attempt, Evidence, ClosedMountStagePlanTest

### Community 70 - ".roots"
Cohesion: 0.21
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "SnapshotEnvelopeBatch"
Cohesion: 0.17
Nodes (7): ResidentChunkBlockRestore, SnapshotEnvelopeBatch, BiomeRows, BlockEventRows, LightRows, ResidentMetadata, TickRows

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.17
Nodes (3): CoWorldServer, ServerSyncCoordinator, Session

### Community 76 - "SyncAdmission"
Cohesion: 0.09
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 78 - ".capture"
Cohesion: 0.15
Nodes (3): DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain

### Community 79 - "Partitions"
Cohesion: 0.17
Nodes (3): Partition, Partitions, PartitionState

### Community 81 - "ChunkSectionRestoreTest"
Cohesion: 0.14
Nodes (5): ChunkSectionRestore, ResidentChunkBiomeRestore, Change, ChunkSectionRestoreTest, HolderOwner<>

### Community 82 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 83 - "CoWorldLog"
Cohesion: 0.20
Nodes (3): CoWorldLog, CoWorldLogTest, Verified native shape

### Community 87 - "ManifestBuilder"
Cohesion: 0.16
Nodes (7): ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp, UnsupportedEntryException

### Community 88 - "CachePublisher"
Cohesion: 0.14
Nodes (3): CachePublisher, CachePublisherTest, CacheUsageTest

### Community 90 - "ChunkDeltaReceiver"
Cohesion: 0.16
Nodes (8): AdmittedDelta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "net.minecraft.world.level.chunk.LevelChunk"
Cohesion: 0.12
Nodes (12): NativeTailCapture, Cancellation, Captured, Pending, ResidentChunkSourceTrack, Started, NativeSchedulerEligibility, CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED (+4 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.07
Nodes (29): Goal, Accessors and mixins, Block entities and pistons, Boundary contract, Capture and restore, Encoding and restore, Exact encoding, `extra.block_events` (+21 more)

### Community 97 - "Limits"
Cohesion: 0.14
Nodes (3): CanonicalReader, Limits, CanonicalReaderTest

### Community 98 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 104 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.10
Nodes (4): SelectedBlockEntityRow, TransferUnit, ChunkSnapshotCaptureTest, TransferUnitTest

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

### Community 111 - ".set"
Cohesion: 0.14
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 113 - "ResidentChunkLightBoundary.java"
Cohesion: 0.06
Nodes (14): ChunkLightRestore, Layer, PublishedLightGate, Access, Busy, ResidentChunkLightBoundary, Access, View (+6 more)

### Community 115 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 116 - "CompoundFrame"
Cohesion: 0.23
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 119 - "ScheduledTickCapture"
Cohesion: 0.10
Nodes (10): ChunkSnapshotCapture, NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, Block entities: canonical data hygiene, Blocks restore staging (+2 more)

### Community 120 - ".resolve"
Cohesion: 0.17
Nodes (10): EntityGroupMath, Component, Group, Leash, Node, Ownership, Position, Riding (+2 more)

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 125 - ".replaceAtPausedTickTail"
Cohesion: 0.24
Nodes (3): ResidentChunkMetadataRestore, MapRows, ResidentChunkMetadataRestoreTest

### Community 128 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 129 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 130 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 134 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 135 - ".applyNextAtPausedTickTail"
Cohesion: 0.14
Nodes (7): CanonicalChunkHasher, ResidentChunkDeltaInstall, Change, SlotState, ANDESITE, STONE, CanonicalChunkHasherTest

### Community 142 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 146 - "OneShotAccess"
Cohesion: 0.13
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 147 - "ServerSyncCoordinator.java"
Cohesion: 0.06
Nodes (4): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 148 - "SnapshotEntityGraph"
Cohesion: 0.23
Nodes (6): SnapshotEntityGraph, Member, Row, Entities and AI, Persisted vs transient, V1 mob coverage

### Community 149 - ".stage"
Cohesion: 0.24
Nodes (3): ClosedMountStagePlan, Position, StagedMember

### Community 155 - ".member"
Cohesion: 0.28
Nodes (7): MemberEvidence, Scope, CLOSED_MOUNT, EXTERNAL, LEASH, PLAYER, UNSUPPORTED

### Community 157 - "Initial sync"
Cohesion: 0.22
Nodes (9): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+1 more)

### Community 159 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 160 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

## Knowledge Gaps
- **39 isolated node(s):** `CLOSED_MOUNT`, `UNSUPPORTED`, `LEASH`, `EXTERNAL`, `PLAYER` (+34 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 594 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **80 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `SyncManifest` connect `SyncManifest` to `SyncAttempt`, `SyncAttemptTest`, `ClientSyncBridge`, `assertequals`, `.roots`, `ServerSyncCoordinator`, `SyncAdmission`, `ClientSyncReceiver`, `net.minecraft.network.FriendlyByteBuf`, `net.minecraft.world.level.ChunkPos`, `ServerSyncCoordinator.java`?**
  _High betweenness centrality (0.027) - this node is a cross-community bridge._
- **Are the 30 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.applyNextAtPausedTickTail()`) actually correct?**
  _`CanonicalWriter` has 30 INFERRED edges - model-reasoned connections that need verification._
- **What connects `CLOSED_MOUNT`, `UNSUPPORTED`, `LEASH` to the rest of the system?**
  _39 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CanonicalWriterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.13793103448275862 - nodes in this community are weakly interconnected._
- **Why does `FieldAccessor` connect `FieldAccessor` to `BlockEntityCapture`, `net.minecraft.nbt.CompoundTag`, `.prepare`, `TimedBehaviorCapture.java`, `net.minecraft.nbt.Tag`, `GoalCoverage.java`, `BrainCapture`, `ExtraCapture`, `VillagerBehaviorCapture`, `.field`, `.prepare`, `NavigationCapture`, `.get`, `net.minecraft.world.level.ChunkPos`, `.replaceAtPausedTickTail`, `.set`, `ResidentChunkLightBoundary.java`, `BlockEventCapture`, `ScheduledTickCapture`, `net.minecraft.world.entity.ai.Brain`, `SensingCapture`, `assertthrows`, `.selectorMismatch`, `RngCapture`?**
  _High betweenness centrality (0.023) - this node is a cross-community bridge._
- **Should `CoWorldCommon` be split into smaller, more focused modules?**
  _Cohesion score 0.08547008547008547 - nodes in this community are weakly interconnected._
- **Why does `Initial sync` connect `Initial sync` to `coremodel.md`, `Boundary`?**
  _High betweenness centrality (0.022) - this node is a cross-community bridge._