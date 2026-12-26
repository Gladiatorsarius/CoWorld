# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 224 files · ~131,126 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 3512 nodes · 11980 edges · 162 communities (89 shown, 73 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1158 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `c5c8cf34`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.junit.jupiter.api.Test
- ClientSyncBridge
- coremodel.md
- CoWorldCommon
- SyncAdmission
- jobs
- .stage
- steps
- net.minecraft.nbt.CompoundTag
- Single implementation list
- Client server bootstrap
- CoWorldLog
- Core model: live chunk simulation offloading
- .loadOrCreate
- TransferUnit
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- NativeChunkCaptureTest.java
- SyncFilePart
- dry_run
- Border-only connection detection
- at
- Ownership handover
- BrainCaptureTest
- ChunkDeltaReceiver
- PingProber
- CoWorld
- path
- net.minecraft.world.entity.LivingEntity
- AcquirePoiMixin.java
- SyncAttemptTest
- release_app.py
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
- .prepare
- .select
- net.minecraft.nbt.Tag
- ExtraCapture
- net.minecraft.server.level.ServerLevel
- VillagerBehaviorCapture
- FieldAccessor
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- CanonicalNbtTest
- TriggerGateMixin.java
- OneShotAccess
- SyncAttempt
- SnapshotEnvelopeBatch
- EntityCaptureTest
- .field
- PartitionState
- CacheDeclarationTest
- .roots
- .get
- SnapshotAdapter
- with
- Decline
- ServerSyncCoordinator
- State
- ClientSyncReceiver
- RngCaptureTest
- .add
- AdapterManifestTest
- BackgroundSyncQueueTest
- ChunkDeltaReceiverTest
- .prepare
- CanonicalReaderTest
- ManifestBuilder
- MovementBehaviorCapture
- .stagingPath
- SyncAllowance
- ChunkDeltaReceiverTest.java
- TokenBucketTest
- release.yml
- net.minecraft.network.FriendlyByteBuf
- Snapshot adapter
- Boundary
- .accepts
- .replaceAtPausedTickTail
- ServerSyncCoordinator.java
- CoWorld release App rollout
- CompoundFrame
- SetClosestHomeAsWalkTargetMixin.java
- CachePins
- CanonicalWriter
- plan
- stage
- SyncSendLedger
- ExecutionRoot
- Bugs
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- AdapterManifestException
- NavigationCapture
- PiglinAiMixin.java
- Handshake
- CoWorldServer
- BlockEventCapture
- CoWorldLog
- steps
- .reason
- run
- Hosted release App pilot proposal, not started
- SensingCapture
- env
- AdmittedDeltaTest
- check
- land
- .stage
- SyncWireTest
- Technical Plan (Architecture)
- .register
- CoWorldConfig
- CanonicalChunkHasherTest
- RngCapture
- PathCapture
- .read
- Initial sync
- org.junit.jupiter.params.ParameterizedTest
- AdmittedDelta
- .stage
- State
- with
- UnknownRandomSource
- CoWorld Handshake
- .requireSamePlainMetadata
- .checkStandaloneData
- PositionRandom
- .requireConsistent
- native-chest-inventory-validation
- HandshakeHandler
- State
- Publication
- `extra.block_events`
- mutation
- CoWorldClientClient.java
- SyncIdentity

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 116 edges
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
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java

## Import Cycles
- None detected.

## Communities (162 total, 73 thin omitted)

### Community 1 - "ClientSyncBridge"
Cohesion: 0.14
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 3 - "CoWorldCommon"
Cohesion: 0.12
Nodes (14): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+6 more)

### Community 4 - "SyncAdmission"
Cohesion: 0.09
Nodes (10): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+2 more)

### Community 5 - "jobs"
Cohesion: 0.17
Nodes (11): if, runs-on, jobs, client-start, name, on, pull_request, push (+3 more)

### Community 6 - ".stage"
Cohesion: 0.11
Nodes (4): BlockEntityCapture, PistonState, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "CoWorldLog"
Cohesion: 0.14
Nodes (8): CoWorldLog, CoWorldLogTest, Capture and restore, Exact encoding, Partition model, `random` compound, Tests, Verified native shape

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 14 - "TransferUnit"
Cohesion: 0.23
Nodes (5): SnapshotEntityGraph, Member, Row, TransferUnit, TransferUnitTest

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

