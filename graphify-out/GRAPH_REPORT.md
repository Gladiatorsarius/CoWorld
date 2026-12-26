# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 215 files · ~126,251 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 3418 nodes · 11535 edges · 145 communities (85 shown, 60 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1136 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `85b97af5`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.junit.jupiter.api.Test
- ClientSyncBridge
- coremodel.md
- CoWorldCommon
- SyncAdmission
- jobs
- Snapshot adapter
- steps
- PartitionState
- Single implementation list
- Client server bootstrap
- NativeChunkCaptureTest.java
- Core model: live chunk simulation offloading
- .loadOrCreate
- net.minecraft.core.BlockPos
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- CoWorldServer.java
- ServerSyncCoordinator.java
- dry_run
- Border-only connection detection
- .add
- Ownership handover
- SyncAttempt
- FieldAccessor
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
- RngCapture
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- SnapshotEntityGraphTest
- Disconnect
- Server configuration
- Entity handover
- net.minecraft.nbt.CompoundTag
- BrainCaptureTest
- .select
- BrainCapture
- ExtraCapture
- VillagerBehaviorCapture
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- CanonicalNbtTest
- TriggerGateMixin.java
- at
- net.minecraft.world.entity.Entity
- .end
- net.minecraft.network.FriendlyByteBuf
- .captureSelector
- TokenBucketTest
- .rejects
- .reason
- ScheduledTickCapture
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- with
- Decline
- ServerSyncCoordinator
- CoWorldServer
- CachePublisher
- RngCaptureTest
- EntityCaptureTest
- GoalCoverage
- PathCapture
- BackgroundSyncQueueTest
- AdapterAccessorTest
- ClientSyncReceiver
- CanonicalReaderTest
- ManifestBuilder
- State
- .stagingPath
- SensingCapture
- ChunkDeltaReceiverTest.java
- .checkStandaloneData
- release.yml
- CoWorldPackets
- java.nio.file.FileVisitResult
- Boundary
- ChunkDeltaReceiver
- CoWorld release App rollout
- steps
- OneShotAccess
- run
- .put
- plan
- stage
- SyncSendLedger
- NavigationCapture
- Bugs
- ChunkDeltaReceiverTest
- .capture
- AdmittedDeltaTest
- SetEntityLookTargetSometimesMixin.java
- with
- net.minecraft.world.entity.ai.Brain
- BlockEventCapture
- net.minecraft.world.level.ChunkPos
- .restoresCompositeChildStateAndShuffledOrder
- .prepare
- Hosted release App pilot proposal, not started
- .stage
- env
- AdmittedDelta
- check
- land
- CanonicalWriter
- ChunkCatchUpSessionTest
- Technical Plan (Architecture)
- native-armor-stand-validation
- CanonicalChunkHasher
- Handshake
- Alternatives Considered
- mutation
- UnknownRandomSource
- SyncIdentity
- State
- CoWorld Handshake

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 112 edges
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
- `9. `CoWorld/src/main/java/gladiatorsarius/coworld/client/handshake/HelloSender.java` (Create)` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Hello validation and cache handoff` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java
- `Packet and component responsibilities` --references--> `CacheDeclaration`  [INFERRED]
  docs/handshake-design.md → CoWorld/src/main/java/gladiatorsarius/coworld/common/protocol/CoWorldPackets.java

## Import Cycles
- None detected.

## Communities (145 total, 60 thin omitted)

### Community 0 - "org.junit.jupiter.api.Test"
Cohesion: 0.10
Nodes (3): CanonicalWriterTest, ProtocolVersionTest, ExecutionSourceTest

### Community 1 - "ClientSyncBridge"
Cohesion: 0.06
Nodes (18): ClientNetworkBridge, CoWorldClientClient, ClientSyncBridge, Play, Retention, ClientSettings, HelloSender, CoWorldLog (+10 more)

### Community 3 - "CoWorldCommon"
Cohesion: 0.12
Nodes (14): CoWorldCommon, Logging plan, Client package, Common package, Folder structure, Notes, Server package, 11. `CoWorld/src/client/java/gladiatorsarius/coworld/client/ClientNetworkBridge.java` (Create) (+6 more)

### Community 4 - "SyncAdmission"
Cohesion: 0.11
Nodes (9): ExecutionSource, FrozenExecutionSource, SyncAdmission, PartSource, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST (+1 more)

### Community 5 - "jobs"
Cohesion: 0.17
Nodes (11): if, runs-on, jobs, client-start, name, on, pull_request, push (+3 more)

### Community 6 - "Snapshot adapter"
Cohesion: 0.05
Nodes (33): BlockEntityCapture, PistonState, BlockEntityCaptureTest, ChunkBlockEntityRestoreTest, Goal, Accessors and mixins, Block entities and pistons, Block entities: canonical data hygiene (+25 more)

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 8 - "PartitionState"
Cohesion: 0.19
Nodes (3): Partition, Partitions, PartitionState

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 14 - "net.minecraft.core.BlockPos"
Cohesion: 0.07
Nodes (14): NativeChunkCaptureTest, Run, LevelLightEngine, ChunkHeightmapRestore, Layer, ChunkLightRestore, Layer, ChunkTerrainRestore (+6 more)

### Community 16 - "AGENTS.md"
Cohesion: 0.17
Nodes (10): Build and test, Commits, branches, pull requests, Design docs are the contract, Graphify code graph, Logging, Performance first, Project overview, Repository layout (+2 more)

### Community 17 - "pull_request_template.md"
Cohesion: 0.25
Nodes (7): Changes, Checklist, Linked issue, Performance, Summary, Testing, Type

### Community 18 - "Syncing order"
Cohesion: 0.18
Nodes (11): 1. Manifest and validation, 2. Runtime first, 3. Server setup, 4. World bootstrap and all player data, 5. Required chunk snapshots and catch-up, 6. Commit before ticking, 7. Background sync, 8. Continuous simulation cycle (+3 more)

### Community 19 - "CoWorldServer.java"
Cohesion: 0.10
Nodes (3): CoWorldDefaults, ProtocolVersion, CoWorldLog

### Community 20 - "ServerSyncCoordinator.java"
Cohesion: 0.07
Nodes (4): SyncPackets, SyncAdmissionResult, SyncCacheStatus, SyncFilePart

### Community 21 - "dry_run"
Cohesion: 0.15
Nodes (13): default, description, type, dry_run, resume_draft, on, push, workflow_dispatch (+5 more)

### Community 22 - "Border-only connection detection"
Cohesion: 0.22
Nodes (9): Border changes and piston moves, Border-only connection detection, Boundary graph algorithm, Dependency-rule requirements, Minimum detector validation cases, Purpose, Redstone, Topology changes and moving machines (+1 more)

### Community 23 - ".add"
Cohesion: 0.08
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 24 - "Ownership handover"
Cohesion: 0.25
Nodes (8): Complete-state scope, Optional verification, Ownership handover, Purpose, Role collapse, State and readiness, Transfer, Triggers

### Community 25 - "SyncAttempt"
Cohesion: 0.10
Nodes (12): Pin, ExecutionFileInspection, Details, SyncAttempt, Guard, PreparedRevision, Publication, ACTIVE (+4 more)

### Community 26 - "FieldAccessor"
Cohesion: 0.11
Nodes (5): AdapterAccessor, FieldAccessor, Mismatch, Timing, Member

### Community 27 - "PingProber"
Cohesion: 0.07
Nodes (11): CoWorldConfig, HandshakeHandler, State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO, PingProber (+3 more)

### Community 28 - "CoWorld"
Cohesion: 0.50
Nodes (3): CoWorld, License, Setup

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "AcquirePoiMixin.java"
Cohesion: 0.15
Nodes (5): AcquirePoiMixin, SetClosestHomeAsWalkTargetMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 35 - "SyncAttemptTest"
Cohesion: 0.15
Nodes (4): CachePins, WriteQueue, CachePinsTest, SyncAttemptTest

### Community 36 - "release_app.py"
Cohesion: 0.06
Nodes (46): lamp_ticks(), pos(), Reader, verify_blocks(), verify_capture(), verify_full_root(), verify_production_jar(), api() (+38 more)

### Community 37 - "AdapterManifestTest"
Cohesion: 0.05
Nodes (9): AdapterManifest, DefaultValue, Entry, Field, AdapterManifestException, AdapterManifestLoader, SnapshotAdapter, Envelope (+1 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "RngCapture"
Cohesion: 0.18
Nodes (3): RngCapture, PositionRandom, LegacyRandomSource

### Community 42 - "SyncManifest"
Cohesion: 0.12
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

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.18
Nodes (8): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.11
Nodes (11): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetHiddenStateMixin, SetWalkTargetFromBlockMemoryMixin (+3 more)

### Community 63 - "at"
Cohesion: 0.13
Nodes (5): CompositeBehaviorAccess, CompositeBehaviorMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 69 - ".rejects"
Cohesion: 0.10
Nodes (4): ManifestEntry, CacheDeclarationTest, Check, ManifestEntryTest

### Community 70 - ".reason"
Cohesion: 0.10
Nodes (6): ClientSyncReceiverTest, Setup, Fixtures, ManifestBuilderTest, SyncAdmissionTest, Fixture

### Community 72 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.21
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 75 - "ServerSyncCoordinator"
Cohesion: 0.16
Nodes (3): ServerSyncCoordinator, Session, ServerSyncCoordinatorTest

### Community 76 - "CoWorldServer"
Cohesion: 0.32
Nodes (5): CoWorldServer, Debug, Logging messages, Normal, Warnings and errors (always shown)

### Community 77 - "CachePublisher"
Cohesion: 0.16
Nodes (3): CachePublisher, SimpleFileVisitor<>, SyncFailure

### Community 82 - "BackgroundSyncQueueTest"
Cohesion: 0.15
Nodes (13): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest, Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync (+5 more)

### Community 83 - "AdapterAccessorTest"
Cohesion: 0.18
Nodes (3): MethodAccessor, AdapterAccessorTest, Fixture

### Community 84 - "ClientSyncReceiver"
Cohesion: 0.13
Nodes (3): ClientSyncReceiver, SyncAllowance, SyncAllowanceTest

### Community 85 - "CanonicalReaderTest"
Cohesion: 0.16
Nodes (3): CanonicalReader, Limits, CanonicalReaderTest

### Community 86 - "ManifestBuilder"
Cohesion: 0.13
Nodes (10): ExecutionRoot, ExecutionSnapshot, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp (+2 more)

### Community 90 - "ChunkDeltaReceiverTest.java"
Cohesion: 0.11
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 93 - "CoWorldPackets"
Cohesion: 0.07
Nodes (3): CoWorldPackets, CacheDeclaration, CoWorldPacketsValidationTest

### Community 94 - "java.nio.file.FileVisitResult"
Cohesion: 0.21
Nodes (4): SimpleFileVisitor<>, CacheUsage, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 95 - "Boundary"
Cohesion: 0.17
Nodes (5): Boundary, Scope, ChunkCatchUpSession, ChunkCatchUpTest, Snapshot and delta ordering

### Community 98 - "ChunkDeltaReceiver"
Cohesion: 0.20
Nodes (9): ChunkCatchUp, Delta, ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt (+1 more)

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 100 - "steps"
Cohesion: 0.36
Nodes (12): steps, steps, GH_TOKEN, steps, steps, steps, env, if (+4 more)

### Community 103 - "OneShotAccess"
Cohesion: 0.15
Nodes (4): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin

### Community 104 - "run"
Cohesion: 0.18
Nodes (11): defaults, if, runs-on, defaults, run, build, server-smoke, working-directory (+3 more)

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

### Community 112 - ".capture"
Cohesion: 0.18
Nodes (3): Prepared, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, MovementBrain

### Community 115 - "with"
Cohesion: 0.20
Nodes (10): with, cache-read-only, distribution, fetch-depth, if-no-files-found, java-version, name, path (+2 more)

### Community 120 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.20
Nodes (6): SnapshotEntityGraph, Member, Row, SnapshotEnvelopeBatch, TransferUnit, TransferUnitTest

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 124 - ".stage"
Cohesion: 0.11
Nodes (5): BlockSnapshotRestore, ChunkSectionRestore, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 125 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 126 - "AdmittedDelta"
Cohesion: 0.16
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 127 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 128 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 131 - "Technical Plan (Architecture)"
Cohesion: 0.18
Nodes (11): Accept and Decline behavior, Data flow, Hello validation and cache handoff, Logging, Packet and component responsibilities, Packet schema, Probe transport and thread behavior, Rejection routing (+3 more)

### Community 134 - "native-armor-stand-validation"
Cohesion: 0.29
Nodes (7): native-armor-stand-validation, if, permissions, runs-on, timeout-minutes, actions, contents

### Community 136 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 137 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 140 - "mutation"
Cohesion: 0.50
Nodes (4): mutation, defaults, if, runs-on

### Community 145 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 148 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

## Knowledge Gaps
- **27 isolated node(s):** `INT`, `LONG`, `POSITION`, `OPTIONAL_POSITION`, `POSITION_LIST` (+22 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 572 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **60 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `jobs` connect `release.yml` to `plan`, `stage`, `check`, `land`?**
  _High betweenness centrality (0.035) - this node is a cross-community bridge._
- **Are the 26 inferred relationships involving `CanonicalWriter` (e.g. with `.canonical()` and `.canonical()`) actually correct?**
  _`CanonicalWriter` has 26 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INT`, `LONG`, `POSITION` to the rest of the system?**
  _27 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.junit.jupiter.api.Test` be split into smaller, more focused modules?**
  _Cohesion score 0.10083256244218317 - nodes in this community are weakly interconnected._
- **Why does `Snapshot adapter` connect `Snapshot adapter` to `ClientSyncBridge`, `coremodel.md`, `CoWorldCommon`, `net.minecraft.core.BlockPos`?**
  _High betweenness centrality (0.028) - this node is a cross-community bridge._
- **Are the 21 inferred relationships involving `ManifestEntry` (e.g. with `.acceptsTwoDistinctPaths()` and `.copiesManifestList()`) actually correct?**
  _`ManifestEntry` has 21 INFERRED edges - model-reasoned connections that need verification._
- **Should `ClientSyncBridge` be split into smaller, more focused modules?**
  _Cohesion score 0.055364905056051246 - nodes in this community are weakly interconnected._