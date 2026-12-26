# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 198 files · ~115,079 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 3174 nodes · 10533 edges · 147 communities (78 shown, 69 thin omitted)
- Extraction: 89% EXTRACTED · 11% INFERRED · 0% AMBIGUOUS · INFERRED: 1106 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `e22a803c`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- CanonicalWriterTest
- ClientSyncBridge
- coremodel.md
- CoWorldServer
- SyncAdmission
- with
- BlockEntityCapture
- steps
- RngCaptureTest
- Single implementation list
- Client server bootstrap
- Snapshot adapter
- Core model: live chunk simulation offloading
- .loadOrCreate
- org.junit.jupiter.api.Test
- AGENTS.md
- pull_request_template.md
- Syncing order
- BrainCaptureTest
- path
- dry_run
- Border-only connection detection
- CanonicalWriter
- Ownership handover
- AdapterManifestLoader
- SyncWireTest
- PingProber
- CoWorld
- net.minecraft.world.level.ChunkPos
- net.minecraft.world.entity.LivingEntity
- AcquirePoiMixin.java
- SyncAttemptTest
- release_app.py
- CanonicalChunkHasher
- Delta sync
- testing.md
- CanonicalReader
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- CoWorldPackets
- Disconnect
- Server configuration
- Entity handover
- net.minecraft.nbt.CompoundTag
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- .select
- BrainCapture
- ChunkDeltaReceiverTest
- VillagerBehaviorCapture
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- .end
- ConnectionSendMixin.java
- CachePublisher
- net.minecraft.nbt.Tag
- .field
- ChunkDeltaReceiver
- .captureSelector
- TokenBucketTest
- CacheDeclarationTest
- .roots
- ScheduledTickCaptureTest
- net.minecraft.network.FriendlyByteBuf
- with
- Decline
- ServerSyncCoordinator
- CoWorld Handshake
- .reason
- CanonicalNbtTest
- Envelope
- PathCapture
- BackgroundSyncQueueTest
- AdapterManifestTest
- SyncAllowance
- CanonicalReaderTest
- ManifestBuilder
- .prepare
- .stagingPath
- CoWorldLog
- ChunkDeltaReceiverTest.java
- ServerSyncCoordinator.java
- release.yml
- AdapterAccessorTest
- Boundary
- .accepts
- MovementBehaviorCapture
- CoWorldConfig
- CoWorld release App rollout
- SensingCapture.java
- OneShotAccess
- SyncFilePart
- Technical Plan (Architecture)
- plan
- stage
- SyncSendLedger
- NavigationCapture
- Bugs
- SnapshotAdapter
- GoalCoverage
- AdmittedDeltaTest
- PiglinAiMixin.java
- CompoundFrame
- Handshake
- BlockEventCapture
- State
- .stage
- SyncAdmissionTest
- Hosted release App pilot proposal, not started
- State
- env
- UnknownRandomSource
- check
- land
- ExtraCapture.java
- .selectorMismatch
- State
- AdapterManifestException
- Alternatives Considered
- BlockSnapshotRestore.java
- ScheduledTickCapture
- State
- FieldAccessor
- TransferUnit
- CompositeBehaviorMixin.java
- ProtocolVersionTest
- .capturesArmadilloMovementSinkSubclass

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 106 edges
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

## Communities (147 total, 69 thin omitted)

### Community 1 - "ClientSyncBridge"
Cohesion: 0.11
Nodes (8): ClientNetworkBridge, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, ClientSyncBridgeTest, Link

### Community 3 - "CoWorldServer"
Cohesion: 0.09
Nodes (20): CoWorldClientClient, CoWorldCommon, CoWorldServer, Logging plan, Client package, Common package, Folder structure, Notes (+12 more)