### Community 19 - "NativeChunkCaptureTest.java"
Cohesion: 0.06
Nodes (3): ChunkBlockEntityRestore, ChunkSectionRestore, SnapshotArmorStandRestore

### Community 20 - "SyncFilePart"
Cohesion: 0.07
Nodes (4): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 23 - "at"
Cohesion: 0.13
Nodes (5): CompositeBehaviorAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "BrainCaptureTest"
Cohesion: 0.12
Nodes (6): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain, TestBrain

### Community 26 - "ChunkDeltaReceiver"
Cohesion: 0.22
Nodes (7): ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 27 - "PingProber"
Cohesion: 0.21
Nodes (3): PingProber, Echo, Pending

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 34 - "AcquirePoiMixin.java"
Cohesion: 0.17
Nodes (4): AcquirePoiMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 36 - "release_app.py"
Cohesion: 0.06
Nodes (46): lamp_ticks(), pos(), Reader, verify_blocks(), verify_capture(), verify_full_root(), verify_production_jar(), api() (+38 more)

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

### Community 52 - ".prepare"
Cohesion: 0.17
Nodes (4): CompositeBehaviorCapture, TimedBehaviorCapture, Slot, Timing

### Community 54 - "net.minecraft.nbt.Tag"
Cohesion: 0.12
Nodes (4): BrainCapture, LiveMemories, EntityMemoryCapture, Binding

### Community 56 - "net.minecraft.server.level.ServerLevel"
Cohesion: 0.16
Nodes (3): NativeChunkCaptureTest, Run, ChunkSnapshotCapture

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.18
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.14
Nodes (9): BlockEventQueueProbe, BabyFollowAdultMixin, InsideBrownianWalkMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin, SocializeAtBellMixin (+1 more)

### Community 63 - "OneShotAccess"
Cohesion: 0.20
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 64 - "SyncAttempt"
Cohesion: 0.12
Nodes (7): Pin, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision, WriteQueue

### Community 65 - "SnapshotEnvelopeBatch"
Cohesion: 0.21
Nodes (5): SnapshotEnvelopeBatch, BlockEventRows, Envelope, SelectedBlockEntityRow, TickRows

### Community 67 - ".field"
Cohesion: 0.05
Nodes (8): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, AdapterAccessorTest, Fixture, GoalCoverageTest

### Community 68 - "PartitionState"
Cohesion: 0.17
Nodes (3): Partition, Partitions, PartitionState

### Community 70 - ".roots"
Cohesion: 0.20
Nodes (6): ExecutionSnapshot, SelectedRoots, Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 71 - ".get"
Cohesion: 0.09
Nodes (6): NativeScheduledQueueRestore, OrderKey, ScheduledTickCapture, TickIdentity, NativeScheduledQueueRestoreTest, ScheduledTickCaptureTest

### Community 72 - "SnapshotAdapter"
Cohesion: 0.23
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "Decline"
Cohesion: 0.13
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 82 - "BackgroundSyncQueueTest"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 85 - "CanonicalReaderTest"
Cohesion: 0.16
Nodes (3): CanonicalReader, Limits, CanonicalReaderTest

### Community 86 - "ManifestBuilder"
Cohesion: 0.09
Nodes (11): SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget (+3 more)

### Community 90 - "ChunkDeltaReceiverTest.java"
Cohesion: 0.11
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 94 - "Snapshot adapter"
Cohesion: 0.08
Nodes (25): Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Entities and AI, Fail-closed rules, Goal-class coverage (+17 more)

### Community 95 - "Boundary"
Cohesion: 0.10
Nodes (7): ChunkCatchUp, Boundary, Delta, Scope, ChunkCatchUpSession, ChunkCatchUpSessionTest, ChunkCatchUpTest

### Community 98 - "ServerSyncCoordinator.java"
Cohesion: 0.08
Nodes (4): CoWorldDefaults, NativeScheduledTickBoundary, ProtocolVersion, CoWorldLog

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "CompoundFrame"
Cohesion: 0.25
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 104 - "CachePins"
Cohesion: 0.17
Nodes (4): CachePins, ExecutionFileInspection, Details, CachePinsTest

