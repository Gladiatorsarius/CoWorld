# Graph Report - CoWorld  (2026-12-26)

## Corpus Check
- 205 files · ~120,799 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .bat 1)

## Summary
- 3294 nodes · 10981 edges · 149 communities (86 shown, 63 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 1122 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `71ebf519`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- org.junit.jupiter.api.Test
- ClientSyncBridge
- coremodel.md
- CoWorldServer
- ExecutionSource
- jobs
- BlockEntityCapture
- steps
- RngCaptureTest
- Single implementation list
- Client server bootstrap
- Snapshot adapter
- Core model: live chunk simulation offloading
- .loadOrCreate
- NativeChunkCaptureTest.java
- HelloTest
- AGENTS.md
- pull_request_template.md
- Syncing order
- net.minecraft.resources.Identifier
- dry_run
- Border-only connection detection
- CanonicalWriter
- Ownership handover
- AdapterManifestLoader
- EntityCaptureTest
- PingProber
- CoWorld
- .stage
- net.minecraft.world.entity.LivingEntity
- AcquirePoiMixin.java
- SyncAttemptTest
- release_app.py
- CanonicalChunkHasher
- Delta sync
- testing.md
- SyncAttempt
- net.minecraft.world.entity.ai.behavior.BehaviorControl
- SyncManifest
- Multi-client arbitration
- Player border handover
- Rejoin
- net.minecraft.network.FriendlyByteBuf
- Disconnect
- Server configuration
- Entity handover
- net.minecraft.nbt.CompoundTag
- BrainCaptureTest
- .reason
- BrainCapture
- ChunkDeltaReceiverTest
- VillagerBehaviorCapture
- BrainCapture.java
- org.spongepowered.asm.mixin.Mixin
- OneShotFixture
- .prepare
- at
- CachePublisher
- net.minecraft.world.entity.Entity
- .end
- ChunkDeltaReceiver
- .field
- TokenBucketTest
- .rejects
- .roots
- ScheduledTickCapture
- PartitionState
- with
- Decline
- ServerSyncCoordinator
- CoWorld Handshake
- SyncFilePart
- net.minecraft.core.BlockPos
- CanonicalNbtTest
- .revisionId
- PathCapture
- net.minecraft.world.level.ChunkPos
- AdapterManifestTest
- SyncAllowance
- CanonicalReaderTest
- ManifestBuilder
- .stagingPath
- CoWorldLog
- ChunkDeltaReceiverTest.java
- ServerSyncCoordinator.java
- release.yml
- State
- Boundary
- .accepts
- net.minecraft.world.entity.ai.Brain
- CoWorldConfig
- CoWorld release App rollout
- SensingCaptureTest.java
- OneShotAccess
- Initial sync
- Technical Plan (Architecture)
- plan
- stage
- SyncSendLedger
- NavigationCapture
- Bugs
- SnapshotAdapter
- .register
- AdmittedDeltaTest
- SetEntityLookTargetSometimesMixin.java
- CompoundFrame
- Handshake
- BlockEventCapture
- RngCapture
- java.nio.file.FileVisitResult
- SyncAdmission
- UnknownRandomSource
- Hosted release App pilot proposal, not started
- steps
- env
- run
- check
- land
- ExtraCapture
- with
- AdmittedDelta
- AdapterManifestException
- .inspectExecutionFiles
- native-chunk-light-validation
- PositionRandom
- .putInt
- Alternatives Considered
- State
- TransferUnit
- TriggerGateMixin.java
- State
- Publication
- mutation
- CachePinsTest

## God Nodes (most connected - your core abstractions)
1. `CanonicalWriter` - 110 edges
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

## Communities (149 total, 63 thin omitted)

### Community 0 - "org.junit.jupiter.api.Test"
Cohesion: 0.07
Nodes (4): CanonicalWriterTest, ProtocolVersionTest, SyncWireTest, SyncAdmissionTest

### Community 1 - "ClientSyncBridge"
Cohesion: 0.17
Nodes (5): ClientSyncBridge, Play, Retention, ClientSyncBridgeTest, Link

### Community 3 - "CoWorldServer"
Cohesion: 0.09
Nodes (20): CoWorldClientClient, CoWorldCommon, CoWorldServer, Logging plan, Client package, Common package, Folder structure, Notes (+12 more)

### Community 4 - "ExecutionSource"
Cohesion: 0.16
Nodes (3): ExecutionSource, FrozenExecutionSource, PartSource

### Community 5 - "jobs"
Cohesion: 0.17
Nodes (11): if, runs-on, jobs, client-start, name, on, pull_request, push (+3 more)

### Community 6 - "BlockEntityCapture"
Cohesion: 0.16
Nodes (3): BlockEntityCapture, PistonState, BlockEntityCaptureTest

### Community 7 - "steps"
Cohesion: 0.07
Nodes (29): concurrency, cancel-in-progress, group, BOT_SHA, BRANCH, GH_TOKEN, RUN_ID, jobs (+21 more)

### Community 9 - "Single implementation list"
Cohesion: 0.09
Nodes (22): 10. Probe echo in `ClientNetworkBridge.java`, 12. `CoWorld/src/main/java/gladiatorsarius/coworld/common/CoWorldCommon.java` (Modify), 13. `docs/handshake.md` (Modify), 14. `docs/folder-structure.md` (Modify), 15. `CoWorld/src/test/java/gladiatorsarius/coworld/common/protocol/CoWorldPacketsTest.java` (Not present), 16. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/HandshakeHandlerTest.java` (Not present), 17. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/PingProberTest.java` (Not present), 18. `CoWorld/src/test/java/gladiatorsarius/coworld/server/handshake/SessionManagerTest.java` (Not present) (+14 more)

### Community 10 - "Client server bootstrap"
Cohesion: 0.29
Nodes (7): Client server bootstrap, Failure, Lifecycle and networking, Region and data, Same-process mod environment, Start conditions, TPS guard

### Community 11 - "Snapshot adapter"
Cohesion: 0.05
Nodes (40): LevelLightEngine, ChunkLightRestore, Layer, ChunkLightRestoreTest, LightChunkGetter, Goal, Accessors and mixins, Block entities and pistons (+32 more)

### Community 12 - "Core model: live chunk simulation offloading"
Cohesion: 0.29
Nodes (7): Borders and explicit shadow exceptions, Core model: live chunk simulation offloading, Disconnect and cache, Joining, Networking and conflicts, Ownership, Simulation distance update

### Community 13 - ".loadOrCreate"
Cohesion: 0.18
Nodes (3): IdentityStore, SyncIdentity, IdentityStoreTest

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

### Community 20 - "net.minecraft.resources.Identifier"
Cohesion: 0.06
Nodes (4): SyncPackets, SyncAdmissionResult, SyncCacheStatus, CacheUsage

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

### Community 32 - ".stage"
Cohesion: 0.12
Nodes (4): BlockSnapshotRestore, BlockSnapshotRestoreTest, ChunkSectionRestoreTest, HolderOwner<>

### Community 33 - "net.minecraft.world.entity.LivingEntity"
Cohesion: 0.22
Nodes (4): VisibilityMemoryAccess, VisibilityMemoryCapture, VisibilityMemoryMixin, VisibilityMemoryCaptureTest

### Community 34 - "AcquirePoiMixin.java"
Cohesion: 0.17
Nodes (4): AcquirePoiMixin, StrollAroundPoiMixin, StrollToPoiListMixin, StrollToPoiMixin

### Community 36 - "release_app.py"
Cohesion: 0.06
Nodes (46): lamp_ticks(), pos(), Reader, verify_blocks(), verify_capture(), verify_full_root(), verify_production_jar(), api() (+38 more)

### Community 38 - "Delta sync"
Cohesion: 0.25
Nodes (8): Delta sync, Heartbeats and completed cycles, Inputs from outside, Latest applied state, Ordering and recovery, Other chunks and hash checks, Purpose, Results and batching

### Community 40 - "SyncAttempt"
Cohesion: 0.12
Nodes (6): Pin, SyncAttempt, Guard, PreparedRevision, Transport, VerifiedRevision

### Community 41 - "net.minecraft.world.entity.ai.behavior.BehaviorControl"
Cohesion: 0.22
Nodes (3): CompositeBehaviorCapture, TimedBehaviorCapture, Slot

### Community 42 - "SyncManifest"
Cohesion: 0.11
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

### Community 52 - "BrainCaptureTest"
Cohesion: 0.13
Nodes (4): BrainCaptureTest, DoNothing, Brain<net.minecraft.world.entity.monster.piglin.Piglin>, TestBrain

### Community 53 - ".reason"
Cohesion: 0.16
Nodes (3): RuntimeArtifactSelection, ExecutionSourceTest, RuntimeArtifactSelectionTest

### Community 54 - "BrainCapture"
Cohesion: 0.15
Nodes (3): BrainCapture, LiveMemories, Prepared

### Community 57 - "VillagerBehaviorCapture"
Cohesion: 0.17
Nodes (9): VillagerBehaviorCapture, Kind, INT, ITEM_SET, LONG, OPTIONAL_POSITION, POSITION, POSITION_LIST (+1 more)

### Community 59 - "org.spongepowered.asm.mixin.Mixin"
Cohesion: 0.12
Nodes (10): BabyFollowAdultMixin, GoToClosestVillageMixin, InsideBrownianWalkMixin, InteractWithMixin, RandomStrollMixin, SetEntityLookTargetMixin, SetWalkTargetFromBlockMemoryMixin, SetWalkTargetFromLookTargetMixin (+2 more)

### Community 62 - "at"
Cohesion: 0.11
Nodes (6): CompositeBehaviorAccess, CompositeBehaviorMixin, SetClosestHomeAsWalkTargetMixin, ConnectionSendMixin, ServerKeepAliveMixin, 6a. `CoWorld/src/main/java/gladiatorsarius/coworld/server/mixin/` (Create)

### Community 66 - "ChunkDeltaReceiver"
Cohesion: 0.22
Nodes (7): ChunkDeltaReceiver, Claim, Decision, Entry, Pending, Receipt, Stalled

### Community 67 - ".field"
Cohesion: 0.05
Nodes (9): AdapterAccessor, MethodAccessor, Mismatch, GoalCoverage, GoalField, Timing, AdapterAccessorTest, Fixture (+1 more)

### Community 70 - ".roots"
Cohesion: 0.22
Nodes (4): Setup, Fixtures, ManifestBuilderTest, Fixture

### Community 72 - "PartitionState"
Cohesion: 0.16
Nodes (3): Partition, Partitions, PartitionState

### Community 73 - "with"
Cohesion: 0.22
Nodes (17): steps, steps, steps, steps, steps, id, if, name (+9 more)

### Community 74 - "Decline"
Cohesion: 0.12
Nodes (4): Accept, Decline, AcceptTest, DeclineTest

### Community 76 - "CoWorld Handshake"
Cohesion: 0.17
Nodes (12): Additional Resources, CoWorld Handshake, Detailed Implementation Plan, Future Improvements, Goals, Non-Functional Requirements, Non-Goals, Open Questions (+4 more)

### Community 77 - "SyncFilePart"
Cohesion: 0.16
Nodes (3): SyncFilePart, ClientSyncReceiver, ClientSyncReceiverTest

### Community 82 - "net.minecraft.world.level.ChunkPos"
Cohesion: 0.26
Nodes (4): BackgroundSyncQueue, Chunk, PlayerSample, BackgroundSyncQueueTest

### Community 85 - "CanonicalReaderTest"
Cohesion: 0.16
Nodes (3): CanonicalReader, Limits, CanonicalReaderTest

### Community 86 - "ManifestBuilder"
Cohesion: 0.11
Nodes (11): ExecutionRoot, ExecutionSnapshot, ManifestBuilder, ChangedDuringBuildException, SimpleFileVisitor<>, EntryBudget, FileHasher, Stamp (+3 more)

### Community 89 - "CoWorldLog"
Cohesion: 0.11
Nodes (5): CoWorldLog, CoWorldLog, CoWorldLog, CoWorldLogTest, Verified native shape

### Community 90 - "ChunkDeltaReceiverTest.java"
Cohesion: 0.11
Nodes (16): Decision, ALREADY_REPRESENTED, GAP, INVALID_BOUNDARY, NEXT, WRONG_SCOPE, Kind, ALREADY_APPLIED (+8 more)

### Community 92 - "release.yml"
Cohesion: 0.18
Nodes (10): concurrency, cancel-in-progress, group, if, needs, runs-on, jobs, draft (+2 more)

### Community 95 - "Boundary"
Cohesion: 0.10
Nodes (7): ChunkCatchUp, Boundary, Delta, Scope, ChunkCatchUpSession, ChunkCatchUpSessionTest, ChunkCatchUpTest

### Community 99 - "CoWorld release App rollout"
Cohesion: 0.50
Nodes (3): Before enabling production, CoWorld release App rollout, If a check or draft fails

### Community 103 - "OneShotAccess"
Cohesion: 0.15
Nodes (5): OneShotAccess, DoorInteraction, InteractWithDoorMixin, OneShotStateMixin, SetHiddenStateMixin

### Community 104 - "Initial sync"
Cohesion: 0.20
Nodes (10): Deterministic chunk order, Eviction and insufficient space, Failure and resume, Initial sync, Mod-state policy, Mods, config, runtime and world scope, Order, Purpose (+2 more)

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
Cohesion: 0.24
Nodes (5): AdapterManifest, DefaultValue, Entry, Field, SnapshotAdapter

### Community 112 - ".register"
Cohesion: 0.19
Nodes (3): ClientNetworkBridge, ClientSettings, HelloSender

### Community 115 - "CompoundFrame"
Cohesion: 0.21
Nodes (3): CompoundFrame, Frame, ListFrame

### Community 116 - "Handshake"
Cohesion: 0.25
Nodes (8): Compatibility and cache validity, Disk allowance, Exchange, Execution-file admission, Handshake, Ping and deadlines, Purpose, Session state

### Community 120 - "java.nio.file.FileVisitResult"
Cohesion: 0.22
Nodes (4): SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>, SimpleFileVisitor<>

### Community 121 - "SyncAdmission"
Cohesion: 0.18
Nodes (6): SyncAdmission, Phase, ABORTED, ADMITTED, AWAITING_MANIFEST, SENDING

### Community 123 - "Hosted release App pilot proposal, not started"
Cohesion: 0.50
Nodes (3): Evidence to collect, Hosted release App pilot proposal, not started, Isolation before any write

### Community 124 - "steps"
Cohesion: 0.36
Nodes (12): steps, steps, GH_TOKEN, steps, steps, steps, env, if (+4 more)

### Community 125 - "env"
Cohesion: 0.20
Nodes (10): BASE, GH_TOKEN, LANDING_RECEIPT, RELEASE_PUSH_TOKEN, RELEASE_READ_TOKEN, RESUME, REVIEWED_PR_RULESET_ID, SHA (+2 more)

### Community 126 - "run"
Cohesion: 0.18
Nodes (11): defaults, if, runs-on, defaults, run, build, server-smoke, working-directory (+3 more)

### Community 127 - "check"
Cohesion: 0.28
Nodes (9): needs, permissions, runs-on, timeout-minutes, permissions, check, permissions, actions (+1 more)

### Community 128 - "land"
Cohesion: 0.29
Nodes (7): land, environment, if, needs, outputs, runs-on, receipt

### Community 130 - "with"
Cohesion: 0.20
Nodes (10): with, cache-read-only, distribution, fetch-depth, if-no-files-found, java-version, name, path (+2 more)

### Community 131 - "AdmittedDelta"
Cohesion: 0.16
Nodes (7): AdmittedDelta, State, ACKNOWLEDGED, APPLIED, APPLYING, BOUND, FAILED

### Community 135 - "native-chunk-light-validation"
Cohesion: 0.29
Nodes (7): native-chunk-light-validation, if, permissions, runs-on, timeout-minutes, actions, contents

### Community 139 - "Alternatives Considered"
Cohesion: 0.33
Nodes (6): Alternative A: Use one ping sample, Alternative B: Reject when any probe has the maximum RTT, Alternative C: Make the handshake mandatory, Alternative D: Use a separate bootstrap connection, Alternative E: Add a persistent session during login, Alternatives Considered

### Community 140 - "State"
Cohesion: 0.50
Nodes (4): State, AWAITING_SNAPSHOT, INSTALLED, RETIRED

### Community 142 - "TransferUnit"
Cohesion: 0.17
Nodes (4): SnapshotEnvelopeBatch, Envelope, TransferUnit, TransferUnitTest

### Community 144 - "State"
Cohesion: 0.40
Nodes (5): State, ACCEPTED, NORMAL_PLAY, PROBING, WAITING_FOR_HELLO

### Community 146 - "Publication"
Cohesion: 0.50
Nodes (4): Publication, ACTIVE, COMMITTING, RETIRED

### Community 147 - "mutation"
Cohesion: 0.50
Nodes (4): mutation, defaults, if, runs-on

## Knowledge Gaps
- **27 isolated node(s):** `INT`, `LONG`, `POSITION`, `OPTIONAL_POSITION`, `POSITION_LIST` (+22 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 562 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **63 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Snapshot adapter` connect `Snapshot adapter` to `coremodel.md`, `CoWorldServer`?**
  _High betweenness centrality (0.039) - this node is a cross-community bridge._
- **Are the 24 inferred relationships involving `CanonicalWriter` (e.g. with `.decodesBytesForTheExpectedChunk()` and `.refusesToReturnDecodedRootForWrongChunk()`) actually correct?**
  _`CanonicalWriter` has 24 INFERRED edges - model-reasoned connections that need verification._
- **What connects `INT`, `LONG`, `POSITION` to the rest of the system?**
  _27 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `org.junit.jupiter.api.Test` be split into smaller, more focused modules?**
  _Cohesion score 0.07307692307692308 - nodes in this community are weakly interconnected._
- **Why does `jobs` connect `release.yml` to `plan`, `stage`, `check`, `land`?**
  _High betweenness centrality (0.035) - this node is a cross-community bridge._
- **Are the 21 inferred relationships involving `ManifestEntry` (e.g. with `.acceptsTwoDistinctPaths()` and `.copiesManifestList()`) actually correct?**
  _`ManifestEntry` has 21 INFERRED edges - model-reasoned connections that need verification._
- **Should `CoWorldServer` be split into smaller, more focused modules?**
  _Cohesion score 0.09411764705882353 - nodes in this community are weakly interconnected._