### Community 4 - "SyncAdmission"
Cohesion: 0.10
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 5 - "with"
Cohesion: 0.07
Nodes (39): defaults, runs-on, steps, defaults, runs-on, steps, run, jobs (+31 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.15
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

### Community 11 - "Snapshot adapter"
Cohesion: 0.06
Nodes (35): Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene, Blocks restore staging, Boundary contract, Capture and restore, Encoding and restore (+27 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 15 - "org.junit.jupiter.api.Test"
Cohesion: 0.07
Nodes (4): Hello, HelloTest, ChunkCatchUpSessionTest, ExecutionSourceTest

### Community 16 - "AGENTS.md"
Cohesion: 0.17
Nodes (10): Build and test, Commits, branches, pull requests, Design docs are the contract, Graphify code graph, Logging, Performance first, Project overview, Repository layout (+2 more)

### Community 17 - "pull_request_template.md"
Cohesion: 0.25
Nodes (7): Changes, Checklist, Linked issue, Performance, Summary, Testing, Type

### Community 18 - "Syncing order"
Cohesion: 0.18
Nodes (11): 1. Manifest and validation, 2. Runtime first, 3. Server setup, 4. World bootstrap and all player data, 5. Required chunk snapshots and catch-up, 6. Commit before ticking, 7. Background sync, 8. Continuous simulation cycle (+3 more)

### Community 19 - "BrainCaptureTest"
Cohesion: 0.13
Nodes (5): Prepared, BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 20 - "path"
Cohesion: 0.10
Nodes (4): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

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
Cohesion: 0.11
Nodes (5): HandshakeHandler, PingProber, Echo, Pending, SessionManager

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 32 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.13
Nodes (5): Partition, Partitions, PartitionState, PositionRandom, ChunkSnapshotCaptureTest

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.18
Nodes (3): VisibilityMemoryAccess, SetEntityLookTargetSometimesMixin, VisibilityMemoryMixin

### Community 34 - "AcquirePoiMixin.java"
Cohesion: 0.18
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

### Community 42 - "SyncManifest"
Cohesion: 0.10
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

### Community 46 - "CoWorldPackets"
Cohesion: 0.12
Nodes (3): CoWorldPackets, CacheDeclaration, 9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)

### Community 47 - "Disconnect"
Cohesion: 0.40
Nodes (5): Cache reconciliation, Clean shutdown, Disconnect, Mid-transfer ownership, Ungraceful loss

### Community 48 - "Server configuration"
Cohesion: 0.50
Nodes (4): Admission and ownership, Performance and verification, Server configuration, Transfer and liveness

### Community 49 - "Entity handover"
Cohesion: 0.50
Nodes (4): Entity handover, Ownership and trigger, Related entities and block references, Tick ordering and state

### Community 51 - "net.minecraft.nbt.CompoundTag"
Cohesion: 0.09
Nodes (4): EntityCapture, CreeperSwelling, Overlay, EntityCaptureTest

### Community 52 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.21
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.11
Nodes (12): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetClosestHomeAsWalkTargetMixin, SetEntityLookTargetMixin, SetHiddenStateMixin (+4 more)

### Community 62 - "ConnectionSendMixin.java"
Cohesion: 0.26
Nodes (3): ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 63 - "CachePublisher"
Cohesion: 0.17
Nodes (3): CachePublisher, SimpleFileVisitor<>, SyncFailure

### Community 64 - "net.minecraft.nbt.Tag"
Cohesion: 0.16
Nodes (4): EntityMemoryCapture, Binding, VisibilityMemoryCapture, VisibilityMemoryCaptureTest

### Community 65 - ".field"
Cohesion: 0.15
Nodes (3): AdapterAccessor, Mismatch, Timing

### Community 66 - "ChunkDeltaReceiver"
Cohesion: 0.13
Nodes (10): AdmittedDelta, ChunkCatchUp, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending (+2 more)

### Community 70 - ".roots"
Cohesion: 0.22
Nodes (4): Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.15
Nodes (4): SyncIdentity, ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 82 - "BackgroundSyncQueueTest"
Cohesion: 0.15
Nodes (13): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+5 more)

### Community 86 - "ManifestBuilder"
Cohesion: 0.13
Nodes (10): ExecutionRoot, ExecutionSnapshot, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp (+2 more)

### Community 89 - "CoWorldLog"
Cohesion: 0.12
Nodes (5): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 90 - "ChunkDeltaReceiverTest.java"
Cohesion: 0.11
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "AdapterAccessorTest"
Cohesion: 0.18
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 95 - "Boundary"
Cohesion: 0.16
Nodes (5): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest, Snapshot and delta ordering

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 103 - "OneShotAccess"
Cohesion: 0.14
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 104 - "SyncFilePart"
Cohesion: 0.11
Nodes (4): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 105 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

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

### Community 111 - "SnapshotAdapter"
Cohesion: 0.21
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 115 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 116 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 124 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 125 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 127 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 128 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 129 - "ExtraCapture.java"
Cohesion: 0.09
Nodes (3): ExtraCapture, ExtraCaptureTest, HolderOwner<>

### Community 131 - "State"
Cohesion: 0.33
Nodes (6): State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 134 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 140 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 141 - "FieldAccessor"
Cohesion: 0.10
Nodes (3): FieldAccessor, RngCapture, LegacyRandomSource

### Community 143 - "CompositeBehaviorMixin.java"
Cohesion: 0.13
Nodes (4): CompositeBehaviorAccess, TriggerGateAccess, CompositeBehaviorMixin, TriggerGateMixin

## Knowledge Gaps
- **27 isolated node(s):** `INT`, `LONG`, `POSITION`, `OPTIONAL_POSITION`, `POSITION_LIST` (+22 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 540 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **69 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `CacheDeclaration` connect `CoWorldPackets` to `ClientSyncBridge`, `list`, `org.junit.jupiter.api.Test`, `SyncManifest`, `CacheDeclarationTest`, `net.minecraft.network.FriendlyByteBuf`, `ServerSyncCoordinator.java`, `Technical Plan (Architecture)`, `Handshake`?**
  _High betweenness centrality (0.040) - this node is a cross-community bridge._
- **Are the 24 inferred relationships involving `CanonicalWriter` (e.g. with `.decodesBytesForTheExpectedChunk()` and `.refusesToReturnDecodedRootForWrongChunk()`) actually correct?**
  _`CanonicalWriter` has 24 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INT`, `LONG`, `POSITION` to the rest of the system?**
  _27 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CanonicalWriterTest` be split into smaller, more focused modules?**
  _Cohesion score 0.10384068278805121 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldServer`?**
  _High betweenness centrality (0.037) - this node is a cross-community bridge._
- **Are the 21 inferred relationships involving `ManifestEntry` (e.g. with `.acceptsTwoDistinctPaths()` and `.copiesManifestList()`) actually correct?**
  _`ManifestEntry` has 21 INFERRED edges - model-reasoned connections that need verification._
- **Should `ClientSyncBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.10987726475745178 - nodes in this community are weakly interconnected._