### Community 105 - "CanonicalWriter"
Cohesion: 0.10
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

### Community 110 - "Bugs"
Cohesion: 0.40
Nodes (4): Bugs, Client file sync followed the wrong play listener, Release rule check rejected GitHub's unused review fields, Snapshot preflight accepted the wrong transfer scope

### Community 111 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.16
Nodes (4): GoToClosestVillageMixin, InteractWithMixin, SetEntityLookTargetSometimesMixin, SetHiddenStateMixin

### Community 115 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 116 - "CoWorldServer"
Cohesion: 0.32
Nodes (5): CoWorldServer, Debug, Logging messages, Normal, Warnings and errors (always shown)

### Community 117 - "BlockEventCapture"
Cohesion: 0.14
Nodes (3): BlockEventQueueAccess, BlockEventCapture, BlockEventCaptureTest

### Community 120 - "steps"
Cohesion: 0.36
Nodes (12): steps, steps, GH_TOKEN, steps, steps, steps, env, if (+4 more)

### Community 122 - "run"
Cohesion: 0.18
Nodes (11): defaults, if, runs-on, defaults, run, build, server-smoke, working-directory (+3 more)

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

### Community 131 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 132 - ".register"
Cohesion: 0.33
Nodes (3): ClientNetworkBridge, ClientSettings, HelloSender

### Community 141 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

### Community 143 - "AdmittedDelta"
Cohesion: 0.16
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 144 - ".stage"
Cohesion: 0.06
Nodes (14): LevelLightEngine, ChunkHeightmapRestore, Layer, ChunkLightRestore, Layer, ChunkTerrainRestore, Staged, ChunkHeightmapRestoreTest (+6 more)

### Community 145 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 146 - "with"
Cohesion: 0.20
Nodes (10): with, cache-read-only, distribution, fetch-depth, if-no-files-found, java-version, name, path (+2 more)

### Community 148 - "CoWorld Handshake"
Cohesion: 0.11
Nodes (18): Additional Resources, Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered, CoWorld Handshake (+10 more)

### Community 153 - "native-chest-inventory-validation"
Cohesion: 0.29
Nodes (7): native-chest-inventory-validation, if, permissions, runs-on, timeout-minutes, actions, contents

### Community 155 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 157 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

### Community 158 - "`extra.block_events`"
Cohesion: 0.50
Nodes (4): Boundary contract, Encoding and restore, `extra.block_events`, Verified native shape

### Community 159 - "mutation"
Cohesion: 0.50
Nodes (4): mutation, defaults, if, runs-on

## Knowledge Gaps
- **27 isolated node(s):** `INT`, `LONG`, `POSITION`, `OPTIONAL_POSITION`, `POSITION_LIST` (+22 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 575 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **73 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldCommon`, `CoWorldLog`, `.stage`, ``extra.block_events``?**
  _High betweenness centrality (0.053) - this node is a cross-community bridge._
- **Are the 26 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.canonical()`) actually correct?**
  _`CanonicalWriter` has 26 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INT`, `LONG`, `POSITION` to the rest of the system?**
  _27 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.junit.jupiter.api.Test` be split into smaller, more focused modules?**
  _Cohesion score 0.11414141414141414 - nodes in this community are weakly interconnected._
- **Why does `Initial sync` connect `Initial sync` to `coremodel.md`?**
  _High betweenness centrality (0.036) - this node is a cross-community bridge._
- **Should `ClientSyncBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.14361702127659576 - nodes in this community are weakly interconnected._
- **Why does `SyncManifest` connect `SyncManifest` to `ClientSyncBridge`, `SyncAdmission`, `SyncFilePart`, `path`, `SyncAttemptTest`, `SyncAttempt`, `.roots`, `ServerSyncCoordinator`, `ClientSyncReceiver`, `net.minecraft.network.FriendlyByteBuf`, `ServerSyncCoordinator.java`, `net.minecraft.world.level.ChunkPos`?**
  _High betweenness centrality (0.036) - this node is a cross-community bridge._